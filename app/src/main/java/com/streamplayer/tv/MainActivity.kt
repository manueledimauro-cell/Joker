package com.streamplayer.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import com.streamplayer.tv.ui.theme.JollyColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.streamplayer.tv.ui.screens.BrowseScreen
import com.streamplayer.tv.ui.screens.HomeScreen
import com.streamplayer.tv.ui.screens.LoginScreen
import com.streamplayer.tv.ui.screens.SeriesDetailScreen
import com.streamplayer.tv.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                val vm: MainViewModel = viewModel()
                AppRoot(vm)
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    val screen = vm.current
    BackHandler(enabled = vm.canGoBack) { vm.back() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(JollyColors.backgroundBrush),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        when (screen) {
            is Screen.Login -> LoginScreen(vm)
            is Screen.Home -> HomeScreen(vm)
            is Screen.Browse -> BrowseScreen(vm, screen.section)
            is Screen.SeriesDetail -> SeriesDetailScreen(vm, screen.item)
        }
    }
}
