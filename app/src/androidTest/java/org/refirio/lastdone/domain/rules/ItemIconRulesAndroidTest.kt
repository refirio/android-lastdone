package org.refirio.lastdone.domain.rules

import android.icu.text.BreakIterator
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemIconRulesAndroidTest {
    @Test
    fun validatesExtendedGraphemeClustersOnDevice() {
        val expectations = listOf(
            "猫" to true,
            "A" to true,
            "😀" to true,
            "🇯🇵" to true,
            "👍🏽" to true,
            "👩‍👩‍👧‍👦" to true,
            "🧑🏽‍🚀" to true,
            "🙂‍↔️" to true,
            "✈️" to true,
            "e\u0301" to true,
            "猫A" to false,
            "🇯🇵🇫🇷" to false,
            "😀😀" to false,
            " A" to false,
        )

        val platformDifferences = expectations.filter { (icon, expected) ->
            val platform = BreakIterator.getCharacterInstance(Locale.ROOT)
            platform.setText(icon)
            platform.first()
            platform.next()
            (platform.next() == BreakIterator.DONE) != expected
        }.map { it.first }
        Log.i("LastDoneIconTest", "API ${Build.VERSION.SDK_INT}: platform ICU differs on $platformDifferences")

        for ((icon, expected) in expectations) assertEquals(icon, expected, isValidItemIcon(icon))
        for (empty in listOf(null, "", " \t　\n")) assertEquals(true, isValidItemIcon(empty))
    }
}
