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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.InvoiceEntity
import com.example.domain.model.DecimalMath
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.DangerText
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.viewmodel.ErpUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InvoicesPaymentsScreen(
  state: ErpUiState,
  onRecordPayment: (invoiceId: Long, amountPaise: Long, mode: String, refNo: String) -> Unit,
  onCancelInvoiceWithCreditNote: (invoiceId: Long, reason: String) -> Unit,
  onExportInvoicePdf: (InvoiceEntity) -> Unit,
) {
  val context = LocalContext.current
  val canTransact = state.currentUser?.role in listOf(UserRole.OWNER, UserRole.FACTORY_ADMIN)
  val custById = state.customers.associateBy { it.id }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  var paymentTarget by remember { mutableStateOf<InvoiceEntity?>(null) }
  var creditNoteTarget by remember { mutableStateOf<InvoiceEntity?>(null) }

  Column(
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SectionHeader(
      title = "GST Invoices & Customer Payments",
      subtitle = "Intra-state CGST+SGST (2.5% + 2.5%) & Inter-state IGST (5%) • Immutable Credit Note workflow",
    )

    if (state.invoices.isEmpty()) {
      ErpCard { Text("No GST invoices generated yet.", color = Slate500) }
    } else {
      state.invoices.forEach { inv ->
        val cust = custById[inv.customerId]
        val payments = state.payments.filter { it.invoiceId == inv.id }
        val paidPaise = payments.sumOf { it.amountPaise }
        val outstandingPaise = inv.totalAmountPaise - paidPaise

        ErpCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${inv.invoiceNumber} • ${cust?.name ?: "Customer"}", style = MaterialTheme.typography.titleMedium)
              Text(
                "${dateFmt.format(Date(inv.invoiceDate))} • POS: ${inv.placeOfSupplyState} • GSTIN: ${inv.customerGstin}",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500,
              )
            }
            StatusBadge(
              text = inv.status.label,
              tone = if (inv.status == InvoiceStatus.POSTED) AlertTone.INFO else AlertTone.DANGER,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Taxable Value", style = MaterialTheme.typography.bodySmall, color = Slate500)
            Text(DecimalMath.formatPaise(inv.taxableAmountPaise), style = MonoNumberStyle)
          }
          if (inv.igstPaise > 0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("IGST (5.0%)", style = MaterialTheme.typography.bodySmall, color = Slate500)
              Text(DecimalMath.formatPaise(inv.igstPaise), style = MonoNumberStyle)
            }
          } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("CGST (2.5%) + SGST (2.5%)", style = MaterialTheme.typography.bodySmall, color = Slate500)
              Text(
                "${DecimalMath.formatPaise(inv.cgstPaise)} + ${DecimalMath.formatPaise(inv.sgstPaise)}",
                style = MonoNumberStyle,
              )
            }
          }
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate200)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Invoice Total", style = MaterialTheme.typography.titleSmall)
            Text(DecimalMath.formatPaise(inv.totalAmountPaise), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Received: ${DecimalMath.formatPaise(paidPaise)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
            Text(
              "Outstanding: ${DecimalMath.formatPaise(outstandingPaise)}",
              style = MonoNumberStyle.copy(
                fontWeight = FontWeight.Bold,
                color = if (outstandingPaise > 0) DangerText else BrandIndigo,
              ),
            )
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { onExportInvoicePdf(inv) },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Icon(Icons.Default.PictureAsPdf, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("PDF Invoice")
            }
            if (canTransact && inv.status == InvoiceStatus.POSTED && outstandingPaise > 0) {
              Button(
                onClick = { paymentTarget = inv },
                colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                modifier = Modifier.weight(1f).height(48.dp),
              ) { Text("Record Payment") }
            }
          }
          if (canTransact && inv.status == InvoiceStatus.POSTED && paidPaise == 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
              onClick = { creditNoteTarget = inv },
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Cancel via Credit Note", color = DangerText) }
          }
        }
      }
    }

    if (state.payments.isNotEmpty()) {
      ErpCard {
        Text("Payment Ledger", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        state.payments.forEach { p ->
          Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text("${p.paymentNumber} • ${custById[p.customerId]?.name ?: ""}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
              Text("${p.paymentMode} (${p.referenceNo}) • ${dateFmt.format(Date(p.paymentDate))}", style = MaterialTheme.typography.bodySmall, color = Slate500)
            }
            Text(DecimalMath.formatPaise(p.amountPaise), style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold))
          }
          HorizontalDivider(color = Slate200)
        }
      }
    }
  }

  paymentTarget?.let { inv ->
    val paid = state.payments.filter { it.invoiceId == inv.id }.sumOf { it.amountPaise }
    val due = inv.totalAmountPaise - paid
    var amountText by remember { mutableStateOf(DecimalMath.paiseToRupees(due).toPlainString()) }
    var mode by remember { mutableStateOf("UPI / NEFT") }
    var refNo by remember { mutableStateOf("UTR-${System.currentTimeMillis() % 100000}") }

    AlertDialog(
      onDismissRequest = { paymentTarget = null },
      title = { Text("Record Payment (${inv.invoiceNumber})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Outstanding: ${DecimalMath.formatPaise(due)}", style = MaterialTheme.typography.bodySmall, color = Slate500)
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          )
          OutlinedTextField(value = mode, onValueChange = { mode = it }, label = { Text("Payment Mode") })
          OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Reference / UTR #") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val paise = amountText.toBigDecimalOrNull()?.let { DecimalMath.rupeesToPaise(it) } ?: 0L
            paymentTarget = null
            onRecordPayment(inv.id, paise, mode, refNo)
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
        ) { Text("Post Payment") }
      },
      dismissButton = { OutlinedButton(onClick = { paymentTarget = null }) { Text("Cancel") } },
    )
  }

  creditNoteTarget?.let { inv ->
    var reason by remember { mutableStateOf("Billing correction") }
    AlertDialog(
      onDismissRequest = { creditNoteTarget = null },
      title = { Text("Issue Credit Note for ${inv.invoiceNumber}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Posted invoices are never deleted. Cancelling issues a Credit Note (${"CN-${inv.invoiceNumber}"}).", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            creditNoteTarget = null
            onCancelInvoiceWithCreditNote(inv.id, reason)
          },
          colors = ButtonDefaults.buttonColors(containerColor = DangerText),
        ) { Text("Issue Credit Note") }
      },
      dismissButton = { OutlinedButton(onClick = { creditNoteTarget = null }) { Text("Cancel") } },
    )
  }
}
