package dev.standby.presentation.standby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.standby.platform.device.TimeTickSource
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Composable
fun rememberCurrentDateTime(
    isVisible: Boolean,
    nowOverride: LocalDateTime? = null,
): LocalDateTime {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val timeFlow = remember(context, isVisible, isInspection, nowOverride) {
        when {
            nowOverride != null -> flowOf(nowOverride)
            !isVisible || isInspection -> flowOf(LocalDateTime.now())
            else -> TimeTickSource.observe(context).map { instant ->
                instant.atZone(ZoneId.systemDefault()).toLocalDateTime()
            }
        }
    }
    return timeFlow.collectAsStateWithLifecycle(
        initialValue = nowOverride ?: LocalDateTime.now(),
        minActiveState = Lifecycle.State.STARTED,
    ).value
}
