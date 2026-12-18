package icu.windea.pls.lang.util

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiReference
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import icu.windea.pls.ChronicleDocBundle
import icu.windea.pls.core.collections.toArray
import icu.windea.pls.core.isExactDigit
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationTextColorPsiReference
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.localisation.psi.ParadoxLocalisationArgument
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextColorAwareElement
import icu.windea.pls.model.ParadoxGameType

object ParadoxLocalisationArgumentManager {
    fun getReferences(element: ParadoxLocalisationArgument): Array<out PsiReference> {
        return getReferencesFromCache(element)
    }

    private fun getReferencesFromCache(element: ParadoxLocalisationArgument): Array<out PsiReference> {
        ProgressManager.checkCanceled()
        return CachedValuesManager.getCachedValue(element) {
            val value = resolveReferences(element)
            CachedValueProvider.Result.create(value, element)
        }
    }

    private fun resolveReferences(element: ParadoxLocalisationArgument): Array<out PsiReference> {
        val references = mutableListOf<PsiReference>()
        val argumentText = element.text
        run {
            if (element !is ParadoxLocalisationTextColorAwareElement) return@run
            val i = argumentText.indexOfFirst { ParadoxTextColorManager.isColorIdInArgument(it) }
            if (i == -1) return@run
            val rangeInElement = TextRange(i, i + 1)
            val reference = ParadoxLocalisationTextColorPsiReference(element, rangeInElement)
            references += reference
        }
        return references.toArray(PsiReference.EMPTY_ARRAY)
    }

    fun getInfo(element: ParadoxLocalisationArgument): String {
        return getFormattingTagInfos(element.text, selectGameType(element)).joinToString("<br>")
    }

    fun getFormattingTagInfos(text: String, gameType: ParadoxGameType? = null): Set<String> {
        // https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/137

        if (text.isEmpty()) return emptySet()
        val set = mutableSetOf<String>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '*' || c == '^' -> {
                    set += ChronicleDocBundle.message("formattingTag.1")
                }
                c == '=' -> {
                    set += ChronicleDocBundle.message("formattingTag.2")
                }
                c.isExactDigit() -> {
                    set += ChronicleDocBundle.message("formattingTag.3")
                }
                c == '%' -> {
                    if (text.getOrNull(i + 1) != '%') {
                        set += ChronicleDocBundle.message("formattingTag.4")
                    } else {
                        set += ChronicleDocBundle.message("formattingTag.5")
                        i++
                    }
                }
                c == '+' -> {
                    set += ChronicleDocBundle.message("formattingTag.6")
                }
                c == '-' -> {
                    set += ChronicleDocBundle.message("formattingTag.7")
                }
                c == 'q' || c == 'Q' -> {
                    if (gameType == ParadoxGameType.Vic3) {
                        set += ChronicleDocBundle.message("formattingTag.q")
                    }
                }
            }
            i++
        }
        return set
    }
}
