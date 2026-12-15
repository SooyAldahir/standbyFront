package dev.standby.domain

import dev.standby.domain.model.WidgetType
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStackCodecTest {

    @Test
    fun serializeAndParse_roundTripPreservesOrder() {
        val original = listOf(WidgetType.Weather, WidgetType.Clock, WidgetType.NextAlarm)
        val serialized = serializeWidgetStack(original)

        assertEquals("Weather,Clock,NextAlarm", serialized)
        assertEquals(original, parseWidgetStack(serialized))
    }

    @Test
    fun parse_ignoresUnknownEntriesBlankTokensAndDuplicates() {
        assertEquals(emptyList<WidgetType>(), parseWidgetStack(""))
        assertEquals(emptyList<WidgetType>(), parseWidgetStack("   "))
        assertEquals(
            listOf(WidgetType.Calendar, WidgetType.Battery),
            parseWidgetStack(" Calendar , Unknown , , Battery , Calendar , LegacyWidget "),
        )
    }

    @Test
    fun toggleAndReorder_modifyStackPredictably() {
        val initial = listOf(WidgetType.Clock, WidgetType.NextAlarm, WidgetType.Battery)

        assertEquals(
            listOf(WidgetType.Clock, WidgetType.Battery),
            toggleWidgetInStack(initial, WidgetType.NextAlarm),
        )
        assertEquals(
            listOf(WidgetType.Clock, WidgetType.NextAlarm, WidgetType.Battery, WidgetType.Weather),
            toggleWidgetInStack(initial, WidgetType.Weather),
        )
        assertEquals(
            listOf(WidgetType.NextAlarm, WidgetType.Clock, WidgetType.Battery),
            moveWidgetUp(initial, WidgetType.NextAlarm),
        )
        assertEquals(initial, moveWidgetUp(initial, WidgetType.Clock))
        assertEquals(initial, moveWidgetUp(initial, WidgetType.Weather))

        assertEquals(
            listOf(WidgetType.Clock, WidgetType.Battery, WidgetType.NextAlarm),
            moveWidgetDown(initial, WidgetType.NextAlarm),
        )
        assertEquals(initial, moveWidgetDown(initial, WidgetType.Battery))
        assertEquals(initial, moveWidgetDown(initial, WidgetType.Weather))
    }
}
