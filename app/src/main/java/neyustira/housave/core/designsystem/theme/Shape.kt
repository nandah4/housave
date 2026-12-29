package neyustira.housave.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object HousaveRadius {
    val SmallControl = 8.dp
    val Thumbnail = 12.dp
    val Input = 12.dp
    val AccordionCard = 16.dp
    val Card = 18.dp
    val SegmentedThumb = 9.dp
    val SegmentedTrack = 12.dp
}

val HousaveShapes = Shapes(
    extraSmall = RoundedCornerShape(HousaveRadius.SmallControl),
    small = RoundedCornerShape(HousaveRadius.Thumbnail),
    medium = RoundedCornerShape(HousaveRadius.Input),
    large = RoundedCornerShape(HousaveRadius.Card),
    extraLarge = RoundedCornerShape(HousaveRadius.SegmentedTrack)
)
