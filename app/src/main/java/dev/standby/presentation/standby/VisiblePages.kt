package dev.standby.presentation.standby

import dev.standby.domain.model.UserSettings

enum class StandbyPage { Widgets, Clock, Photos, Music, Calendar, Notifications }

/** Module pages always follow the product's fixed order; Clock is always present. */
fun visiblePages(settings: UserSettings): List<StandbyPage> = buildList {
    if (settings.showWidgets) add(StandbyPage.Widgets)
    add(StandbyPage.Clock)
    if (settings.showPhotos) add(StandbyPage.Photos)
    if (settings.showMusic) add(StandbyPage.Music)
    if (settings.showCalendar) add(StandbyPage.Calendar)
    if (settings.showNotifications) add(StandbyPage.Notifications)
}

/** Standby always opens on the Clock page even when Widgets sits to its left. */
fun initialPageIndex(pages: List<StandbyPage>): Int =
    pages.indexOf(StandbyPage.Clock).coerceAtLeast(0)

/**
 * Whether page [index] is visible given the pager's [current] and [target] pages.
 * While [screenBlanked] is true, every page is reported invisible so animations, timers,
 * and external listeners stop underneath the black overlay.
 */
fun isPageVisible(
    current: Int,
    target: Int,
    index: Int,
    screenBlanked: Boolean,
): Boolean = index >= 0 && !screenBlanked && (current == index || target == index)
