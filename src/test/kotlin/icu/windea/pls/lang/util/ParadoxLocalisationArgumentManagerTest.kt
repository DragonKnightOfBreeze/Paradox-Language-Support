package icu.windea.pls.lang.util

import icu.windea.pls.ChronicleDocBundle
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxLocalisationArgumentManager
 */
class ParadoxLocalisationArgumentManagerTest {
    @Test
    fun getFormattingTagInfos_empty() {
        Assert.assertEquals(emptySet<String>(), ParadoxLocalisationArgumentManager.getFormattingTagInfos(""))
    }

    @Test
    fun getFormattingTagInfos_unrecognizedOnly() {
        Assert.assertEquals(emptySet<String>(), ParadoxLocalisationArgumentManager.getFormattingTagInfos("Y"))
        Assert.assertEquals(emptySet<String>(), ParadoxLocalisationArgumentManager.getFormattingTagInfos("abc"))
    }

    @Test
    fun getFormattingTagInfos_siUnitsAndSignAndColor() {
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.1")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("*"))
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.1")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("^"))
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.2")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("="))
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.3")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("2"))
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.6")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("+"))
        Assert.assertEquals(setOf(ChronicleDocBundle.message("formattingTag.7")), ParadoxLocalisationArgumentManager.getFormattingTagInfos("-"))
    }

    @Test
    fun getFormattingTagInfos_singlePercent() {
        Assert.assertEquals(
            setOf(ChronicleDocBundle.message("formattingTag.4")),
            ParadoxLocalisationArgumentManager.getFormattingTagInfos("%"),
        )
    }

    @Test
    fun getFormattingTagInfos_doublePercent_doesNotDoubleCountSinglePercent() {
        Assert.assertEquals(
            setOf(ChronicleDocBundle.message("formattingTag.5")),
            ParadoxLocalisationArgumentManager.getFormattingTagInfos("%%"),
        )
        Assert.assertEquals(
            setOf(ChronicleDocBundle.message("formattingTag.5")),
            ParadoxLocalisationArgumentManager.getFormattingTagInfos("%%%%"),
        )
    }

    @Test
    fun getFormattingTagInfos_triplePercent_includesBothDoubleAndSinglePercent() {
        Assert.assertEquals(
            setOf(ChronicleDocBundle.message("formattingTag.5"), ChronicleDocBundle.message("formattingTag.4")),
            ParadoxLocalisationArgumentManager.getFormattingTagInfos("%%%"),
        )
    }

    @Test
    fun getFormattingTagInfos_combinedTagsWithDoublePercent() {
        Assert.assertEquals(
            setOf(
                ChronicleDocBundle.message("formattingTag.3"),
                ChronicleDocBundle.message("formattingTag.5"),
                ChronicleDocBundle.message("formattingTag.6"),
            ),
            ParadoxLocalisationArgumentManager.getFormattingTagInfos("+2%%"),
        )
    }

    @Test
    fun getFormattingTagInfos_quoteEscapeOnlyForVic3() {
        val expected = setOf(ChronicleDocBundle.message("formattingTag.q"))
        Assert.assertEquals(expected, ParadoxLocalisationArgumentManager.getFormattingTagInfos("q", ParadoxGameType.Vic3))
        Assert.assertEquals(expected, ParadoxLocalisationArgumentManager.getFormattingTagInfos("Q", ParadoxGameType.Vic3))
        Assert.assertEquals(emptySet<String>(), ParadoxLocalisationArgumentManager.getFormattingTagInfos("q", ParadoxGameType.Stellaris))
        Assert.assertEquals(emptySet<String>(), ParadoxLocalisationArgumentManager.getFormattingTagInfos("q", null))
    }
}
