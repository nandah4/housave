package neyustira.housave.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.usecase.CompleteOnboardingUseCase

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
}
