package icu.windea.pls.lang.util

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxLocalisationManager
 */
class ParadoxLocalisationManagerTest {
    @Test
    fun isRichLocalisationText() {
        val cases = listOf(
            // checkEscape = true
            Triple("", true, false),
            Triple(" ", true, false),
            Triple("abc", true, false),
            Triple("abc[", true, true),
            Triple("abc[[", true, true),
            Triple("abc\\[", true, true),
            Triple("abc]", true, false),
            Triple("abc$", true, true),
            Triple("abc\\$", true, false),
            Triple("abc§", true, true),
            Triple("abc\\§", true, false),
            Triple("abc£", true, true),
            Triple("abc\\£", true, false),
            Triple("abc#", true, true),
            Triple("abc\\#", true, false),
            Triple("abc@", true, true),
            Triple("abc\\@", true, false),
            Triple("abc|||def", true, true),
            Triple("abc|def", true, true),
            Triple("abc\\|def", true, false),
            Triple("abc&!t", true, true),
            Triple("abc&t", true, true),
            Triple("abc\\&t", true, false),

            // checkEscape = false
            Triple("", false, false),
            Triple(" ", false, false),
            Triple("abc", false, false),
            Triple("abc[", false, true),
            Triple("abc[[", false, true),
            Triple("abc\\[", false, true),
            Triple("abc]", false, false),
            Triple("abc$", false, true),
            Triple("abc\\$", false, true),
            Triple("abc§", false, true),
            Triple("abc\\§", false, true),
            Triple("abc£", false, true),
            Triple("abc\\£", false, true),
            Triple("abc#", false, true),
            Triple("abc\\#", false, true),
            Triple("abc@", false, true),
            Triple("abc\\@", false, true),
            Triple("abc|||def", false, true),
            Triple("abc|def", false, true),
            Triple("abc\\|def", false, true),
            Triple("abc&!t", false, true),
            Triple("abc&t", false, true),
            Triple("abc\\&t", false, true),
        )

        collectMatrixFailures("isRichLocalisationText matrix") {
            for ((text, checkEscape, expected) in cases) {
                runCase("checkEscape=$checkEscape: \"$text\"") {
                    Assert.assertEquals(expected, ParadoxLocalisationManager.isRichLocalisationText(text, checkEscape = checkEscape))
                }
            }
        }
    }
}
