package icu.windea.pls.ep.resolve.parameter

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.parentOfType
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.core.orNull
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.util.ParadoxLocalisationParameterManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement

class ParadoxBaseLocalisationParameterSupport : ParadoxLocalisationParameterSupport {
    override fun resolveParameter(localisationElement: ParadoxLocalisationProperty, name: String): ParadoxLocalisationParameterLightElement? {
        val localisationName = localisationElement.name.orNull() ?: return null
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val file = localisationElement.containingFile
        val gameType = selectGameType(file) ?: return null
        val project = file.project
        val readWriteAccess = ReadWriteAccess.Read
        val resolved = ParadoxLocalisationParameterLightElement(localisationElement, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }

    override fun resolveParameter(element: ParadoxLocalisationParameter): ParadoxLocalisationParameterLightElement? {
        val name = element.name.orNull() ?: return null
        val localisationElement = element.parentOfType<ParadoxLocalisationProperty>(withSelf = false) ?: return null
        val localisationName = localisationElement.name.orNull() ?: return null
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val file = localisationElement.containingFile
        val gameType = selectGameType(file) ?: return null
        val project = file.project
        val readWriteAccess = ReadWriteAccess.Read
        val resolved = ParadoxLocalisationParameterLightElement(element, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }

    override fun resolveArgument(element: ParadoxScriptExpressionElement, rangeInExpression: TextRange?, config: CwtConfig<*>): ParadoxLocalisationParameterLightElement? {
        if (config !is CwtPropertyConfig || config.configExpression.type != CwtDataTypes.LocalisationParameter) return null
        // TODO [review] 3.1.1+ 在 `ParadoxParameterSupport.resolveArgument` 中，以 `ParadoxParameterSupportFactory.resolveArgumentForDefinition` 为例，目前并不会用到 `rangeInExpression`。
        //  需要评估这里是应对齐行为（`val name = element.value`），还是仍然应首先尝试截取（`val name = rangeInExpression?.substring(element.value) ?: element.name`）。
        //  就目前的实际游戏行为来看，脚本文件中的本地化传入参数（`localisationArgument`）仅来自属性键，并且可以用双引号括起，并且其参数值可以继续传入脚本参数。
        //  例如，`"$MAX$" = $MAX$`。
        val name = try {
            rangeInExpression?.substring(element.value) ?: element.name
        } catch (e: StringIndexOutOfBoundsException) {
            println(1)
            throw e
        }
        val localisationReferenceElement = ParadoxLocalisationParameterManager.getLocalisationReferenceElement(element, config) ?: return null
        val localisationName = localisationReferenceElement.name.orNull() ?: return null
        val localisationIcon = ChronicleIcons.Nodes.Localisation
        val readWriteAccess = ReadWriteAccess.Write
        val configGroup = config.configGroup
        val gameType = configGroup.gameType
        val project = configGroup.project
        val resolved = ParadoxLocalisationParameterLightElement(element, name, localisationName, localisationIcon, readWriteAccess, gameType, project)
        return resolved
    }
}
