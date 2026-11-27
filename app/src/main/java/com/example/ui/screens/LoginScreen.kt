package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.UserEntity
import com.example.domain.model.UserRole
import com.example.ui.components.AlertTone
import com.example.ui.components.ErpCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerText
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.ui.theme.WorkspaceBg

@Composable
fun LoginScreen(
  users: List<UserEntity>,
  errorMessage: String?,
  onLogin: (String, String) -> Unit,
  onQuickLogin: (UserEntity) -> Unit,
) {
  var username by remember { mutableStateOf("owner") }
  var password by remember { mutableStateOf("demo123") }

  Box(
    modifier = Modifier.fillMaxSize().background(WorkspaceBg),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 560.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Brand Header
      Surface(
        color = Slate900,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(20.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Image(
            painter = painterResource(id = R.drawable.factoryflow_icon_clean),
            contentDescription = "FactoryFlow emblem",
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
          )
          Spacer(modifier = Modifier.width(14.dp))
          Column {
            Text(
              text = "FactoryFlow ERP",
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = "Order-to-Audit Manufacturing System • Tamil Nadu",
              style = MaterialTheme.typography.bodySmall,
              color = BrandAmber,
            )
          }
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          color = DangerBg,
          shape = MaterialTheme.shapes.small,
          border = BorderStroke(1.dp, DangerText.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errorMessage,
            color = DangerText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      // Standard Credentials Card
      ErpCard {
        Text(
          text = "Sign In",
          style = MaterialTheme.typography.titleMedium,
          color = Slate900,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text("Username") },
          leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("login_username_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text("Password") },
          leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = { onLogin(username, password) },
          colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit_button"),
        ) {
          Text("Sign In to Workspace")
        }
      }

      // Demo Role Switcher
      ErpCard {
        Text(
          text = "Seeded Test Role Accounts",
          style = MaterialTheme.typography.titleMedium,
          color = Slate900,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Tap any account for instant role-enforced access (password: demo123).",
          style = MaterialTheme.typography.bodySmall,
          color = Slate500,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          users.forEach { user ->
            val tone =
              when (user.role) {
                UserRole.OWNER -> AlertTone.INFO
                UserRole.SALESMAN -> AlertTone.SUCCESS
                UserRole.FACTORY_ADMIN -> AlertTone.WARNING
                UserRole.PRODUCTION_SUPERVISOR -> AlertTone.NEUTRAL
                UserRole.ACCOUNTANT_AUDITOR -> AlertTone.DANGER
              }
            Card(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onQuickLogin(user) }
                  .testTag("quick_login_${user.username}"),
              colors = CardDefaults.cardColors(containerColor = WorkspaceBg),
              border = BorderStroke(1.dp, Slate200),
              shape = MaterialTheme.shapes.small,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = user.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                  )
                  Text(
                    text = "user: ${user.username} • pass: ${user.passwordPlainForDemo}",
                    style = MonoNumberStyle.copy(color = Slate500),
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(text = user.role.displayName, tone = tone)
              }
            }
          }
        }
      }
    }
  }
}
