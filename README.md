# FactoryFlow — Order-to-Audit Manufacturing ERP (Android Edition)

**Project Context**: Individual internship project for the **Centre for Digital Infrastructure, NIT Tiruchirappalli**, built for a small-scale South Indian packaged snacks manufacturer (*Kaveri Traditional Snacks Pvt Ltd*, Tamil Nadu).

> **Platform Architecture Note**: Built inside the Android AI Studio Build environment as a native **Kotlin + Jetpack Compose + Material 3 + Room (SQLite)** offline-capable transactional Android ERP application with adaptive phone/tablet layouts, local `PdfDocument` GST invoice/report generation, CSV export, and Robolectric JVM verification.

---

## Key Features Implemented

- **Role-Based Access Control (Service-Enforced)**:
  - **Owner (`owner` / `demo123`)**: Executive dashboard, KPIs, variance alerts, cost/packet analytics, approvals, reports, demo benchmark controls.
  - **Salesman A (`salesman_a` / `demo123`) & Salesman B (`salesman_b` / `demo123`)**: Mobile-first field order entry, scoped *My Orders* (strictly isolated by `salesmanUserId`), customer-wise sales.
  - **Factory Admin (`admin` / `demo123`)**: Order inbox with inline quantity/price editing, stock availability & shortage alerts, approval/rejection, GST invoicing, stock-guarded dispatch (full/partial), payment recording, Credit Note cancellation.
  - **Production Supervisor (`supervisor` / `demo123`)**: Purchases with weighted-average valuation, versioned BOMs, production runs, material issues, output/wastage posting, labour & gas/power overheads.
  - **Accountant / Auditor (`auditor` / `demo123`)**: Strictly read-only access to all 14 reports, GST summaries, invoices, complete stock ledger, audit logs, and CSV/PDF exports.
- **Immutable Inventory Ledger (`inventory_movements`)**: Stock balances are never directly overwritten; every balance is computed dynamically from ledger deltas linked to source documents, actors, and timestamps inside atomic Room `@Transaction` blocks.
- **Exact Financial Arithmetic**: All money totals use integer paise (`Long`) and `BigDecimal` (`RoundingMode.HALF_UP`, scale 3–4 for unit valuation rates) — zero floating-point arithmetic.
- **GST Compliance Prototype**: Intra-state (`Tamil Nadu -> Tamil Nadu`: CGST 2.5% + SGST 2.5%) vs Inter-state (`Tamil Nadu -> Karnataka`: IGST 5%), financial-year sequential invoice numbering (`FF/2026-27/0001`), downloadable PDF Tax Invoices, and Credit Note cancellation (no silent deletion).
- **14 Date-Filterable Reports + CSV & PDF Exports**: Derived live from SQLite records.

---

## Build & Test Commands

```bash
# Run full unit + Robolectric benchmark verification suite
gradle :app:testDebugUnitTest

# Build debug APK
gradle assembleDebug
```

---

## Verified Benchmark Results

Executed from a clean database (`BenchmarkSeeder.seedOpeningState()` -> Steps 1–9):

| Metric | Expected Benchmark | Verified Result |
|---|---|---|
| Flour Weighted Avg Rate | ₹43.125/kg | ₹43.1250/kg |
| Flour Closing Balance | 120 kg | 120 kg |
| Oil Closing Balance | 19.5 litres | 19.5 L |
| Spice Mix Closing Balance | 3.8 kg | 3.8 kg |
| Pouches Closing Balance | 306 pieces | 306 pcs (500 - 188 - 6) |
| Cartons Closing Balance | 21 pieces | 21 pcs (30 - 9) |
| Finished Goods After Production | 238 packets | 238 pkts (50 + 188) |
| Finished Goods After Retailer A Dispatch | 88 packets | 88 pkts (238 - 150) |
| Yield Variance | -6%, flagged | -6.00%, flagged |
| Oil Consumption Variance | +5%, flagged | +5.00%, flagged |
| Retailer A Taxable / CGST / SGST / Total | ₹7,500 / ₹187.50 / ₹187.50 / ₹7,875 | ₹7,500.00 / ₹187.50 / ₹187.50 / ₹7,875.00 |
| Retailer A Outstanding After ₹4,000 Payment | ₹3,875 | ₹3,875.00 |
| Distributor B Shortage (120 req vs 88 avail) | 32 packets | 32 pkts (dispatch blocked > 88) |
| Material + Packaging Cost | ₹4,055 | ₹4,055.00 |
| Total Run Cost (incl. ₹1,200 + ₹600) | ₹5,855 | ₹5,855.00 |
| Cost Per Good Packet | ~₹31.14 | ₹31.14 (5855 / 188 = 31.1436) |

---

## Assumptions & Limitations

1. **Prototype GST Scope**: Covers 5% HSN slab (`21069099`) for packaged snacks and state-based CGST+SGST vs IGST branching; does not integrate with live GSTN e-Invoice/IRN APIs.
2. **Local SQLite Persistence**: Uses Room SQLite for single-device offline-capable atomic transactions and deterministic benchmark testing rather than a remote PostgreSQL instance.
3. **Invoice Immutability**: Posted invoices cannot be deleted or edited; corrections are handled via Credit Note cancellation (`CANCELLED_BY_CN`).

---

## 8-Minute Demonstration Flow

1. **0:00 – 1:00 (Owner & Setup)**: Sign in as `owner`, inspect Dashboard, tap **Reset Opening** to start cleanly from Step 0 opening balances.
2. **1:00 – 2:00 (Supervisor — Purchase)**: Switch to `supervisor` -> **Purchases** -> Post 60 kg Flour @ ₹45/kg -> show Weighted Avg rate updating to `₹43.125/kg`.
3. **2:00 – 3:30 (Supervisor — Production)**: Go to **Production** -> Start Run -> issue 40 kg Flour, 10.5 L Oil (`+5%` flagged), 1.2 kg Spice -> Record Output `188` good, `6` damaged pouches, `9` cartons (`-6%` yield flagged, material cost `₹4,055`).
4. **3:30 – 4:30 (Salesman A — Mobile Entry)**: Switch to `salesman_a` -> select Retailer A (Tamil Nadu) -> order `150` pkts -> submit.
5. **4:30 – 5:30 (Admin — Verify, Invoice, Dispatch)**: Switch to `admin` -> verify & approve -> **Create GST Invoice** (`₹7,875` with CGST/SGST) -> export PDF -> **Dispatch** 150 pkts (`88` pkts remaining).
6. **5:30 – 6:30 (Salesman B & Shortage Guard)**: Switch to `salesman_b` -> verify Salesman A's order is hidden -> order `120` pkts for Distributor B (Karnataka) -> switch to `admin` -> show `Shortage: 32 pkts` alert & IGST 5% calculation.
7. **6:30 – 7:15 (Payment & Overheads)**: Record `₹4,000` payment on Retailer A invoice (`₹3,875` due); switch to `supervisor` -> add `₹1,200` labour + `₹600` gas/power (`₹5,855` total, `₹31.14/pkt`).
8. **7:15 – 8:00 (Auditor Console)**: Switch to `auditor` (READ-ONLY) -> inspect all 14 reports, Audit Trail, and export CSV/PDF.
