package com.example.data.seed

import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.db.AppSettingEntity
import com.example.data.db.CustomerEntity
import com.example.data.db.PackagingMaterialEntity
import com.example.data.db.ProductEntity
import com.example.data.db.ProductPackSizeEntity
import com.example.data.db.RawMaterialEntity
import com.example.data.db.RoleEntity
import com.example.data.db.SupplierEntity
import com.example.data.db.UserEntity
import com.example.data.repository.BomLineInput
import com.example.data.repository.DispatchLineInput
import com.example.data.repository.FactoryFlowService
import com.example.data.repository.MaterialIssueInput
import com.example.data.repository.OrderLineInput
import com.example.data.repository.PurchaseLineInput
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import java.math.BigDecimal

data class SeedContext(
  val ownerId: Long,
  val salesmanAId: Long,
  val salesmanBId: Long,
  val adminId: Long,
  val supervisorId: Long,
  val auditorId: Long,
  val supplierId: Long,
  val retailerAId: Long,
  val distributorBId: Long,
  val murukkuProductId: Long,
  val flourId: Long,
  val oilId: Long,
  val spiceId: Long,
  val pouchId: Long,
  val cartonId: Long,
)

class BenchmarkSeeder(
  private val db: AppDatabase,
  private val service: FactoryFlowService,
) {
  private val masterDao = db.masterDao()

  suspend fun ensureSeededWithBenchmarkIfEmpty() {
    val existingUsers = masterDao.getAllUsers()
    if (existingUsers.isNotEmpty()) return
    val ctx = seedOpeningState()
    executeBenchmarkScenario(ctx)
  }

  suspend fun resetToCleanOpeningState(): SeedContext {
    db.clearAllTables()
    return seedOpeningState()
  }

  suspend fun resetAndRunFullBenchmark(): SeedContext {
    val ctx = resetToCleanOpeningState()
    executeBenchmarkScenario(ctx)
    return ctx
  }

  /**
   * Seeds normalized roles, 6 test user accounts, Tamil Nadu factory settings,
   * masters, version-1 BOM, and opening inventory balances.
   */
  suspend fun seedOpeningState(baseTimestamp: Long = System.currentTimeMillis() - 86_400_000L * 5): SeedContext {
    return db.withTransaction {
      masterDao.insertRoles(
        listOf(
          RoleEntity("OWNER", "Owner", "Full visibility across operations, costing, approvals, reports, audit logs"),
          RoleEntity("SALESMAN", "Salesman", "Mobile order entry, own order history, customer-wise sales"),
          RoleEntity("FACTORY_ADMIN", "Factory Admin", "Order verification, approval/rejection, GST invoices, dispatch, payments"),
          RoleEntity("PRODUCTION_SUPERVISOR", "Production Supervisor", "Purchases, BOMs, material issues, production runs, wastage"),
          RoleEntity("ACCOUNTANT_AUDITOR", "Accountant / Auditor", "Strictly read-only access to reports, invoices, stock ledger, GST, exports"),
        )
      )

      masterDao.setSetting(AppSettingEntity(FactoryFlowService.SETTING_FACTORY_NAME, "Kaveri Traditional Snacks Pvt Ltd"))
      masterDao.setSetting(AppSettingEntity(FactoryFlowService.SETTING_FACTORY_STATE, "Tamil Nadu"))
      masterDao.setSetting(AppSettingEntity(FactoryFlowService.SETTING_FACTORY_GSTIN, "33AAFCF9876K1Z2"))
      masterDao.setSetting(AppSettingEntity(FactoryFlowService.SETTING_FINANCIAL_YEAR, "2026-27"))
      masterDao.setSetting(AppSettingEntity(FactoryFlowService.SETTING_INVOICE_SEQ, "0"))

      val ownerId =
        masterDao.insertUser(
          UserEntity(
            username = "owner",
            fullName = "Sundaramurthy K",
            role = UserRole.OWNER,
            email = "owner@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )
      val salesmanAId =
        masterDao.insertUser(
          UserEntity(
            username = "salesman_a",
            fullName = "Karthik R (Salesman A)",
            role = UserRole.SALESMAN,
            email = "karthik@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )
      val salesmanBId =
        masterDao.insertUser(
          UserEntity(
            username = "salesman_b",
            fullName = "Praveen V (Salesman B)",
            role = UserRole.SALESMAN,
            email = "praveen@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )
      val adminId =
        masterDao.insertUser(
          UserEntity(
            username = "admin",
            fullName = "Meenakshi S (Admin)",
            role = UserRole.FACTORY_ADMIN,
            email = "admin@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )
      val supervisorId =
        masterDao.insertUser(
          UserEntity(
            username = "supervisor",
            fullName = "Senthil N (Supervisor)",
            role = UserRole.PRODUCTION_SUPERVISOR,
            email = "production@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )
      val auditorId =
        masterDao.insertUser(
          UserEntity(
            username = "auditor",
            fullName = "Lakshmi CPA (Auditor)",
            role = UserRole.ACCOUNTANT_AUDITOR,
            email = "audit@factoryflow.in",
            passwordPlainForDemo = "demo123",
          )
        )

      val supplierId =
        masterDao.insertSupplier(
          SupplierEntity(
            name = "Sri Amman Agro Mills",
            state = "Tamil Nadu",
            gstin = "33AABCS4412M1Z8",
            phone = "+91 98424 11022",
            address = "Erode Industrial Estate, Tamil Nadu",
          )
        )

      val retailerAId =
        masterDao.insertCustomer(
          CustomerEntity(
            name = "Retailer A (Trichirappalli)",
            state = "Tamil Nadu",
            gstin = "33AABCR1234F1Z5",
            phone = "+91 94431 77210",
            address = "Thillai Nagar, Tiruchirappalli, Tamil Nadu",
          )
        )

      val distributorBId =
        masterDao.insertCustomer(
          CustomerEntity(
            name = "Distributor B (Bengaluru)",
            state = "Karnataka",
            gstin = "29AABCD5678G1Z9",
            phone = "+91 98450 88123",
            address = "Yeshwanthpur APMC Yard, Bengaluru, Karnataka",
          )
        )

      val murukkuProductId =
        masterDao.insertProduct(
          ProductEntity(
            sku = "MRK-200G",
            name = "Murukku 200 g",
            hsnCode = "21069099",
            unit = UnitType.PACKET,
            sellingPricePaise = 5000L, // ₹50.00 before tax
            gstRatePercent = DecimalMath.bd("5.00"),
            packSizeGrams = 200,
            packetsPerCarton = 20,
          )
        )
      masterDao.insertPackSize(
        ProductPackSizeEntity(
          productId = murukkuProductId,
          label = "200 g Retail Pouch",
          gramsPerPack = 200,
          packetsPerCarton = 20,
        )
      )

      val flourId =
        masterDao.insertRawMaterial(
          RawMaterialEntity(
            code = "RM-FLR",
            name = "Rice & Urad Flour",
            unit = UnitType.KG,
            weightedAvgRatePerUnit = DecimalMath.bd("42.0000"),
            reorderLevel = DecimalMath.bd("50.000"),
          )
        )
      val oilId =
        masterDao.insertRawMaterial(
          RawMaterialEntity(
            code = "RM-OIL",
            name = "Cooking Oil",
            unit = UnitType.LITRE,
            weightedAvgRatePerUnit = DecimalMath.bd("140.0000"),
            reorderLevel = DecimalMath.bd("15.000"),
          )
        )
      val spiceId =
        masterDao.insertRawMaterial(
          RawMaterialEntity(
            code = "RM-SPC",
            name = "Salt & Spice Mix",
            unit = UnitType.KG,
            weightedAvgRatePerUnit = DecimalMath.bd("200.0000"),
            reorderLevel = DecimalMath.bd("2.000"),
          )
        )

      val pouchId =
        masterDao.insertPackagingMaterial(
          PackagingMaterialEntity(
            code = "PK-200G",
            name = "200 g Pouch",
            unit = UnitType.PIECE,
            weightedAvgRatePerUnit = DecimalMath.bd("2.5000"),
            reorderLevel = DecimalMath.bd("150.000"),
          )
        )
      val cartonId =
        masterDao.insertPackagingMaterial(
          PackagingMaterialEntity(
            code = "PK-CTN20",
            name = "Carton (20-Pack)",
            unit = UnitType.PIECE,
            weightedAvgRatePerUnit = DecimalMath.bd("15.0000"),
            reorderLevel = DecimalMath.bd("10.000"),
          )
        )

      // BOM v1: Expected yield 200 packets, tolerance ±2.00%
      service.createBomVersion(
        actorUserId = supervisorId,
        productId = murukkuProductId,
        expectedYieldPackets = DecimalMath.bd("200"),
        tolerancePercent = DecimalMath.bd("2.00"),
        items =
          listOf(
            BomLineInput(InventoryCategory.RAW_MATERIAL, flourId, DecimalMath.bd("40"), UnitType.KG),
            BomLineInput(InventoryCategory.RAW_MATERIAL, oilId, DecimalMath.bd("10"), UnitType.LITRE),
            BomLineInput(InventoryCategory.RAW_MATERIAL, spiceId, DecimalMath.bd("1.2"), UnitType.KG),
            BomLineInput(InventoryCategory.PACKAGING, pouchId, DecimalMath.bd("200"), UnitType.PIECE),
            BomLineInput(InventoryCategory.PACKAGING, cartonId, DecimalMath.bd("10"), UnitType.PIECE),
          ),
        notes = "Standard Murukku 200g recipe (200 pkts / 10 cartons per batch)",
      )

      // Opening Inventory Balances via Ledger
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.RAW_MATERIAL, flourId, "Rice & Urad Flour", DecimalMath.bd("100"), UnitType.KG, DecimalMath.bd("42.00"), baseTimestamp)
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.RAW_MATERIAL, oilId, "Cooking Oil", DecimalMath.bd("30"), UnitType.LITRE, DecimalMath.bd("140.00"), baseTimestamp)
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.RAW_MATERIAL, spiceId, "Salt & Spice Mix", DecimalMath.bd("5"), UnitType.KG, DecimalMath.bd("200.00"), baseTimestamp)
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.PACKAGING, pouchId, "200 g Pouch", DecimalMath.bd("500"), UnitType.PIECE, DecimalMath.bd("2.50"), baseTimestamp)
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.PACKAGING, cartonId, "Carton (20-Pack)", DecimalMath.bd("30"), UnitType.PIECE, DecimalMath.bd("15.00"), baseTimestamp)
      service.postOpeningBalanceMovement(ownerId, InventoryCategory.FINISHED_GOOD, murukkuProductId, "Murukku 200 g", DecimalMath.bd("50"), UnitType.PACKET, DecimalMath.bd("31.00"), baseTimestamp)

      SeedContext(
        ownerId = ownerId,
        salesmanAId = salesmanAId,
        salesmanBId = salesmanBId,
        adminId = adminId,
        supervisorId = supervisorId,
        auditorId = auditorId,
        supplierId = supplierId,
        retailerAId = retailerAId,
        distributorBId = distributorBId,
        murukkuProductId = murukkuProductId,
        flourId = flourId,
        oilId = oilId,
        spiceId = spiceId,
        pouchId = pouchId,
        cartonId = cartonId,
      )
    }
  }

  /**
   * Executes steps 1..9 of the benchmark scenario sequentially through FactoryFlowService.
   */
  suspend fun executeBenchmarkScenario(
    ctx: SeedContext,
    now: Long = System.currentTimeMillis(),
  ) {
    val hour = 3_600_000L

    // Step 1: Purchase 60 kg flour at ₹45/kg
    service.recordPurchase(
      actorUserId = ctx.supervisorId,
      supplierId = ctx.supplierId,
      invoiceRef = "SAAM/26-27/104",
      lines =
        listOf(
          PurchaseLineInput(
            itemCategory = InventoryCategory.RAW_MATERIAL,
            itemId = ctx.flourId,
            quantity = DecimalMath.bd("60"),
            unit = UnitType.KG,
            unitRateInRupees = DecimalMath.bd("45.00"),
          )
        ),
      purchaseDate = now - 36 * hour,
      idempotencyKey = "bench-step-1-purchase",
    )

    // Step 2: Start one Murukku production run & issue 40 kg flour, 10.5 L oil, 1.2 kg spice mix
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
        startedAt = now - 30 * hour,
        idempotencyKey = "bench-step-2-run",
      )

    // Step 3: Record actual output 188 good packets, 6 damaged pouches and 9 cartons used
    service.recordProductionOutput(
      actorUserId = ctx.supervisorId,
      runId = run.id,
      actualGoodPackets = DecimalMath.bd("188"),
      damagedPouches = DecimalMath.bd("6"),
      cartonsUsed = DecimalMath.bd("9"),
      completedAt = now - 24 * hour,
    )

    // Step 4: Salesman A creates order for Retailer A, Tamil Nadu, for 150 packets
    val orderA =
      service.submitSalesOrder(
        actorUserId = ctx.salesmanAId,
        customerId = ctx.retailerAId,
        items = listOf(OrderLineInput(productId = ctx.murukkuProductId, quantity = DecimalMath.bd("150"))),
        notes = "Priority morning delivery — Trichy market",
        orderDate = now - 18 * hour,
        idempotencyKey = "bench-step-4-order-a",
      )

    // Step 5: Admin approves, creates GST invoice and dispatches all 150 packets
    service.approveOrder(
      actorUserId = ctx.adminId,
      orderId = orderA.id,
      approvedAt = now - 16 * hour,
    )
    val invoiceA =
      service.createGstInvoiceForOrder(
        actorUserId = ctx.adminId,
        orderId = orderA.id,
        invoiceDate = now - 15 * hour,
        idempotencyKey = "bench-step-5-invoice-a",
      )
    service.dispatchOrder(
      actorUserId = ctx.adminId,
      orderId = orderA.id,
      lines = listOf(DispatchLineInput(ctx.murukkuProductId, DecimalMath.bd("150"))),
      dispatchDate = now - 14 * hour,
      notes = "Dispatched via Trichy LCV TN-45-AK-2214",
      idempotencyKey = "bench-step-5-dispatch-a",
    )

    // Step 6: Salesman B creates order for Distributor B, Karnataka, for 120 packets (insufficient stock: 88 avail, 32 short)
    service.submitSalesOrder(
      actorUserId = ctx.salesmanBId,
      customerId = ctx.distributorBId,
      items = listOf(OrderLineInput(productId = ctx.murukkuProductId, quantity = DecimalMath.bd("120"))),
      notes = "Inter-state order — awaiting next batch if short",
      orderDate = now - 8 * hour,
      idempotencyKey = "bench-step-6-order-b",
    )

    // Step 7: Record ₹4,000 payment from Retailer A
    service.recordPayment(
      actorUserId = ctx.adminId,
      invoiceId = invoiceA.id,
      amountPaise = 400_000L, // ₹4,000.00
      paymentMode = "UPI / NEFT",
      referenceNo = "UTR2611448901",
      paymentDate = now - 4 * hour,
      idempotencyKey = "bench-step-7-payment-a",
    )

    // Step 8: Add ₹1,200 labour and ₹600 gas/power to the production run
    service.addProductionOverheads(
      actorUserId = ctx.supervisorId,
      runId = run.id,
      labourCostPaise = 120_000L, // ₹1,200.00
      gasPowerCostPaise = 60_000L, // ₹600.00
      recordedAt = now - 2 * hour,
    )
  }
}
