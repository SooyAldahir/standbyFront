package dev.standby.presentation.standby

import dev.standby.domain.model.UserSettings

enum class StandbyPage { Clock, Music, Calendar, Notifications }

/** Module pages always follow the product's fixed order; Clock is always present. */
fun visiblePages(settings: UserSettings): List<StandbyPage> = buildList {
    add(StandbyPage.Clock)
    if (settings.showMusic) add(StandbyPage.Music)
    if (settings.showCalendar) add(StandbyPage.Calendar)
    if (settings.showNotifications) add(StandbyPage.Notifications)
}
