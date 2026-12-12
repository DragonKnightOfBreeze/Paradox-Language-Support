package icu.windea.pls.lang.util

import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * @see ParadoxLocalisationManager
 */
@RunWith(Parameterized::class)
class ParadoxLocalisationManagerTest(
    private val text: String,
    private val checkEscape: Boolean,
    private val expected: Boolean,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: isRichLocalisationText(\"{0}\", checkEscape={1}) -> {2}")
        fun data(): List<Array<Any>> = listOf(
            // checkEscape = true
            arrayOf("", true, false),
            arrayOf(" ", true, false),
            arrayOf("abc", true, false),
            arrayOf("abc[", true, true),
            arrayOf("abc[[", true, true),
            arrayOf("abc\\[", true, true),
            arrayOf("abc]", true, false),
            arrayOf("abc$", true, true),
            arrayOf("abc\\$", true, false),
            arrayOf("abc§", true, true),
            arrayOf("abc\\§", true, false),
            arrayOf("abc£", true, true),
            arrayOf("abc\\£", true, false),
            arrayOf("abc#", true, true),
            arrayOf("abc\\#", true, false),
            arrayOf("abc@", true, true),
            arrayOf("abc\\@", true, false),
            arrayOf("abc|||def", true, true),
            arrayOf("abc|def", true, true),
            arrayOf("abc\\|def", true, false),
            arrayOf("abc&!t", true, true),
            arrayOf("abc&t", true, true),
            arrayOf("abc\\&t", true, false),

            // checkEscape = false
            arrayOf("", false, false),
            arrayOf(" ", false, false),
            arrayOf("abc", false, false),
            arrayOf("abc[", false, true),
            arrayOf("abc[[", false, true),
            arrayOf("abc\\[", false, true),
            arrayOf("abc]", false, false),
            arrayOf("abc$", false, true),
            arrayOf("abc\\$", false, true),
            arrayOf("abc§", false, true),
            arrayOf("abc\\§", false, true),
            arrayOf("abc£", false, true),
            arrayOf("abc\\£", false, true),
            arrayOf("abc#", false, true),
            arrayOf("abc\\#", false, true),
            arrayOf("abc@", false, true),
            arrayOf("abc\\@", false, true),
            arrayOf("abc|||def", false, true),
            arrayOf("abc|def", false, true),
            arrayOf("abc\\|def", false, true),
            arrayOf("abc&!t", false, true),
            arrayOf("abc&t", false, true),
            arrayOf("abc\\&t", false, true),
        )
    }

    @Test
    fun isRichLocalisationText() {
        Assert.assertEquals(expected, ParadoxLocalisationManager.isRichLocalisationText(text, checkEscape = checkEscape))
    }
}
