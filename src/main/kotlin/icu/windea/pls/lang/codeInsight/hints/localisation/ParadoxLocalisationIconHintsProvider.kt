package icu.windea.pls.lang.codeInsight.hints.localisation

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.codeInsight.hints.SettingsKey
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.endOffset
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.base.settings.ChroniclePresentationSettings
import icu.windea.pls.core.createPointer
import icu.windea.pls.core.util.ImageFrameInfo
import icu.windea.pls.lang.codeInsight.hints.AsyncIconPresentation
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsContext
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsProvider
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsService
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsSettings
import icu.windea.pls.lang.codeInsight.hints.addInlinePresentation
import icu.windea.pls.lang.isParameterized
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.resolve.ParadoxImageService
import icu.windea.pls.lang.util.ParadoxLocalisationIconManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon

/**
 * 为本地化图标显示渲染后图标。
 *
 * 对应的图标需要大小合适且存在。
 */
@Suppress("UnstableApiUsage")
class ParadoxLocalisationIconHintsProvider : ParadoxHintsProvider() {
    private val settingsKey = SettingsKey<ParadoxHintsSettings>("paradox.localisation.localisationIcon")

    override val name get() = ChronicleBundle.message("localisation.hints.localisationIcon")
    override val description get() = ChronicleBundle.message("localisation.hints.localisationIcon.description")
    override val key get() = settingsKey

    override val renderIcon get() = true

    // icu.windea.pls.tool.localisation.ParadoxLocalisationTextInlayRenderer.renderIconTo

    context(context: ParadoxHintsContext)
    override fun collectFromElement(element: PsiElement, sink: InlayHintsSink) {
        if (element !is ParadoxLocalisationIcon) return
        val name = element.name ?: return
        if (name.isEmpty()) return
        if (name.isParameterized()) return

        val resolved = element.reference?.resolve()
        val iconFrame = ParadoxLocalisationIconManager.getFrame(element)
        val iconFrameInfo = ImageFrameInfo.of(iconFrame)
        val iconResolveResult = when (resolved) {
            is ParadoxDefinitionElement -> ParadoxImageService.resolveByDefinition(resolved, iconFrameInfo)
            is PsiFile -> ParadoxImageService.resolveByFile(resolved, iconFrameInfo)
            else -> null
        }
        if (iconResolveResult == null) return

        // 如果无法解析（包括对应文件不存在的情况）就直接跳过
        if (!iconResolveResult.canResolve()) return
        val maxHeight = ChroniclePresentationSettings.getInstance().state.inlayTextIconHeightLimit
        val pointer = resolved?.createPointer(context.project)
        sink.addInlinePresentation(element.endOffset, smallInset = true) {
            // 点击可以导航到声明处（定义或图片）
            add(AsyncIconPresentation(context, iconResolveResult, maxHeight, pointer))
        }
    }

    context(context: ParadoxHintsContext)
    override fun collectForPreview(element: PsiElement, sink: InlayHintsSink) {
        if (element !is ParadoxLocalisationIcon) return
        ParadoxHintsService.fillPreviewIconData(element, sink, ChronicleIcons.Nodes.LocalisationIcon)
    }
}
