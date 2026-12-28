package neyustira.housave.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.usecase.CompleteOnboardingUseCase
import neyustira.housave.domain.usecase.CreateLocationUseCase
import neyustira.housave.domain.usecase.DeleteItemUseCase
import neyustira.housave.domain.usecase.DeleteLocationCascadeUseCase
import neyustira.housave.domain.usecase.GetLocationDeleteSummaryUseCase
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.SaveItemUseCase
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
        logger: AppLogger
    ): UpdateLocationUseCase = UpdateLocationUseCase(
        locationRepository = locationRepository,
        mediaStorage = mediaStorage,
        transactionRunner = transactionRunner,
        logger = logger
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
        logger: AppLogger
    ): DeleteLocationCascadeUseCase = DeleteLocationCascadeUseCase(
        locationRepository = locationRepository,
        itemRepository = itemRepository,
        mediaStorage = mediaStorage,
        transactionRunner = transactionRunner,
        logger = logger
    )

    @Provides
    fun provideSaveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        mediaStorage: MediaStorage,
        expiryReminderScheduler: ExpiryReminderScheduler,
        transactionRunner: TransactionRunner,
        logger: AppLogger
    ): SaveItemUseCase = SaveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        mediaStorage = mediaStorage,
        expiryReminderScheduler = expiryReminderScheduler,
        transactionRunner = transactionRunner,
        logger = logger
    )

    @Provides
    fun provideTogglePinItemUseCase(
        itemRepository: ItemRepository,
        logger: AppLogger
    ): TogglePinItemUseCase = TogglePinItemUseCase(
        itemRepository = itemRepository,
        logger = logger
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
        logger: AppLogger
    ): DeleteItemUseCase = DeleteItemUseCase(
        itemRepository = itemRepository,
        mediaStorage = mediaStorage,
        expiryReminderScheduler = expiryReminderScheduler,
        transactionRunner = transactionRunner,
        logger = logger
    )

    @Provides
    fun provideMoveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        transactionRunner: TransactionRunner,
        logger: AppLogger
    ): MoveItemUseCase = MoveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        transactionRunner = transactionRunner,
        logger = logger
    )

    @Provides
    fun provideUndoMoveItemUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository,
        historyRepository: HistoryRepository,
        transactionRunner: TransactionRunner,
        logger: AppLogger
    ): UndoMoveItemUseCase = UndoMoveItemUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository,
        historyRepository = historyRepository,
        transactionRunner = transactionRunner,
        logger = logger
    )

    @Provides
    fun provideSearchItemsAndLocationsUseCase(
        itemRepository: ItemRepository,
        locationRepository: LocationRepository
    ): SearchItemsAndLocationsUseCase = SearchItemsAndLocationsUseCase(
        itemRepository = itemRepository,
        locationRepository = locationRepository
    )
}
