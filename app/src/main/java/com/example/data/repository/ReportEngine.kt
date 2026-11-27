package com.example.data.repository

import com.example.data.db.CustomerEntity
import com.example.data.db.InventoryMovementEntity
import com.example.data.db.InvoiceEntity
import com.example.data.db.InvoiceItemEntity
import com.example.data.db.MaterialIssueEntity
import com.example.data.db.PackagingMaterialEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ProductEntity
import com.example.data.db.ProductionRunEntity
import com.example.data.db.PurchaseEntity
import com.example.data.db.PurchaseItemEntity
import com.example.data.db.RawMaterialEntity
import com.example.data.db.SupplierEntity
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.ReportType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportTable(
  val reportType: ReportType,
  val headers: List<String>,
  val rows: List<List<String>>,
  val summaryFooter: String,
)

object ReportEngine {
  private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

  private fun fmtDate(ts: Long): String = dateFormat.format(Date(ts))

  fun buildReport(
    type: ReportType,
    fromMillis: Long,
    toMillis: Long,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    rawMaterials: List<RawMaterialEntity>,
    packagingMaterials: List<PackagingMaterialEntity>,
    purchases: List<PurchaseEntity>,
    purchaseItems: List<PurchaseItemEntity>,
    productionRuns: List<ProductionRunEntity>,
    materialIssues: List<MaterialIssueEntity>,
    invoices: List<InvoiceEntity>,
    invoiceItems: List<InvoiceItemEntity>,
    payments: List<PaymentEntity>,
    movements: List<InventoryMovementEntity>,
    nowMillis: Long = System.currentTimeMillis(),
  ): ReportTable {
    val customerById = customers.associateBy { it.id }
    val supplierById = suppliers.associateBy { it.id }
    val stockBalances =
      movements
        .groupBy { it.itemCategory to it.itemId }
        .mapValues { (_, list) ->
          list.fold(BigDecimal.ZERO) { acc, m -> acc.add(m.deltaQty) }.setScale(3, RoundingMode.HALF_UP)
        }

    return when (type) {
      ReportType.SALES_REGISTER -> {
        val filtered = invoices.filter { it.invoiceDate in fromMillis..toMillis }
        val rows =
          filtered.map { inv ->
            listOf(
              inv.invoiceNumber,
              fmtDate(inv.invoiceDate),
              customerById[inv.customerId]?.name ?: "Customer #${inv.customerId}",
              inv.placeOfSupplyState,
              DecimalMath.formatPaise(inv.taxableAmountPaise),
              DecimalMath.formatPaise(inv.cgstPaise + inv.sgstPaise + inv.igstPaise),
              DecimalMath.formatPaise(inv.totalAmountPaise),
              inv.status.label,
            )
          }
        val total = filtered.filter { it.status == InvoiceStatus.POSTED }.sumOf { it.totalAmountPaise }
        ReportTable(
          type,
          listOf("Invoice #", "Date", "Customer", "Supply State", "Taxable", "GST", "Total", "Status"),
          rows,
          "Posted Sales Total: ${DecimalMath.formatPaise(total)} (${filtered.size} invoices)",
        )
      }

      ReportType.CUSTOMER_WISE_SALES -> {
        val posted = invoices.filter { it.invoiceDate in fromMillis..toMillis && it.status == InvoiceStatus.POSTED }
        val grouped = posted.groupBy { it.customerId }
        val rows =
          grouped.entries.map { (custId, invs) ->
            val cust = customerById[custId]
            val taxable = invs.sumOf { it.taxableAmountPaise }
            val tax = invs.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise }
            val total = invs.sumOf { it.totalAmountPaise }
            listOf(
              cust?.name ?: "Customer #$custId",
              cust?.state ?: "-",
              invs.size.toString(),
              DecimalMath.formatPaise(taxable),
              DecimalMath.formatPaise(tax),
              DecimalMath.formatPaise(total),
            )
          }
        ReportTable(
          type,
          listOf("Customer", "State", "Invoices", "Taxable", "GST", "Total Sales"),
          rows,
          "Total Customers Billed: ${rows.size}",
        )
      }

      ReportType.PRODUCT_WISE_SALES -> {
        val validInvoiceIds =
          invoices.filter { it.invoiceDate in fromMillis..toMillis && it.status == InvoiceStatus.POSTED }.map { it.id }.toSet()
        val items = invoiceItems.filter { it.invoiceId in validInvoiceIds }
        val grouped = items.groupBy { it.productId }
        val rows =
          grouped.entries.map { (_, lines) ->
            val qty = lines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.quantity) }
            val taxable = lines.sumOf { it.taxableAmountPaise }
            val total = lines.sumOf { it.lineTotalPaise }
            listOf(
              lines.first().productName,
              lines.first().hsnCode,
              DecimalMath.formatQty(qty),
              DecimalMath.formatPaise(taxable),
              DecimalMath.formatPaise(total),
            )
          }
        ReportTable(
          type,
          listOf("Product", "HSN", "Qty Sold (pkts)", "Taxable Value", "Total Inc. GST"),
          rows,
          "Products Sold: ${rows.size}",
        )
      }

      ReportType.GST_OUTWARD_SUMMARY -> {
        val posted = invoices.filter { it.invoiceDate in fromMillis..toMillis && it.status == InvoiceStatus.POSTED }
        val rows =
          posted.map { inv ->
            listOf(
              inv.invoiceNumber,
              inv.customerGstin,
              inv.placeOfSupplyState,
              DecimalMath.formatPaise(inv.taxableAmountPaise),
              DecimalMath.formatPaise(inv.cgstPaise),
              DecimalMath.formatPaise(inv.sgstPaise),
              DecimalMath.formatPaise(inv.igstPaise),
              DecimalMath.formatPaise(inv.totalAmountPaise),
            )
          }
        val cgst = posted.sumOf { it.cgstPaise }
        val sgst = posted.sumOf { it.sgstPaise }
        val igst = posted.sumOf { it.igstPaise }
        ReportTable(
          type,
          listOf("Invoice #", "Cust GSTIN", "POS", "Taxable", "CGST 2.5%", "SGST 2.5%", "IGST 5%", "Total"),
          rows,
          "Total GST Outward: CGST ${DecimalMath.formatPaise(cgst)} | SGST ${DecimalMath.formatPaise(sgst)} | IGST ${DecimalMath.formatPaise(igst)}",
        )
      }

      ReportType.PURCHASE_REGISTER -> {
        val filtered = purchases.filter { it.purchaseDate in fromMillis..toMillis }
        val rows =
          filtered.map { p ->
            val lines = purchaseItems.filter { it.purchaseId == p.id }
            val summary = lines.joinToString { "${it.itemName} (${DecimalMath.formatQty(it.quantity)} ${it.unit.symbol})" }
            listOf(
              p.purchaseNumber,
              fmtDate(p.purchaseDate),
              supplierById[p.supplierId]?.name ?: "Supplier #${p.supplierId}",
              p.invoiceRef,
              summary,
              DecimalMath.formatPaise(p.totalAmountPaise),
            )
          }
        ReportTable(
          type,
          listOf("Purchase #", "Date", "Supplier", "Bill Ref", "Items", "Total"),
          rows,
          "Total Purchases: ${DecimalMath.formatPaise(filtered.sumOf { it.totalAmountPaise })}",
        )
      }

      ReportType.RAW_MATERIAL_SUMMARY -> {
        val rows =
          rawMaterials.map { rm ->
            val bal = stockBalances[InventoryCategory.RAW_MATERIAL to rm.id] ?: DecimalMath.ZERO
            val valuePaise = DecimalMath.multiplyQtyByRateToPaise(bal, rm.weightedAvgRatePerUnit)
            listOf(
              rm.code,
              rm.name,
              "${DecimalMath.formatQty(bal)} ${rm.unit.symbol}",
              DecimalMath.formatRate(rm.weightedAvgRatePerUnit),
              DecimalMath.formatPaise(valuePaise),
              if (bal <= rm.reorderLevel) "LOW" else "OK",
            )
          }
        ReportTable(
          type,
          listOf("Code", "Raw Material", "Closing Stock", "W.Avg Rate", "Stock Value", "Status"),
          rows,
          "Raw Material SKUs: ${rows.size}",
        )
      }

      ReportType.PACKAGING_STOCK_SUMMARY -> {
        val rows =
          packagingMaterials.map { pm ->
            val bal = stockBalances[InventoryCategory.PACKAGING to pm.id] ?: DecimalMath.ZERO
            val valuePaise = DecimalMath.multiplyQtyByRateToPaise(bal, pm.weightedAvgRatePerUnit)
            listOf(
              pm.code,
              pm.name,
              "${DecimalMath.formatQty(bal)} ${pm.unit.symbol}",
              DecimalMath.formatRate(pm.weightedAvgRatePerUnit),
              DecimalMath.formatPaise(valuePaise),
              if (bal <= pm.reorderLevel) "LOW" else "OK",
            )
          }
        ReportTable(
          type,
          listOf("Code", "Packaging Item", "Closing Stock", "W.Avg Rate", "Stock Value", "Status"),
          rows,
          "Packaging SKUs: ${rows.size}",
        )
      }

      ReportType.FINISHED_GOODS_SUMMARY -> {
        val rows =
          products.map { p ->
            val bal = stockBalances[InventoryCategory.FINISHED_GOOD to p.id] ?: DecimalMath.ZERO
            val cartons =
              if (p.packetsPerCarton > 0) bal.divide(BigDecimal(p.packetsPerCarton), 1, RoundingMode.DOWN)
              else BigDecimal.ZERO
            val salesValuePaise = DecimalMath.multiplyQtyByRateToPaise(bal, DecimalMath.paiseToRupees(p.sellingPricePaise))
            listOf(
              p.sku,
              p.name,
              "${DecimalMath.formatQty(bal)} pkts",
              "${cartons.toPlainString()} ctns",
              DecimalMath.formatPaise(p.sellingPricePaise),
              DecimalMath.formatPaise(salesValuePaise),
            )
          }
        ReportTable(
          type,
          listOf("SKU", "Product", "Closing Stock", "Cartons Eq.", "Selling Price", "Stock Sales Value"),
          rows,
          "Finished Good SKUs: ${rows.size}",
        )
      }

      ReportType.COMPLETE_STOCK_LEDGER -> {
        val filtered = movements.filter { it.createdAt in fromMillis..toMillis }
        val rows =
          filtered.map { m ->
            val sign = if (m.deltaQty >= BigDecimal.ZERO) "+" else ""
            listOf(
              fmtDate(m.createdAt),
              m.itemCategory.label,
              m.itemName,
              "$sign${DecimalMath.formatQty(m.deltaQty)} ${m.unit.symbol}",
              DecimalMath.formatRate(m.unitRate),
              "${m.sourceDocType.label} (${m.sourceDocNumber})",
              m.actorName,
            )
          }
        ReportTable(
          type,
          listOf("Date", "Category", "Item", "Delta Qty", "Rate", "Source Doc", "Actor"),
          rows,
          "Total Ledger Entries: ${rows.size}",
        )
      }

      ReportType.PRODUCTION_CONSUMPTION -> {
        val runById = productionRuns.associateBy { it.id }
        val filtered = materialIssues.filter { it.issuedAt in fromMillis..toMillis }
        val rows =
          filtered.map { mi ->
            listOf(
              runById[mi.productionRunId]?.runNumber ?: "Run #${mi.productionRunId}",
              mi.itemName,
              "${DecimalMath.formatQty(mi.plannedQty)} ${mi.unit.symbol}",
              "${DecimalMath.formatQty(mi.actualIssuedQty)} ${mi.unit.symbol}",
              "${mi.variancePercent.toPlainString()}%",
              if (mi.isFlagged) "FLAGGED" else "OK",
              DecimalMath.formatPaise(mi.lineCostPaise),
            )
          }
        ReportTable(
          type,
          listOf("Run #", "Material", "Planned", "Actual", "Variance", "Alert", "Cost"),
          rows,
          "Total Material Issue Cost: ${DecimalMath.formatPaise(filtered.sumOf { it.lineCostPaise })}",
        )
      }

      ReportType.YIELD_AND_WASTAGE -> {
        val productById = products.associateBy { it.id }
        val filtered = productionRuns.filter { it.startedAt in fromMillis..toMillis }
        val rows =
          filtered.map { r ->
            listOf(
              r.runNumber,
              productById[r.productId]?.name ?: "Product #${r.productId}",
              DecimalMath.formatQty(r.expectedYieldPackets),
              DecimalMath.formatQty(r.actualGoodPackets),
              DecimalMath.formatQty(r.damagedPouches),
              "${r.yieldVariancePercent.toPlainString()}%${if (r.yieldFlagged) " !" else ""}",
              DecimalMath.formatPaise(r.totalCostPaise),
              "₹${r.costPerGoodPacket.toPlainString()}",
            )
          }
        ReportTable(
          type,
          listOf("Run #", "Product", "Expected", "Actual Good", "Dmg Pouches", "Yield Var", "Total Cost", "Cost/Pkt"),
          rows,
          "Total Runs: ${rows.size}",
        )
      }

      ReportType.PAYMENTS_REGISTER -> {
        val invoiceById = invoices.associateBy { it.id }
        val filtered = payments.filter { it.paymentDate in fromMillis..toMillis }
        val rows =
          filtered.map { p ->
            listOf(
              p.paymentNumber,
              fmtDate(p.paymentDate),
              customerById[p.customerId]?.name ?: "Customer #${p.customerId}",
              invoiceById[p.invoiceId]?.invoiceNumber ?: "INV-${p.invoiceId}",
              p.paymentMode,
              p.referenceNo,
              DecimalMath.formatPaise(p.amountPaise),
            )
          }
        ReportTable(
          type,
          listOf("Payment #", "Date", "Customer", "Invoice #", "Mode", "Ref #", "Amount"),
          rows,
          "Total Collected: ${DecimalMath.formatPaise(filtered.sumOf { it.amountPaise })}",
        )
      }

      ReportType.CUSTOMER_OUTSTANDING -> {
        val postedInvoices = invoices.filter { it.status == InvoiceStatus.POSTED }
        val paidByInvoice = payments.groupBy { it.invoiceId }.mapValues { (_, ps) -> ps.sumOf { it.amountPaise } }
        val rows =
          customers.map { cust ->
            val custInvoices = postedInvoices.filter { it.customerId == cust.id }
            val billed = custInvoices.sumOf { it.totalAmountPaise }
            val paid = custInvoices.sumOf { paidByInvoice[it.id] ?: 0L }
            val due = billed - paid
            listOf(
              cust.name,
              cust.state,
              DecimalMath.formatPaise(billed),
              DecimalMath.formatPaise(paid),
              DecimalMath.formatPaise(due),
            )
          }
        val totalDue =
          postedInvoices.sumOf { it.totalAmountPaise - (paidByInvoice[it.id] ?: 0L) }
        ReportTable(
          type,
          listOf("Customer", "State", "Total Billed", "Total Received", "Outstanding"),
          rows,
          "Total Receivables Outstanding: ${DecimalMath.formatPaise(totalDue)}",
        )
      }

      ReportType.RECEIVABLES_AGEING -> {
        val postedInvoices = invoices.filter { it.status == InvoiceStatus.POSTED }
        val paidByInvoice = payments.groupBy { it.invoiceId }.mapValues { (_, ps) -> ps.sumOf { it.amountPaise } }
        val dayMs = 86_400_000L
        val rows =
          postedInvoices.mapNotNull { inv ->
            val due = inv.totalAmountPaise - (paidByInvoice[inv.id] ?: 0L)
            if (due <= 0L) return@mapNotNull null
            val ageDays = ((nowMillis - inv.invoiceDate) / dayMs).coerceAtLeast(0L)
            val bucket =
              when {
                ageDays <= 30 -> "0-30 Days"
                ageDays <= 60 -> "31-60 Days"
                else -> "60+ Days"
              }
            listOf(
              inv.invoiceNumber,
              customerById[inv.customerId]?.name ?: "Customer #${inv.customerId}",
              fmtDate(inv.invoiceDate),
              "$ageDays d",
              bucket,
              DecimalMath.formatPaise(due),
            )
          }
        ReportTable(
          type,
          listOf("Invoice #", "Customer", "Inv Date", "Age", "Bucket", "Due Amount"),
          rows,
          "Open Invoices: ${rows.size}",
        )
      }
    }
  }
}
