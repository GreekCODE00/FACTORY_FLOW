package com.example.domain.model

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Exact decimal and integer-paise arithmetic utilities.
 * Prevents JavaScript/JVM floating-point precision loss in financial and stock computations.
 */
object DecimalMath {
  val MC: MathContext = MathContext(16, RoundingMode.HALF_UP)
  val ZERO: BigDecimal = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP)
  val HUNDRED: BigDecimal = BigDecimal("100")

  private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

  fun bd(value: String): BigDecimal = BigDecimal(value.trim())

  fun qty(value: BigDecimal): BigDecimal = value.setScale(3, RoundingMode.HALF_UP)

  fun rate(value: BigDecimal): BigDecimal = value.setScale(4, RoundingMode.HALF_UP)

  fun percent(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

  fun rupeesToPaise(rupees: BigDecimal): Long =
    rupees.multiply(HUNDRED, MC).setScale(0, RoundingMode.HALF_UP).longValueExact()

  fun paiseToRupees(paise: Long): BigDecimal =
    BigDecimal(paise).divide(HUNDRED, 2, RoundingMode.HALF_UP)

  fun multiplyQtyByRateToPaise(quantity: BigDecimal, rateInRupeesPerUnit: BigDecimal): Long {
    val totalRupees = quantity.multiply(rateInRupeesPerUnit, MC)
    return rupeesToPaise(totalRupees)
  }

  /**
   * Computes weighted-average rate in rupees/unit after a purchase.
   * Preserves up to 4 decimal places (e.g., 43.1250 for ₹43.125/kg).
   */
  fun weightedAverageRate(
    existingQty: BigDecimal,
    existingRate: BigDecimal,
    addedQty: BigDecimal,
    addedRate: BigDecimal,
  ): BigDecimal {
    val totalQty = existingQty.add(addedQty)
    require(totalQty > BigDecimal.ZERO) { "Total quantity must be positive for weighted average." }
    val existingValue = existingQty.multiply(existingRate, MC)
    val addedValue = addedQty.multiply(addedRate, MC)
    return existingValue.add(addedValue).divide(totalQty, 4, RoundingMode.HALF_UP)
  }

  fun percentageVariance(planned: BigDecimal, actual: BigDecimal): BigDecimal {
    if (planned.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    return actual
      .subtract(planned)
      .multiply(HUNDRED, MC)
      .divide(planned, 2, RoundingMode.HALF_UP)
  }

  fun formatPaise(paise: Long): String {
    val format = NumberFormat.getCurrencyInstance(indianLocale)
    return format.format(paiseToRupees(paise))
  }

  fun formatRate(rate: BigDecimal): String {
    val trimmed = rate.stripTrailingZeros()
    val scale = maxOf(2, trimmed.scale())
    return "₹${rate.setScale(minOf(4, scale), RoundingMode.HALF_UP).toPlainString()}"
  }

  fun formatQty(qty: BigDecimal): String {
    val stripped = qty.stripTrailingZeros()
    return if (stripped.scale() <= 0) stripped.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
    else stripped.toPlainString()
  }
}

/**
 * Explicit unit conversion rules across compatible measurement families.
 * Unrelated units (e.g. kg vs litre, kg vs piece) are strictly rejected.
 */
object UnitConverter {
  fun convert(
    quantity: BigDecimal,
    from: UnitType,
    to: UnitType,
    packetsPerCarton: Int? = null,
  ): BigDecimal {
    if (from == to) return DecimalMath.qty(quantity)
    require(from.family == to.family) {
      "Incompatible unit conversion: cannot convert ${from.symbol} (${from.family}) to ${to.symbol} (${to.family})."
    }
    return when (from to to) {
      UnitType.KG to UnitType.G -> DecimalMath.qty(quantity.multiply(BigDecimal("1000"), DecimalMath.MC))
      UnitType.G to UnitType.KG -> DecimalMath.qty(quantity.divide(BigDecimal("1000"), 3, RoundingMode.HALF_UP))
      UnitType.LITRE to UnitType.ML -> DecimalMath.qty(quantity.multiply(BigDecimal("1000"), DecimalMath.MC))
      UnitType.ML to UnitType.LITRE -> DecimalMath.qty(quantity.divide(BigDecimal("1000"), 3, RoundingMode.HALF_UP))
      UnitType.CARTON to UnitType.PACKET -> {
        val factor = packetsPerCarton ?: throw IllegalArgumentException("packetsPerCarton is required to convert carton to packet.")
        DecimalMath.qty(quantity.multiply(BigDecimal(factor), DecimalMath.MC))
      }
      UnitType.PACKET to UnitType.CARTON -> {
        val factor = packetsPerCarton ?: throw IllegalArgumentException("packetsPerCarton is required to convert packet to carton.")
        DecimalMath.qty(quantity.divide(BigDecimal(factor), 3, RoundingMode.HALF_UP))
      }
      else -> throw IllegalArgumentException("Unsupported conversion from ${from.symbol} to ${to.symbol}.")
    }
  }
}
