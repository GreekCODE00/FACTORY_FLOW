package com.example.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.db.ProductionRunEntity
import com.example.data.repository.BomLineInput
import com.example.data.repository.MaterialIssueInput
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.ProductionStatus
import com.example.domain.model.UnitType
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.CostBreakdownBar
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal

@Composable
fun ProductionAndBomScreen(
  state: ErpUiState,
  onStartRun: (productId: Long, batchSize: BigDecimal, rawIssues: List<MaterialIssueInput>) -> Unit,
  onRecordOutput: (runId: Long, goodPackets: BigDecimal, damagedPouches: BigDecimal, cartonsUsed: BigDecimal) -> Unit,
  onAddOverheads: (runId: Long, labourPaise: Long, gasPowerPaise: Long) -> Unit,
  onCreateBomVersion: (productId: Long, expectedYield: BigDecimal, tolerance: BigDecimal, items: List<BomLineInput>, notes: String) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Production Runs", "Versioned BOMs")

  Column(modifier = Modifier.fillMaxWidth()) {
    TabRow(selectedTabIndex = selectedTab) {
      tabs.forEachIndexed { idx, title ->
        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
      }
    }
    when (selectedTab) {
      0 -> ProductionRunsTab(state, onStartRun, onRecordOutput, onAddOverheads)
      1 -> BomManagementTab(state, onCreateBomVersion)
    }
  }
}

@Composable
private fun ProductionRunsTab(
  state: ErpUiState,
  onStartRun: (productId: Long, batchSize: BigDecimal, rawIssues: List<MaterialIssueInput>) -> Unit,
  onRecordOutput: (runId: Long, goodPackets: BigDecimal, damagedPouches: BigDecimal, cartonsUsed: BigDecimal) -> Unit,
  onAddOverheads: (runId: Long, labourPaise: Long, gasPowerPaise: Long) -> Unit,
) {
  val canEdit = state.currentUser?.role in listOf(UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR)
  val prodById = state.products.associateBy { it.id }

  var showStartRunDialog by remember { mutableStateOf(false) }
  var outputTarget by remember { mutableStateOf<ProductionRunEntity?>(null) }
  var overheadTarget by remember { mutableStateOf<ProductionRunEntity?>(null) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SectionHeader(
      title = "Production Runs & Variance Engine",
      subtitle = "BOM planned vs actual material issues, yield variance, wastage, and packet costing",
      action = {
        if (canEdit) {
          Button(
            onClick = { showStartRunDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            modifier = Modifier.height(48.dp),
          ) {
            Text("+ New Run")
          }
        }
      },
    )

    if (state.productionRuns.isEmpty()) {
      ErpCard { Text("No production runs started yet.", color = Slate500) }
    } else {
      state.productionRuns.forEach { run ->
        val product = prodById[run.productId]
        val issues = state.materialIssues.filter { it.productionRunId == run.id }
        val statusTone =
          when (run.status) {
            ProductionStatus.COMPLETED -> AlertTone.SUCCESS
            ProductionStatus.OUTPUT_RECORDED -> AlertTone.INFO
            ProductionStatus.IN_PROGRESS -> AlertTone.WARNING
          }

        ErpCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${run.runNumber} • ${product?.name ?: "Product"}", style = MaterialTheme.typography.titleMedium)
              Text(
                "BOM v${run.bomVersion} • Batch ${DecimalMath.formatQty(run.batchSize)} • Expected ${DecimalMath.formatQty(run.expectedYieldPackets)} pkts",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500,
              )
            }
            StatusBadge(text = run.status.label, tone = statusTone)
          }

          Spacer(modifier = Modifier.height(10.dp))
          if (issues.isNotEmpty()) {
            Text("Material & Packaging Consumption", style = MaterialTheme.typography.labelMedium, color = Slate500)
            Spacer(modifier = Modifier.height(6.dp))
            issues.forEach { mi ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(mi.itemName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                  Text(
                    "Plan: ${DecimalMath.formatQty(mi.plannedQty)} ${mi.unit.symbol} | Act: ${DecimalMath.formatQty(mi.actualIssuedQty)} ${mi.unit.symbol} @ ${DecimalMath.formatRate(mi.unitValuationRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  if (mi.isFlagged) {
                    StatusBadge(text = "${mi.variancePercent.toPlainString()}% !", tone = AlertTone.DANGER)
                  } else {
                    StatusBadge(text = "${mi.variancePercent.toPlainString()}%", tone = AlertTone.NEUTRAL)
                  }
                  Text(DecimalMath.formatPaise(mi.lineCostPaise), style = MonoNumberStyle)
                }
              }
            }
          }

          if (run.status != ProductionStatus.IN_PROGRESS) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Slate200)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("Good Output: ${DecimalMath.formatQty(run.actualGoodPackets)} pkts", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Damaged Pouches: ${DecimalMath.formatQty(run.damagedPouches)} | Cartons: ${DecimalMath.formatQty(run.cartonsUsed)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
              }
              StatusBadge(
                text = "Yield Var: ${run.yieldVariancePercent.toPlainString()}%",
                tone = if (run.yieldFlagged) AlertTone.DANGER else AlertTone.SUCCESS,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            CostBreakdownBar(
              materialCost = run.materialCostPaise.toFloat(),
              labourCost = run.labourCostPaise.toFloat(),
              gasPowerCost = run.gasPowerCostPaise.toFloat(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Total Cost: ${DecimalMath.formatPaise(run.totalCostPaise)}", style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
              Text("Cost / Good Pkt: ₹${run.costPerGoodPacket.toPlainString()}", style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, color = BrandIndigo))
            }
          }

          if (canEdit) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (run.status == ProductionStatus.IN_PROGRESS) {
                Button(
                  onClick = { outputTarget = run },
                  colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Text("Record Output & Packaging")
                }
              } else {
                OutlinedButton(
                  onClick = { overheadTarget = run },
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Text("Add Labour / Gas Overhead")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showStartRunDialog) {
    StartRunDialog(
      state = state,
      onConfirm = { productId, batchSize, issues ->
        showStartRunDialog = false
        onStartRun(productId, batchSize, issues)
      },
      onDismiss = { showStartRunDialog = false },
    )
  }

  outputTarget?.let { target ->
    RecordOutputDialog(
      run = target,
      onConfirm = { good, dmg, cartons ->
        outputTarget = null
        onRecordOutput(target.id, good, dmg, cartons)
      },
      onDismiss = { outputTarget = null },
    )
  }

  overheadTarget?.let { target ->
    AddOverheadDialog(
      run = target,
      onConfirm = { lab, gas ->
        overheadTarget = null
        onAddOverheads(target.id, lab, gas)
      },
      onDismiss = { overheadTarget = null },
    )
  }
}

@Composable
private fun StartRunDialog(
  state: ErpUiState,
  onConfirm: (Long, BigDecimal, List<MaterialIssueInput>) -> Unit,
  onDismiss: () -> Unit,
) {
  val product = state.products.firstOrNull()
  val activeBom = product?.let { p -> state.boms.firstOrNull { it.productId == p.id && it.isActive } }
  val bomRawItems =
    activeBom?.let { b -> state.bomItems.filter { it.bomId == b.id && it.itemCategory == InventoryCategory.RAW_MATERIAL } }
      ?: emptyList()

  var batchText by remember { mutableStateOf("1") }
  var issueQtyMap by remember(bomRawItems) {
    mutableStateOf(bomRawItems.associate { it.itemId to DecimalMath.formatQty(it.standardQty) })
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Start Production Run (${product?.name ?: "Product"})") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Active BOM v${activeBom?.version ?: 1} • Tolerance ±${activeBom?.tolerancePercent ?: "2.00"}%", style = MaterialTheme.typography.bodySmall, color = Slate500)
        OutlinedTextField(
          value = batchText,
          onValueChange = { batchText = it },
          label = { Text("Batch Size") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        bomRawItems.forEach { item ->
          val avail = state.stockBalances[InventoryCategory.RAW_MATERIAL to item.itemId] ?: DecimalMath.ZERO
          OutlinedTextField(
            value = issueQtyMap[item.itemId] ?: "",
            onValueChange = { v -> issueQtyMap = issueQtyMap.toMutableMap().apply { put(item.itemId, v) } },
            label = { Text("${item.itemName} (${item.unit.symbol}) — Avail: ${DecimalMath.formatQty(avail)}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (product != null) {
            val batch = batchText.toBigDecimalOrNull() ?: BigDecimal.ONE
            val list =
              bomRawItems.map { item ->
                val q = issueQtyMap[item.itemId]?.toBigDecimalOrNull() ?: BigDecimal.ZERO
                MaterialIssueInput(InventoryCategory.RAW_MATERIAL, item.itemId, q, item.unit)
              }
            onConfirm(product.id, batch, list)
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Issue & Start Run") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun RecordOutputDialog(
  run: ProductionRunEntity,
  onConfirm: (BigDecimal, BigDecimal, BigDecimal) -> Unit,
  onDismiss: () -> Unit,
) {
  var goodText by remember { mutableStateOf("188") }
  var dmgText by remember { mutableStateOf("6") }
  var cartonsText by remember { mutableStateOf("9") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Output (${run.runNumber})") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Expected Yield: ${DecimalMath.formatQty(run.expectedYieldPackets)} packets", style = MaterialTheme.typography.bodySmall, color = Slate500)
        OutlinedTextField(
          value = goodText,
          onValueChange = { goodText = it },
          label = { Text("Actual Good Packets") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = dmgText,
          onValueChange = { dmgText = it },
          label = { Text("Damaged Pouches") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = cartonsText,
          onValueChange = { cartonsText = it },
          label = { Text("Cartons Used") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(
            goodText.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            dmgText.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            cartonsText.toBigDecimalOrNull() ?: BigDecimal.ZERO,
          )
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Post Output") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun AddOverheadDialog(
  run: ProductionRunEntity,
  onConfirm: (Long, Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var labourRupees by remember { mutableStateOf("1200") }
  var gasRupees by remember { mutableStateOf("600") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Overheads (${run.runNumber})") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = labourRupees,
          onValueChange = { labourRupees = it },
          label = { Text("Labour Cost (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = gasRupees,
          onValueChange = { gasRupees = it },
          label = { Text("Gas & Power Cost (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val labP = labourRupees.toBigDecimalOrNull()?.let { DecimalMath.rupeesToPaise(it) } ?: 0L
          val gasP = gasRupees.toBigDecimalOrNull()?.let { DecimalMath.rupeesToPaise(it) } ?: 0L
          onConfirm(labP, gasP)
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Apply Overheads") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun BomManagementTab(
  state: ErpUiState,
  onCreateBomVersion: (Long, BigDecimal, BigDecimal, List<BomLineInput>, String) -> Unit,
) {
  val canEdit = state.currentUser?.role in listOf(UserRole.OWNER, UserRole.PRODUCTION_SUPERVISOR)
  val prodById = state.products.associateBy { it.id }
  var showNewBomDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SectionHeader(
      title = "Bill of Materials (Versioned Recipes)",
      subtitle = "Editing a recipe creates a new version; past production runs preserve their original BOM.",
      action = {
        if (canEdit && state.products.isNotEmpty()) {
          Button(
            onClick = { showNewBomDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
            modifier = Modifier.height(48.dp),
          ) { Text("+ New Version") }
        }
      },
    )

    state.boms.forEach { bom ->
      val prod = prodById[bom.productId]
      val items = state.bomItems.filter { it.bomId == bom.id }
      ErpCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("${prod?.name ?: "Product"} — BOM v${bom.version}", style = MaterialTheme.typography.titleMedium)
          StatusBadge(
            text = if (bom.isActive) "Active" else "Archived",
            tone = if (bom.isActive) AlertTone.SUCCESS else AlertTone.NEUTRAL,
          )
        }
        Text(
          "Expected Yield: ${DecimalMath.formatQty(bom.expectedYieldPackets)} pkts/batch • Tolerance: ±${bom.tolerancePercent}%",
          style = MaterialTheme.typography.bodySmall,
          color = Slate500,
        )
        Spacer(modifier = Modifier.height(8.dp))
        items.forEach { bi ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${bi.itemName} (${bi.itemCategory.label})", style = MaterialTheme.typography.bodySmall, color = Slate900)
            Text("${DecimalMath.formatQty(bi.standardQty)} ${bi.unit.symbol}", style = MonoNumberStyle)
          }
        }
      }
    }
  }

  if (showNewBomDialog && state.products.isNotEmpty()) {
    val prod = state.products.first()
    val currentBom = state.boms.firstOrNull { it.productId == prod.id && it.isActive }
    val currentLines = currentBom?.let { b -> state.bomItems.filter { it.bomId == b.id } } ?: emptyList()

    var yieldText by remember { mutableStateOf(currentBom?.expectedYieldPackets?.let { DecimalMath.formatQty(it) } ?: "200") }
    var tolText by remember { mutableStateOf(currentBom?.tolerancePercent?.toPlainString() ?: "2.00") }
    var notes by remember { mutableStateOf("Updated recipe version") }

    AlertDialog(
      onDismissRequest = { showNewBomDialog = false },
      title = { Text("Create New BOM Version (${prod.name})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = yieldText,
            onValueChange = { yieldText = it },
            label = { Text("Expected Yield (packets/batch)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
          OutlinedTextField(
            value = tolText,
            onValueChange = { tolText = it },
            label = { Text("Tolerance (%)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Revision Notes") })
          Text("Copies standard ingredients from v${currentBom?.version ?: 1}.", style = MaterialTheme.typography.bodySmall, color = Slate500)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showNewBomDialog = false
            val lines =
              if (currentLines.isNotEmpty()) {
                currentLines.map { BomLineInput(it.itemCategory, it.itemId, it.standardQty, it.unit) }
              } else {
                state.rawMaterials.map { BomLineInput(InventoryCategory.RAW_MATERIAL, it.id, BigDecimal.ONE, it.unit) }
              }
            onCreateBomVersion(
              prod.id,
              yieldText.toBigDecimalOrNull() ?: BigDecimal("200"),
              tolText.toBigDecimalOrNull() ?: BigDecimal("2.00"),
              lines,
              notes,
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
        ) { Text("Publish New Version") }
      },
      dismissButton = { OutlinedButton(onClick = { showNewBomDialog = false }) { Text("Cancel") } },
    )
  }
}
