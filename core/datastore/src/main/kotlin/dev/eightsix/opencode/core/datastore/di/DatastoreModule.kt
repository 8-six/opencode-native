package dev.eightsix.opencode.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.eightsix.opencode.core.datastore.KeystoreSecretStore
import dev.eightsix.opencode.core.datastore.SecretStore
import javax.inject.Singleton

private val Context.ocDataStore: DataStore<Preferences> by preferencesDataStore(name = "opencode")

@Module
@InstallIn(SingletonComponent::class)
abstract class SecretsModule {
    @Binds
    abstract fun secretStore(impl: KeystoreSecretStore): SecretStore
}

@Module
@InstallIn(SingletonComponent::class)
object DatastoreModule {
    @Provides
    @Singleton
    fun preferences(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.ocDataStore
}
