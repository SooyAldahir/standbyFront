package dev.standby.presentation.standby

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth

/** Measures its child with swapped dimensions, then rotates the full landscape canvas in place. */
fun Modifier.rotatedLandscape(rotationDegrees: Int): Modifier {
    require(rotationDegrees == 90 || rotationDegrees == -90) {
        "Landscape content must rotate by 90 or -90 degrees"
    }
    return layout { measurable, constraints ->
        val childConstraints = Constraints(
            minWidth = 0,
            maxWidth = constraints.maxHeight,
            minHeight = 0,
            maxHeight = constraints.maxWidth,
        )
        val placeable = measurable.measure(childConstraints)
        val width = constraints.constrainWidth(placeable.height)
        val height = constraints.constrainHeight(placeable.width)

        layout(width, height) {
            placeable.placeWithLayer(
                x = (width - placeable.width) / 2,
                y = (height - placeable.height) / 2,
            ) {
                rotationZ = rotationDegrees.toFloat()
            }
        }
    }
}
