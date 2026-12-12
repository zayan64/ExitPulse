package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppThemeMode
import com.example.ui.ExitPulseApp
import com.example.ui.ExitPulseViewModel
import com.example.ui.theme.ExitPulseTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: ExitPulseViewModel = viewModel()
      val uiState by vm.uiState.collectAsStateWithLifecycle()
      val systemDark = isSystemInDarkTheme()
      val isDark = when (uiState.preferences.appThemeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
      }
      ExitPulseTheme(darkTheme = isDark) {
        ExitPulseApp(
          viewModel = vm,
          isDarkTheme = isDark,
          onToggleTheme = { vm.toggleAppTheme(isDark) },
        )
      }
    }
  }
}
