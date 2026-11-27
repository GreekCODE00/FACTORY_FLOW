package com.example.data.db

import androidx.room.TypeConverter
import com.example.domain.model.DocumentType
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionStatus
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import java.math.BigDecimal

class Converters {
  @TypeConverter
  fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

  @TypeConverter
  fun toBigDecimal(value: String?): BigDecimal? = value?.let { BigDecimal(it) }

  @TypeConverter
  fun fromUserRole(value: UserRole?): String? = value?.name

  @TypeConverter
  fun toUserRole(value: String?): UserRole? = value?.let { UserRole.valueOf(it) }

  @TypeConverter
  fun fromUnitType(value: UnitType?): String? = value?.name

  @TypeConverter
  fun toUnitType(value: String?): UnitType? = value?.let { UnitType.valueOf(it) }

  @TypeConverter
  fun fromInventoryCategory(value: InventoryCategory?): String? = value?.name

  @TypeConverter
  fun toInventoryCategory(value: String?): InventoryCategory? =
    value?.let { InventoryCategory.valueOf(it) }

  @TypeConverter
  fun fromOrderStatus(value: OrderStatus?): String? = value?.name

  @TypeConverter
  fun toOrderStatus(value: String?): OrderStatus? = value?.let { OrderStatus.valueOf(it) }

  @TypeConverter
  fun fromProductionStatus(value: ProductionStatus?): String? = value?.name

  @TypeConverter
  fun toProductionStatus(value: String?): ProductionStatus? =
    value?.let { ProductionStatus.valueOf(it) }

  @TypeConverter
  fun fromInvoiceStatus(value: InvoiceStatus?): String? = value?.name

  @TypeConverter
  fun toInvoiceStatus(value: String?): InvoiceStatus? = value?.let { InvoiceStatus.valueOf(it) }

  @TypeConverter
  fun fromDocumentType(value: DocumentType?): String? = value?.name

  @TypeConverter
  fun toDocumentType(value: String?): DocumentType? = value?.let { DocumentType.valueOf(it) }
}
