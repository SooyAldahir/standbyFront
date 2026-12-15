package dev.standby.presentation.standby

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.UserSettings
import dev.standby.platform.device.StandbyConditionMonitor
import dev.standby.presentation.theme.StandbyTheme
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** Fullscreen, landscape host for the Standby experience. */
class StandbyActivity : ComponentActivity() {

    private val viewModel: StandbyViewModel by viewModels { StandbyViewModel.Factory }
    private val conditionMonitor by lazy { StandbyConditionMonitor(applicationContext) }
    private val openedAutomatically by lazy {
        intent.getBooleanExtra(EXTRA_OPENED_AUTOMATICALLY, false)
    }

    private var latestSettings: UserSettings? = null
    private var screenOffExpired by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (openedAutomatically) setResult(RESULT_MANUAL_EXIT)
                finish()
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.settings.filterNotNull().collect { settings ->
                        latestSettings = settings
                        applyWindowSettings()
                    }
                }
                if (openedAutomatically) {
                    launch {
                        conditionMonitor.observeUpdates().collect { update ->
                            if (!update.isInitial && !update.condition.isActive) {
                                setResult(RESULT_AUTOMATIC_EXIT)
                                finish()
                            }
                        }
                    }
                }
            }
        }

        setContent {
            StandbyTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val notificationsUiState by viewModel.notificationsUiState.collectAsStateWithLifecycle()
                val activeSettings = settings ?: UserSettings()
                StandbyHostSurface(
                    screenOffDelay = activeSettings.screenOffDelay,
                    timerEnabled = !screenOffExpired,
                    onUserInteraction = {
                        if (screenOffExpired) {
                            screenOffExpired = false
                            applyWindowSettings()
                        }
                    },
                    onScreenOff = {
                        screenOffExpired = true
                        applyWindowSettings()
                    },
                ) {
                    StandbyScreen(
                        settings = activeSettings,
                        musicUiState = viewModel.musicUiState,
                        calendarUiState = viewModel.calendarUiState,
                        notificationsUiState = notificationsUiState,
                        onHideNotification = viewModel::hideNotification,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onStop() {
        clearWindowOverrides()
        super.onStop()
    }

    override fun onDestroy() {
        clearWindowOverrides()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun applyWindowSettings() {
        val settings = latestSettings ?: return
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
            settings.keepScreenOn && !screenOffExpired
        ) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val attributes = window.attributes
        attributes.screenBrightness = if (settings.clockStyle == ClockStyle.Night) {
            NIGHT_SCREEN_BRIGHTNESS
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attributes
    }

    private fun clearWindowOverrides() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val attributes = window.attributes
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = attributes
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        const val EXTRA_OPENED_AUTOMATICALLY = "dev.standby.extra.OPENED_AUTOMATICALLY"
        const val RESULT_MANUAL_EXIT = 41
        const val RESULT_AUTOMATIC_EXIT = 42
        private const val NIGHT_SCREEN_BRIGHTNESS = 0.05f
    }
}
