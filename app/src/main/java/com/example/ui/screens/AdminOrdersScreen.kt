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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.OrderItemEntity
import com.example.data.db.SalesOrderEntity
import com.example.data.repository.DispatchLineInput
import com.example.domain.model.DecimalMath
import com.example.domain.model.InventoryCategory
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.OrderStatus
import com.example.ui.components.AlertTone
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.DangerText
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.viewmodel.ErpUiState
import java.math.BigDecimal

@Composable
fun AdminOrdersScreen(
  state: ErpUiState,
  onApproveOrder: (orderId: Long, editedLines: Map<Long, Pair<BigDecimal, Long>>?) -> Unit,
  onRejectOrder: (orderId: Long, reason: String) -> Unit,
  onCreateGstInvoice: (orderId: Long) -> Unit,
  onDispatchOrder: (orderId: Long, lines: List<DispatchLineInput>, notes: String) -> Unit,
) {
  val custById = state.customers.associateBy { it.id }
  val prodById = state.products.associateBy { it.id }
  val userById = state.users.associateBy { it.id }

  var editOrderTarget by remember { mutableStateOf<SalesOrderEntity?>(null) }
  var rejectOrderTarget by remember { mutableStateOf<SalesOrderEntity?>(null) }
  var dispatchOrderTarget by remember { mutableStateOf<SalesOrderEntity?>(null) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SectionHeader(
      title = "Order Verification, GST & Dispatch",
      subtitle = "Approval verifies price & stock without deducting inventory; dispatch deducts stock atomically.",
    )

    if (state.salesOrders.isEmpty()) {
      ErpCard { Text("No sales orders submitted yet.", color = Slate500) }
    } else {
      state.salesOrders.forEach { order ->
        val cust = custById[order.customerId]
        val salesman = userById[order.salesmanUserId]
        val items = state.orderItems.filter { it.orderId == order.id }
        val activeInvoice =
          state.invoices.firstOrNull { it.orderId == order.id && it.status == InvoiceStatus.POSTED }

        val tone =
          when (order.status) {
            OrderStatus.DISPATCHED -> AlertTone.SUCCESS
            OrderStatus.APPROVED, OrderStatus.INVOICED -> AlertTone.INFO
            OrderStatus.SUBMITTED, OrderStatus.PARTIALLY_DISPATCHED -> AlertTone.WARNING
            OrderStatus.REJECTED -> AlertTone.DANGER
          }

        ErpCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "${order.orderNumber} • ${cust?.name ?: "Customer"}",
                style = MaterialTheme.typography.titleMedium,
                color = Slate900,
              )
              Text(
                "By ${salesman?.fullName ?: "Sales"} • POS: ${cust?.state ?: "-"} (${cust?.gstin ?: "-"})",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500,
              )
            }
            StatusBadge(text = order.status.label, tone = tone)
          }

          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = Slate200)
          Spacer(modifier = Modifier.height(8.dp))

          items.forEach { item ->
            val prod = prodById[item.productId]
            val avail = state.stockBalances[InventoryCategory.FINISHED_GOOD to item.productId] ?: DecimalMath.ZERO
            val remainingToDispatch = item.approvedQty.subtract(item.dispatchedQty)
            val shortage =
              if (remainingToDispatch > avail && order.status != OrderStatus.DISPATCHED && order.status != OrderStatus.REJECTED) {
                remainingToDispatch.subtract(avail)
              } else BigDecimal.ZERO

            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(prod?.name ?: "Product #${item.productId}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  "${DecimalMath.formatQty(item.approvedQty)} pkts @ ${DecimalMath.formatPaise(item.unitPricePaise)}",
                  style = MonoNumberStyle,
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                  "Dispatched: ${DecimalMath.formatQty(item.dispatchedQty)} / ${DecimalMath.formatQty(item.approvedQty)} • Stock Avail: ${DecimalMath.formatQty(avail)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Slate500,
                )
                if (shortage > BigDecimal.ZERO) {
                  StatusBadge(
                    text = "Shortage: ${DecimalMath.formatQty(shortage)} pkts",
                    tone = AlertTone.DANGER,
                  )
                }
              }
            }
          }

          if (activeInvoice != null) {
            Spacer(modifier = Modifier.height(6.dp))
            StatusBadge(
              text = "Invoice ${activeInvoice.invoiceNumber}: ${DecimalMath.formatPaise(activeInvoice.totalAmountPaise)}",
              tone = AlertTone.INFO,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (order.status == OrderStatus.SUBMITTED) {
              OutlinedButton(
                onClick = { editOrderTarget = order },
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Text("Verify & Approve")
              }
              OutlinedButton(
                onClick = { rejectOrderTarget = order },
                modifier = Modifier.height(48.dp),
              ) {
                Text("Reject", color = DangerText)
              }
            }
            if (order.status == OrderStatus.APPROVED && activeInvoice == null) {
              Button(
                onClick = { onCreateGstInvoice(order.id) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                modifier = Modifier.weight(1f).height(48.dp).testTag("create_invoice_${order.id}"),
              ) {
                Text("Create GST Invoice")
              }
            }
            if (order.status in listOf(OrderStatus.APPROVED, OrderStatus.INVOICED, OrderStatus.PARTIALLY_DISPATCHED)) {
              Button(
                onClick = { dispatchOrderTarget = order },
                colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                modifier = Modifier.weight(1f).height(48.dp).testTag("dispatch_order_${order.id}"),
              ) {
                Text("Dispatch Stock")
              }
            }
          }
        }
      }
    }
  }

  editOrderTarget?.let { target ->
    val lineItems = state.orderItems.filter { it.orderId == target.id }
    ApproveOrderDialog(
      order = target,
      items = lineItems,
      productNames = prodById.mapValues { it.value.name },
      onConfirm = { edited ->
        editOrderTarget = null
        onApproveOrder(target.id, edited)
      },
      onDismiss = { editOrderTarget = null },
    )
  }

  rejectOrderTarget?.let { target ->
    var reason by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { rejectOrderTarget = null },
      title = { Text("Reject ${target.orderNumber}") },
      text = {
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Rejection Reason") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            rejectOrderTarget = null
            onRejectOrder(target.id, reason)
          },
          colors = ButtonDefaults.buttonColors(containerColor = DangerText),
        ) { Text("Confirm Reject") }
      },
      dismissButton = {
        OutlinedButton(onClick = { rejectOrderTarget = null }) { Text("Cancel") }
      },
    )
  }

  dispatchOrderTarget?.let { target ->
    val lineItems = state.orderItems.filter { it.orderId == target.id }
    DispatchOrderDialog(
      order = target,
      items = lineItems,
      state = state,
      onConfirm = { lines, notes ->
        dispatchOrderTarget = null
        onDispatchOrder(target.id, lines, notes)
      },
      onDismiss = { dispatchOrderTarget = null },
    )
  }
}

@Composable
private fun ApproveOrderDialog(
  order: SalesOrderEntity,
  items: List<OrderItemEntity>,
  productNames: Map<Long, String>,
  onConfirm: (Map<Long, Pair<BigDecimal, Long>>) -> Unit,
  onDismiss: () -> Unit,
) {
  val firstItem = items.firstOrNull()
  var qtyText by remember { mutableStateOf(firstItem?.let { DecimalMath.formatQty(it.requestedQty) } ?: "0") }
  var priceRupeesText by remember {
    mutableStateOf(firstItem?.let { DecimalMath.paiseToRupees(it.unitPricePaise).toPlainString() } ?: "50.00")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Verify & Approve ${order.orderNumber}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (firstItem != null) {
          Text(productNames[firstItem.productId] ?: "Product", style = MaterialTheme.typography.titleSmall)
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it },
            label = { Text("Approved Qty (pkts)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
          OutlinedTextField(
            value = priceRupeesText,
            onValueChange = { priceRupeesText = it },
            label = { Text("Verified Price (₹ / pkt)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
        }
        Text("Approval updates order status without deducting finished stock.", style = MaterialTheme.typography.bodySmall, color = Slate500)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val map =
            if (firstItem != null) {
              val q = qtyText.toBigDecimalOrNull() ?: firstItem.requestedQty
              val p = priceRupeesText.toBigDecimalOrNull()?.let { DecimalMath.rupeesToPaise(it) } ?: firstItem.unitPricePaise
              mapOf(firstItem.id to (q to p))
            } else emptyMap()
          onConfirm(map)
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Approve Order") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun DispatchOrderDialog(
  order: SalesOrderEntity,
  items: List<OrderItemEntity>,
  state: ErpUiState,
  onConfirm: (List<DispatchLineInput>, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val firstItem = items.firstOrNull()
  val remaining = firstItem?.let { it.approvedQty.subtract(it.dispatchedQty) } ?: BigDecimal.ZERO
  val avail = firstItem?.let { state.stockBalances[InventoryCategory.FINISHED_GOOD to it.productId] } ?: DecimalMath.ZERO
  val maxAllowed = minOf(remaining, avail)
  var qtyText by remember { mutableStateOf(DecimalMath.formatQty(remaining)) }
  var notes by remember { mutableStateOf("Standard dispatch") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Dispatch ${order.orderNumber}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Remaining on Order: ${DecimalMath.formatQty(remaining)} pkts", style = MaterialTheme.typography.bodySmall)
        Text("Available Finished Stock: ${DecimalMath.formatQty(avail)} pkts", style = MaterialTheme.typography.bodySmall)
        if (remaining > avail) {
          StatusBadge(
            text = "Shortage: ${DecimalMath.formatQty(remaining.subtract(avail))} pkts. Max dispatchable: ${DecimalMath.formatQty(avail)}",
            tone = AlertTone.DANGER,
          )
        }
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it },
          label = { Text("Dispatch Qty (Max ${DecimalMath.formatQty(maxAllowed)})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Vehicle / Dispatch Note") },
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (firstItem != null) {
            val q = qtyText.toBigDecimalOrNull() ?: BigDecimal.ZERO
            onConfirm(listOf(DispatchLineInput(firstItem.productId, q)), notes)
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
      ) { Text("Confirm Dispatch") }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
