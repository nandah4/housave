package neyustira.housave.feature.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import neyustira.housave.MainActivity
import neyustira.housave.R
import neyustira.housave.core.common.DeepLinkConstants
import neyustira.housave.core.designsystem.theme.HousaveColors
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.repository.ItemRepository

/**
 * Jetpack Glance home screen widget mirroring the Housave Warm Neutral + Deep Brown
 * visual system. Reads live pinned items through [ItemRepository] via a Hilt [EntryPoint].
 */
class HousaveGlanceWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun itemRepository(): ItemRepository
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val pinnedItems = entryPoint.itemRepository()
            .observePinnedItems()
            .first()
            .take(MAX_PINNED_ITEMS)

        provideContent {
            WidgetContent(context = context, pinnedItems = pinnedItems)
        }
    }

    @androidx.compose.runtime.Composable
    private fun WidgetContent(
        context: Context,
        pinnedItems: List<ItemWithDetails>
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(HousaveColors.Background)
                .cornerRadius(16.dp)
                .padding(12.dp)
        ) {
            // Top quick-action row: Search pill, Add Item (+), Scan QR
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(48.dp)
                        .background(HousaveColors.Surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 12.dp)
                        .clickable(
                            actionStartActivity(
                                createWidgetIntent(context, DeepLinkConstants.WIDGET_ACTION_SEARCH)
                            )
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_search),
                        contentDescription = context.getString(R.string.widget_search_cd),
                        modifier = GlanceModifier.size(18.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = context.getString(R.string.widget_search_hint),
                        style = TextStyle(
                            color = ColorProvider(HousaveColors.TextSecondary),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Box(
                    modifier = GlanceModifier
                        .size(48.dp)
                        .background(HousaveColors.Primary)
                        .cornerRadius(12.dp)
                        .clickable(
                            actionStartActivity(
                                createWidgetIntent(context, DeepLinkConstants.WIDGET_ACTION_ADD_ITEM)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_add),
                        contentDescription = context.getString(R.string.widget_add_item_cd),
                        modifier = GlanceModifier.size(22.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Box(
                    modifier = GlanceModifier
                        .size(48.dp)
                        .background(HousaveColors.PrimaryContainer)
                        .cornerRadius(12.dp)
                        .clickable(
                            actionStartActivity(
                                createWidgetIntent(context, DeepLinkConstants.WIDGET_ACTION_SCAN_QR)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_qr),
                        contentDescription = context.getString(R.string.widget_scan_qr_cd),
                        modifier = GlanceModifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Text(
                text = context.getString(R.string.home_pinned_section),
                style = TextStyle(
                    color = ColorProvider(HousaveColors.Primary),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(6.dp))

            if (pinnedItems.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(HousaveColors.Surface)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = context.getString(R.string.widget_empty_pinned),
                        style = TextStyle(
                            color = ColorProvider(HousaveColors.TextSecondary),
                            fontSize = 12.sp
                        ),
                        maxLines = 2
                    )
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    pinnedItems.forEachIndexed { index, details ->
                        if (index > 0) {
                            Spacer(modifier = GlanceModifier.height(6.dp))
                        }
                        PinnedItemRow(context = context, details = details)
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun PinnedItemRow(
        context: Context,
        details: ItemWithDetails
    ) {
        val item = details.item
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(52.dp)
                .background(HousaveColors.Surface)
                .cornerRadius(10.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clickable(actionStartActivity(createOpenItemIntent(context, item.id))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(28.dp)
                    .background(HousaveColors.Primary)
                    .cornerRadius(2.dp)
            ) {}
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = item.name,
                    style = TextStyle(
                        color = ColorProvider(HousaveColors.TextPrimary),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
                Text(
                    text = details.locationFullPath,
                    style = TextStyle(
                        color = ColorProvider(HousaveColors.TextSecondary),
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }

    private fun createWidgetIntent(context: Context, action: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeepLinkConstants.EXTRA_WIDGET_ACTION, action)
        }
    }

    private fun createOpenItemIntent(context: Context, itemId: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeepLinkConstants.EXTRA_OPEN_ITEM_ID, itemId)
        }
    }

    companion object {
        private const val MAX_PINNED_ITEMS = 3
    }
}
