package icu.windea.pls.ep.resolve.parameter

import com.intellij.openapi.util.TextRange
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.lang.resolve.util.ParadoxLocalisationParameterSupportFactory
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement

class ParadoxBaseLocalisationParameterSupport : ParadoxLocalisationParameterSupport {
    override fun resolveParameter(localisationElement: ParadoxLocalisationProperty, name: String): ParadoxLocalisationParameterLightElement? {
        return ParadoxLocalisationParameterSupportFactory.resolveParameter(localisationElement, name)
    }

    override fun resolveParameter(element: ParadoxLocalisationParameter): ParadoxLocalisationParameterLightElement? {
        val name = element.name
        return ParadoxLocalisationParameterSupportFactory.resolveParameter(element, name)
    }

    override fun resolveArgument(element: ParadoxScriptExpressionElement, rangeInExpression: TextRange?, config: CwtConfig<*>): ParadoxLocalisationParameterLightElement? {
        // TODO [review] 3.1.1+ 在 `ParadoxParameterSupport.resolveArgument` 中，以 `ParadoxParameterSupportFactory.resolveArgumentForDefinition` 为例，目前并不会用到 `rangeInExpression`。
        //  需要评估这里是应对齐行为（`val name = element.value`），还是仍然应首先尝试截取（`val name = rangeInExpression?.substring(element.value) ?: element.name`）。
        //  就目前的实际游戏行为来看，脚本文件中的本地化传入参数（`localisationArgument`）仅来自属性键，并且可以用双引号括起，并且其参数值可以继续传入脚本参数。
        //  例如，`"MAX" = $MAX$`。
        val name = rangeInExpression?.substring(element.value) ?: element.name
        return ParadoxLocalisationParameterSupportFactory.resolveArgument(element, name, config)
    }
}
