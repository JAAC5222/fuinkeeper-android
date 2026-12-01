package com.example.finance.di

import com.example.finance.data.translation.MlKitTranslationEngine
import com.example.finance.domain.translation.TranslationEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class TranslationModule {
    @Binds
    abstract fun bindTranslationEngine(engine: MlKitTranslationEngine): TranslationEngine
}
