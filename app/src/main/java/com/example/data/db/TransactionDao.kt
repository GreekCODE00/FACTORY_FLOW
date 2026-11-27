package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.domain.model.InventoryCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
  // Purchases
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertPurchase(purchase: PurchaseEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)

  @Query("SELECT * FROM purchases WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getPurchaseByIdempotencyKey(key: String): PurchaseEntity?

  @Query("SELECT * FROM purchases ORDER BY purchaseDate DESC, id DESC")
  fun observePurchases(): Flow<List<PurchaseEntity>>

  @Query("SELECT * FROM purchase_items ORDER BY id ASC")
  fun observePurchaseItems(): Flow<List<PurchaseItemEntity>>

  @Query("SELECT COUNT(*) FROM purchases")
  suspend fun countPurchases(): Int

  // Production Runs & Material Issues
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertProductionRun(run: ProductionRunEntity): Long

  @Update
  suspend fun updateProductionRun(run: ProductionRunEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertMaterialIssues(issues: List<MaterialIssueEntity>)

  @Query("SELECT * FROM production_runs WHERE id = :id")
  suspend fun getProductionRunById(id: Long): ProductionRunEntity?

  @Query("SELECT * FROM production_runs WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getProductionRunByIdempotencyKey(key: String): ProductionRunEntity?

  @Query("SELECT * FROM production_runs ORDER BY startedAt DESC, id DESC")
  fun observeProductionRuns(): Flow<List<ProductionRunEntity>>

  @Query("SELECT * FROM material_issues WHERE productionRunId = :runId ORDER BY id ASC")
  suspend fun getMaterialIssuesForRun(runId: Long): List<MaterialIssueEntity>

  @Query("SELECT * FROM material_issues ORDER BY id ASC")
  fun observeAllMaterialIssues(): Flow<List<MaterialIssueEntity>>

  @Query("SELECT COUNT(*) FROM production_runs")
  suspend fun countProductionRuns(): Int

  // Sales Orders & Items
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertSalesOrder(order: SalesOrderEntity): Long

  @Update
  suspend fun updateSalesOrder(order: SalesOrderEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertOrderItems(items: List<OrderItemEntity>)

  @Update
  suspend fun updateOrderItem(item: OrderItemEntity)

  @Query("SELECT * FROM sales_orders WHERE id = :id")
  suspend fun getSalesOrderById(id: Long): SalesOrderEntity?

  @Query("SELECT * FROM sales_orders WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getSalesOrderByIdempotencyKey(key: String): SalesOrderEntity?

  @Query("SELECT * FROM sales_orders ORDER BY orderDate DESC, id DESC")
  fun observeSalesOrders(): Flow<List<SalesOrderEntity>>

  @Query("SELECT * FROM order_items WHERE orderId = :orderId ORDER BY id ASC")
  suspend fun getOrderItemsForOrder(orderId: Long): List<OrderItemEntity>

  @Query("SELECT * FROM order_items ORDER BY id ASC")
  fun observeAllOrderItems(): Flow<List<OrderItemEntity>>

  @Query("SELECT COUNT(*) FROM sales_orders")
  suspend fun countSalesOrders(): Int

  // Invoices & Items
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertInvoice(invoice: InvoiceEntity): Long

  @Update
  suspend fun updateInvoice(invoice: InvoiceEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertInvoiceItems(items: List<InvoiceItemEntity>)

  @Query("SELECT * FROM invoices WHERE id = :id")
  suspend fun getInvoiceById(id: Long): InvoiceEntity?

  @Query("SELECT * FROM invoices WHERE orderId = :orderId AND status = 'POSTED' LIMIT 1")
  suspend fun getActiveInvoiceForOrder(orderId: Long): InvoiceEntity?

  @Query("SELECT * FROM invoices WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getInvoiceByIdempotencyKey(key: String): InvoiceEntity?

  @Query("SELECT * FROM invoices ORDER BY invoiceDate DESC, id DESC")
  fun observeInvoices(): Flow<List<InvoiceEntity>>

  @Query("SELECT * FROM invoice_items WHERE invoiceId = :invoiceId ORDER BY id ASC")
  suspend fun getInvoiceItems(invoiceId: Long): List<InvoiceItemEntity>

  @Query("SELECT * FROM invoice_items ORDER BY id ASC")
  fun observeAllInvoiceItems(): Flow<List<InvoiceItemEntity>>

  @Query("SELECT COUNT(*) FROM invoices")
  suspend fun countInvoices(): Int

  // Dispatches
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertDispatch(dispatch: DispatchEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertDispatchItems(items: List<DispatchItemEntity>)

  @Query("SELECT * FROM dispatches WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getDispatchByIdempotencyKey(key: String): DispatchEntity?

  @Query("SELECT * FROM dispatches ORDER BY dispatchDate DESC, id DESC")
  fun observeDispatches(): Flow<List<DispatchEntity>>

  @Query("SELECT * FROM dispatch_items ORDER BY id ASC")
  fun observeAllDispatchItems(): Flow<List<DispatchItemEntity>>

  @Query("SELECT COUNT(*) FROM dispatches")
  suspend fun countDispatches(): Int

  // Payments & Expenses
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertPayment(payment: PaymentEntity): Long

  @Query("SELECT * FROM payments WHERE idempotencyKey = :key LIMIT 1")
  suspend fun getPaymentByIdempotencyKey(key: String): PaymentEntity?

  @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY paymentDate ASC")
  suspend fun getPaymentsForInvoice(invoiceId: Long): List<PaymentEntity>

  @Query("SELECT * FROM payments ORDER BY paymentDate DESC, id DESC")
  fun observePayments(): Flow<List<PaymentEntity>>

  @Query("SELECT COUNT(*) FROM payments")
  suspend fun countPayments(): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertExpense(expense: ExpenseEntity): Long

  @Query("SELECT * FROM expenses ORDER BY expenseDate DESC, id DESC")
  fun observeExpenses(): Flow<List<ExpenseEntity>>

  // Inventory Movements (Single Source of Truth for Stock Balances)
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertInventoryMovement(movement: InventoryMovementEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertInventoryMovements(movements: List<InventoryMovementEntity>)

  @Query("SELECT * FROM inventory_movements ORDER BY createdAt DESC, id DESC")
  fun observeInventoryMovements(): Flow<List<InventoryMovementEntity>>

  @Query(
    "SELECT * FROM inventory_movements WHERE itemCategory = :category AND itemId = :itemId ORDER BY createdAt ASC, id ASC"
  )
  suspend fun getMovementsForItem(
    category: InventoryCategory,
    itemId: Long,
  ): List<InventoryMovementEntity>

  @Query("SELECT * FROM inventory_movements ORDER BY createdAt ASC, id ASC")
  suspend fun getAllMovements(): List<InventoryMovementEntity>

  // Audit Logs
  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAuditLog(log: AuditLogEntity): Long

  @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC, id DESC")
  fun observeAuditLogs(): Flow<List<AuditLogEntity>>
}
