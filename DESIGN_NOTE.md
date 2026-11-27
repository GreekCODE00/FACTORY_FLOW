# FactoryFlow ERP — System Design Note

## 1. Entity-Relationship Model (Normalized Room SQLite Schema)

```
[users] 1──* [sales_orders] *──1 [customers]
   │              │
   │              1──* [order_items] *──1 [products] 1──* [boms] 1──* [bom_items]
   │              │                            │
   │              1──0..1 [invoices] 1──* [invoice_items]
   │              │         │
   │              │         1──* [payments]
   │              1──* [dispatches] 1──* [dispatch_items]
   │
   ├──* [purchases] 1──* [purchase_items] (supplier_id -> [suppliers])
   ├──* [production_runs] 1──* [material_issues] & [expenses]
   ├──* [inventory_movements]  <-- Single source of truth for stock quantities
   └──* [audit_logs]           <-- Immutable actor/action/before/after trail
```

All tables enforce foreign-key integrity (`RESTRICT` on financial masters, `CASCADE` on document line items) and unique `idempotencyKey` indexes on transactional documents (`purchases`, `production_runs`, `sales_orders`, `invoices`, `dispatches`, `payments`) to eliminate duplicate postings.

---

## 2. Stock Ledger & Transaction Policy

- **No Mutable Balance Columns**: `raw_materials`, `packaging_materials`, and `products` intentionally omit mutable `stock_on_hand` columns. Closing stock for any `(itemCategory, itemId)` is computed strictly as `SUM(deltaQty)` from `inventory_movements`.
- **Traceability**: Every movement records `sourceDocType` (`OPENING_BALANCE`, `PURCHASE`, `PRODUCTION_ISSUE`, `PRODUCTION_OUTPUT`, `DISPATCH`), `sourceDocId`, `sourceDocNumber`, `actorUserId`, `unitRate`, and `valueDeltaPaise`.
- **Atomicity & Non-Negative Guards**: Every stock-changing operation executes inside `db.withTransaction { ... }`. Before writing negative deltas (material issue, packaging output consumption, sales dispatch), the transaction computes live ledger balance and aborts with a descriptive shortage exception if `requested > available`.
- **Unit Safety**: `UnitConverter` restricts conversions to matching physical families (`KG <-> G`, `LITRE <-> ML`, `CARTON <-> PACKET` via product-specific `packetsPerCarton`). Cross-family conversions raise `IllegalArgumentException`.

---

## 3. BOM Versioning & Variance Engine

- Editing a product recipe creates a new `BomEntity` row with `version + 1` and marks older versions `isActive = false`. Historical `ProductionRunEntity` rows store `bomId`, `bomVersion`, and `expectedYieldPackets` plus immutable `MaterialIssueEntity` snapshots (`plannedQty`, `actualIssuedQty`, `unitValuationRate`), ensuring past runs never mutate when recipes evolve.
- **Consumption Variance**: `((actualIssued - planned) / planned) * 100`. Flagged when `|variance| > bom.tolerancePercent` (e.g., Oil: `(10.5 - 10) / 10 = +5.00% > 2.00%` -> **FLAGGED**).
- **Yield Variance**: `((actualGoodPackets - expectedYield) / expectedYield) * 100`. Flagged when `|variance| > tolerance` (e.g., `(188 - 200) / 200 = -6.00%` -> **FLAGGED**).
- **Damaged Packaging**: Deducted from packaging inventory (`goodPackets + damagedPouches = 188 + 6 = 194 pouches`) without inflating finished goods (`+188 pkts`).

---

## 4. Costing, Valuation & GST Policy

- **Weighted-Average Valuation**: Updated atomically on every purchase:
  `newRate = (existingQty * existingRate + addedQty * purchaseRate) / (existingQty + addedQty)`
  Stored in `BigDecimal` (scale 4) to preserve exact rates such as `₹43.1250/kg`.
- **Exact Monetary Arithmetic**: Document totals, taxes, and payments are computed in `BigDecimal` and stored as integer paise (`Long`). Floating-point `Double`/`Float` types are excluded from all financial calculations.
- **Batch Cost Allocation**: Total Run Cost = `Raw Material Cost + Packaging Cost + Labour + Gas/Power`. Allocated across `actualGoodPackets` (`₹5,855.00 / 188 = ₹31.14/packet`).
- **GST & Invoice Immutability**: Compares factory state (`Tamil Nadu`) against customer `placeOfSupplyState`: same state applies `CGST 2.5% + SGST 2.5%`; different state applies `IGST 5%`. Posted invoices cannot be deleted or edited; reversals require issuing a Credit Note (`CANCELLED_BY_CN`).
