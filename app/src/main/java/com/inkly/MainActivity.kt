package com.inkly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inkly.ui.AppViewModel
import com.inkly.ui.InklyNav
import com.inkly.ui.theme.InklyTheme

class MainActivity : ComponentActivity() {

    private val sharedText = mutableStateOf<String?>(null)
    private val routeState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        routeState.value = intent?.getStringExtra("route")
        setContent {
            val vm: AppViewModel = viewModel(factory = AppViewModel.factory(application))
            val themeMode by vm.themeMode.collectAsState()
            val dark = when (themeMode) {
                0 -> isSystemInDarkTheme()
                1 -> false
                else -> true
            }
            LaunchedEffect(sharedText.value) {
                sharedText.value?.let {
                    vm.importShared(it)
                    sharedText.value = null
                }
            }
            InklyTheme(dark = dark) {
                InklyNav(vm, initialRoute = routeState.value ?: "notes")
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        routeState.value = intent?.getStringExtra("route")
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let {
                sharedText.value = it
            }
        }
    }
}
