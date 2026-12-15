package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.studio.PlaygroundScreen
import com.example.studio.SettingsScreen
import com.example.studio.StudioViewModel
import com.example.studio.ThemesScreen
import com.example.ui.theme.GlideKeyStudioTheme

private enum class StudioTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  PLAYGROUND("Keyboard", Icons.Filled.Keyboard, Icons.Outlined.Keyboard, "nav_playground"),
  THEMES("Themes", Icons.Filled.ColorLens, Icons.Outlined.ColorLens, "nav_themes"),
  SETTINGS("Settings", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_settings"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val studioViewModel: StudioViewModel = viewModel()
      val settings by studioViewModel.settings.collectAsState()
      val effectiveDark = settings.resolveEffectiveDark(isSystemInDarkTheme())
      val useDynamic = settings.selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID
      GlideKeyStudioTheme(darkTheme = effectiveDark, dynamicColor = useDynamic) {
        GlideKeyStudioApp(studioViewModel = studioViewModel)
      }
    }
  }
}

@Composable
fun GlideKeyStudioApp(studioViewModel: StudioViewModel = viewModel()) {
  var currentTab by rememberSaveable { mutableStateOf(StudioTab.PLAYGROUND) }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    studioViewModel.refreshImeStatus()
  }

  BackHandler(enabled = currentTab != StudioTab.PLAYGROUND) {
    currentTab = StudioTab.PLAYGROUND
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    if (useRail) {
      Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          NavigationRail {
            StudioTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
          Box(modifier = Modifier.weight(1f)) {
            TabContent(currentTab, studioViewModel)
          }
        }
      }
    } else {
      Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
          NavigationBar {
            StudioTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          TabContent(currentTab, studioViewModel)
        }
      }
    }
  }
}

@Composable
private fun TabContent(
  tab: StudioTab,
  viewModel: StudioViewModel,
) {
  when (tab) {
    StudioTab.PLAYGROUND -> PlaygroundScreen(viewModel = viewModel)
    StudioTab.THEMES -> ThemesScreen(viewModel = viewModel)
    StudioTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
  }
}
