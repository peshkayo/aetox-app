package com.detox.app.di

import com.detox.app.domain.session.SessionCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Entry point for non-AndroidEntryPoint contexts (widget provider, receivers). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DetoxWidgetEntryPoint {
    fun sessionCoordinator(): SessionCoordinator
}
