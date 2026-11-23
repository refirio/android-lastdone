package org.refirio.lastdone.domain.rules

import com.ibm.icu.text.BreakIterator
import java.util.Locale

fun isValidItemIcon(icon: String?): Boolean {
    if (icon.isNullOrBlank()) return true

    // Use the same Unicode segmentation data on every Android release.
    val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT)
    boundaries.setText(icon)
    boundaries.first()
    boundaries.next()
    return boundaries.next() == BreakIterator.DONE
}
