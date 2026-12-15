package dev.standby.domain.model

enum class WidgetType {
    Clock,
    Calendar,
    Weather,
    Battery,
    NextAlarm,
}

val DEFAULT_LEFT_WIDGET_STACK: List<WidgetType> = listOf(
    WidgetType.Clock,
    WidgetType.NextAlarm,
    WidgetType.Battery,
)

val DEFAULT_RIGHT_WIDGET_STACK: List<WidgetType> = listOf(
    WidgetType.Weather,
    WidgetType.Calendar,
)
