package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerText
import com.example.ui.theme.InfoBg
import com.example.ui.theme.InfoText
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.theme.SuccessBg
import com.example.ui.theme.SuccessText
import com.example.ui.theme.WarningBg
import com.example.ui.theme.WarningText

enum class AlertTone {
  NEUTRAL,
  SUCCESS,
  WARNING,
  DANGER,
  INFO,
}

@Composable
fun ErpCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = CardWhite),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, Slate200),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun StatusBadge(
  text: String,
  tone: AlertTone = AlertTone.NEUTRAL,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) =
    when (tone) {
      AlertTone.SUCCESS -> SuccessBg to SuccessText
      AlertTone.WARNING -> WarningBg to WarningText
      AlertTone.DANGER -> DangerBg to DangerText
      AlertTone.INFO -> InfoBg to InfoText
      AlertTone.NEUTRAL -> Slate100 to Slate500
    }
  Surface(
    modifier = modifier,
    color = bg,
    shape = RoundedCornerShape(4.dp),
  ) {
    Text(
      text = text,
      color = fg,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun KpiMetricCard(
  title: String,
  value: String,
  subtitle: String,
  tone: AlertTone = AlertTone.NEUTRAL,
  modifier: Modifier = Modifier,
) {
  ErpCard(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Slate500,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (tone != AlertTone.NEUTRAL) {
        val dotColor =
          when (tone) {
            AlertTone.SUCCESS -> SuccessText
            AlertTone.WARNING -> WarningText
            AlertTone.DANGER -> DangerText
            AlertTone.INFO -> InfoText
            AlertTone.NEUTRAL -> Slate500
          }
        Box(
          modifier =
            Modifier.size(8.dp).background(dotColor, RoundedCornerShape(4.dp))
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = value,
      style = MonoNumberStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Slate900),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = Slate500,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
  action: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.titleLarge, color = Slate900)
      if (!subtitle.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Slate500)
      }
    }
    if (action != null) {
      Spacer(modifier = Modifier.width(8.dp))
      action()
    }
  }
}

@Composable
fun CompactDataTable(
  headers: List<String>,
  rows: List<List<String>>,
  columnWidths: List<Dp>? = null,
  emptyMessage: String = "No records found for selected filters.",
) {
  if (rows.isEmpty()) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, Slate200, RoundedCornerShape(6.dp))
          .background(Slate100.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
          .padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(text = emptyMessage, style = MaterialTheme.typography.bodyMedium, color = Slate500)
    }
    return
  }

  val scrollState = rememberScrollState()
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, Slate200, RoundedCornerShape(6.dp))
        .horizontalScroll(scrollState)
  ) {
    // Header
    Row(
      modifier = Modifier.background(Slate900).padding(vertical = 10.dp, horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      headers.forEachIndexed { idx, header ->
        val w = columnWidths?.getOrNull(idx) ?: 116.dp
        Text(
          text = header,
          style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.width(w).padding(horizontal = 6.dp),
        )
      }
    }

    rows.forEachIndexed { rIdx, row ->
      val bg = if (rIdx % 2 == 0) CardWhite else Slate100.copy(alpha = 0.55f)
      Row(
        modifier = Modifier.background(bg).padding(vertical = 9.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        row.forEachIndexed { idx, cell ->
          val w = columnWidths?.getOrNull(idx) ?: 116.dp
          val isNumeric = cell.startsWith("₹") || cell.endsWith("%") || cell.startsWith("+") || cell.startsWith("-")
          Text(
            text = cell,
            style =
              if (isNumeric) MonoNumberStyle.copy(fontSize = 12.sp, color = Slate900)
              else MaterialTheme.typography.bodySmall.copy(color = Slate900),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(w).padding(horizontal = 6.dp),
          )
        }
      }
      if (rIdx < rows.lastIndex) {
        HorizontalDivider(thickness = 1.dp, color = Slate200)
      }
    }
  }
}

@Composable
fun CostBreakdownBar(
  materialCost: Float,
  labourCost: Float,
  gasPowerCost: Float,
  modifier: Modifier = Modifier,
) {
  val total = (materialCost + labourCost + gasPowerCost).coerceAtLeast(1f)
  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
      val w = size.width
      val h = size.height
      val matW = (materialCost / total) * w
      val labW = (labourCost / total) * w
      val gasW = (gasPowerCost / total) * w

      drawRect(color = BrandIndigo, topLeft = Offset.Zero, size = Size(matW, h))
      drawRect(color = BrandAmber, topLeft = Offset(matW, 0f), size = Size(labW, h))
      drawRect(color = SuccessText, topLeft = Offset(matW + labW, 0f), size = Size(gasW, h))
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      LegendDot("Materials", BrandIndigo)
      LegendDot("Labour", BrandAmber)
      LegendDot("Gas & Power", SuccessText)
    }
  }
}

@Composable
private fun LegendDot(label: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
    Spacer(modifier = Modifier.width(6.dp))
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = Slate500)
  }
}

@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
    text = { Text(text = message, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (isDestructive) DangerText else BrandIndigo
          ),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
