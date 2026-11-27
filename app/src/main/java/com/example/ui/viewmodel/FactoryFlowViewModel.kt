package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.db.AuditLogEntity
import com.example.data.db.BomEntity
import com.example.data.db.BomItemEntity
import com.example.data.db.CustomerEntity
import com.example.data.db.DispatchEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.InventoryMovementEntity
import com.example.data.db.InvoiceEntity
import com.example.data.db.InvoiceItemEntity
import com.example.data.db.MaterialIssueEntity
import com.example.data.db.OrderItemEntity
import com.example.data.db.PackagingMaterialEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ProductEntity
import com.example.data.db.ProductionRunEntity
import com.example.data.db.PurchaseEntity
import com.example.data.db.PurchaseItemEntity
import com.example.data.db.RawMaterialEntity
import com.example.data.db.SalesOrderEntity
import com.example.data.db.SupplierEntity
import com.example.data.db.UserEntity
import com.example.data.export.ExportEngine
import com.example.data.repository.BomLineInput
import com.example.data.repository.DispatchLineInput
import com.example.data.repository.FactoryFlowService
import com.example.data.repository.MaterialIssueInput
import com.example.data.repository.OrderLineInput
import com.example.data.repository.PurchaseLineInput
import com.example.data.repository.ReportEngine
import com.example.data.repository.ReportTable
import com.example.data.seed.BenchmarkSeeder
import com.example.domain.model.InventoryCategory
import com.example.domain.model.ReportType
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ErpUiState(
  val isLoading: Boolean = true,
  val currentUser: UserEntity? = null,
  val users: List<UserEntity> = emptyList(),
  val customers: List<CustomerEntity> = emptyList(),
  val suppliers: List<SupplierEntity> = emptyList(),
  val products: List<ProductEntity> = emptyList(),
  val rawMaterials: List<RawMaterialEntity> = emptyList(),
  val packagingMaterials: List<PackagingMaterialEntity> = emptyList(),
  val boms: List<BomEntity> = emptyList(),
  val bomItems: List<BomItemEntity> = emptyList(),
  val purchases: List<PurchaseEntity> = emptyList(),
  val purchaseItems: List<PurchaseItemEntity> = emptyList(),
  val productionRuns: List<ProductionRunEntity> = emptyList(),
  val materialIssues: List<MaterialIssueEntity> = emptyList(),
  val salesOrders: List<SalesOrderEntity> = emptyList(),
  val orderItems: List<OrderItemEntity> = emptyList(),
  val invoices: List<InvoiceEntity> = emptyList(),
  val invoiceItems: List<InvoiceItemEntity> = emptyList(),
  val dispatches: List<DispatchEntity> = emptyList(),
  val payments: List<PaymentEntity> = emptyList(),
  val expenses: List<ExpenseEntity> = emptyList(),
  val movements: List<InventoryMovementEntity> = emptyList(),
  val auditLogs: List<AuditLogEntity> = emptyList(),
  val stockBalances: Map<Pair<InventoryCategory, Long>, BigDecimal> = emptyMap(),
  val settings: Map<String, String> = emptyMap(),
  val bannerMessage: String? = null,
  val errorMessage: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FactoryFlowViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  val service = FactoryFlowService(db)
  private val seeder = BenchmarkSeeder(db, service)

  private val currentUserFlow = MutableStateFlow<UserEntity?>(null)
  private val bannerFlow = MutableStateFlow<String?>(null)
  private val errorFlow = MutableStateFlow<String?>(null)
  private val initializedFlow = MutableStateFlow(false)

  private val masterBundleFlow =
    combine(
      service.observeUsers(),
      service.observeCustomers(),
      service.observeSuppliers(),
      service.observeProducts(),
      service.observeRawMaterials(),
    ) { users, customers, suppliers, products, rawMaterials ->
      MasterBundle(users, customers, suppliers, products, rawMaterials)
    }

  private val productionBundleFlow =
    combine(
      service.observePackagingMaterials(),
      service.observeBoms(),
      service.observeAllBomItems(),
      service.observePurchases(),
      service.observePurchaseItems(),
    ) { packaging, boms, bomItems, purchases, purchaseItems ->
      ProductionBundle1(packaging, boms, bomItems, purchases, purchaseItems)
    }

  private val runsAndSalesFlow =
    combine(
      service.observeProductionRuns(),
      service.observeAllMaterialIssues(),
      currentUserFlow.flatMapLatest { actor -> service.observeSalesOrdersForActor(actor) },
      service.observeAllOrderItems(),
      currentUserFlow.flatMapLatest { actor -> service.observeInvoicesForActor(actor) },
    ) { runs, issues, orders, orderItems, invoices ->
      RunsAndSalesBundle(runs, issues, orders, orderItems, invoices)
    }

  private val ledgerBundleFlow =
    combine(
      service.observeAllInvoiceItems(),
      service.observeDispatches(),
      service.observePayments(),
      service.observeExpenses(),
      service.observeInventoryMovements(),
    ) { invItems, dispatches, payments, expenses, movements ->
      LedgerBundle(invItems, dispatches, payments, expenses, movements)
    }

  private val metaBundleFlow =
    combine(
      service.observeAuditLogs(),
      service.observeStockBalances(),
      service.observeSettings(),
      currentUserFlow,
      initializedFlow,
    ) { audits, balances, settings, user, initDone ->
      MetaBundle(audits, balances, settings, user, initDone)
    }

  val uiState: StateFlow<ErpUiState> =
    combine(
      masterBundleFlow,
      productionBundleFlow,
      runsAndSalesFlow,
      ledgerBundleFlow,
      metaBundleFlow,
    ) { m, p, rs, l, meta ->
      ErpUiState(
        isLoading = !meta.initialized,
        currentUser = meta.user,
        users = m.users,
        customers = m.customers,
        suppliers = m.suppliers,
        products = m.products,
        rawMaterials = m.rawMaterials,
        packagingMaterials = p.packaging,
        boms = p.boms,
        bomItems = p.bomItems,
        purchases = p.purchases,
        purchaseItems = p.purchaseItems,
        productionRuns = rs.runs,
        materialIssues = rs.issues,
        salesOrders = rs.orders,
        orderItems = rs.orderItems,
        invoices = rs.invoices,
        invoiceItems = l.invoiceItems,
        dispatches = l.dispatches,
        payments = l.payments,
        expenses = l.expenses,
        movements = l.movements,
        auditLogs = meta.audits,
        stockBalances = meta.balances,
        settings = meta.settings,
      )
    }.combine(bannerFlow) { state, banner -> state.copy(bannerMessage = banner) }
      .combine(errorFlow) { state, err -> state.copy(errorMessage = err) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ErpUiState(),
      )

  init {
    viewModelScope.launch {
      seeder.ensureSeededWithBenchmarkIfEmpty()
      initializedFlow.value = true
    }
  }

  fun clearMessages() {
    bannerFlow.value = null
    errorFlow.value = null
  }

  fun login(username: String, password: String) {
    runAction {
      val user = service.authenticate(username, password)
      currentUserFlow.value = user
      "Signed in as ${user.fullName} (${user.role.displayName})"
    }
  }

  fun quickLoginAs(user: UserEntity) {
    currentUserFlow.value = user
    bannerFlow.value = "Signed in as ${user.fullName} (${user.role.displayName})"
    errorFlow.value = null
  }

  fun logout() {
    currentUserFlow.value = null
    clearMessages()
  }

  fun resetToOpeningState() {
    runAction {
      val previousUsername = currentUserFlow.value?.username
      seeder.resetToCleanOpeningState()
      if (previousUsername != null) {
        currentUserFlow.value = db.masterDao().getUserByUsername(previousUsername)
      }
      "Database reset to Clean Opening State (Ready for 9-step walkthrough)."
    }
  }

  fun resetAndRunBenchmark() {
    runAction {
      val previousUsername = currentUserFlow.value?.username
      seeder.resetAndRunFullBenchmark()
      if (previousUsername != null) {
        currentUserFlow.value = db.masterDao().getUserByUsername(previousUsername)
      }
      "Executed full 9-step benchmark scenario from clean opening state."
    }
  }

  fun saveCustomer(customer: CustomerEntity) = runAction {
    val actor = requireCurrentUser()
    service.saveCustomer(actor.id, customer)
    "Saved customer ${customer.name}."
  }

  fun saveSupplier(supplier: SupplierEntity) = runAction {
    val actor = requireCurrentUser()
    service.saveSupplier(actor.id, supplier)
    "Saved supplier ${supplier.name}."
  }

  fun saveProduct(product: ProductEntity) = runAction {
    val actor = requireCurrentUser()
    service.saveProduct(actor.id, product)
    "Saved product ${product.name}."
  }

  fun saveRawMaterial(material: RawMaterialEntity) = runAction {
    val actor = requireCurrentUser()
    service.saveRawMaterial(actor.id, material)
    "Saved raw material ${material.name}."
  }

  fun savePackagingMaterial(material: PackagingMaterialEntity) = runAction {
    val actor = requireCurrentUser()
    service.savePackagingMaterial(actor.id, material)
    "Saved packaging item ${material.name}."
  }

  fun createBomVersion(
    productId: Long,
    expectedYieldPackets: BigDecimal,
    tolerancePercent: BigDecimal,
    items: List<BomLineInput>,
    notes: String,
  ) = runAction {
    val actor = requireCurrentUser()
    val bom = service.createBomVersion(actor.id, productId, expectedYieldPackets, tolerancePercent, items, notes)
    "Created BOM v${bom.version} (Yield: ${bom.expectedYieldPackets} pkts, Tolerance: ±${bom.tolerancePercent}%)."
  }

  fun recordPurchase(
    supplierId: Long,
    invoiceRef: String,
    lines: List<PurchaseLineInput>,
  ) = runAction {
    val actor = requireCurrentUser()
    val p = service.recordPurchase(actor.id, supplierId, invoiceRef, lines)
    "Posted ${p.purchaseNumber} & updated weighted-average valuation."
  }

  fun startProductionRun(
    productId: Long,
    batchSize: BigDecimal,
    rawIssues: List<MaterialIssueInput>,
  ) = runAction {
    val actor = requireCurrentUser()
    val run = service.startProductionRunAndIssueMaterials(actor.id, productId, batchSize, rawIssues)
    "Started ${run.runNumber} & deducted raw materials from ledger."
  }

  fun recordProductionOutput(
    runId: Long,
    goodPackets: BigDecimal,
    damagedPouches: BigDecimal,
    cartonsUsed: BigDecimal,
  ) = runAction {
    val actor = requireCurrentUser()
    val run = service.recordProductionOutput(actor.id, runId, goodPackets, damagedPouches, cartonsUsed)
    "Recorded ${run.actualGoodPackets} good pkts for ${run.runNumber} (Yield var: ${run.yieldVariancePercent}%)."
  }

  fun addProductionOverheads(
    runId: Long,
    labourPaise: Long,
    gasPowerPaise: Long,
  ) = runAction {
    val actor = requireCurrentUser()
    val run = service.addProductionOverheads(actor.id, runId, labourPaise, gasPowerPaise)
    "Added overheads to ${run.runNumber}. Cost/packet = ₹${run.costPerGoodPacket}."
  }

  fun submitOrder(customerId: Long, items: List<OrderLineInput>, notes: String) = runAction {
    val actor = requireCurrentUser()
    val order = service.submitSalesOrder(actor.id, customerId, items, notes)
    "Submitted ${order.orderNumber} for approval."
  }

  fun approveOrder(orderId: Long, editedLines: Map<Long, Pair<BigDecimal, Long>>? = null) = runAction {
    val actor = requireCurrentUser()
    val order = service.approveOrder(actor.id, orderId, editedLines)
    "Approved ${order.orderNumber}."
  }

  fun rejectOrder(orderId: Long, reason: String) = runAction {
    val actor = requireCurrentUser()
    val order = service.rejectOrder(actor.id, orderId, reason)
    "Rejected ${order.orderNumber}."
  }

  fun createGstInvoice(orderId: Long) = runAction {
    val actor = requireCurrentUser()
    val inv = service.createGstInvoiceForOrder(actor.id, orderId)
    "Generated GST Invoice ${inv.invoiceNumber}."
  }

  fun cancelInvoiceByCreditNote(invoiceId: Long, reason: String) = runAction {
    val actor = requireCurrentUser()
    val inv = service.cancelInvoiceWithCreditNote(actor.id, invoiceId, reason)
    "Cancelled ${inv.invoiceNumber} via Credit Note ${inv.creditNoteRef}."
  }

  fun dispatchOrder(orderId: Long, lines: List<DispatchLineInput>, notes: String) = runAction {
    val actor = requireCurrentUser()
    val d = service.dispatchOrder(actor.id, orderId, lines, notes = notes)
    "Posted ${d.dispatchNumber} and updated finished-goods ledger."
  }

  fun recordPayment(invoiceId: Long, amountPaise: Long, mode: String, refNo: String) = runAction {
    val actor = requireCurrentUser()
    val pay = service.recordPayment(actor.id, invoiceId, amountPaise, mode, refNo)
    "Recorded payment ${pay.paymentNumber}."
  }

  fun buildReport(type: ReportType, fromMillis: Long, toMillis: Long): ReportTable {
    val s = uiState.value
    return ReportEngine.buildReport(
      type = type,
      fromMillis = fromMillis,
      toMillis = toMillis,
      customers = s.customers,
      suppliers = s.suppliers,
      products = s.products,
      rawMaterials = s.rawMaterials,
      packagingMaterials = s.packagingMaterials,
      purchases = s.purchases,
      purchaseItems = s.purchaseItems,
      productionRuns = s.productionRuns,
      materialIssues = s.materialIssues,
      invoices = s.invoices,
      invoiceItems = s.invoiceItems,
      payments = s.payments,
      movements = s.movements,
    )
  }

  fun exportAndShareInvoicePdf(context: Context, invoice: InvoiceEntity) {
    runAction {
      val s = uiState.value
      val customer = s.customers.first { it.id == invoice.customerId }
      val items = s.invoiceItems.filter { it.invoiceId == invoice.id }
      val paid = s.payments.filter { it.invoiceId == invoice.id }.sumOf { it.amountPaise }
      val factoryName = s.settings[FactoryFlowService.SETTING_FACTORY_NAME] ?: "Kaveri Traditional Snacks Pvt Ltd"
      val file = ExportEngine.exportGstInvoicePdf(context, factoryName, invoice, customer, items, paid)
      ExportEngine.shareFile(context, file, "application/pdf", "Share Tax Invoice ${invoice.invoiceNumber}")
      "Generated PDF: ${file.name}"
    }
  }

  fun exportAndShareReport(context: Context, table: ReportTable, asPdf: Boolean, dateRangeLabel: String) {
    runAction {
      val file: File =
        if (asPdf) ExportEngine.exportReportToPdf(context, table, dateRangeLabel)
        else ExportEngine.exportReportToCsv(context, table)
      val mime = if (asPdf) "application/pdf" else "text/csv"
      ExportEngine.shareFile(context, file, mime, "Export ${table.reportType.title}")
      "Exported ${file.name}"
    }
  }

  private fun requireCurrentUser(): UserEntity =
    currentUserFlow.value ?: throw SecurityException("Please sign in first.")

  private fun runAction(block: suspend () -> String) {
    viewModelScope.launch {
      try {
        errorFlow.value = null
        val msg = block()
        bannerFlow.value = msg
      } catch (e: Exception) {
        bannerFlow.value = null
        errorFlow.value = e.message ?: "Operation failed."
      }
    }
  }

  private data class MasterBundle(
    val users: List<UserEntity>,
    val customers: List<CustomerEntity>,
    val suppliers: List<SupplierEntity>,
    val products: List<ProductEntity>,
    val rawMaterials: List<RawMaterialEntity>,
  )

  private data class ProductionBundle1(
    val packaging: List<PackagingMaterialEntity>,
    val boms: List<BomEntity>,
    val bomItems: List<BomItemEntity>,
    val purchases: List<PurchaseEntity>,
    val purchaseItems: List<PurchaseItemEntity>,
  )

  private data class RunsAndSalesBundle(
    val runs: List<ProductionRunEntity>,
    val issues: List<MaterialIssueEntity>,
    val orders: List<SalesOrderEntity>,
    val orderItems: List<OrderItemEntity>,
    val invoices: List<InvoiceEntity>,
  )

  private data class LedgerBundle(
    val invoiceItems: List<InvoiceItemEntity>,
    val dispatches: List<DispatchEntity>,
    val payments: List<PaymentEntity>,
    val expenses: List<ExpenseEntity>,
    val movements: List<InventoryMovementEntity>,
  )

  private data class MetaBundle(
    val audits: List<AuditLogEntity>,
    val balances: Map<Pair<InventoryCategory, Long>, BigDecimal>,
    val settings: Map<String, String>,
    val user: UserEntity?,
    val initialized: Boolean,
  )
}
