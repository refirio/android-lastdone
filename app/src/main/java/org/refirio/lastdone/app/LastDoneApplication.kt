package org.refirio.lastdone.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.Room
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.refirio.lastdone.data.local.preferences.RecentIconsStore
import org.refirio.lastdone.data.local.room.LastDoneDatabase
import org.refirio.lastdone.data.repository.LastDoneRepository

private val Context.recentIconsDataStore by preferencesDataStore(name = "recent_icons")

class LastDoneApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val database by lazy {
        Room.databaseBuilder(this, LastDoneDatabase::class.java, "lastdone.db").build()
    }
    val recentIcons by lazy { RecentIconsStore(recentIconsDataStore) }
    private val repository by lazy { LastDoneRepository(database) }

    private val _dateChanges = MutableStateFlow(0L)
    val dateChanges = _dateChanges.asStateFlow()

    private val _maintenanceFailed = MutableStateFlow(false)
    val maintenanceFailed = _maintenanceFailed.asStateFlow()
    private var maintenanceJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    refreshDate()
                }
            },
            IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // The first process ON_START covers cold launch as well as subsequent foreground entries.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                refreshDate()
                purgeExpiredItems()
            }
        })
    }

    suspend fun loadRepository(): LastDoneRepository = withContext(Dispatchers.IO) { repository }

    private fun refreshDate() {
        _dateChanges.update { it + 1 }
    }

    fun purgeExpiredItems() {
        if (maintenanceJob?.isActive == true) return
        maintenanceJob = appScope.launch {
            try {
                loadRepository().purgeExpiredItems()
                _maintenanceFailed.value = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("LastDone", "Failed to purge expired items", error)
                _maintenanceFailed.value = true
            }
        }
    }
}
