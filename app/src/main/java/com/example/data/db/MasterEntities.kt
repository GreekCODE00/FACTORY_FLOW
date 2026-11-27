package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.InventoryCategory
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import java.math.BigDecimal

@Entity(tableName = "roles")
data class RoleEntity(
  @PrimaryKey val roleCode: String,
  val displayName: String,
  val permissionsSummary: String,
)

@Entity(
  tableName = "users",
  indices = [Index(value = ["username"], unique = true)],
)
data class UserEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val username: String,
  val fullName: String,
  val role: UserRole,
  val email: String,
  val passwordPlainForDemo: String,
  val isActive: Boolean = true,
)

@Entity(
  tableName = "customers",
  indices = [Index(value = ["name"])],
)
data class CustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val state: String,
  val gstin: String,
  val phone: String,
  val address: String,
  val creditLimitPaise: Long = 5000000L,
  val isActive: Boolean = true,
)

@Entity(
  tableName = "suppliers",
  indices = [Index(value = ["name"])],
)
data class SupplierEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val state: String,
  val gstin: String,
  val phone: String,
  val address: String,
  val isActive: Boolean = true,
)

@Entity(
  tableName = "products",
  indices = [Index(value = ["sku"], unique = true)],
)
data class ProductEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val sku: String,
  val name: String,
  val hsnCode: String,
  val unit: UnitType = UnitType.PACKET,
  val sellingPricePaise: Long,
  val gstRatePercent: BigDecimal,
  val packSizeGrams: Int,
  val packetsPerCarton: Int,
  val isActive: Boolean = true,
)

@Entity(
  tableName = "product_pack_sizes",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["productId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["productId"])],
)
data class ProductPackSizeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val productId: Long,
  val label: String,
  val gramsPerPack: Int,
  val packetsPerCarton: Int,
)

@Entity(
  tableName = "raw_materials",
  indices = [Index(value = ["code"], unique = true)],
)
data class RawMaterialEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val code: String,
  val name: String,
  val unit: UnitType,
  val weightedAvgRatePerUnit: BigDecimal,
  val reorderLevel: BigDecimal,
)

@Entity(
  tableName = "packaging_materials",
  indices = [Index(value = ["code"], unique = true)],
)
data class PackagingMaterialEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val code: String,
  val name: String,
  val unit: UnitType,
  val weightedAvgRatePerUnit: BigDecimal,
  val reorderLevel: BigDecimal,
)

@Entity(
  tableName = "boms",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["productId"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices = [Index(value = ["productId", "version"], unique = true)],
)
data class BomEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val productId: Long,
  val version: Int,
  val expectedYieldPackets: BigDecimal,
  val tolerancePercent: BigDecimal,
  val isActive: Boolean = true,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "bom_items",
  foreignKeys =
    [
      ForeignKey(
        entity = BomEntity::class,
        parentColumns = ["id"],
        childColumns = ["bomId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["bomId"])],
)
data class BomItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val bomId: Long,
  val itemCategory: InventoryCategory,
  val itemId: Long,
  val itemName: String,
  val standardQty: BigDecimal,
  val unit: UnitType,
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
  @PrimaryKey val settingKey: String,
  val settingValue: String,
)
