package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities =
    [
      RoleEntity::class,
      UserEntity::class,
      CustomerEntity::class,
      SupplierEntity::class,
      ProductEntity::class,
      ProductPackSizeEntity::class,
      RawMaterialEntity::class,
      PackagingMaterialEntity::class,
      BomEntity::class,
      BomItemEntity::class,
      AppSettingEntity::class,
      PurchaseEntity::class,
      PurchaseItemEntity::class,
      ProductionRunEntity::class,
      MaterialIssueEntity::class,
      SalesOrderEntity::class,
      OrderItemEntity::class,
      InvoiceEntity::class,
      InvoiceItemEntity::class,
      DispatchEntity::class,
      DispatchItemEntity::class,
      PaymentEntity::class,
      ExpenseEntity::class,
      InventoryMovementEntity::class,
      AuditLogEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun masterDao(): MasterDao

  abstract fun transactionDao(): TransactionDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "factoryflow_erp.db",
              )
              .build()
              .also { instance = it }
        }
    }

    fun createInMemory(context: Context): AppDatabase {
      return Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    }
  }
}
