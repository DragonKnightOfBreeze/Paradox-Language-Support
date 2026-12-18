package icu.windea.pls.lang.resolve.util

import com.intellij.psi.util.parentOfType
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.core.annotations.Optimized
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.text.ParadoxResolutionTextValidator
import icu.windea.pls.lang.util.ParadoxLocalisationParameterManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement

@Optimized
object ParadoxLocalisationParameterSupportFactory {
    fun resolveParameter(localisationElement: ParadoxLocalisationProperty, name: String): ParadoxLocalisationParameterLightElement? {
        if (!ParadoxResolutionTextValidator.localisationParameterName(name)) return null // skip
        val localisationName = localisationElement.name
        if (!ParadoxResolutionTextValidator.localisationName(localisationName)) return null // skip
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val file = localisationElement.containingFile
        val gameType = selectGameType(file) ?: return null
        val project = file.project
        val readWriteAccess = ReadWriteAccess.Read
        val resolved = ParadoxLocalisationParameterLightElement(localisationElement, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }

    fun resolveParameter(element: ParadoxLocalisationParameter, name: String): ParadoxLocalisationParameterLightElement? {
        if (!ParadoxResolutionTextValidator.localisationParameterName(name)) return null // skip
        val localisationElement = element.parentOfType<ParadoxLocalisationProperty>(withSelf = false) ?: return null
        val localisationName = localisationElement.name
        if (!ParadoxResolutionTextValidator.localisationName(localisationName)) return null // skip
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val file = localisationElement.containingFile
        val gameType = selectGameType(file) ?: return null
        val project = file.project
        val readWriteAccess = ReadWriteAccess.Read
        val resolved = ParadoxLocalisationParameterLightElement(element, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }

    fun resolveArgument(element: ParadoxScriptExpressionElement, name: String, config: CwtConfig<*>): ParadoxLocalisationParameterLightElement? {
        if (!ParadoxResolutionTextValidator.localisationParameterName(name)) return null // skip
        if (config !is CwtPropertyConfig || config.configExpression.type != CwtDataTypes.LocalisationParameter) return null
        val localisationReferenceElement = ParadoxLocalisationParameterManager.getLocalisationReferenceElement(element, config) ?: return null
        val localisationName = localisationReferenceElement.name
        if (!ParadoxResolutionTextValidator.localisationName(localisationName)) return null // skip
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val readWriteAccess = ReadWriteAccess.Write
        val configGroup = config.configGroup
        val gameType = configGroup.gameType
        val project = configGroup.project
        val resolved = ParadoxLocalisationParameterLightElement(element, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }
}
