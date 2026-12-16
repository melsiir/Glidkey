package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keyboard.theme.KeyboardThemePresets
import com.example.studio.AppearanceScreen
import com.example.studio.PlaygroundScreen
import com.example.studio.SettingsScreen
import com.example.studio.StudioViewModel
import com.example.studio.isStudioDarkSurface
import com.example.ui.theme.GlideKeyStudioTheme

private enum class StudioTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  PLAYGROUND("Keyboard", Icons.Filled.Keyboard, Icons.Outlined.Keyboard, "nav_playground"),
  THEMES("Appearance", Icons.Filled.ColorLens, Icons.Outlined.ColorLens, "nav_themes"),
  SETTINGS("Settings", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_settings"),
}

class MainActivity : ComponentActivity() {
  private val micPermissionRequestCounter = mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC_PERMISSION, false) == true) {
      micPermissionRequestCounter.intValue += 1
    }
    setContent {
      val studioViewModel: StudioViewModel = viewModel()
      val settings by studioViewModel.settings.collectAsState()
      val effectiveDark = settings.resolveEffectiveDark(isSystemInDarkTheme())
      val useDynamic = settings.selectedThemeId == KeyboardThemePresets.MATERIAL_YOU_ID
      GlideKeyStudioTheme(darkTheme = effectiveDark, dynamicColor = useDynamic) {
        GlideKeyStudioApp(
          studioViewModel = studioViewModel,
          micPermissionRequestTrigger = micPermissionRequestCounter.intValue,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(EXTRA_REQUEST_MIC_PERMISSION, false)) {
      micPermissionRequestCounter.intValue += 1
    }
  }

  companion object {
    const val EXTRA_REQUEST_MIC_PERMISSION = "extra_request_mic_permission"
  }
}

@Composable
fun GlideKeyStudioApp(
  studioViewModel: StudioViewModel = viewModel(),
  micPermissionRequestTrigger: Int = 0,
) {
  var currentTab by rememberSaveable { mutableStateOf(StudioTab.PLAYGROUND) }
  var settingsResetTrigger by rememberSaveable { mutableIntStateOf(0) }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      studioViewModel.refreshMicPermission()
    }

  LaunchedEffect(micPermissionRequestTrigger) {
    if (micPermissionRequestTrigger > 0) {
      if (!studioViewModel.hasMicPermission()) {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
      } else {
        studioViewModel.refreshMicPermission()
      }
    }
  }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    studioViewModel.refreshImeStatus()
    studioViewModel.syncSystemClipboard()
    studioViewModel.refreshMicPermission()
  }

  BackHandler(enabled = currentTab != StudioTab.PLAYGROUND) {
    currentTab = StudioTab.PLAYGROUND
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    if (useRail) {
      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            StudioTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = {
                  if (tab == StudioTab.SETTINGS && currentTab == StudioTab.SETTINGS) {
                    settingsResetTrigger++
                  }
                  currentTab = tab
                },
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
            TabContent(
              tab = currentTab,
              viewModel = studioViewModel,
              settingsResetTrigger = settingsResetTrigger,
              onOpenAppearance = { currentTab = StudioTab.THEMES },
            )
          }
        }
      }
    } else {
      Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        bottomBar = {
          IosLiquidGlassBottomBar(
            currentTab = currentTab,
            onSelectTab = { tab ->
              if (tab == StudioTab.SETTINGS && currentTab == StudioTab.SETTINGS) {
                settingsResetTrigger++
              }
              currentTab = tab
            },
          )
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          TabContent(
            tab = currentTab,
            viewModel = studioViewModel,
            settingsResetTrigger = settingsResetTrigger,
            onOpenAppearance = { currentTab = StudioTab.THEMES },
          )
        }
      }
    }
  }
}

@Composable
private fun IosLiquidGlassBottomBar(
  currentTab: StudioTab,
  onSelectTab: (StudioTab) -> Unit,
) {
  val isDark = isStudioDarkSurface()
  val barBgColors =
    if (isDark) {
      listOf(Color(0xFF1F1F23).copy(alpha = 0.94f), Color(0xFF161619).copy(alpha = 0.96f))
    } else {
      listOf(Color(0xFFFFFFFF).copy(alpha = 0.93f), Color(0xFFF6F6FA).copy(alpha = 0.96f))
    }
  val borderColor =
    if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
  val pillHighlightColor =
    if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF007AFF).copy(alpha = 0.11f)

  val tabs = StudioTab.entries
  val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
      .padding(horizontal = 20.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .widthIn(max = 460.dp)
        .fillMaxWidth()
        .height(62.dp)
        .shadow(
          elevation = if (isDark) 12.dp else 10.dp,
          shape = CircleShape,
          clip = false,
          ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.12f),
          spotColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.16f),
        )
        .clip(CircleShape)
        .background(Brush.verticalGradient(barBgColors))
        .border(0.75.dp, borderColor, CircleShape)
        .padding(4.dp),
    ) {
      val tabWidth = maxWidth / tabs.size
      val pillOffset by animateDpAsState(
        targetValue = tabWidth * selectedIndex,
        animationSpec = spring(
          dampingRatio = 0.82f,
          stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_tab_pill_offset",
      )

      Box(
        modifier = Modifier
          .offset(x = pillOffset)
          .width(tabWidth)
          .fillMaxHeight()
          .clip(CircleShape)
          .background(pillHighlightColor),
      )

      Row(modifier = Modifier.fillMaxSize()) {
        tabs.forEach { tab ->
          val selected = tab == currentTab
          val tint by animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(180),
            label = "ios_tab_tint",
          )

          Column(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onSelectTab(tab) },
              )
              .testTag(tab.testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
              contentDescription = tab.label,
              tint = tint,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = tab.label,
              fontSize = 11.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = tint,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TabContent(
  tab: StudioTab,
  viewModel: StudioViewModel,
  settingsResetTrigger: Int,
  onOpenAppearance: () -> Unit,
) {
  when (tab) {
    StudioTab.PLAYGROUND -> PlaygroundScreen(viewModel = viewModel)
    StudioTab.THEMES -> AppearanceScreen(viewModel = viewModel)
    StudioTab.SETTINGS ->
      SettingsScreen(
        viewModel = viewModel,
        resetTrigger = settingsResetTrigger,
        onOpenAppearance = onOpenAppearance,
      )
  }
}
