package com.example

import com.example.domain.model.DecimalMath
import com.example.domain.model.UnitConverter
import com.example.domain.model.UnitType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DecimalMathAndUnitTest {
  @Test
  fun `weighted average and exact paise calculations match benchmark math`() {
    // 100 kg @ 42 + 60 kg @ 45 -> 6900 / 160 = 43.1250
    val wAvg =
      DecimalMath.weightedAverageRate(
        existingQty = DecimalMath.bd("100"),
        existingRate = DecimalMath.bd("42.00"),
        addedQty = DecimalMath.bd("60"),
        addedRate = DecimalMath.bd("45.00"),
      )
    assertEquals(0, DecimalMath.bd("43.1250").compareTo(wAvg))

    // 40 kg * 43.125 = 1725.00 -> 172500 paise
    val flourCost = DecimalMath.multiplyQtyByRateToPaise(DecimalMath.bd("40"), wAvg)
    assertEquals(172_500L, flourCost)

    // Variances
    val yieldVar = DecimalMath.percentageVariance(DecimalMath.bd("200"), DecimalMath.bd("188"))
    assertEquals(0, DecimalMath.bd("-6.00").compareTo(yieldVar))

    val oilVar = DecimalMath.percentageVariance(DecimalMath.bd("10"), DecimalMath.bd("10.5"))
    assertEquals(0, DecimalMath.bd("5.00").compareTo(oilVar))
  }

  @Test
  fun `unit conversions work within families and reject cross-family`() {
    assertEquals(0, DecimalMath.bd("500").compareTo(UnitConverter.convert(DecimalMath.bd("0.5"), UnitType.KG, UnitType.G)))
    assertEquals(0, DecimalMath.bd("1.2").compareTo(UnitConverter.convert(DecimalMath.bd("1200"), UnitType.ML, UnitType.LITRE)))
    assertEquals(0, DecimalMath.bd("200").compareTo(UnitConverter.convert(DecimalMath.bd("10"), UnitType.CARTON, UnitType.PACKET, 20)))

    var rejected = false
    try {
      UnitConverter.convert(BigDecimal.ONE, UnitType.KG, UnitType.PIECE)
    } catch (_: IllegalArgumentException) {
      rejected = true
    }
    assertTrue(rejected)
  }
}
