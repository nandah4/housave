package neyustira.housave.core.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.WidgetRefresher
import neyustira.housave.feature.widget.HousaveGlanceWidget
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Triggers updates on all placed Housave Home Screen Widgets after local mutations.
 * Failures are logged as warnings so widget issues never fail an item or location write.
 */
@Singleton
class GlanceWidgetRefresher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val logger: AppLogger
) : WidgetRefresher {

    override suspend fun refreshAll() {
        try {
            HousaveGlanceWidget().updateAll(context)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            logger.w(TAG, "Failed refreshing Home Screen widget instances", throwable)
        }
    }

    private companion object {
        const val TAG = "[WidgetRefresher]"
    }
}
