package echo.music.iad1tya.ui.screens.library

import java.text.Collator
import java.util.Locale

/**
 * Natural alphanumeric comparator for Spotify-style Library sorting.
 * Orders numbers numerically ("Mix 2" before "Mix 10") and letters case-insensitively.
 */
object NaturalSortComparator : Comparator<String> {
  private val collator: Collator =
    Collator.getInstance(Locale.getDefault()).apply {
      strength = Collator.PRIMARY
    }

  override fun compare(a: String, b: String): Int {
    val s1 = a.trim()
    val s2 = b.trim()
    var i1 = 0
    var i2 = 0

    while (i1 < s1.length && i2 < s2.length) {
      val c1 = s1[i1]
      val c2 = s2[i2]

      if (c1.isDigit() && c2.isDigit()) {
        val start1 = i1
        while (i1 < s1.length && s1[i1].isDigit()) i1++
        val start2 = i2
        while (i2 < s2.length && s2[i2].isDigit()) i2++

        val num1 = s1.substring(start1, i1).trimStart('0').ifEmpty { "0" }
        val num2 = s2.substring(start2, i2).trimStart('0').ifEmpty { "0" }

        if (num1.length != num2.length) {
          return num1.length.compareTo(num2.length)
        }
        val numCmp = num1.compareTo(num2)
        if (numCmp != 0) return numCmp
      } else {
        val start1 = i1
        while (i1 < s1.length && !s1[i1].isDigit()) i1++
        val start2 = i2
        while (i2 < s2.length && !s2[i2].isDigit()) i2++

        val textCmp = collator.compare(s1.substring(start1, i1), s2.substring(start2, i2))
        if (textCmp != 0) return textCmp
      }
    }

    return s1.length.compareTo(s2.length)
  }
}
