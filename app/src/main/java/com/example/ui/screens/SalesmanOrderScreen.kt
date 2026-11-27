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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.OrderLineInput
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.OrderStatus
import com.example.ui.components.AlertTone
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandIndigoContainer
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.theme.WorkspaceBg
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SalesmanOrderScreen(
  state: ErpUiState,
  onSubmitOrder: (customerId: Long, items: List<OrderLineInput>, notes: String) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("New Order", "My Orders", "Customer Sales")

  Column(modifier = Modifier.fillMaxWidth()) {
    TabRow(selectedTabIndex = selectedTab) {
      tabs.forEachIndexed { idx, title ->
        Tab(
          selected = selectedTab == idx,
          onClick = { selectedTab = idx },
          text = { Text(title, maxLines = 1) },
        )
      }
    }

    when (selectedTab) {
      0 -> MobileOrderEntryTab(state, onSubmitOrder)
      1 -> MyOrdersTab(state)
      2 -> SalesmanCustomerSummaryTab(state)
    }
  }
}

@Composable
private fun MobileOrderEntryTab(
  state: ErpUiState,
  onSubmitOrder: (customerId: Long, items: List<OrderLineInput>, notes: String) -> Unit,
) {
  var selectedCustomerId by remember(state.customers) { mutableStateOf(state.customers.firstOrNull()?.id) }
  var selectedProductId by remember(state.products) { mutableStateOf(state.products.firstOrNull()?.id) }
  var qtyText by remember { mutableStateOf("150") }
  var notes by remember { mutableStateOf("") }

  val selectedCustomer = state.customers.firstOrNull { it.id == selectedCustomerId }
  val selectedProduct = state.products.firstOrNull { it.id == selectedProductId }
  val qtyVal = qtyText.toBigDecimalOrNull() ?: BigDecimal.ZERO
  val factoryState = state.settings["factory_state"] ?: "Tamil Nadu"

  val taxablePaise =
    if (selectedProduct != null && qtyVal > BigDecimal.ZERO) {
      qtyVal.multiply(BigDecimal(selectedProduct.sellingPricePaise)).setScale(0, RoundingMode.HALF_UP).toLong()
    } else 0L
  val gstPaise =
    if (selectedProduct != null && taxablePaise > 0) {
      BigDecimal(taxablePaise).multiply(selectedProduct.gstRatePercent).divide(DecimalMath.HUNDRED, 0, RoundingMode.HALF_UP).toLong()
    } else 0L
  val totalPaise = taxablePaise + gstPaise
  val isIntraState = selectedCustomer?.state?.equals(factoryState, ignoreCase = true) == true
  val availableStock =
    selectedProduct?.let { state.stockBalances[InventoryCategory.FINISHED_GOOD to it.id] } ?: DecimalMath.ZERO

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SectionHeader(
      title = "Mobile Order Entry",
      subtitle = "Fast field order submission • ${state.currentUser?.fullName ?: ""}",
    )

    // 1. Customer Selection
    ErpCard {
      Text("1. Select Customer", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.customers.forEach { customer ->
          val isSelected = customer.id == selectedCustomerId
          Card(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { selectedCustomerId = customer.id }
                .testTag("select_customer_${customer.id}"),
            colors =
              CardDefaults.cardColors(
                containerColor = if (isSelected) BrandIndigoContainer.copy(alpha = 0.5f) else WorkspaceBg
              ),
            border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) BrandIndigo else Slate200),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(customer.name, style = MaterialTheme.typography.titleSmall, color = Slate900)
                Text("${customer.state} • GSTIN: ${customer.gstin}", style = MaterialTheme.typography.bodySmall, color = Slate500)
              }
              StatusBadge(
                text = if (customer.state.equals(factoryState, ignoreCase = true)) "Intra-State" else "Inter-State",
                tone = AlertTone.INFO,
              )
            }
          }
        }
      }
    }

    // 2. Product & Quantity
    ErpCard {
      Text("2. Product & Quantity", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(10.dp))
      state.products.forEach { product ->
        val isSelected = product.id == selectedProductId
        val stock = state.stockBalances[InventoryCategory.FINISHED_GOOD to product.id] ?: DecimalMath.ZERO
        Card(
          modifier = Modifier.fillMaxWidth().clickable { selectedProductId = product.id },
          colors =
            CardDefaults.cardColors(
              containerColor = if (isSelected) BrandIndigoContainer.copy(alpha = 0.5f) else WorkspaceBg
            ),
          border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) BrandIndigo else Slate200),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(product.name, style = MaterialTheme.typography.titleSmall)
              Text("Price List: ${DecimalMath.formatPaise(product.sellingPricePaise)} / pkt • GST ${product.gstRatePercent}%", style = MaterialTheme.typography.bodySmall, color = Slate500)
            }
            StatusBadge(
              text = "Stock: ${DecimalMath.formatQty(stock)}",
              tone = if (stock > BigDecimal.ZERO) AlertTone.SUCCESS else AlertTone.DANGER,
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
      }

      Spacer(modifier = Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(
          onClick = {
            val cur = (qtyText.toIntOrNull() ?: 0).coerceAtLeast(10) - 10
            qtyText = cur.coerceAtLeast(1).toString()
          },
          modifier = Modifier.height(48.dp).width(48.dp),
        ) {
          Icon(Icons.Default.Remove, contentDescription = "Decrease by 10")
        }
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it },
          label = { Text("Quantity (packets)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("salesman_qty_input"),
        )
        IconButton(
          onClick = {
            val cur = (qtyText.toIntOrNull() ?: 0) + 10
            qtyText = cur.toString()
          },
          modifier = Modifier.height(48.dp).width(48.dp),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Increase by 10")
        }
      }

      if (qtyVal > availableStock) {
        Spacer(modifier = Modifier.height(8.dp))
        StatusBadge(
          text = "Note: Requested ${DecimalMath.formatQty(qtyVal)} exceeds current stock (${DecimalMath.formatQty(availableStock)}) by ${DecimalMath.formatQty(qtyVal.subtract(availableStock))} pkts",
          tone = AlertTone.WARNING,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Delivery Notes (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // 3. Order Total & Submit
    ErpCard {
      Text("3. Order Summary", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(8.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Taxable Value", style = MaterialTheme.typography.bodyMedium, color = Slate500)
        Text(DecimalMath.formatPaise(taxablePaise), style = MonoNumberStyle)
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          if (isIntraState) "Est. CGST (2.5%) + SGST (2.5%)" else "Est. IGST (5.0%)",
          style = MaterialTheme.typography.bodyMedium,
          color = Slate500,
        )
        Text(DecimalMath.formatPaise(gstPaise), style = MonoNumberStyle)
      }
      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate200)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Estimated Order Total", style = MaterialTheme.typography.titleSmall)
        Text(
          DecimalMath.formatPaise(totalPaise),
          style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, color = BrandIndigo),
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Button(
        onClick = {
          if (selectedCustomerId != null && selectedProductId != null && qtyVal > BigDecimal.ZERO) {
            onSubmitOrder(selectedCustomerId!!, listOf(OrderLineInput(selectedProductId!!, qtyVal)), notes)
            notes = ""
          }
        },
        enabled = selectedCustomerId != null && selectedProductId != null && qtyVal > BigDecimal.ZERO,
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_order_button"),
      ) {
        Text("Submit Order for Admin Verification")
      }
    }
  }
}

@Composable
private fun MyOrdersTab(state: ErpUiState) {
  val custById = state.customers.associateBy { it.id }
  val prodById = state.products.associateBy { it.id }
  val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SectionHeader(
      title = "My Submitted Orders",
      subtitle = "Scoped strictly to ${state.currentUser?.fullName ?: "current salesman"}",
    )
    if (state.salesOrders.isEmpty()) {
      ErpCard { Text("You have not submitted any orders yet.", color = Slate500) }
    } else {
      state.salesOrders.forEach { order ->
        val cust = custById[order.customerId]
        val items = state.orderItems.filter { it.orderId == order.id }
        val tone =
          when (order.status) {
            OrderStatus.DISPATCHED -> AlertTone.SUCCESS
            OrderStatus.INVOICED, OrderStatus.APPROVED -> AlertTone.INFO
            OrderStatus.PARTIALLY_DISPATCHED, OrderStatus.SUBMITTED -> AlertTone.WARNING
            OrderStatus.REJECTED -> AlertTone.DANGER
          }
        ErpCard {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(order.orderNumber, style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
            StatusBadge(text = order.status.label, tone = tone)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(cust?.name ?: "Customer #${order.customerId}", style = MaterialTheme.typography.titleSmall)
          Text(dateFmt.format(Date(order.orderDate)), style = MaterialTheme.typography.bodySmall, color = Slate500)
          Spacer(modifier = Modifier.height(8.dp))
          items.forEach { it ->
            val pName = prodById[it.productId]?.name ?: "Product #${it.productId}"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("$pName × ${DecimalMath.formatQty(it.requestedQty)} pkts", style = MaterialTheme.typography.bodySmall)
              Text(
                DecimalMath.formatPaise(it.requestedQty.multiply(BigDecimal(it.unitPricePaise)).toLong()),
                style = MonoNumberStyle,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SalesmanCustomerSummaryTab(state: ErpUiState) {
  val custById = state.customers.associateBy { it.id }
  val grouped = state.salesOrders.groupBy { it.customerId }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SectionHeader(title = "Customer-wise Sales (My Accounts)", subtitle = "Based on your submitted orders")
    if (grouped.isEmpty()) {
      ErpCard { Text("No customer orders recorded yet.", color = Slate500) }
    } else {
      grouped.forEach { (custId, orders) ->
        val cust = custById[custId]
        val orderIds = orders.map { it.id }.toSet()
        val lines = state.orderItems.filter { it.orderId in orderIds }
        val totalQty = lines.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.requestedQty) }
        val totalPaise = lines.sumOf { it.requestedQty.multiply(BigDecimal(it.unitPricePaise)).toLong() }
        ErpCard {
          Text(cust?.name ?: "Customer #$custId", style = MaterialTheme.typography.titleSmall)
          Text("${cust?.state ?: ""} • ${orders.size} orders", style = MaterialTheme.typography.bodySmall, color = Slate500)
          Spacer(modifier = Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total Ordered: ${DecimalMath.formatQty(totalQty)} pkts", style = MaterialTheme.typography.bodyMedium)
            Text(DecimalMath.formatPaise(totalPaise), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
          }
        }
      }
    }
  }
}
