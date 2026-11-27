package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.db.AppSettingEntity
import com.example.data.db.AuditLogEntity
import com.example.data.db.BomEntity
import com.example.data.db.BomItemEntity
import com.example.data.db.CustomerEntity
import com.example.data.db.DispatchEntity
import com.example.data.db.DispatchItemEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.InventoryMovementEntity
import com.example.data.db.InvoiceEntity
import com.example.data.db.InvoiceItemEntity
import com.example.data.db.MaterialIssueEntity
import com.example.data.db.OrderItemEntity
import com.example.data.db.PackagingMaterialEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ProductEntity
import com.example.data.db.ProductPackSizeEntity
import com.example.data.db.ProductionRunEntity
import com.example.data.db.PurchaseEntity
import com.example.data.db.PurchaseItemEntity
import com.example.data.db.RawMaterialEntity
import com.example.data.db.SalesOrderEntity
import com.example.data.db.SupplierEntity
import com.example.data.db.UserEntity
import com.example.domain.model.DecimalMath
import com.example.domain.model.DocumentType
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionStatus
import com.example.domain.model.UnitConverter
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class PurchaseLineInput(
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val quantity: BigDecimal,
  val unit: UnitType,
  val unitRateInRupees: BigDecimal,
)

data class BomLineInput(
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val standardQty: BigDecimal,
  val unit: UnitType,
)

data class MaterialIssueInput(
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val actualQty: BigDecimal,
  val unit: UnitType,
)

data class OrderLineInput(
  val productId: Long,
  val quantity: BigDecimal,
  val unitPricePaise: Long? = null,
)

data class DispatchLineInput(
  val productId: Long,
  val quantity: BigDecimal,
)

data class StockAvailability(
  val category: InventoryCategory,
  val itemId: Long,
  val itemName: String,
  val unit: UnitType,
  val balance: BigDecimal,
  val weightedAvgRate: BigDecimal,
)

class FactoryFlowService(private val db: AppDatabase) {
  private val masterDao = db.masterDao()
  private val txDao = db.transactionDao()

  companion object {
    const val SETTING_FACTORY_NAME = "factory_name"
    const val SETTING_FACTORY_STATE = "factory_state"
    const val SETTING_FACTORY_GSTIN = "factory_gstin"
    const val SETTING_FINANCIAL_YEAR = "financial_year"
    const val SETTING_INVOICE_SEQ = "invoice_seq"
  }

  // --- Reactive Streams ---
  fun observeUsers(): Flow<List<UserEntity>> = masterDao.observeUsers()

  fun observeCustomers(): Flow<List<CustomerEntity>> = masterDao.observeCustomers()

  fun observeSuppliers(): Flow<List<SupplierEntity>> = masterDao.observeSuppliers()

  fun observeProducts(): Flow<List<ProductEntity>> = masterDao.observeProducts()

  fun observeRawMaterials(): Flow<List<RawMaterialEntity>> = masterDao.observeRawMaterials()

  fun observePackagingMaterials(): Flow<List<PackagingMaterialEntity>> =
    masterDao.observePackagingMaterials()

  fun observeBoms(): Flow<List<BomEntity>> = masterDao.observeBoms()

  fun observeAllBomItems(): Flow<List<BomItemEntity>> = masterDao.observeAllBomItems()

  fun observePurchases(): Flow<List<PurchaseEntity>> = txDao.observePurchases()

  fun observePurchaseItems(): Flow<List<PurchaseItemEntity>> = txDao.observePurchaseItems()

  fun observeProductionRuns(): Flow<List<ProductionRunEntity>> = txDao.observeProductionRuns()

  fun observeAllMaterialIssues(): Flow<List<MaterialIssueEntity>> =
    txDao.observeAllMaterialIssues()

  fun observeSalesOrdersForActor(actor: UserEntity?): Flow<List<SalesOrderEntity>> =
    txDao.observeSalesOrders().map { list ->
      when (actor?.role) {
        null -> emptyList()
        UserRole.SALESMAN -> list.filter { it.salesmanUserId == actor.id }
        else -> list
      }
    }

  fun observeAllOrderItems(): Flow<List<OrderItemEntity>> = txDao.observeAllOrderItems()

  fun observeInvoicesForActor(actor: UserEntity?): Flow<List<InvoiceEntity>> =
    txDao.observeInvoices().map { list ->
      when (actor?.role) {
        null,
        UserRole.SALESMAN -> emptyList()
        else -> list
      }
    }

  fun observeAllInvoiceItems(): Flow<List<InvoiceItemEntity>> = txDao.observeAllInvoiceItems()

  fun observeDispatches(): Flow<List<DispatchEntity>> = txDao.observeDispatches()

  fun observePayments(): Flow<List<PaymentEntity>> = txDao.observePayments()

  fun observeExpenses(): Flow<List<ExpenseEntity>> = txDao.observeExpenses()

  fun observeInventoryMovements(): Flow<List<InventoryMovementEntity>> =
    txDao.observeInventoryMovements()

  fun observeAuditLogs(): Flow<List<AuditLogEntity>> = txDao.observeAuditLogs()

  fun observeSettings(): Flow<Map<String, String>> =
    masterDao.observeSettings().map { list -> list.associate { it.settingKey to it.settingValue } }

  /** Derives live stock balances strictly by aggregating inventory_movements. */
  fun observeStockBalances(): Flow<Map<Pair<InventoryCategory, Long>, BigDecimal>> =
    txDao.observeInventoryMovements().map { movements ->
      movements
        .groupBy { it.itemCategory to it.itemId }
        .mapValues { (_, rows) ->
          rows.fold(BigDecimal.ZERO) { acc, m -> acc.add(m.deltaQty) }.setScale(3, RoundingMode.HALF_UP)
        }
    }

  // --- Authentication & RBAC ---
  suspend fun authenticate(username: String, password: String): UserEntity {
    val user =
      masterDao.getUserByUsername(username.trim())
        ?: throw IllegalArgumentException("Invalid username or password.")
    if (!user.isActive) throw SecurityException("User account is inactive.")
    if (user.passwordPlainForDemo != password) {
      throw IllegalArgumentException("Invalid username or password.")
    }
    return user
  }

  private suspend fun requireActor(actorUserId: Long, vararg allowedRoles: UserRole): UserEntity {
    val actor =
      masterDao.getUserById(actorUserId)
        ?: throw SecurityException("Authentication required: unknown user.")
    if (!actor.isActive) throw SecurityException("User account is deactivated.")
    if (actor.role !in allowedRoles) {
      throw SecurityException(
        "Permission denied for role ${actor.role.displayName}. Required: ${allowedRoles.joinToString { it.displayName }}."
      )
    }
    return actor
  }

  suspend fun getCurrentStockBalance(category: InventoryCategory, itemId: Long): BigDecimal {
    val movements = txDao.getMovementsForItem(category, itemId)
    return movements
      .fold(BigDecimal.ZERO) { acc, m -> acc.add(m.deltaQty) }
      .setScale(3, RoundingMode.HALF_UP)
  }

  // --- Opening Balance Seeding Helper (System/Owner only) ---
  suspend fun postOpeningBalanceMovement(
    actorUserId: Long,
    category: InventoryCategory,
    itemId: Long,
    itemName: String,
    quantity: BigDecimal,
    unit: UnitType,
    unitRate: BigDecimal,
    timestamp: Long = System.currentTimeMillis(),
  ) {
    val actor = requireActor(actorUserId, UserRole.OWNER)
    db.withTransaction {
      val qtyScaled = DecimalMath.qty(quantity)
      val valuePaise = DecimalMath.multiplyQtyByRateToPaise(qtyScaled, unitRate)
      txDao.insertInventoryMovement(
        InventoryMovementEntity(
          itemCategory = category,
          itemId = itemId,
          itemName = itemName,
          deltaQty = qtyScaled,
          unit = unit,
          unitRate = DecimalMath.rate(unitRate),
          valueDeltaPaise = valuePaise,
          sourceDocType = DocumentType.OPENING_BALANCE,
          sourceDocId = itemId,
          sourceDocNumber = "OPEN-${category.name.take(3)}-$itemId",
          actorUserId = actor.id,
          actorName = actor.fullName,
          notes = "Opening inventory balance",
          createdAt = timestamp,
        )
      )
    }
  }

  // --- Master Management ---
  suspend fun saveCustomer(actorUserId: Long, customer: CustomerEntity): Long {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    require(customer.name.isNotBlank()) { "Customer name is required." }
    require(customer.state.isNotBlank()) { "Customer state / place of supply is required." }
    require(customer.gstin.length == 15) { "GSTIN must be 15 characters." }
    return db.withTransaction {
      val before = if (customer.id > 0) masterDao.getCustomerById(customer.id)?.toString() ?: "NEW" else "NEW"
      val id = masterDao.insertCustomer(customer)
      logAudit(actor, if (customer.id == 0L) "CREATE_CUSTOMER" else "UPDATE_CUSTOMER", "Customer", id.toString(), before, customer.copy(id = id).toString())
      id
    }
  }

  suspend fun saveSupplier(actorUserId: Long, supplier: SupplierEntity): Long {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN, UserRole.PRODUCTION_SUPERVISOR)
    require(supplier.name.isNotBlank()) { "Supplier name is required." }
    require(supplier.gstin.length == 15) { "Supplier GSTIN must be 15 characters." }
    return db.withTransaction {
      val before = if (supplier.id > 0) masterDao.getSupplierById(supplier.id)?.toString() ?: "NEW" else "NEW"
      val id = masterDao.insertSupplier(supplier)
      logAudit(actor, if (supplier.id == 0L) "CREATE_SUPPLIER" else "UPDATE_SUPPLIER", "Supplier", id.toString(), before, supplier.copy(id = id).toString())
      id
    }
  }

  suspend fun saveProduct(actorUserId: Long, product: ProductEntity): Long {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    require(product.name.isNotBlank() && product.sku.isNotBlank()) { "Product name and SKU are required." }
    require(product.sellingPricePaise > 0) { "Selling price must be positive." }
    return db.withTransaction {
      val before = if (product.id > 0) masterDao.getProductById(product.id)?.toString() ?: "NEW" else "NEW"
      val id = masterDao.insertProduct(product)
      if (product.id == 0L) {
        masterDao.insertPackSize(
          ProductPackSizeEntity(
            productId = id,
            label = "${product.packSizeGrams} g",
            gramsPerPack = product.packSizeGrams,
            packetsPerCarton = product.packetsPerCarton,
          )
        )
      }
      logAudit(actor, if (product.id == 0L) "CREATE_PRODUCT" else "UPDATE_PRODUCT", "Product", id.toString(), before, product.copy(id = id).toString())
      id
    }
  }

  suspend fun saveRawMaterial(actorUserId: Long, material: RawMaterialEntity): Long {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR, UserRole.FACTORY_ADMIN)
    require(material.name.isNotBlank() && material.code.isNotBlank()) { "Material name and code are required." }
    return db.withTransaction {
      val before = if (material.id > 0) masterDao.getRawMaterialById(material.id)?.toString() ?: "NEW" else "NEW"
      val id = masterDao.insertRawMaterial(material)
      logAudit(actor, if (material.id == 0L) "CREATE_RAW_MATERIAL" else "UPDATE_RAW_MATERIAL", "RawMaterial", id.toString(), before, material.copy(id = id).toString())
      id
    }
  }

  suspend fun savePackagingMaterial(actorUserId: Long, material: PackagingMaterialEntity): Long {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR, UserRole.FACTORY_ADMIN)
    require(material.name.isNotBlank() && material.code.isNotBlank()) { "Packaging name and code are required." }
    return db.withTransaction {
      val before = if (material.id > 0) masterDao.getPackagingMaterialById(material.id)?.toString() ?: "NEW" else "NEW"
      val id = masterDao.insertPackagingMaterial(material)
      logAudit(actor, if (material.id == 0L) "CREATE_PACKAGING" else "UPDATE_PACKAGING", "PackagingMaterial", id.toString(), before, material.copy(id = id).toString())
      id
    }
  }

  // --- BOM Management (Versioned; historical runs stay bound to their original BOM version) ---
  suspend fun createBomVersion(
    actorUserId: Long,
    productId: Long,
    expectedYieldPackets: BigDecimal,
    tolerancePercent: BigDecimal,
    items: List<BomLineInput>,
    notes: String = "",
  ): BomEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR)
    require(expectedYieldPackets > BigDecimal.ZERO) { "Expected yield must be positive." }
    require(items.isNotEmpty()) { "BOM must contain at least one material or packaging item." }

    return db.withTransaction {
      masterDao.getProductById(productId) ?: throw IllegalArgumentException("Product not found.")
      val nextVersion = (masterDao.getMaxBomVersion(productId) ?: 0) + 1
      masterDao.deactivateBomsForProduct(productId)

      val bom =
        BomEntity(
          productId = productId,
          version = nextVersion,
          expectedYieldPackets = DecimalMath.qty(expectedYieldPackets),
          tolerancePercent = DecimalMath.percent(tolerancePercent),
          isActive = true,
          notes = notes,
        )
      val bomId = masterDao.insertBom(bom)

      val bomItems =
        items.map { line ->
          require(line.standardQty > BigDecimal.ZERO) { "BOM item standard quantity must be positive." }
          val (itemName, baseUnit) =
            when (line.itemCategory) {
              InventoryCategory.RAW_MATERIAL -> {
                val rm =
                  masterDao.getRawMaterialById(line.itemId)
                    ?: throw IllegalArgumentException("Raw material ${line.itemId} not found.")
                rm.name to rm.unit
              }
              InventoryCategory.PACKAGING -> {
                val pm =
                  masterDao.getPackagingMaterialById(line.itemId)
                    ?: throw IllegalArgumentException("Packaging material ${line.itemId} not found.")
                pm.name to pm.unit
              }
              InventoryCategory.FINISHED_GOOD ->
                throw IllegalArgumentException("Finished good cannot be a BOM input.")
            }
          val convertedQty = UnitConverter.convert(line.standardQty, line.unit, baseUnit)
          BomItemEntity(
            bomId = bomId,
            itemCategory = line.itemCategory,
            itemId = line.itemId,
            itemName = itemName,
            standardQty = convertedQty,
            unit = baseUnit,
          )
        }
      masterDao.insertBomItems(bomItems)

      val saved = bom.copy(id = bomId)
      logAudit(actor, "CREATE_BOM_VERSION", "BOM", bomId.toString(), "v${nextVersion - 1}", "Product $productId BOM v$nextVersion (yield $expectedYieldPackets)")
      saved
    }
  }

  // --- Purchases & Weighted-Average Inventory Valuation ---
  suspend fun recordPurchase(
    actorUserId: Long,
    supplierId: Long,
    invoiceRef: String,
    lines: List<PurchaseLineInput>,
    purchaseDate: Long = System.currentTimeMillis(),
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): PurchaseEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR, UserRole.FACTORY_ADMIN)
    require(lines.isNotEmpty()) { "Purchase must include at least one item." }
    require(invoiceRef.isNotBlank()) { "Supplier invoice reference is required." }

    return db.withTransaction {
      txDao.getPurchaseByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      val supplier = masterDao.getSupplierById(supplierId) ?: throw IllegalArgumentException("Supplier not found.")
      val nextNum = txDao.countPurchases() + 1
      val purchaseNumber = "PUR-${nextNum.toString().padStart(4, '0')}"

      var totalAmountPaise = 0L
      val computedLines =
        lines.map { line ->
          require(line.quantity > BigDecimal.ZERO) { "Purchase quantity must be positive." }
          require(line.unitRateInRupees > BigDecimal.ZERO) { "Unit rate must be positive." }

          when (line.itemCategory) {
            InventoryCategory.RAW_MATERIAL -> {
              val rm =
                masterDao.getRawMaterialById(line.itemId)
                  ?: throw IllegalArgumentException("Raw material not found.")
              val qtyBase = UnitConverter.convert(line.quantity, line.unit, rm.unit)
              val existingQty = getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, rm.id)
              val newAvgRate =
                DecimalMath.weightedAverageRate(
                  existingQty = existingQty,
                  existingRate = rm.weightedAvgRatePerUnit,
                  addedQty = qtyBase,
                  addedRate = line.unitRateInRupees,
                )
              val linePaise = DecimalMath.multiplyQtyByRateToPaise(qtyBase, line.unitRateInRupees)
              totalAmountPaise += linePaise
              LineComputed(
                category = InventoryCategory.RAW_MATERIAL,
                itemId = rm.id,
                itemName = rm.name,
                qtyBase = qtyBase,
                baseUnit = rm.unit,
                purchaseRate = DecimalMath.rate(line.unitRateInRupees),
                newWeightedAvgRate = newAvgRate,
                oldRate = rm.weightedAvgRatePerUnit,
                linePaise = linePaise,
              )
            }
            InventoryCategory.PACKAGING -> {
              val pm =
                masterDao.getPackagingMaterialById(line.itemId)
                  ?: throw IllegalArgumentException("Packaging material not found.")
              val qtyBase = UnitConverter.convert(line.quantity, line.unit, pm.unit)
              val existingQty = getCurrentStockBalance(InventoryCategory.PACKAGING, pm.id)
              val newAvgRate =
                DecimalMath.weightedAverageRate(
                  existingQty = existingQty,
                  existingRate = pm.weightedAvgRatePerUnit,
                  addedQty = qtyBase,
                  addedRate = line.unitRateInRupees,
                )
              val linePaise = DecimalMath.multiplyQtyByRateToPaise(qtyBase, line.unitRateInRupees)
              totalAmountPaise += linePaise
              LineComputed(
                category = InventoryCategory.PACKAGING,
                itemId = pm.id,
                itemName = pm.name,
                qtyBase = qtyBase,
                baseUnit = pm.unit,
                purchaseRate = DecimalMath.rate(line.unitRateInRupees),
                newWeightedAvgRate = newAvgRate,
                oldRate = pm.weightedAvgRatePerUnit,
                linePaise = linePaise,
              )
            }
            InventoryCategory.FINISHED_GOOD ->
              throw IllegalArgumentException("Finished goods cannot be procured via raw purchase.")
          }
        }

      val purchase =
        PurchaseEntity(
          purchaseNumber = purchaseNumber,
          supplierId = supplier.id,
          invoiceRef = invoiceRef.trim(),
          purchaseDate = purchaseDate,
          totalAmountPaise = totalAmountPaise,
          actorUserId = actor.id,
          idempotencyKey = idempotencyKey,
        )
      val purchaseId = txDao.insertPurchase(purchase)

      val itemEntities =
        computedLines.map { cl ->
          PurchaseItemEntity(
            purchaseId = purchaseId,
            itemCategory = cl.category,
            itemId = cl.itemId,
            itemName = cl.itemName,
            quantity = cl.qtyBase,
            unit = cl.baseUnit,
            unitRate = cl.purchaseRate,
            lineTotalPaise = cl.linePaise,
          )
        }
      txDao.insertPurchaseItems(itemEntities)

      for (cl in computedLines) {
        if (cl.category == InventoryCategory.RAW_MATERIAL) {
          val rm = masterDao.getRawMaterialById(cl.itemId)!!
          masterDao.updateRawMaterial(rm.copy(weightedAvgRatePerUnit = cl.newWeightedAvgRate))
        } else {
          val pm = masterDao.getPackagingMaterialById(cl.itemId)!!
          masterDao.updatePackagingMaterial(pm.copy(weightedAvgRatePerUnit = cl.newWeightedAvgRate))
        }

        txDao.insertInventoryMovement(
          InventoryMovementEntity(
            itemCategory = cl.category,
            itemId = cl.itemId,
            itemName = cl.itemName,
            deltaQty = cl.qtyBase,
            unit = cl.baseUnit,
            unitRate = cl.purchaseRate,
            valueDeltaPaise = cl.linePaise,
            sourceDocType = DocumentType.PURCHASE,
            sourceDocId = purchaseId,
            sourceDocNumber = purchaseNumber,
            actorUserId = actor.id,
            actorName = actor.fullName,
            notes = "Purchase from ${supplier.name} (Inv: $invoiceRef). WAvg updated ${cl.oldRate} -> ${cl.newWeightedAvgRate}",
            createdAt = purchaseDate,
          )
        )
      }

      logAudit(
        actor,
        "POST_PURCHASE",
        "Purchase",
        purchaseId.toString(),
        "N/A",
        "$purchaseNumber total ${DecimalMath.formatPaise(totalAmountPaise)}",
      )
      purchase.copy(id = purchaseId)
    }
  }

  private data class LineComputed(
    val category: InventoryCategory,
    val itemId: Long,
    val itemName: String,
    val qtyBase: BigDecimal,
    val baseUnit: UnitType,
    val purchaseRate: BigDecimal,
    val newWeightedAvgRate: BigDecimal,
    val oldRate: BigDecimal,
    val linePaise: Long,
  )

  // --- Production Loop ---
  suspend fun startProductionRunAndIssueMaterials(
    actorUserId: Long,
    productId: Long,
    batchSize: BigDecimal = BigDecimal.ONE,
    rawMaterialIssues: List<MaterialIssueInput>,
    startedAt: Long = System.currentTimeMillis(),
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): ProductionRunEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR)
    require(batchSize > BigDecimal.ZERO) { "Batch size must be positive." }

    return db.withTransaction {
      txDao.getProductionRunByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      masterDao.getProductById(productId) ?: throw IllegalArgumentException("Product not found.")
      val bom =
        masterDao.getActiveBomForProduct(productId)
          ?: throw IllegalStateException("No active BOM configured for this product.")
      val bomItems = masterDao.getBomItems(bom.id)

      val nextNum = txDao.countProductionRuns() + 1
      val runNumber = "PRD-${nextNum.toString().padStart(4, '0')}"
      val expectedYield = DecimalMath.qty(bom.expectedYieldPackets.multiply(batchSize, DecimalMath.MC))

      val run =
        ProductionRunEntity(
          runNumber = runNumber,
          productId = productId,
          bomId = bom.id,
          bomVersion = bom.version,
          batchSize = DecimalMath.qty(batchSize),
          expectedYieldPackets = expectedYield,
          status = ProductionStatus.IN_PROGRESS,
          actorUserId = actor.id,
          idempotencyKey = idempotencyKey,
          startedAt = startedAt,
        )
      val runId = txDao.insertProductionRun(run)

      val rawBomItems = bomItems.filter { it.itemCategory == InventoryCategory.RAW_MATERIAL }
      val issueEntities = mutableListOf<MaterialIssueEntity>()
      var materialCostPaise = 0L

      for (issue in rawMaterialIssues) {
        require(issue.categoryValidForRawIssue())
        require(issue.actualQty >= BigDecimal.ZERO) { "Issued quantity cannot be negative." }
        val rm =
          masterDao.getRawMaterialById(issue.itemId)
            ?: throw IllegalArgumentException("Raw material ${issue.itemId} not found.")
        val actualBase = UnitConverter.convert(issue.actualQty, issue.unit, rm.unit)
        val available = getCurrentStockBalance(InventoryCategory.RAW_MATERIAL, rm.id)
        if (actualBase > available) {
          throw IllegalStateException(
            "Insufficient stock for ${rm.name}: available ${DecimalMath.formatQty(available)} ${rm.unit.symbol}, requested ${DecimalMath.formatQty(actualBase)} ${rm.unit.symbol}."
          )
        }

        val planned =
          rawBomItems
            .firstOrNull { it.itemId == rm.id }
            ?.standardQty
            ?.multiply(batchSize, DecimalMath.MC)
            ?.let { DecimalMath.qty(it) } ?: DecimalMath.ZERO

        val variancePct = DecimalMath.percentageVariance(planned, actualBase)
        val isFlagged = variancePct.abs() > bom.tolerancePercent
        val lineCostPaise = DecimalMath.multiplyQtyByRateToPaise(actualBase, rm.weightedAvgRatePerUnit)
        materialCostPaise += lineCostPaise

        issueEntities +=
          MaterialIssueEntity(
            productionRunId = runId,
            itemCategory = InventoryCategory.RAW_MATERIAL,
            itemId = rm.id,
            itemName = rm.name,
            plannedQty = planned,
            actualIssuedQty = actualBase,
            unit = rm.unit,
            unitValuationRate = rm.weightedAvgRatePerUnit,
            lineCostPaise = lineCostPaise,
            variancePercent = variancePct,
            isFlagged = isFlagged,
            actorUserId = actor.id,
            issuedAt = startedAt,
          )

        if (actualBase > BigDecimal.ZERO) {
          txDao.insertInventoryMovement(
            InventoryMovementEntity(
              itemCategory = InventoryCategory.RAW_MATERIAL,
              itemId = rm.id,
              itemName = rm.name,
              deltaQty = actualBase.negate(),
              unit = rm.unit,
              unitRate = rm.weightedAvgRatePerUnit,
              valueDeltaPaise = -lineCostPaise,
              sourceDocType = DocumentType.PRODUCTION_ISSUE,
              sourceDocId = runId,
              sourceDocNumber = runNumber,
              actorUserId = actor.id,
              actorName = actor.fullName,
              notes = "Issued to $runNumber (Planned: ${DecimalMath.formatQty(planned)}, Variance: ${variancePct.toPlainString()}%)",
              createdAt = startedAt,
            )
          )
        }
      }

      txDao.insertMaterialIssues(issueEntities)
      val updatedRun =
        run.copy(
          id = runId,
          materialCostPaise = materialCostPaise,
          totalCostPaise = materialCostPaise,
        )
      txDao.updateProductionRun(updatedRun)

      logAudit(
        actor,
        "START_PRODUCTION_RUN",
        "ProductionRun",
        runId.toString(),
        "N/A",
        "$runNumber BOM v${bom.version} batch $batchSize; raw material cost ${DecimalMath.formatPaise(materialCostPaise)}",
      )
      updatedRun
    }
  }

  private fun MaterialIssueInput.categoryValidForRawIssue(): Boolean {
    require(itemCategory == InventoryCategory.RAW_MATERIAL) {
      "Only raw materials can be issued at run start; packaging is consumed on output."
    }
    return true
  }

  suspend fun recordProductionOutput(
    actorUserId: Long,
    runId: Long,
    actualGoodPackets: BigDecimal,
    damagedPouches: BigDecimal,
    cartonsUsed: BigDecimal,
    completedAt: Long = System.currentTimeMillis(),
  ): ProductionRunEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR)
    require(actualGoodPackets >= BigDecimal.ZERO) { "Good packets cannot be negative." }
    require(damagedPouches >= BigDecimal.ZERO) { "Damaged pouches cannot be negative." }
    require(cartonsUsed >= BigDecimal.ZERO) { "Cartons used cannot be negative." }

    return db.withTransaction {
      val run =
        txDao.getProductionRunById(runId)
          ?: throw IllegalArgumentException("Production run not found.")
      if (run.status != ProductionStatus.IN_PROGRESS) {
        throw IllegalStateException("Production output has already been recorded for ${run.runNumber}.")
      }

      val product = masterDao.getProductById(run.productId)!!
      val bom = masterDao.getBomById(run.bomId)!!
      val bomItems = masterDao.getBomItems(bom.id)
      val packagingBomItems = bomItems.filter { it.itemCategory == InventoryCategory.PACKAGING }

      // Identify pouch and carton from BOM packaging items (or packaging master)
      val allPackaging = masterDao.getBomItems(bom.id).filter { it.itemCategory == InventoryCategory.PACKAGING }
      val pouchBom = allPackaging.firstOrNull { it.itemName.contains("pouch", ignoreCase = true) }
        ?: allPackaging.firstOrNull()
      val cartonBom = allPackaging.firstOrNull { it.itemName.contains("carton", ignoreCase = true) }

      val packagingIssues = mutableListOf<MaterialIssueEntity>()
      var packagingCostPaise = 0L

      val pouchesTotalUsed = DecimalMath.qty(actualGoodPackets.add(damagedPouches))
      if (pouchBom != null && pouchesTotalUsed > BigDecimal.ZERO) {
        val pm = masterDao.getPackagingMaterialById(pouchBom.itemId)!!
        val availablePouches = getCurrentStockBalance(InventoryCategory.PACKAGING, pm.id)
        if (pouchesTotalUsed > availablePouches) {
          throw IllegalStateException(
            "Insufficient ${pm.name}: available ${DecimalMath.formatQty(availablePouches)}, needed ${DecimalMath.formatQty(pouchesTotalUsed)}."
          )
        }
        val plannedPouches = DecimalMath.qty(pouchBom.standardQty.multiply(run.batchSize, DecimalMath.MC))
        val variance = DecimalMath.percentageVariance(plannedPouches, pouchesTotalUsed)
        val lineCost = DecimalMath.multiplyQtyByRateToPaise(pouchesTotalUsed, pm.weightedAvgRatePerUnit)
        packagingCostPaise += lineCost
        packagingIssues +=
          MaterialIssueEntity(
            productionRunId = run.id,
            itemCategory = InventoryCategory.PACKAGING,
            itemId = pm.id,
            itemName = pm.name,
            plannedQty = plannedPouches,
            actualIssuedQty = pouchesTotalUsed,
            unit = pm.unit,
            unitValuationRate = pm.weightedAvgRatePerUnit,
            lineCostPaise = lineCost,
            variancePercent = variance,
            isFlagged = variance.abs() > bom.tolerancePercent,
            actorUserId = actor.id,
            issuedAt = completedAt,
          )
        txDao.insertInventoryMovement(
          InventoryMovementEntity(
            itemCategory = InventoryCategory.PACKAGING,
            itemId = pm.id,
            itemName = pm.name,
            deltaQty = pouchesTotalUsed.negate(),
            unit = pm.unit,
            unitRate = pm.weightedAvgRatePerUnit,
            valueDeltaPaise = -lineCost,
            sourceDocType = DocumentType.PRODUCTION_ISSUE,
            sourceDocId = run.id,
            sourceDocNumber = run.runNumber,
            actorUserId = actor.id,
            actorName = actor.fullName,
            notes = "${DecimalMath.formatQty(actualGoodPackets)} good + ${DecimalMath.formatQty(damagedPouches)} damaged pouches",
            createdAt = completedAt,
          )
        )
      }

      if (cartonBom != null && cartonsUsed > BigDecimal.ZERO) {
        val cm = masterDao.getPackagingMaterialById(cartonBom.itemId)!!
        val availableCartons = getCurrentStockBalance(InventoryCategory.PACKAGING, cm.id)
        val cartonsScaled = DecimalMath.qty(cartonsUsed)
        if (cartonsScaled > availableCartons) {
          throw IllegalStateException(
            "Insufficient ${cm.name}: available ${DecimalMath.formatQty(availableCartons)}, needed ${DecimalMath.formatQty(cartonsScaled)}."
          )
        }
        val plannedCartons = DecimalMath.qty(cartonBom.standardQty.multiply(run.batchSize, DecimalMath.MC))
        val variance = DecimalMath.percentageVariance(plannedCartons, cartonsScaled)
        val lineCost = DecimalMath.multiplyQtyByRateToPaise(cartonsScaled, cm.weightedAvgRatePerUnit)
        packagingCostPaise += lineCost
        packagingIssues +=
          MaterialIssueEntity(
            productionRunId = run.id,
            itemCategory = InventoryCategory.PACKAGING,
            itemId = cm.id,
            itemName = cm.name,
            plannedQty = plannedCartons,
            actualIssuedQty = cartonsScaled,
            unit = cm.unit,
            unitValuationRate = cm.weightedAvgRatePerUnit,
            lineCostPaise = lineCost,
            variancePercent = variance,
            isFlagged = variance.abs() > bom.tolerancePercent,
            actorUserId = actor.id,
            issuedAt = completedAt,
          )
        txDao.insertInventoryMovement(
          InventoryMovementEntity(
            itemCategory = InventoryCategory.PACKAGING,
            itemId = cm.id,
            itemName = cm.name,
            deltaQty = cartonsScaled.negate(),
            unit = cm.unit,
            unitRate = cm.weightedAvgRatePerUnit,
            valueDeltaPaise = -lineCost,
            sourceDocType = DocumentType.PRODUCTION_ISSUE,
            sourceDocId = run.id,
            sourceDocNumber = run.runNumber,
            actorUserId = actor.id,
            actorName = actor.fullName,
            notes = "Cartons consumed for ${run.runNumber}",
            createdAt = completedAt,
          )
        )
      } else if (packagingBomItems.isEmpty()) {
        // No-op when product BOM has no packaging
      }

      if (packagingIssues.isNotEmpty()) {
        txDao.insertMaterialIssues(packagingIssues)
      }

      val goodScaled = DecimalMath.qty(actualGoodPackets)
      val totalMaterialCost = run.materialCostPaise + packagingCostPaise
      val totalRunCost = totalMaterialCost + run.labourCostPaise + run.gasPowerCostPaise
      val costPerPacket =
        if (goodScaled > BigDecimal.ZERO) {
          DecimalMath.paiseToRupees(totalRunCost).divide(goodScaled, 2, RoundingMode.HALF_UP)
        } else {
          BigDecimal.ZERO
        }

      val yieldVariance = DecimalMath.percentageVariance(run.expectedYieldPackets, goodScaled)
      val yieldFlagged = yieldVariance.abs() > bom.tolerancePercent

      if (goodScaled > BigDecimal.ZERO) {
        txDao.insertInventoryMovement(
          InventoryMovementEntity(
            itemCategory = InventoryCategory.FINISHED_GOOD,
            itemId = product.id,
            itemName = product.name,
            deltaQty = goodScaled,
            unit = product.unit,
            unitRate = costPerPacket,
            valueDeltaPaise = totalRunCost,
            sourceDocType = DocumentType.PRODUCTION_OUTPUT,
            sourceDocId = run.id,
            sourceDocNumber = run.runNumber,
            actorUserId = actor.id,
            actorName = actor.fullName,
            notes = "Finished goods produced (Yield variance: ${yieldVariance.toPlainString()}%)",
            createdAt = completedAt,
          )
        )
      }

      val updated =
        run.copy(
          actualGoodPackets = goodScaled,
          damagedPouches = DecimalMath.qty(damagedPouches),
          cartonsUsed = DecimalMath.qty(cartonsUsed),
          materialCostPaise = totalMaterialCost,
          totalCostPaise = totalRunCost,
          costPerGoodPacket = costPerPacket,
          yieldVariancePercent = yieldVariance,
          yieldFlagged = yieldFlagged,
          status = ProductionStatus.OUTPUT_RECORDED,
          completedAt = completedAt,
        )
      txDao.updateProductionRun(updated)

      logAudit(
        actor,
        "RECORD_PRODUCTION_OUTPUT",
        "ProductionRun",
        run.id.toString(),
        "IN_PROGRESS",
        "${run.runNumber}: ${DecimalMath.formatQty(goodScaled)} good pkts, ${DecimalMath.formatQty(damagedPouches)} dmg pouches, ${DecimalMath.formatQty(cartonsUsed)} cartons, material cost ${DecimalMath.formatPaise(totalMaterialCost)}",
      )
      updated
    }
  }

  suspend fun addProductionOverheads(
    actorUserId: Long,
    runId: Long,
    labourCostPaise: Long,
    gasPowerCostPaise: Long,
    recordedAt: Long = System.currentTimeMillis(),
  ): ProductionRunEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR, UserRole.FACTORY_ADMIN)
    require(labourCostPaise >= 0L && gasPowerCostPaise >= 0L) { "Overhead costs cannot be negative." }

    return db.withTransaction {
      val run =
        txDao.getProductionRunById(runId)
          ?: throw IllegalArgumentException("Production run not found.")
      val newLabour = run.labourCostPaise + labourCostPaise
      val newGas = run.gasPowerCostPaise + gasPowerCostPaise
      val totalCost = run.materialCostPaise + newLabour + newGas
      val costPerPacket =
        if (run.actualGoodPackets > BigDecimal.ZERO) {
          DecimalMath.paiseToRupees(totalCost).divide(run.actualGoodPackets, 2, RoundingMode.HALF_UP)
        } else {
          BigDecimal.ZERO
        }

      if (labourCostPaise > 0) {
        txDao.insertExpense(
          ExpenseEntity(
            productionRunId = run.id,
            category = "LABOUR",
            description = "Production labour for ${run.runNumber}",
            amountPaise = labourCostPaise,
            expenseDate = recordedAt,
            actorUserId = actor.id,
          )
        )
      }
      if (gasPowerCostPaise > 0) {
        txDao.insertExpense(
          ExpenseEntity(
            productionRunId = run.id,
            category = "GAS_POWER",
            description = "Gas & power overhead for ${run.runNumber}",
            amountPaise = gasPowerCostPaise,
            expenseDate = recordedAt,
            actorUserId = actor.id,
          )
        )
      }

      val updated =
        run.copy(
          labourCostPaise = newLabour,
          gasPowerCostPaise = newGas,
          totalCostPaise = totalCost,
          costPerGoodPacket = costPerPacket,
          status =
            if (run.status == ProductionStatus.OUTPUT_RECORDED) ProductionStatus.COMPLETED
            else run.status,
        )
      txDao.updateProductionRun(updated)

      logAudit(
        actor,
        "ADD_PRODUCTION_OVERHEADS",
        "ProductionRun",
        run.id.toString(),
        "Total=${DecimalMath.formatPaise(run.totalCostPaise)}",
        "Total=${DecimalMath.formatPaise(totalCost)}, Cost/pkt=₹${costPerPacket.toPlainString()}",
      )
      updated
    }
  }

  // --- Sales Loop (Order -> Verification/Approve -> GST Invoice -> Dispatch -> Payment) ---
  suspend fun submitSalesOrder(
    actorUserId: Long,
    customerId: Long,
    items: List<OrderLineInput>,
    notes: String = "",
    orderDate: Long = System.currentTimeMillis(),
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): SalesOrderEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.SALESMAN, UserRole.FACTORY_ADMIN)
    require(items.isNotEmpty()) { "Order must contain at least one product." }

    return db.withTransaction {
      txDao.getSalesOrderByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      val customer =
        masterDao.getCustomerById(customerId) ?: throw IllegalArgumentException("Customer not found.")
      val nextNum = txDao.countSalesOrders() + 1
      val orderNumber = "SO-${nextNum.toString().padStart(4, '0')}"

      val order =
        SalesOrderEntity(
          orderNumber = orderNumber,
          customerId = customer.id,
          salesmanUserId = actor.id,
          status = OrderStatus.SUBMITTED,
          orderDate = orderDate,
          notes = notes,
          idempotencyKey = idempotencyKey,
        )
      val orderId = txDao.insertSalesOrder(order)

      val orderItems =
        items.map { line ->
          require(line.quantity > BigDecimal.ZERO) { "Order quantity must be positive." }
          val product =
            masterDao.getProductById(line.productId)
              ?: throw IllegalArgumentException("Product ${line.productId} not found.")
          val pricePaise = line.unitPricePaise ?: product.sellingPricePaise
          require(pricePaise > 0) { "Unit price must be positive." }
          OrderItemEntity(
            orderId = orderId,
            productId = product.id,
            requestedQty = DecimalMath.qty(line.quantity),
            approvedQty = DecimalMath.qty(line.quantity),
            dispatchedQty = DecimalMath.ZERO,
            unitPricePaise = pricePaise,
          )
        }
      txDao.insertOrderItems(orderItems)

      // Note: Submitting an order NEVER deducts finished-goods stock.
      logAudit(
        actor,
        "SUBMIT_ORDER",
        "SalesOrder",
        orderId.toString(),
        "N/A",
        "$orderNumber for ${customer.name} (${customer.state})",
      )
      order.copy(id = orderId)
    }
  }

  suspend fun approveOrder(
    actorUserId: Long,
    orderId: Long,
    editedLines: Map<Long, Pair<BigDecimal, Long>>? = null, // orderItemId -> (approvedQty, unitPricePaise)
    approvedAt: Long = System.currentTimeMillis(),
  ): SalesOrderEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    return db.withTransaction {
      val order =
        txDao.getSalesOrderById(orderId) ?: throw IllegalArgumentException("Sales order not found.")
      if (order.status != OrderStatus.SUBMITTED) {
        throw IllegalStateException("Only SUBMITTED orders can be approved (current: ${order.status.label}).")
      }
      val existingItems = txDao.getOrderItemsForOrder(orderId)
      if (editedLines != null) {
        for (item in existingItems) {
          val edit = editedLines[item.id]
          if (edit != null) {
            require(edit.first > BigDecimal.ZERO && edit.second > 0) {
              "Approved quantity and unit price must be positive."
            }
            txDao.updateOrderItem(
              item.copy(approvedQty = DecimalMath.qty(edit.first), unitPricePaise = edit.second)
            )
          }
        }
      }
      val updated =
        order.copy(
          status = OrderStatus.APPROVED,
          approvedByUserId = actor.id,
          approvedAt = approvedAt,
        )
      txDao.updateSalesOrder(updated)
      logAudit(actor, "APPROVE_ORDER", "SalesOrder", orderId.toString(), order.status.name, OrderStatus.APPROVED.name)
      updated
    }
  }

  suspend fun rejectOrder(actorUserId: Long, orderId: Long, reason: String): SalesOrderEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    return db.withTransaction {
      val order =
        txDao.getSalesOrderById(orderId) ?: throw IllegalArgumentException("Sales order not found.")
      if (order.status != OrderStatus.SUBMITTED && order.status != OrderStatus.APPROVED) {
        throw IllegalStateException("Cannot reject order in status ${order.status.label}.")
      }
      val updated = order.copy(status = OrderStatus.REJECTED, notes = reason.ifBlank { "Rejected by Admin" })
      txDao.updateSalesOrder(updated)
      logAudit(actor, "REJECT_ORDER", "SalesOrder", orderId.toString(), order.status.name, "REJECTED: $reason")
      updated
    }
  }

  suspend fun createGstInvoiceForOrder(
    actorUserId: Long,
    orderId: Long,
    invoiceDate: Long = System.currentTimeMillis(),
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): InvoiceEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    return db.withTransaction {
      txDao.getInvoiceByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      val existing = txDao.getActiveInvoiceForOrder(orderId)
      if (existing != null) return@withTransaction existing

      val order =
        txDao.getSalesOrderById(orderId) ?: throw IllegalArgumentException("Sales order not found.")
      if (order.status == OrderStatus.SUBMITTED || order.status == OrderStatus.REJECTED) {
        throw IllegalStateException("Order must be APPROVED before generating a GST invoice.")
      }
      val customer = masterDao.getCustomerById(order.customerId)!!
      val items = txDao.getOrderItemsForOrder(orderId)

      val factoryState = masterDao.getSetting(SETTING_FACTORY_STATE) ?: "Tamil Nadu"
      val factoryGstin = masterDao.getSetting(SETTING_FACTORY_GSTIN) ?: "33AAFCF9876K1Z2"
      val fy = masterDao.getSetting(SETTING_FINANCIAL_YEAR) ?: "2026-27"
      val nextSeq = (masterDao.getSetting(SETTING_INVOICE_SEQ)?.toIntOrNull() ?: 0) + 1
      val invoiceNumber = "FF/$fy/${nextSeq.toString().padStart(4, '0')}"

      val isIntraState = factoryState.trim().equals(customer.state.trim(), ignoreCase = true)

      var totalTaxablePaise = 0L
      var totalCgstPaise = 0L
      var totalSgstPaise = 0L
      var totalIgstPaise = 0L

      val computedInvoiceItems =
        items.map { item ->
          val product = masterDao.getProductById(item.productId)!!
          val lineTaxable =
            item.approvedQty
              .multiply(BigDecimal(item.unitPricePaise), DecimalMath.MC)
              .setScale(0, RoundingMode.HALF_UP)
              .longValueExact()
          val gstRate = product.gstRatePercent // e.g., 5.00
          val totalTaxPaise =
            BigDecimal(lineTaxable)
              .multiply(gstRate, DecimalMath.MC)
              .divide(DecimalMath.HUNDRED, 0, RoundingMode.HALF_UP)
              .longValueExact()

          val cgst: Long
          val sgst: Long
          val igst: Long
          if (isIntraState) {
            cgst = totalTaxPaise / 2L
            sgst = totalTaxPaise - cgst
            igst = 0L
          } else {
            cgst = 0L
            sgst = 0L
            igst = totalTaxPaise
          }
          totalTaxablePaise += lineTaxable
          totalCgstPaise += cgst
          totalSgstPaise += sgst
          totalIgstPaise += igst

          InvoiceItemEntity(
            invoiceId = 0L,
            productId = product.id,
            productName = product.name,
            hsnCode = product.hsnCode,
            quantity = item.approvedQty,
            unitPricePaise = item.unitPricePaise,
            taxableAmountPaise = lineTaxable,
            gstRatePercent = gstRate,
            cgstPaise = cgst,
            sgstPaise = sgst,
            igstPaise = igst,
            lineTotalPaise = lineTaxable + cgst + sgst + igst,
          )
        }

      val invoiceTotalPaise = totalTaxablePaise + totalCgstPaise + totalSgstPaise + totalIgstPaise
      val invoice =
        InvoiceEntity(
          invoiceNumber = invoiceNumber,
          financialYear = fy,
          orderId = order.id,
          customerId = customer.id,
          supplierGstin = factoryGstin,
          supplierState = factoryState,
          customerGstin = customer.gstin,
          placeOfSupplyState = customer.state,
          invoiceDate = invoiceDate,
          taxableAmountPaise = totalTaxablePaise,
          cgstPaise = totalCgstPaise,
          sgstPaise = totalSgstPaise,
          igstPaise = totalIgstPaise,
          totalAmountPaise = invoiceTotalPaise,
          status = InvoiceStatus.POSTED,
          actorUserId = actor.id,
          idempotencyKey = idempotencyKey,
        )
      val invoiceId = txDao.insertInvoice(invoice)
      txDao.insertInvoiceItems(computedInvoiceItems.map { it.copy(invoiceId = invoiceId) })
      masterDao.setSetting(AppSettingEntity(SETTING_INVOICE_SEQ, nextSeq.toString()))

      if (order.status == OrderStatus.APPROVED) {
        txDao.updateSalesOrder(order.copy(status = OrderStatus.INVOICED))
      }

      logAudit(
        actor,
        "POST_GST_INVOICE",
        "Invoice",
        invoiceId.toString(),
        "Order ${order.orderNumber}",
        "$invoiceNumber (${if (isIntraState) "CGST+SGST" else "IGST"}) Total=${DecimalMath.formatPaise(invoiceTotalPaise)}",
      )
      invoice.copy(id = invoiceId)
    }
  }

  suspend fun cancelInvoiceWithCreditNote(
    actorUserId: Long,
    invoiceId: Long,
    reason: String,
  ): InvoiceEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    return db.withTransaction {
      val invoice =
        txDao.getInvoiceById(invoiceId) ?: throw IllegalArgumentException("Invoice not found.")
      if (invoice.status == InvoiceStatus.CANCELLED_BY_CN) {
        throw IllegalStateException("Invoice is already cancelled by ${invoice.creditNoteRef}.")
      }
      val payments = txDao.getPaymentsForInvoice(invoiceId)
      if (payments.isNotEmpty()) {
        throw IllegalStateException("Cannot cancel an invoice that already has recorded payments.")
      }
      val creditNoteRef = "CN-${invoice.invoiceNumber}"
      val updated = invoice.copy(status = InvoiceStatus.CANCELLED_BY_CN, creditNoteRef = creditNoteRef)
      txDao.updateInvoice(updated)
      logAudit(
        actor,
        "CANCEL_INVOICE_CREDIT_NOTE",
        "Invoice",
        invoiceId.toString(),
        "POSTED",
        "CANCELLED_BY_CN ($creditNoteRef): $reason",
      )
      updated
    }
  }

  suspend fun dispatchOrder(
    actorUserId: Long,
    orderId: Long,
    lines: List<DispatchLineInput>,
    dispatchDate: Long = System.currentTimeMillis(),
    notes: String = "",
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): DispatchEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    require(lines.isNotEmpty()) { "Dispatch must include at least one item." }

    return db.withTransaction {
      txDao.getDispatchByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      val order =
        txDao.getSalesOrderById(orderId) ?: throw IllegalArgumentException("Sales order not found.")
      if (order.status !in listOf(OrderStatus.APPROVED, OrderStatus.INVOICED, OrderStatus.PARTIALLY_DISPATCHED)) {
        throw IllegalStateException("Order ${order.orderNumber} cannot be dispatched in status ${order.status.label}.")
      }
      val orderItems = txDao.getOrderItemsForOrder(orderId)
      val activeInvoice = txDao.getActiveInvoiceForOrder(orderId)

      val nextNum = txDao.countDispatches() + 1
      val dispatchNumber = "DSP-${nextNum.toString().padStart(4, '0')}"

      val dispatch =
        DispatchEntity(
          dispatchNumber = dispatchNumber,
          orderId = order.id,
          invoiceId = activeInvoice?.id,
          dispatchDate = dispatchDate,
          actorUserId = actor.id,
          notes = notes,
          idempotencyKey = idempotencyKey,
        )
      val dispatchId = txDao.insertDispatch(dispatch)

      val dispatchItems = mutableListOf<DispatchItemEntity>()
      for (line in lines) {
        val qty = DecimalMath.qty(line.quantity)
        require(qty > BigDecimal.ZERO) { "Dispatch quantity must be positive." }
        val orderItem =
          orderItems.firstOrNull { it.productId == line.productId }
            ?: throw IllegalArgumentException("Product ${line.productId} is not part of order ${order.orderNumber}.")
        val remainingToDispatch = orderItem.approvedQty.subtract(orderItem.dispatchedQty)
        if (qty > remainingToDispatch) {
          throw IllegalStateException(
            "Cannot dispatch ${DecimalMath.formatQty(qty)} packets; only ${DecimalMath.formatQty(remainingToDispatch)} remaining on order."
          )
        }
        val product = masterDao.getProductById(line.productId)!!
        val availableStock = getCurrentStockBalance(InventoryCategory.FINISHED_GOOD, product.id)
        if (qty > availableStock) {
          val shortage = qty.subtract(availableStock)
          throw IllegalStateException(
            "Insufficient finished-goods stock for ${product.name}: available ${DecimalMath.formatQty(availableStock)}, requested ${DecimalMath.formatQty(qty)}, shortage ${DecimalMath.formatQty(shortage)}."
          )
        }

        txDao.updateOrderItem(orderItem.copy(dispatchedQty = orderItem.dispatchedQty.add(qty)))
        dispatchItems +=
          DispatchItemEntity(dispatchId = dispatchId, productId = product.id, quantity = qty)

        val valueDelta = DecimalMath.multiplyQtyByRateToPaise(qty, DecimalMath.paiseToRupees(orderItem.unitPricePaise))
        txDao.insertInventoryMovement(
          InventoryMovementEntity(
            itemCategory = InventoryCategory.FINISHED_GOOD,
            itemId = product.id,
            itemName = product.name,
            deltaQty = qty.negate(),
            unit = product.unit,
            unitRate = DecimalMath.paiseToRupees(orderItem.unitPricePaise),
            valueDeltaPaise = -valueDelta,
            sourceDocType = DocumentType.DISPATCH,
            sourceDocId = dispatchId,
            sourceDocNumber = dispatchNumber,
            actorUserId = actor.id,
            actorName = actor.fullName,
            notes = "Dispatched against ${order.orderNumber}",
            createdAt = dispatchDate,
          )
        )
      }
      txDao.insertDispatchItems(dispatchItems)

      val refreshedItems = txDao.getOrderItemsForOrder(orderId)
      val allDispatched = refreshedItems.all { it.dispatchedQty >= it.approvedQty }
      val newStatus = if (allDispatched) OrderStatus.DISPATCHED else OrderStatus.PARTIALLY_DISPATCHED
      txDao.updateSalesOrder(order.copy(status = newStatus))

      logAudit(
        actor,
        "DISPATCH_ORDER",
        "Dispatch",
        dispatchId.toString(),
        order.status.name,
        "$dispatchNumber -> Order ${order.orderNumber} status $newStatus",
      )
      dispatch.copy(id = dispatchId)
    }
  }

  suspend fun recordPayment(
    actorUserId: Long,
    invoiceId: Long,
    amountPaise: Long,
    paymentMode: String,
    referenceNo: String,
    paymentDate: Long = System.currentTimeMillis(),
    idempotencyKey: String = UUID.randomUUID().toString(),
  ): PaymentEntity {
    val actor = requireActor(actorUserId, UserRole.OWNER, UserRole.FACTORY_ADMIN)
    require(amountPaise > 0L) { "Payment amount must be positive." }

    return db.withTransaction {
      txDao.getPaymentByIdempotencyKey(idempotencyKey)?.let { return@withTransaction it }
      val invoice =
        txDao.getInvoiceById(invoiceId) ?: throw IllegalArgumentException("Invoice not found.")
      if (invoice.status != InvoiceStatus.POSTED) {
        throw IllegalStateException("Cannot record payment against a cancelled invoice.")
      }
      val existingPaid = txDao.getPaymentsForInvoice(invoiceId).sumOf { it.amountPaise }
      val outstanding = invoice.totalAmountPaise - existingPaid
      if (amountPaise > outstanding) {
        throw IllegalStateException(
          "Payment ${DecimalMath.formatPaise(amountPaise)} exceeds invoice outstanding ${DecimalMath.formatPaise(outstanding)}."
        )
      }

      val nextNum = txDao.countPayments() + 1
      val paymentNumber = "PAY-${nextNum.toString().padStart(4, '0')}"
      val payment =
        PaymentEntity(
          paymentNumber = paymentNumber,
          invoiceId = invoice.id,
          customerId = invoice.customerId,
          amountPaise = amountPaise,
          paymentMode = paymentMode.ifBlank { "NEFT" },
          referenceNo = referenceNo.ifBlank { "REF-$nextNum" },
          paymentDate = paymentDate,
          actorUserId = actor.id,
          idempotencyKey = idempotencyKey,
        )
      val paymentId = txDao.insertPayment(payment)
      val newOutstanding = outstanding - amountPaise
      logAudit(
        actor,
        "RECORD_PAYMENT",
        "Payment",
        paymentId.toString(),
        "Outstanding=${DecimalMath.formatPaise(outstanding)}",
        "$paymentNumber (${DecimalMath.formatPaise(amountPaise)}) -> Outstanding=${DecimalMath.formatPaise(newOutstanding)}",
      )
      payment.copy(id = paymentId)
    }
  }

  private suspend fun logAudit(
    actor: UserEntity,
    action: String,
    entityType: String,
    entityId: String,
    beforeValue: String,
    afterValue: String,
  ) {
    txDao.insertAuditLog(
      AuditLogEntity(
        actorUserId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        action = action,
        entityType = entityType,
        entityId = entityId,
        beforeValue = beforeValue,
        afterValue = afterValue,
      )
    )
  }
}
