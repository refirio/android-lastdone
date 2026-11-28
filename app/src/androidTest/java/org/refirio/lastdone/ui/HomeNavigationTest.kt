package org.refirio.lastdone.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.icu.text.DateFormat
import android.icu.text.DisplayContext
import android.icu.util.TimeZone
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.refirio.lastdone.data.local.preferences.RecentIconsStore
import org.refirio.lastdone.data.local.preferences.TestIconDataStore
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
    private val iconDataStore = TestIconDataStore()
    private val recentIcons = RecentIconsStore(iconDataStore)
    private val dateChanges = MutableStateFlow(0L)
    private val maintenanceFailed = MutableStateFlow(false)
    @Volatile private var instant = Instant.parse("2024-03-08T23:30:00Z")
    private var zone: ZoneId = ZoneOffset.UTC

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(compose.activity, LastDoneDatabase::class.java).build()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = fixed(instant, zone)
            override fun instant(): Instant = this@HomeNavigationTest.instant
        }
        repository = LastDoneRepository(database, clock) { zone }
    }

    @After
    fun closeDatabase() {
        // Dispose the navigation entry and its Room collectors before closing the test DB.
        compose.activityRule.scenario.close()
        database.close()
    }

    @Test
    fun privacyPolicyOpensOnlyThePublicUrlAndClosesTheMenu() {
        runBlocking { repository.createItem("保存済みの項目", null, "端末内のメモ", null) }
        val before = runBlocking { repository.observeActiveItems().first() }
        var opened: Intent? = null
        openApp(launchExternalActivity = { opened = it })
        awaitText("保存済みの項目")
        compose.onNodeWithContentDescription("その他の操作").performClick()
        val deleted = compose.onNodeWithText("最近削除した項目").assertIsDisplayed()
        val policy = compose.onNodeWithText("プライバシーポリシー").assertIsDisplayed().assertHasClickAction()
        assertTrue(policy.fetchSemanticsNode().positionInRoot.y > deleted.fetchSemanticsNode().positionInRoot.y)
        policy.performClick()

        awaitGone("プライバシーポリシー")
        awaitText("保存済みの項目")
        compose.runOnIdle {
            val intent = requireNotNull(opened)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("https://refirio.org/page/privacypolicy", intent.dataString)
            assertNull(intent.extras)
            assertNull(intent.clipData)
        }
        assertEquals(before, runBlocking { repository.observeActiveItems().first() })
    }

    @Test
    fun privacyPolicyWithoutAHandlerShowsSnackbarAndLeavesHomeUsable() {
        openApp(launchExternalActivity = { throw ActivityNotFoundException() })
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("その他の操作").performClick()
        compose.onNodeWithText("プライバシーポリシー").performClick()

        awaitGone("プライバシーポリシー")
        awaitText("プライバシーポリシーを開けませんでした。対応するアプリが見つかりません。")
        compose.onNodeWithContentDescription("その他の操作").performClick()
        compose.onNodeWithText("最近削除した項目").performClick()
        awaitText("最近削除した項目はありません")
    }

    @Test
    fun emptyStateFabOverflowAndBothBackActionsReachExpectedScreens() {
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithText("項目を長押しして並び替え").assertDoesNotExist()

        compose.onNodeWithText("最初の項目を追加").performClick()
        awaitText("項目を追加")
        compose.onNode(hasText("項目名（必須）") and hasSetTextAction()).performClick()
        awaitText("例：エアコンの掃除", unmerged = true)
        awaitText("絵文字や文字を1文字指定できます。未設定でも保存できます。", unmerged = true)
        compose.onNodeWithText("オフの場合は「未記録」で登録します。").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("まだ項目がありません")

        compose.onNodeWithContentDescription("項目を追加").performClick()
        awaitText("項目を追加")
        pressBack()
        awaitText("まだ項目がありません")

        compose.onNodeWithContentDescription("その他の操作").performClick()
        compose.onNodeWithText("最近削除した項目").performClick()
        awaitText("最近削除した項目")
        awaitText("最近削除した項目はありません")
        awaitText("削除した項目は、削除から168時間が経過するまで復元できます。")
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("まだ項目がありません")
    }

    @Test
    fun homeUsesSavedOrderAndPassesSelectedIdToDetailAndEdit() {
        runBlocking {
            val recorded = repository.createItem(
                name = "歯ブラシの交換",
                icon = "猫",
                firstPerformedAt = repository.today().minusDays(1),
            ).value()
            val unrecorded = repository.createItem("フィルター交換").value()
            val deleted = repository.createItem("削除済みのテスト項目").value()
            repository.softDeleteItem(deleted.id).value()
            repository.reorderItems(listOf(unrecorded.id, recorded.id)).value()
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
        awaitText("歯ブラシの交換")
        compose.onNodeWithText("項目を編集").performClick()
        awaitText("項目を編集")
        awaitField("歯ブラシの交換")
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

    @Test
    fun newItemValidatesAndSavesOneRowAtTheEndAfterRepeatedSubmit() {
        val original = runBlocking { repository.createItem("同名の項目", icon = "猫").value() }
        openApp()
        awaitText("同名の項目")
        compose.onNodeWithContentDescription("項目を追加").performClick()

        clickFormControl("保存")
        awaitText("項目名を入力してください。空白だけの名前は使えません。")
        enterField("項目名（必須）", "　  ")
        clickFormControl("保存")
        awaitText("項目名を入力してください。空白だけの名前は使えません。")

        enterField("項目名（必須）", "  同名の項目　")
        enterField("アイコン（任意）", "猫A")
        clickFormControl("保存")
        awaitText("アイコンは絵文字や文字を1文字で入力してください。")
        enterField("アイコン（任意）", "　 ")
        val memo = "  一行目\n二行目  "
        enterField("メモ（任意）", memo)

        compose.onNodeWithText("保存").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { click ->
                click()
                click()
            }
        awaitText("最後にいつやった？")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("同名の項目").fetchSemanticsNodes().size == 2
        }

        val saved = runBlocking { repository.observeActiveItems().first() }
        assertEquals(original.id, saved.first().id)
        assertEquals(2, saved.size)
        val newItem = saved.last()
        assertEquals("同名の項目", newItem.name)
        assertEquals(memo, newItem.memo)
        assertNull(newItem.icon)
        assertTrue(runBlocking { repository.observeHistory(newItem.id).first() }.isEmpty())
    }

    @Test
    fun firstDateStartsTodayAndCalendarCancelPreservesPreviouslySelectedDay() {
        zone = ZoneId.of("Asia/Tokyo")
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "初回日あり")
        enterField("アイコン（任意）", "🇯🇵")
        clickFormControl("最初の実施日を記録する")
        clickFormControl("2024年3月9日")
        awaitText("選択")

        calendarDay(LocalDate.of(2024, 3, 10)).assertIsNotEnabled()
        calendarDay(LocalDate.of(2024, 3, 7)).performClick()
        compose.onNodeWithText("選択").performClick()
        clickFormControl("2024年3月7日")
        calendarDay(LocalDate.of(2024, 3, 8)).performClick()
        compose.onNodeWithText("キャンセル").performClick()
        compose.onNodeWithText("2024年3月7日").performScrollTo().assertIsDisplayed()
        clickFormControl("保存")

        awaitText("初回日あり")
        val item = runBlocking { repository.observeActiveItems().first().single() }
        assertEquals("🇯🇵", item.icon)
        val history = runBlocking { repository.observeHistory(item.id).first().single() }
        assertEquals(LocalDate.of(2024, 3, 7), history.performedAt)
    }

    @Test
    fun removingFirstDateAfterTimezoneChangeSavesWithoutHistory() {
        zone = ZoneId.of("Asia/Tokyo")
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "初回日なし")
        clickFormControl("最初の実施日を記録する")

        compose.runOnIdle {
            zone = ZoneOffset.UTC
            dateChanges.value += 1
        }
        clickFormControl("保存")
        awaitText("未来の日付は指定できません。")
        assertTrue(runBlocking { repository.observeActiveItems().first() }.isEmpty())

        clickFormControl("最初の実施日を記録する")
        clickFormControl("保存")
        awaitText("初回日なし")
        val item = runBlocking { repository.observeActiveItems().first().single() }
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())
    }

    @Test
    fun saveFailureKeepsTheDraftAndAllowsRetry() {
        var fail = false
        openApp {
            if (fail) throw IOException("Test failed save")
            repository
        }
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "再試行する項目")
        enterField("メモ（任意）", "  残すメモ  ")
        compose.runOnIdle { fail = true }

        clickFormControl("保存")
        awaitText("項目を保存できませんでした。もう一度お試しください。")
        assertTrue(runBlocking { repository.observeActiveItems().first() }.isEmpty())
        compose.runOnIdle { fail = false }

        clickFormControl("保存")
        awaitText("再試行する項目")
        assertEquals("  残すメモ  ", runBlocking { repository.observeActiveItems().first().single() }.memo)
    }

    @Test
    fun editingShowsInitialDataAndUpdatesOnlyTheItem() {
        val item = runBlocking {
            repository.createItem(
                "既存項目", "猫", "  既存メモ\n次の行  ",
                firstPerformedAt = repository.today().minusDays(2),
            ).value()
        }
        val existingHistory = runBlocking { repository.observeHistory(item.id).first() }
        runBlocking { repository.createItem("同名の項目").value() }
        openApp()
        openEdit("既存項目")

        compose.onNode(hasText("既存項目") and hasSetTextAction()).assertIsDisplayed()
        compose.onNode(hasText("猫") and hasSetTextAction()).assertIsDisplayed()
        compose.onNode(hasText("  既存メモ\n次の行  ") and hasSetTextAction()).assertIsDisplayed()
        compose.onNodeWithText("最初の実施日を記録する").assertDoesNotExist()
        awaitText("絵文字や文字を1文字指定できます。未設定でも保存できます。", unmerged = true)

        enterField("項目名（必須）", "　 ")
        clickFormControl("保存")
        awaitText("項目名を入力してください。空白だけの名前は使えません。")

        enterField("項目名（必須）", "　同名の項目  ")
        enterField("アイコン（任意）", "猫A")
        clickFormControl("保存")
        awaitText("アイコンは絵文字や文字を1文字で入力してください。")

        enterField("アイコン（任意）", "🧑🏽‍🚀")
        val memo = "  編集したメモ\n二行目  "
        enterField("メモ（任意）", memo)
        compose.onNodeWithText("保存").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { click ->
                click()
                click()
            }

        awaitText("項目の詳細")
        awaitText("同名の項目")
        compose.onNodeWithText("🧑🏽‍🚀").assertIsDisplayed()
        compose.onNodeWithText(memo).assertIsDisplayed()
        val updated = runBlocking { repository.findActiveItem(item.id) }
        assertEquals(item.copy(name = "同名の項目", icon = "🧑🏽‍🚀", memo = memo), updated)
        assertEquals(existingHistory, runBlocking { repository.observeHistory(item.id).first() })
    }

    @Test
    fun cancellingDeleteKeepsDraftAndConfirmedDeleteReturnsHomeWithHistoryPreserved() {
        val item = runBlocking {
            repository.createItem("削除対象", firstPerformedAt = repository.today()).value()
        }
        val existingHistory = runBlocking { repository.observeHistory(item.id).first() }
        openApp()
        openEdit("削除対象")
        enterField("項目名（必須）", "未保存の名前")

        clickFormControl("項目を削除")
        awaitText("項目を削除しますか？")
        compose.onNodeWithText("キャンセル").performClick()
        compose.onNode(hasText("未保存の名前") and hasSetTextAction()).performScrollTo().assertIsDisplayed()
        assertEquals(item, runBlocking { repository.findActiveItem(item.id) })

        clickFormControl("項目を削除")
        compose.onNodeWithText("削除").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }

        awaitText("まだ項目がありません")
        compose.onNodeWithText("項目の詳細").assertDoesNotExist()
        compose.onNodeWithText("項目を編集").assertDoesNotExist()
        assertEquals(listOf(item.id), runBlocking { repository.observeRecentlyDeletedItems().first().map { it.id } })
        assertEquals(existingHistory, runBlocking { repository.observeHistory(item.id).first() })
    }

    @Test
    fun detailsStopShowingAnItemWhenItIsDeleted() {
        val item = runBlocking { repository.createItem("削除された項目").value() }
        openApp()
        openDetail("削除された項目")
        runBlocking { repository.softDeleteItem(item.id).value() }
        assertUnavailableDetail("削除された項目")
    }

    @Test
    fun detailHandlesItemRemovedBeforeInitialRead() {
        val item = runBlocking { repository.createItem("消去された項目").value() }
        var removeBeforeLoad = false
        openApp {
            if (removeBeforeLoad) {
                removeBeforeLoad = false
                repository.softDeleteItem(item.id).value()
                repository.permanentlyDeleteItem(item.id, instant).value()
            }
            repository
        }
        awaitText("消去された項目")
        compose.runOnIdle { removeBeforeLoad = true }
        compose.onNodeWithText("消去された項目").performClick()
        awaitText("項目の詳細")
        assertUnavailableDetail("消去された項目")
    }

    @Test
    fun editCannotLoadItemDeletedBetweenDetailAndEdit() {
        val name = "編集中に削除"
        val item = runBlocking { repository.createItem(name).value() }
        var removeBeforeLoad = false
        openApp {
            if (removeBeforeLoad) {
                removeBeforeLoad = false
                repository.softDeleteItem(item.id).value()
            }
            repository
        }
        openDetail(name)
        compose.runOnIdle { removeBeforeLoad = true }
        compose.onNodeWithText("項目を編集").performClick()
        assertUnavailableEdit()
    }

    @Test
    fun detailShowsLatestAndHistoryInDescendingOrderAndReevaluatesToday() {
        val today = LocalDate.of(2024, 3, 8)
        val item = runBlocking {
            val created = repository.createItem("電池の交換", "🔋", "電池の種類\n単三").value()
            repository.addHistory(created.id, today.minusDays(2)).value()
            repository.addHistory(created.id, today).value()
            repository.addHistory(created.id, today.minusDays(1)).value()
            created
        }

        openApp()
        openDetail("電池の交換")
        assertLatestDate("2024年3月8日")
        compose.onNodeWithText("🔋").assertIsDisplayed()
        compose.onNodeWithText("電池の種類\n単三").assertIsDisplayed()
        compose.onNode(hasText("今日") and hasAnyAncestor(hasTestTag("detail-last-performed"))).assertIsDisplayed()
        val rows = (8 downTo 6).map { day ->
            historyRow("2024年3月${day}日").fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue(rows.zipWithNext().all { (before, after) -> before < after })

        compose.runOnIdle {
            zone = ZoneId.of("Asia/Tokyo")
            dateChanges.value += 1
        }
        awaitText("昨日")
        compose.runOnIdle {
            instant = instant.plusSeconds(86_400)
            dateChanges.value += 1
        }
        awaitText("2日前")
        assertEquals(today, runBlocking { repository.observeLatestPerformedAt(item.id).first() })
    }

    @Test
    fun recordTodayUpdatesDetailAndRejectsDuplicateAfterSuccessfulWrite() {
        zone = ZoneId.of("Asia/Tokyo")
        val item = runBlocking { repository.createItem("記録のテスト").value() }
        val writes = AtomicInteger()
        val allowWrite = CompletableDeferred<Unit>()
        var intercept = false
        openApp {
            if (intercept) {
                writes.incrementAndGet()
                allowWrite.await()
            }
            repository
        }
        openDetail("記録のテスト")
        assertLatestDate("未記録")
        compose.onNodeWithText("実施履歴はまだありません。").assertIsDisplayed()

        compose.runOnIdle { intercept = true }
        compose.onNodeWithText("今日やった！").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }
        awaitText("記録中…")
        assertEquals(1, writes.get())
        compose.runOnIdle {
            intercept = false
            allowWrite.complete(Unit)
        }

        awaitText("記録しました")
        compose.onNodeWithText("項目の詳細").assertIsDisplayed()
        assertLatestDate("2024年3月9日")
        awaitText("今日")
        historyRow("2024年3月9日").assertIsDisplayed()

        compose.onNodeWithText("今日やった！").performClick()
        awaitText("今日は記録済みです")
        val saved = runBlocking { repository.observeHistory(item.id).first().single() }
        assertEquals(LocalDate.of(2024, 3, 9), saved.performedAt)
    }

    @Test
    fun recordFailureShowsMessageAndLeavesDetailReadyForRetry() {
        val item = runBlocking { repository.createItem("記録エラーのテスト").value() }
        var fail = false
        openApp {
            if (fail) throw IOException("Test record failure")
            repository
        }
        openDetail("記録エラーのテスト")
        compose.runOnIdle { fail = true }
        compose.onNodeWithText("今日やった！").performClick()
        awaitText("記録できませんでした。もう一度お試しください。")
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())
        compose.runOnIdle { fail = false }
        compose.onNodeWithText("今日やった！").performClick()
        awaitText("記録しました")
        assertEquals(1, runBlocking { repository.observeHistory(item.id).first().size })
    }

    @Test
    fun editLoadAndWriteFailuresHaveSeparateMessagesAndPreserveDraft() {
        val item = runBlocking { repository.createItem("元の名前", icon = "猫").value() }
        var fail = false
        openApp {
            if (fail) throw IOException("Test edit operation failure")
            repository
        }
        awaitText("元の名前")
        compose.onNodeWithText("元の名前").performClick()
        awaitText("項目を編集")
        compose.runOnIdle { fail = true }
        compose.onNodeWithText("項目を編集").performClick()
        awaitText("編集する項目を読み込めませんでした。")
        compose.runOnIdle { fail = false }
        compose.onNodeWithText("再試行").performClick()
        awaitField("元の名前")

        enterField("項目名（必須）", "新しい名前")
        enterField("アイコン（任意）", "　")
        compose.runOnIdle { fail = true }
        clickFormControl("保存")
        awaitText("項目を保存できませんでした。もう一度お試しください。")
        clickFormControl("項目を削除")
        compose.onNodeWithText("削除").performClick()
        awaitText("項目を削除できませんでした。もう一度お試しください。")
        assertEquals(item, runBlocking { repository.findActiveItem(item.id) })

        compose.runOnIdle { fail = false }
        clickFormControl("保存")
        awaitText("項目の詳細")
        assertEquals(item.copy(name = "新しい名前", icon = null), runBlocking { repository.findActiveItem(item.id) })
    }

    @Test
    fun datedHistoryStartsTodayAndSupportsCancelPastTodayAndDuplicate() {
        val item = runBlocking { repository.createItem("指定日の記録").value() }
        val today = repository.today()
        openApp()
        openDetail("指定日の記録")

        clickFormControl("日付を指定して追加")
        awaitText("実施日を追加")
        calendarDay(today).assertIsSelected()
        calendarDay(today.plusDays(1)).assertIsNotEnabled()
        calendarDay(today.minusDays(2)).performClick()
        compose.onNodeWithText("キャンセル").performClick()
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())

        clickFormControl("日付を指定して追加")
        calendarDay(today).assertIsSelected()
        calendarDay(today.minusDays(2)).performClick()
        compose.onNodeWithText("記録する").performClick()
        awaitGone("実施日を追加")
        assertLatestDate("2024年3月6日")
        compose.onNodeWithText("項目の詳細").assertIsDisplayed()

        clickFormControl("日付を指定して追加")
        calendarDay(today).assertIsSelected()
        compose.onNodeWithText("記録する").performClick()
        assertLatestDate("2024年3月8日")

        clickFormControl("日付を指定して追加")
        compose.onNodeWithText("記録する").performClick()
        awaitText("この日は記録済みです")
        awaitText("実施日を追加")
        calendarDay(today).assertIsSelected()
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(
            listOf(today, today.minusDays(2)),
            runBlocking { repository.observeHistory(item.id).first().map { it.performedAt } },
        )
        clickFormControl("日付を指定して追加")
        compose.onNodeWithText("この日は記録済みです").assertDoesNotExist()
        compose.onNodeWithText("記録する").performClick()
        awaitText("この日は記録済みです")
        calendarDay(today.minusDays(1)).performClick()
        compose.onNodeWithText("この日は記録済みです").assertDoesNotExist()
        compose.onNodeWithText("記録する").performClick()
        awaitGone("実施日を追加")
        assertEquals(3, runBlocking { repository.observeHistory(item.id).first().size })
    }

    @Test
    fun editingHistoryKeepsIdentityAndReordersAfterChange() {
        val today = repository.today()
        val (item, older, newer) = runBlocking {
            val item = repository.createItem("日付編集の項目").value()
            val older = repository.addHistory(item.id, today.minusDays(2)).value()
            val newer = repository.addHistory(item.id, today.minusDays(1)).value()
            Triple(item, older, newer)
        }
        openApp()
        openDetail("日付編集の項目")

        awaitText("日付をタップすると変更・削除できます。")
        val row = historyRow("2024年3月6日").fetchSemanticsNode()
        assertEquals("履歴の変更・削除メニューを開く", row.config[SemanticsActions.OnClick].label)
        openHistoryChange("2024年3月6日")
        awaitText("実施日を変更")
        calendarDay(older.performedAt).assertIsSelected()
        calendarDay(today.plusDays(1)).assertIsNotEnabled()
        calendarDay(today).performClick()
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(listOf(newer, older), runBlocking { repository.observeHistory(item.id).first() })

        openHistoryChange("2024年3月6日")
        calendarDay(newer.performedAt).performClick()
        compose.onNodeWithText("変更する").performClick()
        awaitText("この日は記録済みです")
        awaitText("実施日を変更")
        calendarDay(newer.performedAt).assertIsSelected()
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(listOf(newer, older), runBlocking { repository.observeHistory(item.id).first() })

        openHistoryChange("2024年3月6日")
        calendarDay(newer.performedAt).performClick()
        compose.onNodeWithText("変更する").performClick()
        awaitText("この日は記録済みです")
        calendarDay(today).performClick()
        compose.onNodeWithText("変更する").performClick()
        awaitGone("実施日を変更")
        assertLatestDate("2024年3月8日")
        val first = historyRow("2024年3月8日").fetchSemanticsNode().boundsInRoot.top
        val second = historyRow("2024年3月7日").fetchSemanticsNode().boundsInRoot.top
        assertTrue(first < second)
        assertEquals(
            listOf(older.copy(performedAt = today), newer),
            runBlocking { repository.observeHistory(item.id).first() },
        )
    }

    @Test
    fun pendingDateSaveBlocksDismissAndRepeatedSubmitThenCanRetrySameDate() {
        val item = runBlocking { repository.createItem("履歴の再試行").value() }
        val today = repository.today()
        val releaseWrite = CompletableDeferred<Unit>()
        val writes = AtomicInteger()
        var fail = false
        val restoration = StateRestorationTester(compose)
        openApp(restoration = restoration) {
            if (fail) {
                writes.incrementAndGet()
                releaseWrite.await()
                throw IOException("Temporary failure")
            }
            repository
        }
        openDetail(item.name)
        clickFormControl("日付を指定して追加")
        calendarDay(today.minusDays(1)).performClick()
        compose.runOnIdle { fail = true }
        compose.onNodeWithText("記録する").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }
        awaitText("保存中…")
        compose.onNodeWithText("保存中…").assertIsNotEnabled()
        compose.onNodeWithText("キャンセル").assertIsNotEnabled()
        restoration.emulateSavedInstanceStateRestore()
        awaitText("保存中…")
        pressBack()
        awaitText("保存中…")
        assertEquals(1, writes.get())
        releaseWrite.complete(Unit)
        awaitText("記録できませんでした。もう一度お試しください。")
        restoration.emulateSavedInstanceStateRestore()
        awaitText("記録できませんでした。もう一度お試しください。")
        calendarDay(today.minusDays(1)).assertIsSelected()
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())

        compose.runOnIdle { fail = false }
        compose.onNodeWithText("記録する").performClick()
        awaitGone("実施日を追加")
        assertEquals(today.minusDays(1), runBlocking { repository.observeHistory(item.id).first().single().performedAt })
    }

    @Test
    fun missingHistoryClosesDateEditorAndNotifies() {
        val item = runBlocking { repository.createItem("変更中に消失", firstPerformedAt = repository.today()).value() }
        val history = runBlocking { repository.observeHistory(item.id).first().single() }
        openApp()
        openDetail(item.name)
        openHistoryChange("2024年3月8日")
        runBlocking { repository.deleteHistory(history.id).value() }
        compose.onNodeWithText("変更する").performClick()
        awaitGone("実施日を変更")
        awaitText("対象の履歴が見つかりません。")
    }

    @Test
    fun dateBecomingFutureDuringWriteStaysSelectedAndItemDeletionClosesEditor() {
        val item = runBlocking { repository.createItem("日付変更と項目消失").value() }
        val today = repository.today()
        val releaseWrite = CompletableDeferred<Unit>()
        val writeStarted = CompletableDeferred<Unit>()
        var intercept = false
        openApp {
            if (intercept) {
                writeStarted.complete(Unit)
                releaseWrite.await()
            }
            repository
        }
        openDetail(item.name)
        clickFormControl("日付を指定して追加")
        calendarDay(today).assertIsSelected()
        compose.runOnIdle { intercept = true }
        compose.onNodeWithText("記録する").performClick()
        awaitText("保存中…")
        assertTrue(writeStarted.isCompleted)
        compose.runOnIdle {
            instant = instant.minusSeconds(86_400)
            dateChanges.value += 1
        }
        releaseWrite.complete(Unit)
        awaitText("未来の日付は指定できません。")
        calendarDay(today).assertIsSelected().assertIsNotEnabled()
        compose.onNodeWithText("記録する").assertIsNotEnabled()
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())
        runBlocking { repository.softDeleteItem(item.id).value() }
        awaitGone("実施日を追加")
        awaitText("項目が見つかりません。削除された可能性があります。")
    }

    @Test
    fun confirmingUnchangedHistoryDoesNotWriteToTheDatabase() {
        val item = runBlocking { repository.createItem("変更なし", firstPerformedAt = repository.today()).value() }
        val original = runBlocking { repository.observeHistory(item.id).first().single() }
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_history_update BEFORE UPDATE ON histories
            BEGIN SELECT RAISE(ABORT, 'unexpected history update'); END
            """.trimIndent(),
        )
        openApp()
        openDetail("変更なし")

        openHistoryChange("2024年3月8日")
        calendarDay(original.performedAt).assertIsSelected()
        compose.onNodeWithText("変更する").performClick()
        awaitText("実施日を保存しました")
        assertEquals(listOf(original), runBlocking { repository.observeHistory(item.id).first() })
    }

    @Test
    fun historyDeletionNeedsConfirmationAndKeepsItemAndOtherHistory() {
        val today = repository.today()
        val (item, retained) = runBlocking {
            val item = repository.createItem("履歴削除の項目", firstPerformedAt = today).value()
            item to repository.addHistory(item.id, today.minusDays(1)).value()
        }
        openApp()
        openDetail("履歴削除の項目")

        openHistoryDeletion("2024年3月8日")
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(2, runBlocking { repository.observeHistory(item.id).first().size })

        openHistoryDeletion("2024年3月8日")
        compose.onNodeWithText("履歴を完全に削除").performClick()
        assertLatestDate("2024年3月7日")
        assertEquals(listOf(retained), runBlocking { repository.observeHistory(item.id).first() })

        openHistoryDeletion("2024年3月7日")
        compose.onNodeWithText("履歴を完全に削除").performClick()
        assertLatestDate("未記録")
        compose.onNodeWithText("実施履歴はまだありません。").assertIsDisplayed()
        compose.onNodeWithText("日付をタップすると変更・削除できます。").assertDoesNotExist()
        assertEquals(item, runBlocking { repository.findActiveItem(item.id) })
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())
    }

    @Test
    fun repeatedHistoryDeleteRunsOnceAndHandlesHistoryRemovedDuringConfirmation() {
        val item = runBlocking {
            repository.createItem("履歴の消失", firstPerformedAt = repository.today()).value()
        }
        val history = runBlocking { repository.observeHistory(item.id).first().single() }
        val allowWrite = CompletableDeferred<Unit>()
        val writes = AtomicInteger()
        var intercept = false
        openApp {
            if (intercept) {
                writes.incrementAndGet()
                allowWrite.await()
            }
            repository
        }

        openDetail("履歴の消失")
        openHistoryDeletion("2024年3月8日")
        runBlocking { repository.deleteHistory(history.id).value() }
        compose.runOnIdle { intercept = true }
        compose.onNodeWithText("履歴を完全に削除").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }
        compose.waitUntil(5_000) { writes.get() >= 1 }
        compose.onNodeWithText("日付を指定して追加").assertIsNotEnabled()
        assertEquals(1, writes.get())
        compose.runOnIdle {
            intercept = false
            allowWrite.complete(Unit)
        }

        awaitText("対象の履歴が見つかりません。")
        compose.onNodeWithText("日付をタップすると変更・削除できます。").assertDoesNotExist()
        assertEquals(item, runBlocking { repository.findActiveItem(item.id) })
        awaitText("未記録")
    }

    private fun assertLatestDate(value: String) {
        val group = hasAnyAncestor(hasTestTag("detail-last-performed"))
        val date = hasText(value) and group
        compose.waitUntil(10_000) { compose.onAllNodes(date).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("最終実施日") and group).performScrollTo().assertIsDisplayed()
        compose.onNode(date).assertIsDisplayed()
    }

    private fun historyRow(date: String) = compose.onNode(hasText(date) and hasClickAction())

    private fun openHistoryChange(row: String) {
        historyRow(row).performScrollTo().performClick()
        compose.onNodeWithText("日付を変更").performClick()
    }

    private fun openHistoryDeletion(row: String) {
        historyRow(row).performScrollTo().performClick()
        compose.onNodeWithText("履歴を削除").performClick()
        awaitText("この履歴を削除しますか？")
    }

    @Test
    fun recentlyDeletedShowsTimestampsAndRestoredItemReturnsAtEndWithHistory() {
        val (removed, remaining) = runBlocking {
            val removed = repository.createItem("復元対象", icon = "猫", firstPerformedAt = repository.today()).value()
            val remaining = repository.createItem("表示中の項目").value()
            repository.softDeleteItem(removed.id).value()
            removed to remaining
        }
        val history = runBlocking { repository.observeHistory(removed.id).first() }
        openApp()
        awaitText("表示中の項目")
        openRecentlyDeleted()

        awaitText("復元対象")
        compose.onNodeWithText("猫").assertIsDisplayed()
        compose.onNodeWithText("削除日時 2024年3月8日 23:30:00").assertIsDisplayed()
        compose.onNodeWithText("復元期限 2024年3月15日 23:30:00").assertIsDisplayed()
        compose.runOnIdle {
            zone = ZoneId.of("Asia/Tokyo")
            dateChanges.value += 1
        }
        awaitText("削除日時 2024年3月9日 08:30:00")
        awaitText("復元期限 2024年3月16日 08:30:00")

        deletedAction(removed.id, "復元").performClick()
        awaitText("「復元対象」を復元しますか？")
        compose.onNodeWithText("キャンセル").performClick()
        assertNull(runBlocking { repository.findActiveItem(removed.id) })

        deletedAction(removed.id, "復元").performClick()
        compose.onNodeWithText("復元する").performClick()
        awaitText("項目を復元しました")
        awaitText("最近削除した項目はありません")
        pressBack()

        awaitText("復元対象")
        assertEquals(listOf(remaining.id, removed.id), runBlocking { repository.observeActiveItems().first().map { it.id } })
        assertEquals(history, runBlocking { repository.observeHistory(removed.id).first() })
    }

    @Test
    fun permanentDeletionNeedsConfirmationCascadesAndIgnoresRepeatedConfirm() {
        val item = runBlocking {
            val created = repository.createItem("完全削除対象", firstPerformedAt = repository.today()).value()
            repository.softDeleteItem(created.id).value()
            created
        }
        val allowWrite = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        var intercept = false
        openApp {
            if (intercept) {
                calls.incrementAndGet()
                allowWrite.await()
            }
            repository
        }
        openRecentlyDeleted()
        awaitText("完全削除対象")

        deletedAction(item.id, "完全に削除").performClick()
        awaitText("項目と関連するすべての実施履歴が完全に削除されます。削除後は復元できません。")
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(1, runBlocking { repository.observeHistory(item.id).first().size })

        deletedAction(item.id, "完全に削除").performClick()
        compose.runOnIdle { intercept = true }
        compose.onNodeWithText("完全に削除する").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }
        compose.waitUntil(5_000) { calls.get() >= 1 }
        deletedAction(item.id, "復元").assertIsNotEnabled()
        assertEquals(1, calls.get())
        compose.runOnIdle {
            intercept = false
            allowWrite.complete(Unit)
        }
        awaitText("項目を完全に削除しました")
        awaitText("最近削除した項目はありません")
        assertTrue(runBlocking { repository.observeHistory(item.id).first() }.isEmpty())
        assertEquals(OperationResult.Failure.NotFound, runBlocking { repository.restoreItem(item.id, instant) })
    }

    @Test
    fun visibleRowDisappearsAtDeadlineWithoutDatabaseWrite() {
        val deletedAt = instant
        val deadline = deletedAt.plusSeconds(168 * 3_600L)
        val item = runBlocking {
            val created = repository.createItem("期限到達の項目").value()
            repository.softDeleteItem(created.id).value()
            created
        }
        instant = deadline.minusMillis(500)
        openApp()
        openRecentlyDeleted()
        awaitText("期限到達の項目")

        // Advance the injected clock without publishing a date event.
        instant = deadline
        awaitText("最近削除した項目はありません")
        assertEquals(OperationResult.Failure.RestoreExpired, runBlocking { repository.restoreItem(item.id, deletedAt) })
        instant = deadline.plusMillis(1)
        assertEquals(OperationResult.Failure.RestoreExpired, runBlocking { repository.restoreItem(item.id, deletedAt) })
    }

    @Test
    fun pendingRestorationIsCheckedAtWriteAndIgnoresRepeatedConfirm() {
        val deadline = instant.plusSeconds(168 * 3_600L)
        val item = runBlocking {
            val created = repository.createItem("復元中に期限切れ").value()
            repository.softDeleteItem(created.id).value()
            created
        }
        instant = deadline.minusMillis(500)
        val allowWrite = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        var intercept = false
        openApp {
            if (intercept) {
                calls.incrementAndGet()
                allowWrite.await()
            }
            repository
        }
        openRecentlyDeleted()
        awaitText("復元中に期限切れ")
        deletedAction(item.id, "復元").performClick()
        compose.runOnIdle { intercept = true }
        compose.onNodeWithText("復元する").performSemanticsAction(SemanticsActions.OnClick) { click ->
            click()
            click()
        }
        compose.waitUntil(5_000) { calls.get() >= 1 }
        assertEquals(1, calls.get())
        instant = deadline
        compose.runOnIdle {
            intercept = false
            allowWrite.complete(Unit)
        }
        awaitText("復元期限を過ぎているため、この項目は復元できません。")
        awaitText("最近削除した項目はありません")
        assertNull(runBlocking { repository.findActiveItem(item.id) })
    }

    @Test
    fun confirmationHandlesItemAlreadyPermanentlyDeleted() {
        val item = runBlocking {
            val created = repository.createItem("先に消去された項目").value()
            repository.softDeleteItem(created.id).value()
            created
        }
        openApp()
        openRecentlyDeleted()
        awaitText("先に消去された項目")
        deletedAction(item.id, "復元").performClick()
        runBlocking { repository.permanentlyDeleteItem(item.id, instant).value() }
        compose.onNodeWithText("復元する").performClick()
        awaitText("対象の削除済み項目が見つかりません。")
        awaitText("最近削除した項目はありません")
    }

    @Test
    fun oldDeleteConfirmationIsRejectedAfterRedeletion() {
        val deletedAt = instant
        val item = runBlocking {
            val created = repository.createItem("再削除の項目", firstPerformedAt = repository.today()).value()
            repository.softDeleteItem(created.id).value()
            created
        }
        openApp()
        openRecentlyDeleted()
        awaitText(item.name)
        deletedAction(item.id, "完全に削除").performClick()
        awaitText("完全に削除する")

        runBlocking {
            repository.restoreItem(item.id, deletedAt).value()
            instant = deletedAt.plusMillis(1)
            repository.softDeleteItem(item.id).value()
        }
        compose.onNodeWithText("完全に削除する").performClick()
        awaitText("削除状態が変わりました。項目を選び直してください。")
        awaitText(item.name)
        assertEquals(instant, runBlocking { database.itemDao().findById(item.id)?.deletedAt })
        assertEquals(1, runBlocking { repository.observeHistory(item.id).first().size })
    }

    @Test
    fun failedRestorationKeepsRowAndAllowsRetry() {
        val item = runBlocking {
            val created = repository.createItem("復元を再試行").value()
            repository.softDeleteItem(created.id).value()
            created
        }
        var fail = false
        openApp {
            if (fail) throw IOException("Test restore write failure")
            repository
        }
        openRecentlyDeleted()
        awaitText("復元を再試行")
        compose.runOnIdle { fail = true }
        deletedAction(item.id, "復元").performClick()
        compose.onNodeWithText("復元する").performClick()
        awaitText("項目を復元できませんでした。もう一度お試しください。")
        awaitText("復元を再試行")
        compose.runOnIdle { fail = false }
        deletedAction(item.id, "復元").performClick()
        compose.onNodeWithText("復元する").performClick()
        awaitText("項目を復元しました")
        awaitText("最近削除した項目はありません")
    }

    private fun openRecentlyDeleted() {
        compose.onNodeWithContentDescription("その他の操作").performClick()
        compose.onNodeWithText("最近削除した項目").performClick()
        awaitText("最近削除した項目")
    }

    private fun deletedAction(id: String, label: String): SemanticsNodeInteraction =
        compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("deleted-item-$id")))

    @Test
    fun homeDragMovesFirstToLastAndBackAndKeepsItemDataAndNavigation() {
        val (first, second, third) = runBlocking {
            val first = repository.createItem("ドラッグ先頭", "猫", "保持するメモ", repository.today()).value()
            Triple(first, repository.createItem("ドラッグ中央").value(), repository.createItem("ドラッグ末尾").value())
        }
        val histories = runBlocking { repository.observeHistory(first.id).first() }
        openApp()
        awaitText(first.name)
        awaitText("項目を長押しして並び替え")
        val last = itemCenter(third.name)

        beginHomeDrag(first.name)
        moveHomeDrag(last + Offset(0f, 4f))
        endHomeDrag()
        awaitItemOrder(listOf(second.id, third.id, first.id))

        val top = itemCenter(second.name)
        beginHomeDrag(first.name)
        moveHomeDrag(top - Offset(0f, 4f))
        endHomeDrag()
        awaitItemOrder(listOf(first.id, second.id, third.id))
        assertEquals(first, runBlocking { repository.findActiveItem(first.id) })
        assertEquals(histories, runBlocking { repository.observeHistory(first.id).first() })
        compose.onNodeWithText("項目の詳細").assertDoesNotExist()

        compose.onNodeWithText(first.name).performClick()
        awaitText("項目の詳細")
        awaitText("保持するメモ")
    }

    @Test
    fun singleItemHasNoReorderActionAndStillOpensDetail() {
        runBlocking { repository.createItem("一件だけ").value() }
        openApp()
        awaitText("一件だけ")
        compose.onNodeWithText("項目を長押しして並び替え").assertDoesNotExist()
        val row = compose.onNodeWithText("一件だけ")
        assertTrue(row.fetchSemanticsNode().config[SemanticsActions.CustomActions].isEmpty())
        val center = itemCenter("一件だけ")
        compose.onRoot().performTouchInput {
            down(center)
            advanceEventTime(700)
            moveTo(center + Offset(0f, 50f))
            up()
        }
        compose.onNodeWithText("項目の詳細").assertDoesNotExist()
        row.performClick()
        awaitText("項目の詳細")
    }

    @Test
    fun draggingNearBottomScrollsAndMovesItemToPreviouslyOffscreenRows() {
        val items = runBlocking {
            (1..24).map { repository.createItem("スクロール項目 $it").value() }
        }
        openApp()
        awaitText(items.first().name)
        val list = compose.onNodeWithTag("home-item-list").fetchSemanticsNode().boundsInRoot

        beginHomeDrag(items.first().name)
        moveHomeDrag(Offset(list.center.x, list.bottom - 10f))
        compose.waitUntil(10_000) {
            compose.onNodeWithText(items.last().name).isDisplayed() &&
                compose.onNodeWithText(items.first().name).isDisplayed() &&
                itemCenter(items.last().name).y < itemCenter(items.first().name).y
        }
        endHomeDrag()

        awaitItemOrder(items.drop(1).map { it.id } + items.first().id)
        compose.onNodeWithText("項目の詳細").assertDoesNotExist()
    }

    @Test
    fun failingOrderWriteRestoresThePersistedOrder() {
        val first = runBlocking { repository.createItem("保存失敗の先頭").value() }
        val second = runBlocking { repository.createItem("保存失敗の末尾").value() }
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER reject_order BEFORE UPDATE OF sortOrder ON items
            BEGIN SELECT RAISE(ABORT, 'order write failure'); END
            """.trimIndent(),
        )
        openApp()
        awaitText(first.name)
        val bottom = itemCenter(second.name)

        beginHomeDrag(first.name)
        moveHomeDrag(bottom + Offset(0f, 4f))
        endHomeDrag()
        awaitText("並び順を保存できませんでした。もう一度お試しください。")
        awaitItemOrder(listOf(first.id, second.id))
        compose.waitUntil(5_000) { itemCenter(first.name).y < itemCenter(second.name).y }
    }

    @Test
    fun dragPreviewSurvivesHistoryAndDateFlowUpdates() {
        val first = runBlocking { repository.createItem("更新前の先頭").value() }
        val second = runBlocking { repository.createItem("更新前の中央", memo = "維持").value() }
        val third = runBlocking { repository.createItem("更新前の末尾").value() }
        openApp()
        awaitText(first.name)
        val bottom = itemCenter(third.name)
        beginHomeDrag(first.name)
        moveHomeDrag(bottom + Offset(0f, 4f))

        runBlocking { repository.recordToday(second.id).value() }
        compose.runOnIdle {
            instant = instant.plusSeconds(86_400)
            dateChanges.value += 1
        }
        awaitText("昨日", unmerged = true)
        compose.waitUntil(5_000) { itemCenter(second.name).y < itemCenter(third.name).y }
        endHomeDrag()
        awaitItemOrder(listOf(second.id, third.id, first.id))
    }

    @Test
    fun concurrentAddDeleteAndRestoreCancelStaleDragPreview() {
        val first = runBlocking { repository.createItem("競合の先頭").value() }
        val second = runBlocking { repository.createItem("競合の中央").value() }
        val third = runBlocking { repository.createItem("競合の末尾").value() }
        openApp()
        awaitText(first.name)
        fun startPreview() {
            val target = itemCenter(second.name)
            beginHomeDrag(first.name)
            moveHomeDrag(target + Offset(0f, 4f))
        }

        startPreview()
        val added = runBlocking { repository.createItem("競合で追加").value() }
        awaitText(added.name)
        endHomeDrag()
        awaitItemOrder(listOf(first.id, second.id, third.id, added.id))

        startPreview()
        runBlocking { repository.softDeleteItem(third.id).value() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(third.name).fetchSemanticsNodes().isEmpty() }
        endHomeDrag()
        awaitItemOrder(listOf(first.id, second.id, added.id))

        startPreview()
        runBlocking { repository.restoreItem(third.id, instant).value() }
        awaitText(third.name)
        endHomeDrag()
        awaitItemOrder(listOf(first.id, second.id, added.id, third.id))
    }

    @Test
    fun accessibilityActionsMoveItemsInBothDirections() {
        val (first, second) = runBlocking {
            repository.createItem("先頭の項目").value() to repository.createItem("末尾の項目").value()
        }
        openApp()
        awaitText(first.name)

        fun move(label: String) {
            val actions = compose.onNodeWithText(first.name).fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
            compose.runOnIdle { assertTrue(actions.single { it.label == label }.action()) }
        }

        move("下へ移動")
        awaitItemOrder(listOf(second.id, first.id))
        compose.waitUntil(5_000) {
            compose.onNodeWithText(first.name).fetchSemanticsNode()
                .config.getOrNull(SemanticsActions.CustomActions).orEmpty()
                .any { it.label == "上へ移動" }
        }
        move("上へ移動")
        awaitItemOrder(listOf(first.id, second.id))
    }

    private fun itemCenter(name: String): Offset = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.center

    private fun beginHomeDrag(name: String) {
        val center = itemCenter(name)
        compose.onRoot().performTouchInput {
            down(center)
            advanceEventTime(700L)
            moveTo(center + Offset(0f, 1f))
        }
        compose.onNodeWithText(name).assertIsNotEnabled()
    }

    private fun moveHomeDrag(destination: Offset) {
        compose.onRoot().performTouchInput { moveTo(destination) }
    }

    private fun endHomeDrag() {
        compose.onRoot().performTouchInput { up() }
    }

    private fun awaitItemOrder(ids: List<String>) {
        compose.waitUntil(8_000) {
            runBlocking { repository.observeActiveItems().first().map { it.id } } == ids
        }
    }

    @Test
    fun recentIconsCanBeSelectedInBothFormsAndSurviveItemDeletion() {
        val astronaut = "🧑🏽‍🚀"
        val flag = "🇯🇵"
        runBlocking {
            recentIcons.recordAfterSave(astronaut)
            recentIcons.recordAfterSave(flag)
        }
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "候補の項目")
        compose.onNodeWithTag("recent-icon-$astronaut").performScrollTo()
        compose.onNodeWithContentDescription("アイコン ${astronaut}を使う").assertHasClickAction().performClick()
        assertEquals(listOf(flag, astronaut), runBlocking { recentIcons.icons.first() })
        clickFormControl("保存")
        awaitText("最後にいつやった？")
        awaitText("候補の項目")
        val item = runBlocking { repository.observeActiveItems().first().single() }
        assertEquals(astronaut, item.icon)
        assertEquals(listOf(astronaut, flag), runBlocking { recentIcons.icons.first() })

        openEdit("候補の項目")
        compose.onNodeWithTag("recent-icon-$flag").performScrollTo().performClick()
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("項目の詳細")
        assertEquals(listOf(astronaut, flag), runBlocking { recentIcons.icons.first() })
        compose.onNodeWithText("項目を編集").performClick()
        compose.onNodeWithTag("recent-icon-$flag").performScrollTo().performClick()
        clickFormControl("保存")
        awaitText("項目の詳細")
        assertEquals(flag, runBlocking { repository.findActiveItem(item.id) }?.icon)
        assertEquals(listOf(flag, astronaut), runBlocking { recentIcons.icons.first() })

        runBlocking {
            repository.softDeleteItem(item.id).value()
            repository.restoreItem(item.id, instant).value()
            repository.recordToday(item.id).value()
            repository.softDeleteItem(item.id).value()
            repository.permanentlyDeleteItem(item.id, instant).value()
        }
        assertEquals(listOf(flag, astronaut), runBlocking { recentIcons.icons.first() })
        assertEquals(4, iconDataStore.attempts)
    }

    @Test
    fun iconHistorySkipsInputCancelValidationRoomFailureAndBlankSave() {
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        compose.onNodeWithText("最近使ったアイコン").assertDoesNotExist()
        enterField("アイコン（任意）", "猫")
        clickFormControl("保存")
        awaitText("項目名を入力してください。空白だけの名前は使えません。")
        compose.onNodeWithContentDescription("戻る").performClick()
        awaitText("まだ項目がありません")
        assertEquals(0, iconDataStore.attempts)

        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "履歴なしの項目")
        enterField("アイコン（任意）", "猫")
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_item_insert BEFORE INSERT ON items BEGIN SELECT RAISE(ABORT, 'test'); END",
        )
        clickFormControl("保存")
        awaitText("項目を保存できませんでした。もう一度お試しください。")
        assertEquals(0, iconDataStore.attempts)

        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_item_insert")
        enterField("アイコン（任意）", "　")
        clickFormControl("保存")
        awaitText("最後にいつやった？")
        awaitText("履歴なしの項目")
        assertEquals(0, iconDataStore.attempts)
    }

    @Test
    fun iconWriteFailureStillNavigatesAfterExactlyOneRoomInsert() {
        iconDataStore.failWrites = true
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        enterField("項目名（必須）", "保存済みの項目")
        enterField("アイコン（任意）", "猫")
        compose.onNodeWithText("保存").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { click ->
                click()
                click()
            }

        awaitText("最後にいつやった？")
        awaitText("保存済みの項目")
        assertEquals("猫", runBlocking { repository.observeActiveItems().first().single().icon })
        assertEquals(emptyList<String>(), runBlocking { recentIcons.icons.first() })
        assertEquals(1, iconDataStore.attempts)
    }

    @Test
    fun datePickerKeepsPendingSelectionWhenTodayChangesAndRechecksBeforeConfirming() {
        openApp()
        awaitText("まだ項目がありません")
        compose.onNodeWithContentDescription("項目を追加").performClick()
        clickFormControl("最初の実施日を記録する")
        clickFormControl("2024年3月8日")
        val pending = LocalDate.of(2024, 3, 7)
        calendarDay(pending).performClick()

        compose.runOnIdle {
            instant = instant.plusSeconds(86_400)
            dateChanges.value += 1
        }
        calendarDay(pending).assertIsSelected()
        calendarDay(LocalDate.of(2024, 3, 9)).assertIsEnabled()

        compose.runOnIdle { instant = instant.minusSeconds(3 * 86_400L) }
        // The OS clock can change before the screen receives its date-change event.
        compose.onNodeWithText("選択").performClick()
        compose.onNodeWithText("選択").assertIsDisplayed()
        compose.runOnIdle { dateChanges.value += 1 }
        calendarDay(pending).assertIsSelected().assertIsNotEnabled()
        compose.onNodeWithText("選択").assertIsNotEnabled()

        val valid = LocalDate.of(2024, 3, 6)
        calendarDay(valid).performClick()
        compose.onNodeWithText("選択").assertIsEnabled()
        compose.onNodeWithText("キャンセル").performClick()
        clickFormControl("2024年3月8日")
        calendarDay(LocalDate.of(2024, 3, 8)).assertIsSelected()
        calendarDay(valid).performClick()
        compose.onNodeWithText("選択").performClick()
        awaitText("2024年3月6日")
    }

    @Test
    fun editingHistoricalDateDisplaysAndSavesFirstGregorianDay() {
        val secondDay = LocalDate.of(1, 1, 2)
        val firstDay = secondDay.minusDays(1)
        val item = runBlocking { repository.createItem("古い日付", firstPerformedAt = secondDay).value() }
        openApp()
        openDetail("古い日付")
        openHistoryChange("1年1月2日")
        val locale = compose.activity.resources.configuration.locales[0]
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
        compose.onNodeWithText(secondDay.format(formatter), substring = true).assertIsSelected()
        compose.onNodeWithText(firstDay.format(formatter), substring = true).performClick()
        compose.onNodeWithText("変更する").performClick()
        assertLatestDate("1年1月1日")
        assertEquals(firstDay, runBlocking { repository.observeHistory(item.id).first().single().performedAt })
    }

    private fun openDetail(name: String) {
        awaitText(name)
        compose.onNodeWithText(name).performClick()
        awaitText("今日やった！")
    }

    private fun assertUnavailableDetail(name: String) {
        awaitText("項目が見つかりません。削除された可能性があります。")
        compose.onNodeWithText(name).assertDoesNotExist()
        compose.onNodeWithText("今日やった！").assertDoesNotExist()
        compose.onNodeWithText("項目を編集").assertDoesNotExist()
    }

    private fun openEdit(name: String) {
        openDetail(name)
        compose.onNodeWithText("項目を編集").performClick()
        awaitText("項目を編集")
        awaitField(name)
    }

    private fun awaitField(value: String) {
        val field = hasText(value) and hasSetTextAction()
        compose.waitUntil(5_000) { compose.onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(field).assertIsDisplayed()
    }

    private fun assertUnavailableEdit() {
        awaitText("項目が見つかりません。削除された可能性があります。")
        compose.onNodeWithText("保存").assertDoesNotExist()
        compose.onNodeWithText("項目を削除").assertDoesNotExist()
    }

    private fun calendarDay(date: LocalDate): SemanticsNodeInteraction {
        val locale = compose.activity.resources.configuration.locales[0]
        val formatter = DateFormat.getInstanceForSkeleton("yMMMMEEEEd", locale).apply {
            setContext(DisplayContext.CAPITALIZATION_FOR_STANDALONE)
            timeZone = TimeZone.GMT_ZONE
        }
        val label = formatter.format(Date.from(date.atStartOfDay(ZoneOffset.UTC).toInstant()))
        return compose.onNodeWithText(label, substring = true)
    }

    private fun enterField(label: String, value: String) {
        compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextReplacement(value)
    }

    private fun clickFormControl(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun openApp(
        retryMaintenance: () -> Unit = {},
        restoration: StateRestorationTester? = null,
        launchExternalActivity: (Intent) -> Unit = { compose.activity.startActivity(it) },
        loadRepository: suspend () -> LastDoneRepository = { repository },
    ) {
        val content: @Composable () -> Unit = {
            LastDoneTheme {
                LastDoneNavHost(
                    loadRepository, recentIcons, dateChanges, maintenanceFailed, retryMaintenance,
                    currentDate = repository::today,
                    launchExternalActivity = launchExternalActivity,
                )
            }
        }
        if (restoration != null) restoration.setContent(content) else compose.setContent(content)
    }

    private fun awaitGone(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    }

    private fun awaitText(text: String, unmerged: Boolean = false) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text, useUnmergedTree = unmerged).assertIsDisplayed()
    }

    private fun <T> OperationResult<T>.value(): T = (this as OperationResult.Success<T>).value
}
