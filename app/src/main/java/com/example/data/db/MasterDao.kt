package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MasterDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRoles(roles: List<RoleEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertUser(user: UserEntity): Long

  @Query("SELECT * FROM users ORDER BY id ASC")
  fun observeUsers(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users ORDER BY id ASC")
  suspend fun getAllUsers(): List<UserEntity>

  @Query("SELECT * FROM users WHERE id = :id")
  suspend fun getUserById(id: Long): UserEntity?

  @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
  suspend fun getUserByUsername(username: String): UserEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomer(customer: CustomerEntity): Long

  @Update
  suspend fun updateCustomer(customer: CustomerEntity)

  @Query("SELECT * FROM customers ORDER BY name ASC")
  fun observeCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers WHERE id = :id")
  suspend fun getCustomerById(id: Long): CustomerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSupplier(supplier: SupplierEntity): Long

  @Update
  suspend fun updateSupplier(supplier: SupplierEntity)

  @Query("SELECT * FROM suppliers ORDER BY name ASC")
  fun observeSuppliers(): Flow<List<SupplierEntity>>

  @Query("SELECT * FROM suppliers WHERE id = :id")
  suspend fun getSupplierById(id: Long): SupplierEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProduct(product: ProductEntity): Long

  @Update
  suspend fun updateProduct(product: ProductEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPackSize(packSize: ProductPackSizeEntity): Long

  @Query("SELECT * FROM products ORDER BY name ASC")
  fun observeProducts(): Flow<List<ProductEntity>>

  @Query("SELECT * FROM products WHERE id = :id")
  suspend fun getProductById(id: Long): ProductEntity?

  @Query("SELECT * FROM products WHERE sku = :sku LIMIT 1")
  suspend fun getProductBySku(sku: String): ProductEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRawMaterial(material: RawMaterialEntity): Long

  @Update
  suspend fun updateRawMaterial(material: RawMaterialEntity)

  @Query("SELECT * FROM raw_materials ORDER BY name ASC")
  fun observeRawMaterials(): Flow<List<RawMaterialEntity>>

  @Query("SELECT * FROM raw_materials WHERE id = :id")
  suspend fun getRawMaterialById(id: Long): RawMaterialEntity?

  @Query("SELECT * FROM raw_materials WHERE code = :code LIMIT 1")
  suspend fun getRawMaterialByCode(code: String): RawMaterialEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPackagingMaterial(material: PackagingMaterialEntity): Long

  @Update
  suspend fun updatePackagingMaterial(material: PackagingMaterialEntity)

  @Query("SELECT * FROM packaging_materials ORDER BY name ASC")
  fun observePackagingMaterials(): Flow<List<PackagingMaterialEntity>>

  @Query("SELECT * FROM packaging_materials WHERE id = :id")
  suspend fun getPackagingMaterialById(id: Long): PackagingMaterialEntity?

  @Query("SELECT * FROM packaging_materials WHERE code = :code LIMIT 1")
  suspend fun getPackagingMaterialByCode(code: String): PackagingMaterialEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBom(bom: BomEntity): Long

  @Update
  suspend fun updateBom(bom: BomEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBomItems(items: List<BomItemEntity>)

  @Query("SELECT * FROM boms ORDER BY productId ASC, version DESC")
  fun observeBoms(): Flow<List<BomEntity>>

  @Query("SELECT * FROM bom_items ORDER BY id ASC")
  fun observeAllBomItems(): Flow<List<BomItemEntity>>

  @Query("SELECT * FROM boms WHERE id = :id")
  suspend fun getBomById(id: Long): BomEntity?

  @Query("SELECT * FROM boms WHERE productId = :productId AND isActive = 1 ORDER BY version DESC LIMIT 1")
  suspend fun getActiveBomForProduct(productId: Long): BomEntity?

  @Query("SELECT MAX(version) FROM boms WHERE productId = :productId")
  suspend fun getMaxBomVersion(productId: Long): Int?

  @Query("SELECT * FROM bom_items WHERE bomId = :bomId ORDER BY id ASC")
  suspend fun getBomItems(bomId: Long): List<BomItemEntity>

  @Query("UPDATE boms SET isActive = 0 WHERE productId = :productId")
  suspend fun deactivateBomsForProduct(productId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun setSetting(setting: AppSettingEntity)

  @Query("SELECT settingValue FROM app_settings WHERE settingKey = :key LIMIT 1")
  suspend fun getSetting(key: String): String?

  @Query("SELECT * FROM app_settings")
  fun observeSettings(): Flow<List<AppSettingEntity>>
}
