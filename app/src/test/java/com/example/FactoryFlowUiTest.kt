package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.db.UserEntity
import com.example.domain.model.UserRole
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.FactoryFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FactoryFlowUiTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `login screen renders all seeded role quick-login cards and triggers login`() {
    val users =
      listOf(
        UserEntity(1, "owner", "Sundaramurthy K", UserRole.OWNER, "owner@factoryflow.in", "demo123"),
        UserEntity(2, "salesman_a", "Karthik R", UserRole.SALESMAN, "karthik@factoryflow.in", "demo123"),
        UserEntity(3, "admin", "Meenakshi S", UserRole.FACTORY_ADMIN, "admin@factoryflow.in", "demo123"),
        UserEntity(4, "auditor", "Lakshmi CPA", UserRole.ACCOUNTANT_AUDITOR, "audit@factoryflow.in", "demo123"),
      )
    var selectedUser: UserEntity? = null

    composeTestRule.setContent {
      FactoryFlowTheme {
        LoginScreen(
          users = users,
          errorMessage = null,
          onLogin = { _, _ -> },
          onQuickLogin = { selectedUser = it },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("login_submit_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_login_salesman_a").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals("salesman_a", selectedUser?.username)
  }
}
