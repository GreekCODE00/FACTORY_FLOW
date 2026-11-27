package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.DocumentType
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionStatus
import com.example.domain.model.UnitType
import java.math.BigDecimal

@Entity(
  tableName = "purchases",
  foreignKeys =
    [
      ForeignKey(
        entity = SupplierEntity::class,
        parentColumns = ["id"],
        childColumns = ["supplierId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["actorUserId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["purchaseNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["supplierId"]),
      Index(value = ["actorUserId"]),
    ],
)
data class PurchaseEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val purchaseNumber: String,
  val supplierId: Long,
  val invoiceRef: String,
  val purchaseDate: Long,
  val totalAmountPaise: Long,
  val actorUserId: Long,
  val idempotencyKey: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "purchase_items",
  foreignKeys =
    [
      ForeignKey(
        entity = PurchaseEntity::class,
        parentColumns = ["id"],
        childColumns = ["purchaseId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["purchaseId"])],
)
data class PurchaseItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val purchaseId: Long,
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val itemName: String,
  val quantity: BigDecimal,
  val unit: UnitType,
  val unitRate: BigDecimal,
  val lineTotalPaise: Long,
)

@Entity(
  tableName = "production_runs",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["productId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = BomEntity::class,
        parentColumns = ["id"],
        childColumns = ["bomId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["actorUserId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["runNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["productId"]),
      Index(value = ["bomId"]),
      Index(value = ["actorUserId"]),
    ],
)
data class ProductionRunEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val runNumber: String,
  val productId: Long,
  val bomId: Long,
  val bomVersion: Int,
  val batchSize: BigDecimal,
  val expectedYieldPackets: BigDecimal,
  val actualGoodPackets: BigDecimal = BigDecimal.ZERO,
  val damagedPouches: BigDecimal = BigDecimal.ZERO,
  val cartonsUsed: BigDecimal = BigDecimal.ZERO,
  val labourCostPaise: Long = 0L,
  val gasPowerCostPaise: Long = 0L,
  val materialCostPaise: Long = 0L,
  val totalCostPaise: Long = 0L,
  val costPerGoodPacket: BigDecimal = BigDecimal.ZERO,
  val yieldVariancePercent: BigDecimal = BigDecimal.ZERO,
  val yieldFlagged: Boolean = false,
  val status: ProductionStatus = ProductionStatus.IN_PROGRESS,
  val actorUserId: Long,
  val idempotencyKey: String,
  val startedAt: Long = System.currentTimeMillis(),
  val completedAt: Long? = null,
)

@Entity(
  tableName = "material_issues",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductionRunEntity::class,
        parentColumns = ["id"],
        childColumns = ["productionRunId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["productionRunId"])],
)
data class MaterialIssueEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val productionRunId: Long,
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val itemName: String,
  val plannedQty: BigDecimal,
  val actualIssuedQty: BigDecimal,
  val unit: UnitType,
  val unitValuationRate: BigDecimal,
  val lineCostPaise: Long,
  val variancePercent: BigDecimal,
  val isFlagged: Boolean,
  val actorUserId: Long,
  val issuedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "sales_orders",
  foreignKeys =
    [
      ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["salesmanUserId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["orderNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["customerId"]),
      Index(value = ["salesmanUserId"]),
    ],
)
data class SalesOrderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val orderNumber: String,
  val customerId: Long,
  val salesmanUserId: Long,
  val status: OrderStatus = OrderStatus.SUBMITTED,
  val orderDate: Long = System.currentTimeMillis(),
  val approvedByUserId: Long? = null,
  val approvedAt: Long? = null,
  val notes: String = "",
  val idempotencyKey: String,
)

@Entity(
  tableName = "order_items",
  foreignKeys =
    [
      ForeignKey(
        entity = SalesOrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["orderId"],
        onDelete = ForeignKey.CASCADE,
      ),
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["productId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices = [Index(value = ["orderId"]), Index(value = ["productId"])],
)
data class OrderItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val orderId: Long,
  val productId: Long,
  val requestedQty: BigDecimal,
  val approvedQty: BigDecimal,
  val dispatchedQty: BigDecimal = BigDecimal.ZERO,
  val unitPricePaise: Long,
)

@Entity(
  tableName = "invoices",
  foreignKeys =
    [
      ForeignKey(
        entity = SalesOrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["orderId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["invoiceNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["orderId"]),
      Index(value = ["customerId"]),
    ],
)
data class InvoiceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val invoiceNumber: String,
  val financialYear: String,
  val orderId: Long,
  val customerId: Long,
  val supplierGstin: String,
  val supplierState: String,
  val customerGstin: String,
  val placeOfSupplyState: String,
  val invoiceDate: Long,
  val taxableAmountPaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val totalAmountPaise: Long,
  val status: InvoiceStatus = InvoiceStatus.POSTED,
  val creditNoteRef: String? = null,
  val actorUserId: Long,
  val idempotencyKey: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "invoice_items",
  foreignKeys =
    [
      ForeignKey(
        entity = InvoiceEntity::class,
        parentColumns = ["id"],
        childColumns = ["invoiceId"],
        onDelete = ForeignKey.CASCADE,
      ),
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["productId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices = [Index(value = ["invoiceId"]), Index(value = ["productId"])],
)
data class InvoiceItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val invoiceId: Long,
  val productId: Long,
  val productName: String,
  val hsnCode: String,
  val quantity: BigDecimal,
  val unitPricePaise: Long,
  val taxableAmountPaise: Long,
  val gstRatePercent: BigDecimal,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val lineTotalPaise: Long,
)

@Entity(
  tableName = "dispatches",
  foreignKeys =
    [
      ForeignKey(
        entity = SalesOrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["orderId"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["dispatchNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["orderId"]),
    ],
)
data class DispatchEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val dispatchNumber: String,
  val orderId: Long,
  val invoiceId: Long?,
  val dispatchDate: Long,
  val actorUserId: Long,
  val notes: String = "",
  val idempotencyKey: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "dispatch_items",
  foreignKeys =
    [
      ForeignKey(
        entity = DispatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["dispatchId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["dispatchId"])],
)
data class DispatchItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val dispatchId: Long,
  val productId: Long,
  val quantity: BigDecimal,
)

@Entity(
  tableName = "payments",
  foreignKeys =
    [
      ForeignKey(
        entity = InvoiceEntity::class,
        parentColumns = ["id"],
        childColumns = ["invoiceId"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["paymentNumber"], unique = true),
      Index(value = ["idempotencyKey"], unique = true),
      Index(value = ["invoiceId"]),
      Index(value = ["customerId"]),
    ],
)
data class PaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val paymentNumber: String,
  val invoiceId: Long,
  val customerId: Long,
  val amountPaise: Long,
  val paymentMode: String,
  val referenceNo: String,
  val paymentDate: Long,
  val actorUserId: Long,
  val idempotencyKey: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "expenses",
  indices = [Index(value = ["productionRunId"])],
)
data class ExpenseEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val productionRunId: Long? = null,
  val category: String,
  val description: String,
  val amountPaise: Long,
  val expenseDate: Long,
  val actorUserId: Long,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "inventory_movements",
  indices =
    [
      Index(value = ["itemCategory", "itemId"]),
      Index(value = ["sourceDocType", "sourceDocId"]),
      Index(value = ["createdAt"]),
    ],
)
data class InventoryMovementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val itemName: String,
  val deltaQty: BigDecimal,
  val unit: UnitType,
  val unitRate: BigDecimal,
  val valueDeltaPaise: Long,
  val sourceDocType: DocumentType,
  val sourceDocId: Long,
  val sourceDocNumber: String,
  val actorUserId: Long,
  val actorName: String,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "audit_logs",
  indices = [Index(value = ["createdAt"]), Index(value = ["entityType", "entityId"])],
)
data class AuditLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val actorUserId: Long,
  val actorName: String,
  val actorRole: String,
  val action: String,
  val entityType: String,
  val entityId: String,
  val beforeValue: String,
  val afterValue: String,
  val createdAt: Long = System.currentTimeMillis(),
)
