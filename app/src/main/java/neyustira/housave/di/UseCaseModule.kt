package neyustira.housave.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.ReminderRepository
import neyustira.housave.domain.repository.ReminderWorkScheduler
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher
import neyustira.housave.domain.usecase.CompleteOnboardingUseCase
import neyustira.housave.domain.usecase.CreateLocationUseCase
import neyustira.housave.domain.usecase.DeleteCategoryUseCase
import neyustira.housave.domain.usecase.DeleteItemUseCase
import neyustira.housave.domain.usecase.DeleteLocationCascadeUseCase
import neyustira.housave.domain.usecase.GetLocationDeleteSummaryUseCase
import neyustira.housave.domain.usecase.LocationQrScanResolver
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.QrPayloadParser
import neyustira.housave.domain.usecase.ResolveScanUseCase
import neyustira.housave.domain.usecase.SaveCategoryUseCase
import neyustira.housave.domain.usecase.SaveItemUseCase
import neyustira.housave.domain.usecase.ScheduleExpiryRemindersUseCase
import neyustira.housave.domain.usecase.SearchItemsAndLocationsUseCase
import neyustira.housave.domain.usecase.TogglePinItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import neyustira.housave.domain.usecase.UpdateLocationUseCase

@Module
@InstallIn(SingletonComponent::class)
object UseCaseModule {

    @Provides
    fun provideCompleteOnboardingUseCase(
        locationRepository: LocationRepository,
        preferencesRepository: PreferencesRepository,
        transactionRunner: TransactionRunner
    ): CompleteOnboardingUseCase = CompleteOnboardingUseCase(
        locationRepository = locationRepository,
        preferencesRepository = preferencesRepository,
        transactionRunner = transactionRunner
    )

    @Provides
    fun provideCreateLocationUseCase(
        locationRepository: LocationRepository,
        logger: AppLogger
    ): CreateLocationUseCase = CreateLocationUseCase(
        locationRepository = locationRepository,
        logger = logger
    )

    @Provides
    fun provideUpdateLocationUseCase(
        locationRepository: LocationRepository,
        mediaStorage: MediaStorage,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): UpdateLocationUseCase = UpdateLocationUseCase(
        locationRepository = locationRepository,
        mediaStorage = mediaStorage,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideGetLocationDeleteSummaryUseCase(
        locationRepository: LocationRepository,
        itemRepository: ItemRepository
    ): GetLocationDeleteSummaryUseCase = GetLocationDeleteSummaryUseCase(
        locationRepository = locationRepository,
        itemRepository = itemRepository
    )

    @Provides
    fun provideDeleteLocationCascadeUseCase(
        locationRepository: LocationRepository,
        itemRepository: ItemRepository,
        mediaStorage: MediaStorage,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): DeleteLocationCascadeUseCase = DeleteLocationCascadeUseCase(
        locationRepository = locationRepository,
        itemRepository = itemRepository,
        mediaStorage = mediaStorage,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideSaveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        mediaStorage: MediaStorage,
        expiryReminderScheduler: ExpiryReminderScheduler,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): SaveItemUseCase = SaveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        mediaStorage = mediaStorage,
        expiryReminderScheduler = expiryReminderScheduler,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideTogglePinItemUseCase(
        itemRepository: ItemRepository,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): TogglePinItemUseCase = TogglePinItemUseCase(
        itemRepository = itemRepository,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideUpdateItemStockUseCase(
        itemRepository: ItemRepository,
        logger: AppLogger
    ): UpdateItemStockUseCase = UpdateItemStockUseCase(
        itemRepository = itemRepository,
        logger = logger
    )

    @Provides
    fun provideDeleteItemUseCase(
        itemRepository: ItemRepository,
        mediaStorage: MediaStorage,
        expiryReminderScheduler: ExpiryReminderScheduler,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): DeleteItemUseCase = DeleteItemUseCase(
        itemRepository = itemRepository,
        mediaStorage = mediaStorage,
        expiryReminderScheduler = expiryReminderScheduler,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideMoveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): MoveItemUseCase = MoveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideUndoMoveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        transactionRunner: TransactionRunner,
        logger: AppLogger,
        widgetRefresher: WidgetRefresher
    ): UndoMoveItemUseCase = UndoMoveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        transactionRunner = transactionRunner,
        logger = logger,
        widgetRefresher = widgetRefresher
    )

    @Provides
    fun provideSearchItemsAndLocationsUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository
    ): SearchItemsAndLocationsUseCase = SearchItemsAndLocationsUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository
    )

    @Provides
    fun provideQrPayloadParser(): QrPayloadParser = QrPayloadParser()

    @Provides
    fun provideLocationQrScanResolver(
        locationRepository: LocationRepository,
        logger: AppLogger
    ): LocationQrScanResolver = LocationQrScanResolver(
        locationRepository = locationRepository,
        logger = logger
    )

    @Provides
    fun provideResolveScanUseCase(
        parser: QrPayloadParser,
        locationQrScanResolver: LocationQrScanResolver,
        logger: AppLogger
    ): ResolveScanUseCase = ResolveScanUseCase(
        parser = parser,
        strategies = listOf(locationQrScanResolver),
        logger = logger
    )

    @Provides
    fun provideScheduleExpiryRemindersUseCase(
        reminderRepository: ReminderRepository,
        preferencesRepository: PreferencesRepository,
        reminderWorkScheduler: ReminderWorkScheduler,
        logger: AppLogger
    ): ScheduleExpiryRemindersUseCase = ScheduleExpiryRemindersUseCase(
        reminderRepository = reminderRepository,
        preferencesRepository = preferencesRepository,
        reminderWorkScheduler = reminderWorkScheduler,
        logger = logger
    )

    @Provides
    fun provideSaveCategoryUseCase(
        categoryRepository: CategoryRepository,
        logger: AppLogger
    ): SaveCategoryUseCase = SaveCategoryUseCase(
        categoryRepository = categoryRepository,
        logger = logger
    )

    @Provides
    fun provideDeleteCategoryUseCase(
        categoryRepository: CategoryRepository,
        transactionRunner: TransactionRunner,
        logger: AppLogger
    ): DeleteCategoryUseCase = DeleteCategoryUseCase(
        categoryRepository = categoryRepository,
        transactionRunner = transactionRunner,
        logger = logger
    )
}
