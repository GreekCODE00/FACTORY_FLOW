package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.repository.DispatchLineInput
import com.example.data.repository.FactoryFlowService
import com.example.data.repository.MaterialIssueInput
import com.example.data.repository.OrderLineInput
import com.example.data.repository.PurchaseLineInput
import com.example.data.repository.ReportEngine
import com.example.data.seed.BenchmarkSeeder
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.OrderStatus
import com.example.domain.model.ReportType
import com.example.domain.model.UnitConverter
import com.example.domain.model.UnitType
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FactoryFlowBenchmarkTest {
  private lateinit var db: AppDatabase
  private lateinit var service: FactoryFlowService
  private lateinit var seeder: BenchmarkSeeder

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = AppDatabase.createInMemory(context)
    service = FactoryFlowService(db)
    seeder = BenchmarkSeeder(db, service)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `full 9-step benchmark scenario from clean database matches every expected result`() = runBlocking {
    val ctx = seeder.seedOpeningState()
    val txDao = db.transactionDao()
    val masterDao = db.masterDao()

    // Verify clean opening inventory
    assertEquals(0, DecimalMath.bd("100").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.flourId)))
    assertEquals(0, DecimalMath.bd("30").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.oilId)))
    assertEquals(0, DecimalMath.bd("5").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.spiceId)))
    assertEquals(0, DecimalMath.bd("500").compareTo(service.getCurrentStockBalance(InventoryCategory.PACKAGING, ctx.pouchId)))
    assertEquals(0, DecimalMath.bd("30").compareTo(service.getCurrentStockBalance(InventoryCategory.PACKAGING, ctx.cartonId)))
    assertEquals(0, DecimalMath.bd("50").compareTo(service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)))

    // Step 1: Purchase 60 kg flour at ₹45/kg -> Weighted Avg ₹43.125/kg
    service.recordPurchase(
      actorUserId = ctx.supervisorId,
      supplierId = ctx.supplierId,
      invoiceRef = "SAAM/01",
      lines = listOf(PurchaseLineInput(InventoryCategory.RAW_MATERIAL, ctx.flourId, DecimalMath.bd("60"), UnitType.KG, DecimalMath.bd("45.00"))),
      idempotencyKey = "test-pur-1",
    )
    val flourAfterPurchase = masterDao.getRawMaterialById(ctx.flourId)!!
    assertEquals(0, DecimalMath.bd("43.1250").compareTo(flourAfterPurchase.weightedAvgRatePerUnit))
    assertEquals(0, DecimalMath.bd("160").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.flourId)))

    // Step 2: Start production run & issue 40 kg flour, 10.5 L oil, 1.2 kg spice mix
    val run =
      service.startProductionRunAndIssueMaterials(
        actorUserId = ctx.supervisorId,
        productId = ctx.murukkuProductId,
        batchSize = BigDecimal.ONE,
        rawMaterialIssues =
          listOf(
            MaterialIssueInput(InventoryCategory.RAW_MATERIAL, ctx.flourId, DecimalMath.bd("40"), UnitType.KG),
            MaterialIssueInput(InventoryCategory.RAW_MATERIAL, ctx.oilId, DecimalMath.bd("10.5"), UnitType.LITRE),
            MaterialIssueInput(InventoryCategory.RAW_MATERIAL, ctx.spiceId, DecimalMath.bd("1.2"), UnitType.KG),
          ),
        idempotencyKey = "test-run-1",
      )

    // Verify raw material closing balances & oil variance (+5%, flagged)
    assertEquals(0, DecimalMath.bd("120").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.flourId)))
    assertEquals(0, DecimalMath.bd("19.5").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.oilId)))
    assertEquals(0, DecimalMath.bd("3.8").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.spiceId)))

    val issues = txDao.getMaterialIssuesForRun(run.id)
    val oilIssue = issues.first { it.itemId == ctx.oilId }
    assertEquals(0, DecimalMath.bd("5.00").compareTo(oilIssue.variancePercent))
    assertTrue(oilIssue.isFlagged)
    val flourIssue = issues.first { it.itemId == ctx.flourId }
    assertFalse(flourIssue.isFlagged)

    // Step 3: Record actual output 188 good packets, 6 damaged pouches, 9 cartons used
    val runAfterOutput =
      service.recordProductionOutput(
        actorUserId = ctx.supervisorId,
        runId = run.id,
        actualGoodPackets = DecimalMath.bd("188"),
        damagedPouches = DecimalMath.bd("6"),
        cartonsUsed = DecimalMath.bd("9"),
      )

    assertEquals(0, DecimalMath.bd("306").compareTo(service.getCurrentStockBalance(InventoryCategory.PACKAGING, ctx.pouchId)))
    assertEquals(0, DecimalMath.bd("21").compareTo(service.getCurrentStockBalance(InventoryCategory.PACKAGING, ctx.cartonId)))
    assertEquals(0, DecimalMath.bd("238").compareTo(service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)))
    assertEquals(0, DecimalMath.bd("-6.00").compareTo(runAfterOutput.yieldVariancePercent))
    assertTrue(runAfterOutput.yieldFlagged)
    assertEquals(405_500L, runAfterOutput.materialCostPaise) // ₹4,055.00 exact

    // Step 4: Salesman A creates order for Retailer A (TN) for 150 packets
    val orderA =
      service.submitSalesOrder(
        actorUserId = ctx.salesmanAId,
        customerId = ctx.retailerAId,
        items = listOf(OrderLineInput(ctx.murukkuProductId, DecimalMath.bd("150"))),
        idempotencyKey = "test-order-a",
      )
    assertEquals(OrderStatus.SUBMITTED, orderA.status)
    // Stock must still be 238 before dispatch
    assertEquals(0, DecimalMath.bd("238").compareTo(service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)))

    // Step 5: Admin approves (stock still 238!), invoices (CGST+SGST), and dispatches all 150
    val approvedA = service.approveOrder(ctx.adminId, orderA.id)
    assertEquals(OrderStatus.APPROVED, approvedA.status)
    assertEquals(0, DecimalMath.bd("238").compareTo(service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)))

    val invoiceA = service.createGstInvoiceForOrder(ctx.adminId, orderA.id, idempotencyKey = "test-inv-a")
    assertEquals(750_000L, invoiceA.taxableAmountPaise) // ₹7,500.00
    assertEquals(18_750L, invoiceA.cgstPaise) // ₹187.50
    assertEquals(18_750L, invoiceA.sgstPaise) // ₹187.50
    assertEquals(0L, invoiceA.igstPaise)
    assertEquals(787_500L, invoiceA.totalAmountPaise) // ₹7,875.00

    service.dispatchOrder(
      actorUserId = ctx.adminId,
      orderId = orderA.id,
      lines = listOf(DispatchLineInput(ctx.murukkuProductId, DecimalMath.bd("150"))),
      idempotencyKey = "test-dsp-a",
    )
    assertEquals(0, DecimalMath.bd("88").compareTo(service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)))

    // Step 6: Salesman B creates order for Distributor B (Karnataka) for 120 packets -> shortage 32
    val orderB =
      service.submitSalesOrder(
        actorUserId = ctx.salesmanBId,
        customerId = ctx.distributorBId,
        items = listOf(OrderLineInput(ctx.murukkuProductId, DecimalMath.bd("120"))),
        idempotencyKey = "test-order-b",
      )
    val availForB = service.getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, ctx.murukkuProductId)
    val shortage = DecimalMath.bd("120").subtract(availForB)
    assertEquals(0, DecimalMath.bd("32").compareTo(shortage))

    // Admin approves & creates IGST invoice for B (Karnataka), verifies dispatch above 88 is blocked!
    service.approveOrder(ctx.adminId, orderB.id)
    val invoiceB = service.createGstInvoiceForOrder(ctx.adminId, orderB.id, idempotencyKey = "test-inv-b")
    assertEquals(600_000L, invoiceB.taxableAmountPaise) // ₹6,000.00
    assertEquals(0L, invoiceB.cgstPaise)
    assertEquals(0L, invoiceB.sgstPaise)
    assertEquals(30_000L, invoiceB.igstPaise) // ₹300.00 (5% IGST)
    assertEquals(630_000L, invoiceB.totalAmountPaise) // ₹6,300.00

    var dispatchBlocked = false
    try {
      service.dispatchOrder(
        actorUserId = ctx.adminId,
        orderId = orderB.id,
        lines = listOf(DispatchLineInput(ctx.murukkuProductId, DecimalMath.bd("120"))),
        idempotencyKey = "test-dsp-b-fail",
      )
    } catch (e: IllegalStateException) {
      dispatchBlocked = e.message?.contains("Insufficient") == true
    }
    assertTrue("Dispatch above available 88 must be blocked", dispatchBlocked)

    // Step 7: Record ₹4,000 payment from Retailer A -> Outstanding ₹3,875
    service.recordPayment(
      actorUserId = ctx.adminId,
      invoiceId = invoiceA.id,
      amountPaise = 400_000L,
      paymentMode = "NEFT",
      referenceNo = "UTR001",
      idempotencyKey = "test-pay-a",
    )
    val paidA = txDao.getPaymentsForInvoice(invoiceA.id).sumOf { it.amountPaise }
    val outstandingA = invoiceA.totalAmountPaise - paidA
    assertEquals(387_500L, outstandingA) // ₹3,875.00

    // Step 8: Add ₹1,200 labour and ₹600 gas/power -> Total ₹5,855 -> Cost/pkt ₹31.14
    val completedRun =
      service.addProductionOverheads(
        actorUserId = ctx.supervisorId,
        runId = run.id,
        labourCostPaise = 120_000L,
        gasPowerCostPaise = 60_000L,
      )
    assertEquals(585_500L, completedRun.totalCostPaise) // ₹5,855.00
    assertEquals(0, DecimalMath.bd("31.14").compareTo(completedRun.costPerGoodPacket))

    // Step 9: Reports derived directly from database
    val report =
      ReportEngine.buildReport(
        type = ReportType.GST_OUTWARD_SUMMARY,
        fromMillis = 0L,
        toMillis = System.currentTimeMillis() + 10000L,
        customers = masterDao.observeCustomers().first(),
        suppliers = masterDao.observeSuppliers().first(),
        products = masterDao.observeProducts().first(),
        rawMaterials = masterDao.observeRawMaterials().first(),
        packagingMaterials = masterDao.observePackagingMaterials().first(),
        purchases = txDao.observePurchases().first(),
        purchaseItems = txDao.observePurchaseItems().first(),
        productionRuns = txDao.observeProductionRuns().first(),
        materialIssues = txDao.observeAllMaterialIssues().first(),
        invoices = txDao.observeInvoices().first(),
        invoiceItems = txDao.observeAllInvoiceItems().first(),
        payments = txDao.observePayments().first(),
        movements = txDao.observeInventoryMovements().first(),
      )
    assertEquals(2, report.rows.size)
  }

  @Test
  fun `role permissions and idempotency duplicate prevention are strictly enforced`() = runBlocking {
    val ctx = seeder.seedOpeningState()
    val users = db.masterDao().getAllUsers().associateBy { it.id }

    // 1. Salesman A submits order; Salesman B must NOT see Salesman A's order
    val orderA =
      service.submitSalesOrder(
        actorUserId = ctx.salesmanAId,
        customerId = ctx.retailerAId,
        items = listOf(OrderLineInput(ctx.murukkuProductId, DecimalMath.bd("10"))),
        idempotencyKey = "rbac-order-a",
      )
    val salesmanBOrders = service.observeSalesOrdersForActor(users[ctx.salesmanBId]).first()
    assertTrue("Salesman B should not see Salesman A orders", salesmanBOrders.none { it.id == orderA.id })

    // 2. Salesman cannot approve orders
    var salesmanApproveBlocked = false
    try {
      service.approveOrder(ctx.salesmanAId, orderA.id)
    } catch (e: SecurityException) {
      salesmanApproveBlocked = true
    }
    assertTrue(salesmanApproveBlocked)

    // 3. Accountant/Auditor is strictly read-only
    var auditorBlocked = false
    try {
      service.recordPurchase(
        actorUserId = ctx.auditorId,
        supplierId = ctx.supplierId,
        invoiceRef = "AUD-FAIL",
        lines = listOf(PurchaseLineInput(InventoryCategory.RAW_MATERIAL, ctx.flourId, DecimalMath.bd("10"), UnitType.KG, DecimalMath.bd("40"))),
      )
    } catch (e: SecurityException) {
      auditorBlocked = true
    }
    assertTrue(auditorBlocked)

    // 4. Duplicate idempotency key prevents double posting
    val p1 =
      service.recordPurchase(
        actorUserId = ctx.supervisorId,
        supplierId = ctx.supplierId,
        invoiceRef = "DUP-01",
        lines = listOf(PurchaseLineInput(InventoryCategory.RAW_MATERIAL, ctx.flourId, DecimalMath.bd("10"), UnitType.KG, DecimalMath.bd("50"))),
        idempotencyKey = "same-key-123",
      )
    val p2 =
      service.recordPurchase(
        actorUserId = ctx.supervisorId,
        supplierId = ctx.supplierId,
        invoiceRef = "DUP-01",
        lines = listOf(PurchaseLineInput(InventoryCategory.RAW_MATERIAL, ctx.flourId, DecimalMath.bd("10"), UnitType.KG, DecimalMath.bd("50"))),
        idempotencyKey = "same-key-123",
      )
    assertEquals(p1.id, p2.id)
    assertEquals(0, DecimalMath.bd("110").compareTo(service.getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, ctx.flourId)))
  }

  @Test
  fun `unit converter converts compatible units and rejects unrelated families`() {
    assertEquals(0, DecimalMath.bd("1500").compareTo(UnitConverter.convert(DecimalMath.bd("1.5"), UnitType.KG, UnitType.G)))
    assertEquals(0, DecimalMath.bd("2.5").compareTo(UnitConverter.convert(DecimalMath.bd("2500"), UnitType.ML, UnitType.LITRE)))
    assertEquals(0, DecimalMath.bd("180").compareTo(UnitConverter.convert(DecimalMath.bd("9"), UnitType.CARTON, UnitType.PACKET, packetsPerCarton = 20)))

    var crossFamilyRejected = false
    try {
      UnitConverter.convert(DecimalMath.bd("10"), UnitType.KG, UnitType.LITRE)
    } catch (e: IllegalArgumentException) {
      crossFamilyRejected = true
    }
    assertTrue(crossFamilyRejected)
  }
}
