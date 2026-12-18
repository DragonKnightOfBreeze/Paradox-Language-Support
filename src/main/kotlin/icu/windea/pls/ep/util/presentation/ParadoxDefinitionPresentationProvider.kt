package icu.windea.pls.ep.util.presentation

import com.intellij.openapi.extensions.ExtensionPointName
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.model.presentation.ParadoxDefinitionPresentation

/**
 * 用于得到定义的图形展示。
 */
interface ParadoxDefinitionPresentationProvider {
    fun <T : ParadoxDefinitionPresentation> supports(element: ParadoxDefinitionElement, type: Class<T>, lenient: Boolean = false): Boolean

    fun <T : ParadoxDefinitionPresentation> get(element: ParadoxDefinitionElement, type: Class<T>): T?

    companion object INSTANCE {
        @JvmField val EP_NAME = ExtensionPointName<ParadoxDefinitionPresentationProvider>("icu.windea.pls.definitionPresentationProvider")
    }
}
