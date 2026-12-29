package icu.windea.pls.lang.codeInsight.hints

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.psi.PsiElement
import com.intellij.psi.util.endOffset
import com.intellij.testFramework.LightVirtualFile
import icu.windea.pls.core.collections.forEachFast
import icu.windea.pls.core.orNull
import icu.windea.pls.core.runCatchingCancellable
import icu.windea.pls.core.ui.toIcon
import icu.windea.pls.core.util.io.ImageIoService
import icu.windea.pls.core.util.recursion.RecursionService
import icu.windea.pls.ep.codeInsight.hints.ParadoxHintTextProvider
import icu.windea.pls.lang.psi.ParadoxFile
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.orSpecific
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import javax.swing.Icon

@Suppress("UnstableApiUsage")
object ParadoxHintsService {
    private val previewIconCache = ConcurrentHashMap<String, Optional<Icon>>()
    /**
     * @see ParadoxHintTextProvider.getHintText
     */
    @Suppress("unused")
    fun getHintText(element: PsiElement): String? {
        val gameType = selectGameType(element)
        val eps = ParadoxHintTextProvider.EP_NAME.extensionList
        eps.asReversed().forEachFast f@{ ep -> // reverse before iteration
            if (gameType.orSpecific() != null && !ep.supports(gameType)) return@f // check game type first
            ep.getHintText(element)?.orNull()?.let { return it }
        }
        return null
    }

    /**
     * @see ParadoxHintTextProvider.getHintLocalisation
     */
    fun getHintLocalisation(element: PsiElement): ParadoxLocalisationProperty? {
        val gameType = selectGameType(element)
        val eps = ParadoxHintTextProvider.EP_NAME.extensionList
        eps.asReversed().forEachFast f@{ ep -> // reverse before iteration
            if (gameType.orSpecific() != null && !ep.supports(gameType)) return@f // check game type first
            ep.getHintLocalisation(element)?.let { return it }
        }
        return null
    }

    fun detectPreview(file: ParadoxFile, index: Int): Boolean {
        // 首先判断是否是内存文件，然后再根据堆栈来判断
        val vFile = file.viewProvider.virtualFile
        if (vFile !is LightVirtualFile) return false
        val currentStackTrace = RecursionService.getCurrentStackTrace()
        val toDetect = currentStackTrace.getOrNull(index) ?: return false
        if (toDetect.className != "com.intellij.codeInsight.hints.settings.language.NewInlayProviderSettingsModel") return false
        if (toDetect.methodName != "collectData") return false
        return true
    }

    context(provider: ParadoxHintsProvider, context: ParadoxHintsContext)
    fun fillPreviewData(element: PsiElement, sink: InlayHintsSink) {
        val providerId = provider.key.id
        val offset = element.endOffset
        val text = ParadoxHintsPreviewBundle.get(providerId, offset) ?: return
        sink.addInlinePresentation(offset) { text(text) }
    }

    context(provider: ParadoxHintsProvider, context: ParadoxHintsContext)
    fun fillPreviewIconData(element: PsiElement, sink: InlayHintsSink, fallbackIcon: Icon) {
        val providerId = provider.key.id
        val offset = element.endOffset
        val marker = ParadoxHintsPreviewBundle.get(providerId, offset) ?: return
        val icon = loadPreviewIcon(marker) ?: fallbackIcon
        sink.addInlinePresentation(offset, smallInset = true) { icon(icon) }
    }

    internal fun loadPreviewIcon(resourcePath: String): Icon? {
        if (!resourcePath.startsWith("/")) return null
        return previewIconCache.computeIfAbsent(resourcePath) { path ->
            val loaded = runCatchingCancellable {
                javaClass.getResourceAsStream(path)?.use { stream ->
                    ImageIoService.readImage(stream).toIcon()
                }
            }.getOrNull()
            Optional.ofNullable(loaded)
        }.orElse(null)
    }

    internal fun clearPreviewIconCacheForTests() {
        previewIconCache.clear()
    }
}
