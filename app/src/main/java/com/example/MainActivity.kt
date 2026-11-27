package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.FactoryFlowApp
import com.example.ui.theme.FactoryFlowTheme
import com.example.ui.viewmodel.FactoryFlowViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      FactoryFlowTheme {
        val vm: FactoryFlowViewModel = viewModel()
        FactoryFlowApp(viewModel = vm)
      }
    }
  }
}
