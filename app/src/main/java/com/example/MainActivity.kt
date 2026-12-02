package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.Web2ApkRootScreen
import com.example.ui.theme.Web2ApkProTheme
import com.example.ui.viewmodel.Web2ApkViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: Web2ApkViewModel = viewModel()
      val settings by viewModel.settings.collectAsStateWithLifecycle()
      Web2ApkProTheme(darkTheme = settings.darkMode) {
        Web2ApkRootScreen(viewModel = viewModel)
      }
    }
  }
}
