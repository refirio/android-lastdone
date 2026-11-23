package org.refirio.lastdone.data.local.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecentIconsStoreTest {
    @Test
    fun recentOrderLimitAndUnicodeSurviveReopeningTheFile() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "recent-icons-${UUID.randomUUID()}.preferences_pb")
        var job = SupervisorJob()
        fun open() = RecentIconsStore(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file },
        )
        try {
            val store = open()
            assertEquals(emptyList<String>(), store.icons.first())
            val icons = listOf("🧑🏽‍🚀", "🇯🇵", ",", "\"", "猫", "A", "B", "C", "D", "E")
            icons.forEach { store.recordAfterSave(it) }
            assertEquals(icons.reversed(), store.icons.first())

            store.recordAfterSave(icons.first())
            assertEquals(listOf(icons.first()) + icons.drop(1).reversed(), store.icons.first())
            store.recordAfterSave("✈️")
            val expected = listOf("✈️", icons.first()) + icons.drop(2).reversed()
            assertEquals(expected, store.icons.first())
            store.recordAfterSave("　 ")
            store.recordAfterSave(null)

            job.cancelAndJoin()
            job = SupervisorJob()
            assertEquals(expected, open().icons.first())
        } finally {
            job.cancelAndJoin()
            file.delete()
        }
    }
}
