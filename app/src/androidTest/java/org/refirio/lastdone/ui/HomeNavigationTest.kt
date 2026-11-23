package org.refirio.lastdone.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.refirio.lastdone.data.local.room.LastDoneDatabase
import org.refirio.lastdone.data.repository.LastDoneRepository
import org.refirio.lastdone.data.repository.OperationResult
import org.refirio.lastdone.ui.navigation.LastDoneNavHost
import org.refirio.lastdone.ui.theme.LastDoneTheme

@RunWith(AndroidJUnit4::class)
class HomeNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var database: LastDoneDatabase
    private lateinit var repository: LastDoneRepository
    private val dateChanges = MutableStateFlow(0L)
    private val maintenanceFailed = MutableStateFlow(false)
    private val instant = Instant.parse("2024-03-08T23:30:00Z")
    private var zone: ZoneId = ZoneOffset.UTC

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(compose.activity, LastDoneDatabase::class.java).build()
        repository = LastDoneRepository(database, Clock.fixed(instant, ZoneOffset.UTC)) { zone }
    }

    @After
    fun closeDatabase() {
        // Dispose the navigation entry and its Room collectors before closing the test DB.
        compose.activityRule.scenario.close()
        database.close()
    }

    @Test
    fun emptyStateFabOverflowAndBothBackActionsReachExpectedScreens() {
        openApp()
        awaitText("まだ項目がありません")

        compose.onNodeWithText("最初の項目を追加").performClick()
        awaitText("新規登録")
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("まだ項目がありません")

        compose.onNodeWithContentDescription("新規登録").performClick()
        awaitText("新規登録")
        pressBack()
        awaitText("まだ項目がありません")

        compose.onNodeWithContentDescription("その他の操作").performClick()
        compose.onNodeWithText("最近削除した項目").performClick()
        awaitText("最近削除した項目")
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("まだ項目がありません")
    }

    @Test
    fun homeUsesSavedOrderAndPassesSelectedIdToDetailAndEdit() {
        val selectedId = runBlocking {
            val recorded = repository.createItem(
                name = "歯ブラシの交換",
                icon = "猫",
                firstPerformedAt = repository.today().minusDays(1),
            ).value()
            val unrecorded = repository.createItem("フィルター交換").value()
            val deleted = repository.createItem("削除済みのテスト項目").value()
            repository.softDeleteItem(deleted.id).value()
            repository.reorderItems(listOf(unrecorded.id, recorded.id)).value()
            recorded.id
        }
        openApp()

        awaitText("歯ブラシの交換")
        val first = compose.onNodeWithText("フィルター交換").fetchSemanticsNode().boundsInRoot.top
        val second = compose.onNodeWithText("歯ブラシの交換").fetchSemanticsNode().boundsInRoot.top
        assertTrue(first < second)
        compose.onNodeWithText("未記録", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("最終実施日 2024年3月7日", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("昨日", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("猫", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("削除済みのテスト項目").assertDoesNotExist()

        compose.onNodeWithText("歯ブラシの交換").performClick()
        awaitText("項目の詳細")
        compose.onNodeWithText("項目ID $selectedId").assertIsDisplayed()
        compose.onNodeWithText("項目を編集").performClick()
        awaitText("項目を編集")
        compose.onNodeWithText("項目ID $selectedId").assertIsDisplayed()
        pressBack()
        awaitText("項目の詳細")
        pressBack()
        awaitText("歯ブラシの交換")
    }

    @Test
    fun dateRefreshUpdatesRelativeTextAndKeepsRecordedDate() {
        zone = ZoneId.of("Asia/Tokyo")
        val item = runBlocking { repository.createItem("日付の記録", firstPerformedAt = repository.today()).value() }
        openApp()
        awaitText("今日", unmerged = true)

        compose.runOnIdle {
            zone = ZoneOffset.UTC
            dateChanges.value += 1
        }
        awaitText("明日", unmerged = true)
        compose.onNodeWithText("最終実施日 2024年3月9日", useUnmergedTree = true).assertIsDisplayed()

        runBlocking { repository.deleteHistory(repository.observeHistory(item.id).first().single().id).value() }
        awaitText("未記録", unmerged = true)
    }

    @Test
    fun readFailureShowsRetryAndCanRecover() {
        var first = true
        openApp {
            if (first) {
                first = false
                throw IOException("Test repository initialization failure")
            }
            repository
        }
        awaitText("項目を読み込めませんでした。")
        compose.onNodeWithText("再試行").performClick()
        awaitText("まだ項目がありません")
    }

    @Test
    fun maintenanceFailureIsVisibleAndRetryCanClearIt() {
        maintenanceFailed.value = true
        openApp(retryMaintenance = { maintenanceFailed.value = false })

        awaitText("復元期限が切れた項目を整理できませんでした。")
        compose.onNodeWithText("整理を再試行").performClick()
        awaitText("まだ項目がありません")
        compose.onNodeWithText("復元期限が切れた項目を整理できませんでした。").assertDoesNotExist()
    }

    private fun openApp(
        retryMaintenance: () -> Unit = {},
        loadRepository: suspend () -> LastDoneRepository = { repository },
    ) {
        compose.setContent {
            LastDoneTheme {
                LastDoneNavHost(loadRepository, dateChanges, maintenanceFailed, retryMaintenance)
            }
        }
    }

    private fun awaitText(text: String, unmerged: Boolean = false) {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(text, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text, useUnmergedTree = unmerged).assertIsDisplayed()
    }

    private fun <T> OperationResult<T>.value(): T = (this as OperationResult.Success<T>).value
}
