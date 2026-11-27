package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.PurchaseLineInput
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.CompactDataTable
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandIndigoContainer
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.WorkspaceBg
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PurchasesScreen(
  state: ErpUiState,
  onRecordPurchase: (supplierId: Long, invoiceRef: String, lines: List<PurchaseLineInput>) -> Unit,
) {
  val canPurchase =
    state.currentUser?.role in listOf(UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR, UserRole.FACTORY_ADMIN)
  val suppById = state.suppliers.associateBy { it.id }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SectionHeader(
      title = "Procurement & Weighted-Avg Valuation",
      subtitle = "Each purchase updates raw/packaging weighted-average rate and appends to the ledger.",
      action = {
        if (canPurchase) {
          Button(
            onClick = { showDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            modifier = Modifier.height(48.dp),
          ) { Text("+ Purchase") }
        }
      },
    )

    if (state.purchases.isEmpty()) {
      ErpCard { Text("No purchases recorded yet.", color = Slate500) }
    } else {
      state.purchases.forEach { p ->
        val items = state.purchaseItems.filter { it.purchaseId == p.id }
        ErpCard {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${p.purchaseNumber} • ${suppById[p.supplierId]?.name ?: "Supplier"}", style = MaterialTheme.typography.titleSmall)
            Text(DecimalMath.formatPaise(p.totalAmountPaise), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
          }
          Text("Bill Ref: ${p.invoiceRef} • ${dateFmt.format(Date(p.purchaseDate))}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          Spacer(modifier = Modifier.height(8.dp))
          items.forEach { it ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${it.itemName}: ${DecimalMath.formatQty(it.quantity)} ${it.unit.symbol} @ ${DecimalMath.formatRate(it.unitRate)}", style = MaterialTheme.typography.bodySmall)
              Text(DecimalMath.formatPaise(it.lineTotalPaise), style = MonoNumberStyle)
            }
          }
        }
      }
    }
  }

  if (showDialog && state.suppliers.isNotEmpty() && state.rawMaterials.isNotEmpty()) {
    RecordPurchaseDialog(
      state = state,
      onConfirm = { suppId, ref, lines ->
        showDialog = false
        onRecordPurchase(suppId, ref, lines)
      },
      onDismiss = { showDialog = false },
    )
  }
}

@Composable
private fun RecordPurchaseDialog(
  state: ErpUiState,
  onConfirm: (Long, String, List<PurchaseLineInput>) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedSupplierId by remember { mutableStateOf(state.suppliers.first().id) }
  var selectedMaterialId by remember { mutableStateOf(state.rawMaterials.first().id) }
  var isPackaging by remember { mutableStateOf(false) }
  var invoiceRef by remember { mutableStateOf("SAAM/26-27/105") }
  var qtyText by remember { mutableStateOf("60") }
  var rateText by remember { mutableStateOf("45") }

  val selectedRm = if (!isPackaging) state.rawMaterials.firstOrNull { it.id == selectedMaterialId } else null
  val selectedPm = if (isPackaging) state.packagingMaterials.firstOrNull { it.id == selectedMaterialId } else null
  val unit = selectedRm?.unit ?: selectedPm?.unit ?: UnitType.KG
  val existingQty =
    state.stockBalances[(if (isPackaging) InventoryCategory.PACKAGING else InventoryCategory.RAW_MATERIAL) to selectedMaterialId]
      ?: DecimalMath.ZERO
  val existingRate = selectedRm?.weightedAvgRatePerUnit ?: selectedPm?.weightedAvgRatePerUnit ?: BigDecimal.ZERO

  val qtyVal = qtyText.toBigDecimalOrNull() ?: BigDecimal.ZERO
  val rateVal = rateText.toBigDecimalOrNull() ?: BigDecimal.ZERO
  val previewAvg =
    if (qtyVal > BigDecimal.ZERO && rateVal > BigDecimal.ZERO) {
      DecimalMath.weightedAverageRate(existingQty, existingRate, qtyVal, rateVal)
    } else existingRate

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Purchase Receipt") },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Material", style = MaterialTheme.typography.labelMedium)
        state.rawMaterials.forEach { rm ->
          val sel = !isPackaging && rm.id == selectedMaterialId
          Card(
            modifier = Modifier.fillMaxWidth().clickable {
              isPackaging = false
              selectedMaterialId = rm.id
            },
            colors = CardDefaults.cardColors(containerColor = if (sel) BrandIndigoContainer.copy(alpha = 0.5f) else WorkspaceBg),
            border = BorderStroke(1.dp, if (sel) BrandIndigo else Slate200),
          ) {
            Text(
              "${rm.name} (W.Avg ${DecimalMath.formatRate(rm.weightedAvgRatePerUnit)}/${rm.unit.symbol})",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(8.dp),
            )
          }
        }
        state.packagingMaterials.forEach { pm ->
          val sel = isPackaging && pm.id == selectedMaterialId
          Card(
            modifier = Modifier.fillMaxWidth().clickable {
              isPackaging = true
              selectedMaterialId = pm.id
            },
            colors = CardDefaults.cardColors(containerColor = if (sel) BrandIndigoContainer.copy(alpha = 0.5f) else WorkspaceBg),
            border = BorderStroke(1.dp, if (sel) BrandIndigo else Slate200),
          ) {
            Text(
              "${pm.name} (Rate ${DecimalMath.formatRate(pm.weightedAvgRatePerUnit)}/${pm.unit.symbol})",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(8.dp),
            )
          }
        }

        OutlinedTextField(value = invoiceRef, onValueChange = { invoiceRef = it }, label = { Text("Supplier Bill Ref") })
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it },
          label = { Text("Quantity (${unit.symbol})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = rateText,
          onValueChange = { rateText = it },
          label = { Text("Unit Rate (₹ / ${unit.symbol})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        StatusBadge(
          text = "New W.Avg Rate: ${DecimalMath.formatRate(previewAvg)}/${unit.symbol}",
          tone = AlertTone.INFO,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cat = if (isPackaging) InventoryCategory.PACKAGING else InventoryCategory.RAW_MATERIAL
          onConfirm(selectedSupplierId, invoiceRef, listOf(PurchaseLineInput(cat, selectedMaterialId, qtyVal, unit, rateVal)))
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Post Purchase") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun InventoryLedgerScreen(state: ErpUiState) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  val tabs = listOf("Raw Materials", "Packaging", "Finished Goods", "Stock Ledger")
  val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.ENGLISH) }

  Column(modifier = Modifier.fillMaxWidth()) {
    TabRow(selectedTabIndex = selectedTab) {
      tabs.forEachIndexed { idx, title ->
        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title, maxLines = 1) })
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (selectedTab) {
        0 -> {
          SectionHeader(title = "Raw Material Stock", subtitle = "Balances derived strictly from inventory_movements")
          state.rawMaterials.forEach { rm ->
            val bal = state.stockBalances[InventoryCategory.RAW_MATERIAL to rm.id] ?: DecimalMath.ZERO
            val valPaise = DecimalMath.multiplyQtyByRateToPaise(bal, rm.weightedAvgRatePerUnit)
            ErpCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("${rm.code} • ${rm.name}", style = MaterialTheme.typography.titleSmall)
                  Text("W.Avg: ${DecimalMath.formatRate(rm.weightedAvgRatePerUnit)}/${rm.unit.symbol} • Value: ${DecimalMath.formatPaise(valPaise)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
                }
                StatusBadge(
                  text = "${DecimalMath.formatQty(bal)} ${rm.unit.symbol}",
                  tone = if (bal <= rm.reorderLevel) AlertTone.WARNING else AlertTone.SUCCESS,
                )
              }
            }
          }
        }
        1 -> {
          SectionHeader(title = "Packaging Material Stock", subtitle = "Pouches and cartons tracked separately")
          state.packagingMaterials.forEach { pm ->
            val bal = state.stockBalances[InventoryCategory.PACKAGING to pm.id] ?: DecimalMath.ZERO
            val valPaise = DecimalMath.multiplyQtyByRateToPaise(bal, pm.weightedAvgRatePerUnit)
            ErpCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("${pm.code} • ${pm.name}", style = MaterialTheme.typography.titleSmall)
                  Text("Rate: ${DecimalMath.formatRate(pm.weightedAvgRatePerUnit)}/${pm.unit.symbol} • Value: ${DecimalMath.formatPaise(valPaise)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
                }
                StatusBadge(
                  text = "${DecimalMath.formatQty(bal)} ${pm.unit.symbol}",
                  tone = if (bal <= pm.reorderLevel) AlertTone.WARNING else AlertTone.SUCCESS,
                )
              }
            }
          }
        }
        2 -> {
          SectionHeader(title = "Finished Goods Inventory", subtitle = "Available for dispatch")
          state.products.forEach { prod ->
            val bal = state.stockBalances[InventoryCategory.FINISHED_GOOD to prod.id] ?: DecimalMath.ZERO
            ErpCard {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("${prod.sku} • ${prod.name}", style = MaterialTheme.typography.titleSmall)
                  Text("Selling Price: ${DecimalMath.formatPaise(prod.sellingPricePaise)} • HSN ${prod.hsnCode}", style = MaterialTheme.typography.bodySmall, color = Slate500)
                }
                StatusBadge(
                  text = "${DecimalMath.formatQty(bal)} pkts",
                  tone = if (bal > BigDecimal("50")) AlertTone.SUCCESS else AlertTone.WARNING,
                )
              }
            }
          }
        }
        3 -> {
          SectionHeader(title = "Searchable Stock Ledger", subtitle = "Every stock movement linked to source document & actor")
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Filter by item, doc #, or actor") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          val filtered =
            state.movements.filter { m ->
              val q = searchQuery.trim()
              q.isEmpty() ||
                m.itemName.contains(q, ignoreCase = true) ||
                m.sourceDocNumber.contains(q, ignoreCase = true) ||
                m.actorName.contains(q, ignoreCase = true)
            }
          val rows =
            filtered.map { m ->
              val sign = if (m.deltaQty >= BigDecimal.ZERO) "+" else ""
              listOf(
                dateFmt.format(Date(m.createdAt)),
                m.itemName,
                "$sign${DecimalMath.formatQty(m.deltaQty)} ${m.unit.symbol}",
                DecimalMath.formatRate(m.unitRate),
                "${m.sourceDocType.label} (${m.sourceDocNumber})",
                m.actorName,
              )
            }
          CompactDataTable(
            headers = listOf("Time", "Item", "Delta", "Rate", "Source Doc", "Actor"),
            rows = rows,
            columnWidths = listOf(100.dp, 130.dp, 90.dp, 86.dp, 170.dp, 130.dp),
          )
        }
      }
    }
  }
}
