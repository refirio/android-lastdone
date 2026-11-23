package org.refirio.lastdone.data.local.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class TestIconDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    private val lock = Mutex()
    var failWrites = false
    var attempts = 0
        private set

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = lock.withLock {
        attempts++
        if (failWrites) throw IOException("Injected preferences write failure")
        transform(data.value).also { data.value = it }
    }
}
