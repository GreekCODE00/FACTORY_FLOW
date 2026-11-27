package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.OrderStatus
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CostBreakdownBar
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.DangerText
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.theme.SuccessText
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal

@Composable
fun OwnerDashboardScreen(
  state: ErpUiState,
  onResetToOpening: () -> Unit,
  onRunFullBenchmark: () -> Unit,
) {
  var confirmReset by remember { mutableStateOf(false) }
  var confirmRunBenchmark by remember { mutableStateOf(false) }

  val pendingApprovals = state.salesOrders.count { it.status == OrderStatus.SUBMITTED }
  val murukku = state.products.firstOrNull()
  val fgBalance =
    murukku?.let { state.stockBalances[InventoryCategory.FINISHED_GOOD to it.id] } ?: DecimalMath.ZERO

  val postedInvoices = state.invoices.filter { it.status == InvoiceStatus.POSTED }
  val totalBilledPaise = postedInvoices.sumOf { it.totalAmountPaise }
  val totalCollectedPaise = state.payments.sumOf { it.amountPaise }
  val totalReceivablesPaise = totalBilledPaise - totalCollectedPaise

  val latestRun = state.productionRuns.firstOrNull()
  val flaggedIssues = state.materialIssues.filter { it.isFlagged }
  val flaggedRuns = state.productionRuns.filter { it.yieldFlagged }
  val totalAlerts = flaggedIssues.size + flaggedRuns.size

  val canControlDemo = state.currentUser?.role in listOf(UserRole.OWNER, UserRole.FACTORY_ADMIN)

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    SectionHeader(
      title = "Executive Operations Overview",
      subtitle = "Live ledger-backed metrics • ${state.settings["factory_name"] ?: "Tamil Nadu Factory"}",
    )

    // KPI Grid (2 columns responsive)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      KpiMetricCard(
        title = "Orders / Pending",
        value = "${state.salesOrders.size} / $pendingApprovals",
        subtitle = "$pendingApprovals awaiting approval",
        tone = if (pendingApprovals > 0) AlertTone.WARNING else AlertTone.SUCCESS,
        modifier = Modifier.weight(1f),
      )
      KpiMetricCard(
        title = "Finished Stock",
        value = "${DecimalMath.formatQty(fgBalance)} pkts",
        subtitle = murukku?.name ?: "Murukku 200 g",
        tone = if (fgBalance < BigDecimal("100")) AlertTone.WARNING else AlertTone.SUCCESS,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      KpiMetricCard(
        title = "Receivables Due",
        value = DecimalMath.formatPaise(totalReceivablesPaise),
        subtitle = "Collected: ${DecimalMath.formatPaise(totalCollectedPaise)}",
        tone = if (totalReceivablesPaise > 0) AlertTone.INFO else AlertTone.SUCCESS,
        modifier = Modifier.weight(1f),
      )
      KpiMetricCard(
        title = "Cost / Packet",
        value = latestRun?.let { "₹${it.costPerGoodPacket.toPlainString()}" } ?: "—",
        subtitle =
          if (latestRun != null && murukku != null) {
            val sp = DecimalMath.paiseToRupees(murukku.sellingPricePaise)
            val margin = sp.subtract(latestRun.costPerGoodPacket)
            "Margin: ₹${margin.toPlainString()} / pkt"
          } else "No runs posted yet",
        tone = AlertTone.INFO,
        modifier = Modifier.weight(1f),
      )
    }

    // Production Variance Alerts
    ErpCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Default.Warning,
            contentDescription = "Variance Alerts",
            tint = if (totalAlerts > 0) DangerText else SuccessText,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Production & Variance Alerts", style = MaterialTheme.typography.titleMedium)
        }
        StatusBadge(
          text = if (totalAlerts > 0) "$totalAlerts Flagged" else "Within Tolerance",
          tone = if (totalAlerts > 0) AlertTone.DANGER else AlertTone.SUCCESS,
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      if (totalAlerts == 0) {
        Text(
          "No active yield or material consumption deviations above BOM tolerance.",
          style = MaterialTheme.typography.bodyMedium,
          color = Slate500,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          flaggedRuns.forEach { r ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                "${r.runNumber} Yield Variance (${DecimalMath.formatQty(r.actualGoodPackets)} / ${DecimalMath.formatQty(r.expectedYieldPackets)} pkts)",
                style = MaterialTheme.typography.bodySmall,
                color = Slate900,
                modifier = Modifier.weight(1f),
              )
              StatusBadge(text = "${r.yieldVariancePercent.toPlainString()}%", tone = AlertTone.DANGER)
            }
          }
          flaggedIssues.forEach { mi ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                "${mi.itemName} Consumption (${DecimalMath.formatQty(mi.actualIssuedQty)} vs ${DecimalMath.formatQty(mi.plannedQty)} ${mi.unit.symbol})",
                style = MaterialTheme.typography.bodySmall,
                color = Slate900,
                modifier = Modifier.weight(1f),
              )
              StatusBadge(text = "+${mi.variancePercent.toPlainString()}%", tone = AlertTone.WARNING)
            }
          }
        }
      }
    }

    // Production Cost Breakdown Chart
    if (latestRun != null) {
      ErpCard {
        Text("Latest Run Cost Composition (${latestRun.runNumber})", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          "Total Run Cost: ${DecimalMath.formatPaise(latestRun.totalCostPaise)} for ${DecimalMath.formatQty(latestRun.actualGoodPackets)} good packets",
          style = MaterialTheme.typography.bodySmall,
          color = Slate500,
        )
        Spacer(modifier = Modifier.height(12.dp))
        CostBreakdownBar(
          materialCost = latestRun.materialCostPaise.toFloat(),
          labourCost = latestRun.labourCostPaise.toFloat(),
          gasPowerCost = latestRun.gasPowerCostPaise.toFloat(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Materials & Pkg: ${DecimalMath.formatPaise(latestRun.materialCostPaise)}", style = MonoNumberStyle)
          Text("Overheads: ${DecimalMath.formatPaise(latestRun.labourCostPaise + latestRun.gasPowerCostPaise)}", style = MonoNumberStyle)
        }
      }
    }

    // Raw Material & Packaging Summary
    ErpCard {
      Text("Raw Material & Packaging Balances", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(10.dp))
      state.rawMaterials.forEach { rm ->
        val qty = state.stockBalances[InventoryCategory.RAW_MATERIAL to rm.id] ?: DecimalMath.ZERO
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(rm.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("W.Avg: ${DecimalMath.formatRate(rm.weightedAvgRatePerUnit)}/${rm.unit.symbol}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          }
          Text(
            "${DecimalMath.formatQty(qty)} ${rm.unit.symbol}",
            style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold),
          )
        }
        HorizontalDivider(color = Slate200)
      }
      state.packagingMaterials.forEach { pm ->
        val qty = state.stockBalances[InventoryCategory.PACKAGING to pm.id] ?: DecimalMath.ZERO
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(pm.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("Rate: ${DecimalMath.formatRate(pm.weightedAvgRatePerUnit)}/${pm.unit.symbol}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          }
          Text(
            "${DecimalMath.formatQty(qty)} ${pm.unit.symbol}",
            style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold),
          )
        }
        HorizontalDivider(color = Slate200)
      }
    }

    // Benchmark Demo Controls (Owner / Admin only)
    if (canControlDemo) {
      ErpCard {
        Text("Benchmark Evaluation Controls", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          "Reset to Step 0 Opening Inventory for a live 8-minute walkthrough, or replay all 9 benchmark steps automatically.",
          style = MaterialTheme.typography.bodySmall,
          color = Slate500,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { confirmReset = true },
            modifier = Modifier.weight(1f).height(48.dp).testTag("reset_opening_button"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset Opening")
          }
          Button(
            onClick = { confirmRunBenchmark = true },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            modifier = Modifier.weight(1f).height(48.dp).testTag("run_benchmark_button"),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Run Benchmark")
          }
        }
      }
    }
  }

  if (confirmReset) {
    ConfirmActionDialog(
      title = "Reset to Clean Opening State?",
      message = "This will clear all transactions and restore the exact benchmark opening inventory (Flour 100kg, Oil 30L, Spice 5kg, Pouches 500, Cartons 30, Murukku 50 pkts).",
      confirmLabel = "Reset Database",
      isDestructive = true,
      onConfirm = {
        confirmReset = false
        onResetToOpening()
      },
      onDismiss = { confirmReset = false },
    )
  }

  if (confirmRunBenchmark) {
    ConfirmActionDialog(
      title = "Replay 9-Step Benchmark?",
      message = "This resets to opening balances and executes Steps 1–9 sequentially using the seeded role actors.",
      confirmLabel = "Execute Benchmark",
      onConfirm = {
        confirmRunBenchmark = false
        onRunFullBenchmark()
      },
      onDismiss = { confirmRunBenchmark = false },
    )
  }
}
