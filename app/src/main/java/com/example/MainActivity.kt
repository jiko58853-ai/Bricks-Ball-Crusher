package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.model.AppScreen
import com.example.game.ui.GameScreen
import com.example.game.ui.LevelSelectScreen
import com.example.game.ui.MainMenuScreen
import com.example.game.ui.SettingsScreen
import com.example.game.viewmodel.GameViewModel
import com.example.ui.theme.PrismBreakerTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PrismBreakerTheme {
        val vm: GameViewModel = viewModel()
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_PAUSE -> vm.onLifecyclePause()
              Lifecycle.Event.ON_RESUME -> vm.onLifecycleResume()
              else -> Unit
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Crossfade(
          targetState = vm.currentScreen,
          animationSpec = tween(220),
          label = "screen_crossfade",
        ) { screen ->
          when (screen) {
            AppScreen.MENU -> MainMenuScreen(vm)
            AppScreen.LEVEL_SELECT -> LevelSelectScreen(vm)
            AppScreen.GAME -> GameScreen(vm)
            AppScreen.SETTINGS -> SettingsScreen(vm)
          }
        }
      }
    }
  }
}
