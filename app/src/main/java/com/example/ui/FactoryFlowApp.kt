package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.StatusBadge
import com.example.ui.screens.AdminOrdersScreen
import com.example.ui.screens.InventoryLedgerScreen
import com.example.ui.screens.InvoicesPaymentsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MastersScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.ProductionAndBomScreen
import com.example.ui.screens.PurchasesScreen
import com.example.ui.screens.ReportsAndAuditScreen
import com.example.ui.screens.SalesmanOrderScreen
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerText
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.SuccessBg
import com.example.ui.theme.SuccessText
import com.example.ui.theme.WorkspaceBg
import com.example.ui.viewmodel.FactoryFlowViewModel
import kotlinx.coroutines.launch

sealed class ErpModule(val route: String, val label: String, val icon: ImageVector) {
  data object Dashboard : ErpModule("dashboard", "Overview", Icons.Default.Dashboard)
  data object SalesmanOrder : ErpModule("salesman_order", "Field Orders", Icons.Default.PointOfSale)
  data object AdminOrders : ErpModule("admin_orders", "Orders", Icons.Default.ShoppingCart)
  data object Production : ErpModule("production", "Production", Icons.Default.Factory)
  data object Purchases : ErpModule("purchases", "Purchases", Icons.Default.Warehouse)
  data object Inventory : ErpModule("inventory", "Inventory", Icons.Default.Inventory)
  data object InvoicesPayments : ErpModule("invoices", "GST & Pay", Icons.Default.ReceiptLong)
  data object Masters : ErpModule("masters", "Masters", Icons.Default.Settings)
  data object Reports : ErpModule("reports", "Reports", Icons.Default.Assessment)
}

fun allowedModulesForRole(role: UserRole): List<ErpModule> =
  when (role) {
    UserRole.OWNER ->
      listOf(
        ErpModule.Dashboard,
        ErpModule.AdminOrders,
        ErpModule.Production,
        ErpModule.Purchases,
        ErpModule.Inventory,
        ErpModule.InvoicesPayments,
        ErpModule.Masters,
        ErpModule.Reports,
      )
    UserRole.SALESMAN -> listOf(ErpModule.SalesmanOrder, ErpModule.Inventory)
    UserRole.FACTORY_ADMIN ->
      listOf(
        ErpModule.AdminOrders,
        ErpModule.InvoicesPayments,
        ErpModule.Inventory,
        ErpModule.Purchases,
        ErpModule.Masters,
        ErpModule.Reports,
      )
    UserRole.PRODUCTION_SUPERVISOR ->
      listOf(ErpModule.Production, ErpModule.Purchases, ErpModule.Inventory, ErpModule.Masters)
    UserRole.ACCOUNTANT_AUDITOR ->
      listOf(ErpModule.Reports, ErpModule.InvoicesPayments, ErpModule.Inventory, ErpModule.Dashboard)
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FactoryFlowApp(viewModel: FactoryFlowViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  if (state.isLoading) {
    Box(modifier = Modifier.fillMaxSize().background(WorkspaceBg), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = BrandIndigo)
        Spacer(modifier = Modifier.height(12.dp))
        Text("Initializing FactoryFlow ERP Database...", style = MaterialTheme.typography.bodyMedium)
      }
    }
    return
  }

  val user = state.currentUser
  if (user == null) {
    LoginScreen(
      users = state.users,
      errorMessage = state.errorMessage,
      onLogin = { u, p -> viewModel.login(u, p) },
      onQuickLogin = { viewModel.quickLoginAs(it) },
    )
    return
  }

  val modules = remember(user.role) { allowedModulesForRole(user.role) }
  val startModule = modules.first()
  val navController = rememberNavController()
  var activeRoute by remember(user.id) { mutableStateOf(startModule.route) }
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  LaunchedEffect(user.id) {
    activeRoute = startModule.route
    navController.navigate(startModule.route) {
      popUpTo(0) { inclusive = true }
      launchSingleTop = true
    }
  }

  fun navigateTo(route: String) {
    activeRoute = route
    navController.navigate(route) {
      popUpTo(startModule.route) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BackHandler(enabled = activeRoute != startModule.route) {
    navigateTo(startModule.route)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWideScreen = maxWidth >= 700.dp

    val scaffoldBody: @Composable () -> Unit = {
      Scaffold(
        containerColor = WorkspaceBg,
        topBar = {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Slate900, titleContentColor = Color.White),
            navigationIcon = {
              if (!isWideScreen && modules.size > 4) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                  Icon(Icons.Default.Menu, contentDescription = "Open module menu", tint = Color.White)
                }
              }
            },
            title = {
              Column {
                Text(
                  text = modules.firstOrNull { it.route == activeRoute }?.label ?: "FactoryFlow",
                  style = MaterialTheme.typography.titleMedium,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${user.fullName} • ${user.role.displayName}",
                  style = MaterialTheme.typography.labelSmall,
                  color = BrandAmber,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            },
            actions = {
              if (user.role == UserRole.ACCOUNTANT_AUDITOR) {
                StatusBadge(text = "READ-ONLY", tone = AlertTone.DANGER)
                Spacer(modifier = Modifier.width(6.dp))
              }
              IconButton(
                onClick = { viewModel.logout() },
                modifier = Modifier.testTag("logout_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Switch User / Sign Out", tint = Color.White)
              }
            },
          )
        },
        bottomBar = {
          if (!isWideScreen) {
            NavigationBar(
              containerColor = Color.White,
              windowInsets = WindowInsets.navigationBars,
            ) {
              modules.take(4).forEach { mod ->
                NavigationBarItem(
                  selected = activeRoute == mod.route,
                  onClick = { navigateTo(mod.route) },
                  icon = { Icon(mod.icon, contentDescription = mod.label) },
                  label = { Text(mod.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (isWideScreen) {
            NavigationRail(
              containerColor = Slate900,
              contentColor = Color.White,
              modifier = Modifier.fillMaxHeight(),
            ) {
              Spacer(modifier = Modifier.height(8.dp))
              modules.forEach { mod ->
                NavigationRailItem(
                  selected = activeRoute == mod.route,
                  onClick = { navigateTo(mod.route) },
                  icon = { Icon(mod.icon, contentDescription = mod.label) },
                  label = { Text(mod.label, maxLines = 1) },
                  colors =
                    NavigationRailItemDefaults.colors(
                      selectedIconColor = Color.White,
                      selectedTextColor = BrandAmber,
                      indicatorColor = Slate800,
                      unselectedIconColor = Color.White.copy(alpha = 0.7f),
                      unselectedTextColor = Color.White.copy(alpha = 0.7f),
                    ),
                )
              }
            }
          }

          Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.TopCenter,
          ) {
            Column(modifier = Modifier.widthIn(max = 1040.dp).fillMaxSize()) {
              // Operational feedback banner
              val banner = state.errorMessage ?: state.bannerMessage
              if (!banner.isNullOrBlank()) {
                val isErr = state.errorMessage != null
                Surface(
                  color = if (isErr) DangerBg else SuccessBg,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = banner,
                      color = if (isErr) DangerText else SuccessText,
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.clearMessages() }) {
                      Icon(
                        Icons.Default.Close,
                        contentDescription = "Dismiss message",
                        tint = if (isErr) DangerText else SuccessText,
                      )
                    }
                  }
                }
              }

              NavHost(
                navController = navController,
                startDestination = startModule.route,
                modifier = Modifier.weight(1f),
              ) {
                composable(ErpModule.Dashboard.route) {
                  OwnerDashboardScreen(
                    state = state,
                    onResetToOpening = { viewModel.resetToOpeningState() },
                    onRunFullBenchmark = { viewModel.resetAndRunBenchmark() },
                  )
                }
                composable(ErpModule.SalesmanOrder.route) {
                  SalesmanOrderScreen(
                    state = state,
                    onSubmitOrder = { custId, items, notes -> viewModel.submitOrder(custId, items, notes) },
                  )
                }
                composable(ErpModule.AdminOrders.route) {
                  AdminOrdersScreen(
                    state = state,
                    onApproveOrder = { id, edits -> viewModel.approveOrder(id, edits) },
                    onRejectOrder = { id, reason -> viewModel.rejectOrder(id, reason) },
                    onCreateGstInvoice = { id -> viewModel.createGstInvoice(id) },
                    onDispatchOrder = { id, lines, notes -> viewModel.dispatchOrder(id, lines, notes) },
                  )
                }
                composable(ErpModule.Production.route) {
                  ProductionAndBomScreen(
                    state = state,
                    onStartRun = { pid, batch, issues -> viewModel.startProductionRun(pid, batch, issues) },
                    onRecordOutput = { rid, good, dmg, ctns -> viewModel.recordProductionOutput(rid, good, dmg, ctns) },
                    onAddOverheads = { rid, lab, gas -> viewModel.addProductionOverheads(rid, lab, gas) },
                    onCreateBomVersion = { pid, yld, tol, items, notes ->
                      viewModel.createBomVersion(pid, yld, tol, items, notes)
                    },
                  )
                }
                composable(ErpModule.Purchases.route) {
                  PurchasesScreen(
                    state = state,
                    onRecordPurchase = { sid, ref, lines -> viewModel.recordPurchase(sid, ref, lines) },
                  )
                }
                composable(ErpModule.Inventory.route) {
                  InventoryLedgerScreen(state = state)
                }
                composable(ErpModule.InvoicesPayments.route) {
                  InvoicesPaymentsScreen(
                    state = state,
                    onRecordPayment = { iid, amt, mode, ref -> viewModel.recordPayment(iid, amt, mode, ref) },
                    onCancelInvoiceWithCreditNote = { iid, reason -> viewModel.cancelInvoiceByCreditNote(iid, reason) },
                    onExportInvoicePdf = { inv -> viewModel.exportAndShareInvoicePdf(context, inv) },
                  )
                }
                composable(ErpModule.Masters.route) {
                  MastersScreen(
                    state = state,
                    onSaveCustomer = { viewModel.saveCustomer(it) },
                    onSaveSupplier = { viewModel.saveSupplier(it) },
                    onSaveProduct = { viewModel.saveProduct(it) },
                    onSaveRawMaterial = { viewModel.saveRawMaterial(it) },
                    onSavePackaging = { viewModel.savePackagingMaterial(it) },
                  )
                }
                composable(ErpModule.Reports.route) {
                  ReportsAndAuditScreen(
                    state = state,
                    buildReport = { type, from, to -> viewModel.buildReport(type, from, to) },
                    onExportReport = { table, asPdf, range ->
                      viewModel.exportAndShareReport(context, table, asPdf, range)
                    },
                  )
                }
              }
            }
          }
        }
      }
    }

    if (!isWideScreen && modules.size > 4) {
      ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
          ModalDrawerSheet(drawerContainerColor = Slate900, modifier = Modifier.width(260.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text("FactoryFlow ERP", style = MaterialTheme.typography.titleLarge, color = Color.White)
              Text(user.role.displayName, style = MaterialTheme.typography.bodySmall, color = BrandAmber)
            }
            HorizontalDivider(color = Slate700)
            Spacer(modifier = Modifier.height(8.dp))
            modules.forEach { mod ->
              NavigationDrawerItem(
                label = { Text(mod.label) },
                selected = activeRoute == mod.route,
                onClick = {
                  scope.launch { drawerState.close() }
                  navigateTo(mod.route)
                },
                icon = { Icon(mod.icon, contentDescription = mod.label) },
                colors =
                  NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = Slate800,
                    selectedTextColor = BrandAmber,
                    selectedIconColor = Color.White,
                    unselectedContainerColor = Color.Transparent,
                    unselectedTextColor = Color.White.copy(alpha = 0.85f),
                    unselectedIconColor = Color.White.copy(alpha = 0.85f),
                  ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
              )
            }
          }
        },
        content = scaffoldBody,
      )
    } else {
      scaffoldBody()
    }
  }
}
