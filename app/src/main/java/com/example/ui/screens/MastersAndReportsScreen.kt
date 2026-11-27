package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.CustomerEntity
import com.example.data.db.PackagingMaterialEntity
import com.example.data.db.ProductEntity
import com.example.data.db.RawMaterialEntity
import com.example.data.db.SupplierEntity
import com.example.data.repository.ReportTable
import com.example.domain.model.DecimalMath
import com.example.domain.model.ReportType
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.CompactDataTable
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MastersScreen(
  state: ErpUiState,
  onSaveCustomer: (CustomerEntity) -> Unit,
  onSaveSupplier: (SupplierEntity) -> Unit,
  onSaveProduct: (ProductEntity) -> Unit,
  onSaveRawMaterial: (RawMaterialEntity) -> Unit,
  onSavePackaging: (PackagingMaterialEntity) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Customers", "Suppliers", "Products", "Raw Mat.", "Packaging")
  var showAddDialog by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxWidth()) {
    ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
      tabs.forEachIndexed { idx, title ->
        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SectionHeader(
        title = "${tabs[selectedTab]} Master",
        subtitle = "Normalized master directory with GSTIN, pack sizes & reorder levels",
        action = {
          Button(
            onClick = { showAddDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            modifier = Modifier.height(48.dp),
          ) { Text("+ Add") }
        },
      )

      when (selectedTab) {
        0 -> state.customers.forEach { c ->
          ErpCard {
            Text(c.name, style = MaterialTheme.typography.titleSmall)
            Text("${c.state} • GSTIN: ${c.gstin}", style = MonoNumberStyle.copy(color = Slate500))
            Text("${c.phone} • ${c.address}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          }
        }
        1 -> state.suppliers.forEach { s ->
          ErpCard {
            Text(s.name, style = MaterialTheme.typography.titleSmall)
            Text("${s.state} • GSTIN: ${s.gstin}", style = MonoNumberStyle.copy(color = Slate500))
            Text("${s.phone} • ${s.address}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          }
        }
        2 -> state.products.forEach { p ->
          ErpCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("${p.sku} • ${p.name}", style = MaterialTheme.typography.titleSmall)
                Text("HSN: ${p.hsnCode} • ${p.packSizeGrams}g • ${p.packetsPerCarton} pkts/carton • GST ${p.gstRatePercent}%", style = MaterialTheme.typography.bodySmall, color = Slate500)
              }
              Text(DecimalMath.formatPaise(p.sellingPricePaise), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
            }
          }
        }
        3 -> state.rawMaterials.forEach { rm ->
          ErpCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("${rm.code} • ${rm.name}", style = MaterialTheme.typography.titleSmall)
                Text("Unit: ${rm.unit.symbol} • Reorder <= ${DecimalMath.formatQty(rm.reorderLevel)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
              }
              Text(DecimalMath.formatRate(rm.weightedAvgRatePerUnit), style = MonoNumberStyle)
            }
          }
        }
        4 -> state.packagingMaterials.forEach { pm ->
          ErpCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("${pm.code} • ${pm.name}", style = MaterialTheme.typography.titleSmall)
                Text("Unit: ${pm.unit.symbol} • Reorder <= ${DecimalMath.formatQty(pm.reorderLevel)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
              }
              Text(DecimalMath.formatRate(pm.weightedAvgRatePerUnit), style = MonoNumberStyle)
            }
          }
        }
      }
    }
  }

  if (showAddDialog) {
    MasterAddDialog(
      tabIndex = selectedTab,
      onDismiss = { showAddDialog = false },
      onSaveCustomer = { showAddDialog = false; onSaveCustomer(it) },
      onSaveSupplier = { showAddDialog = false; onSaveSupplier(it) },
      onSaveProduct = { showAddDialog = false; onSaveProduct(it) },
      onSaveRawMaterial = { showAddDialog = false; onSaveRawMaterial(it) },
      onSavePackaging = { showAddDialog = false; onSavePackaging(it) },
    )
  }
}

@Composable
private fun MasterAddDialog(
  tabIndex: Int,
  onDismiss: () -> Unit,
  onSaveCustomer: (CustomerEntity) -> Unit,
  onSaveSupplier: (SupplierEntity) -> Unit,
  onSaveProduct: (ProductEntity) -> Unit,
  onSaveRawMaterial: (RawMaterialEntity) -> Unit,
  onSavePackaging: (PackagingMaterialEntity) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var codeOrState by remember { mutableStateOf(if (tabIndex <= 1) "Tamil Nadu" else "SKU-NEW") }
  var gstinOrPrice by remember { mutableStateOf(if (tabIndex <= 1) "33AABCC1234D1Z5" else "60.00") }
  var extra by remember { mutableStateOf("21069099") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Master Record") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
        OutlinedTextField(
          value = codeOrState,
          onValueChange = { codeOrState = it },
          label = { Text(if (tabIndex <= 1) "State (e.g. Tamil Nadu / Karnataka)" else "SKU / Code") },
        )
        OutlinedTextField(
          value = gstinOrPrice,
          onValueChange = { gstinOrPrice = it },
          label = { Text(if (tabIndex <= 1) "15-char GSTIN" else "Rate / Selling Price (₹)") },
        )
        if (tabIndex == 2) {
          OutlinedTextField(
            value = extra,
            onValueChange = { extra = it },
            label = { Text("HSN Code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when (tabIndex) {
            0 -> onSaveCustomer(CustomerEntity(name = name, state = codeOrState, gstin = gstinOrPrice, phone = "+91 90000 00000", address = codeOrState))
            1 -> onSaveSupplier(SupplierEntity(name = name, state = codeOrState, gstin = gstinOrPrice, phone = "+91 90000 00000", address = codeOrState))
            2 -> onSaveProduct(
              ProductEntity(
                sku = codeOrState,
                name = name,
                hsnCode = extra,
                sellingPricePaise = gstinOrPrice.toBigDecimalOrNull()?.let { DecimalMath.rupeesToPaise(it) } ?: 5000L,
                gstRatePercent = DecimalMath.bd("5.00"),
                packSizeGrams = 200,
                packetsPerCarton = 20,
              )
            )
            3 -> onSaveRawMaterial(
              RawMaterialEntity(
                code = codeOrState,
                name = name,
                unit = UnitType.KG,
                weightedAvgRatePerUnit = gstinOrPrice.toBigDecimalOrNull() ?: BigDecimal("50.0000"),
                reorderLevel = DecimalMath.bd("10.000"),
              )
            )
            4 -> onSavePackaging(
              PackagingMaterialEntity(
                code = codeOrState,
                name = name,
                unit = UnitType.PIECE,
                weightedAvgRatePerUnit = gstinOrPrice.toBigDecimalOrNull() ?: BigDecimal("3.0000"),
                reorderLevel = DecimalMath.bd("50.000"),
              )
            )
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Save") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsAndAuditScreen(
  state: ErpUiState,
  buildReport: (ReportType, Long, Long) -> ReportTable,
  onExportReport: (ReportTable, Boolean, String) -> Unit,
) {
  var mainTab by remember { mutableIntStateOf(0) }
  var selectedReport by remember { mutableStateOf(ReportType.SALES_REGISTER) }
  var rangeDays by remember { mutableIntStateOf(30) } // 7, 30, or 3650 (All)

  val now = System.currentTimeMillis()
  val fromMillis = if (rangeDays >= 3650) 0L else now - rangeDays * 86_400_000L
  val dateRangeLabel =
    when (rangeDays) {
      7 -> "Last 7 Days"
      30 -> "Last 30 Days (Monthly)"
      else -> "All Time"
    }

  val reportTable =
    remember(state, selectedReport, rangeDays) {
      buildReport(selectedReport, fromMillis, now + 86_400_000L)
    }

  Column(modifier = Modifier.fillMaxWidth()) {
    TabRow(selectedTabIndex = mainTab) {
      Tab(selected = mainTab == 0, onClick = { mainTab = 0 }, text = { Text("14 Reports & Exports") })
      Tab(selected = mainTab == 1, onClick = { mainTab = 1 }, text = { Text("Audit Trail (${state.auditLogs.size})") })
    }

    if (mainTab == 0) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SectionHeader(
          title = "Monthly Reports & Exports",
          subtitle = "All figures computed dynamically from PostgreSQL/SQLite ledger records.",
        )

        // Date Filter Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(7 to "Last 7d", 30 to "Monthly (30d)", 3650 to "All Time").forEach { (days, label) ->
            FilterChip(
              selected = rangeDays == days,
              onClick = { rangeDays = days },
              label = { Text(label) },
            )
          }
        }

        // Report Selector Chips
        ErpCard {
          Text("Select Report (${ReportType.entries.size} Available)", style = MaterialTheme.typography.titleSmall)
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            ReportType.entries.forEach { rType ->
              FilterChip(
                selected = selectedReport == rType,
                onClick = { selectedReport = rType },
                label = { Text(rType.title, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }

        // Report Table & Export Actions
        ErpCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(selectedReport.title, style = MaterialTheme.typography.titleMedium)
              Text("${selectedReport.category} • $dateRangeLabel", style = MaterialTheme.typography.bodySmall, color = Slate500)
            }
            StatusBadge(text = "${reportTable.rows.size} rows", tone = AlertTone.INFO)
          }
          Spacer(modifier = Modifier.height(10.dp))
          CompactDataTable(headers = reportTable.headers, rows = reportTable.rows)
          Spacer(modifier = Modifier.height(10.dp))
          Text(reportTable.summaryFooter, style = MonoNumberStyle.copy(fontWeight = FontWeight.SemiBold))
          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = { onExportReport(reportTable, false, dateRangeLabel) },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Icon(Icons.Default.Download, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Export CSV")
            }
            Button(
              onClick = { onExportReport(reportTable, true, dateRangeLabel) },
              colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Export PDF")
            }
          }
        }
      }
    } else {
      val fmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.ENGLISH) }
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SectionHeader(
          title = "Immutable Audit Trail",
          subtitle = "Actor, role, timestamp, action, and before/after snapshots",
        )
        state.auditLogs.forEach { log ->
          ErpCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(log.action, style = MaterialTheme.typography.titleSmall)
              StatusBadge(text = log.actorRole, tone = AlertTone.NEUTRAL)
            }
            Text("${log.actorName} • ${fmt.format(Date(log.createdAt))}", style = MaterialTheme.typography.bodySmall, color = Slate500)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Entity: ${log.entityType} #${log.entityId}", style = MonoNumberStyle)
            Text("Before: ${log.beforeValue}", style = MaterialTheme.typography.bodySmall, color = Slate500)
            Text("After: ${log.afterValue}", style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }
  }
}
