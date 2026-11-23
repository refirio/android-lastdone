package org.refirio.lastdone.ui.item

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.refirio.lastdone.data.local.preferences.RecentIconsStore
import org.refirio.lastdone.data.local.preferences.TestIconDataStore
import org.refirio.lastdone.data.local.room.LastDoneDatabase
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult

@RunWith(AndroidJUnit4::class)
class EditItemViewModelTest {
    @Test
    fun pendingSaveAndPendingDeleteEachRunOnlyOnce() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, LastDoneDatabase::class.java).build()
        try {
            val repository = LastDoneRepository(database)
            val item = (repository.createItem("テスト") as OperationResult.Success).value
            assertOneOperation(repository, item.id, EditItemOperation.Save, EditItemUiState.Saved)
            assertOneOperation(repository, item.id, EditItemOperation.Delete, EditItemUiState.Deleted)
        } finally {
            database.close()
        }
    }

    private suspend fun assertOneOperation(
        repository: LastDoneRepository,
        itemId: String,
        operation: EditItemOperation,
        completed: EditItemUiState,
    ) {
        val store = ViewModelStore()
        val repositoryLoads = AtomicInteger()
        val allowWrite = CompletableDeferred<Unit>()
        val viewModel = withContext(Dispatchers.Main) {
            val factory = viewModelFactory {
                initializer {
                    EditItemViewModel(itemId, RecentIconsStore(TestIconDataStore())) {
                        if (repositoryLoads.incrementAndGet() > 1) allowWrite.await()
                        repository
                    }
                }
            }
            ViewModelProvider.create(store, factory)[EditItemViewModel::class]
        }

        try {
            withTimeout(5_000) { viewModel.state.first { it is EditItemUiState.Ready } }
            withContext(Dispatchers.Main) {
                when (operation) {
                    EditItemOperation.Save -> {
                        viewModel.save()
                        viewModel.save()
                        viewModel.delete()
                    }
                    EditItemOperation.Delete -> {
                        viewModel.delete()
                        viewModel.delete()
                        viewModel.save()
                    }
                }
                assertEquals(operation, (viewModel.state.value as EditItemUiState.Ready).operation)
                assertEquals(2, repositoryLoads.get())
                allowWrite.complete(Unit)
            }
            withTimeout(5_000) { viewModel.state.first { it == completed } }
            assertEquals(2, repositoryLoads.get())
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
        }
    }
}
