package icu.windea.pls.ep.util.presentation

import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import icu.windea.pls.base.ChronicleModificationTrackers
import icu.windea.pls.base.annotations.ChronicleAnnotationService
import icu.windea.pls.base.annotations.ForDefinitionType
import icu.windea.pls.base.annotations.ForGameType
import icu.windea.pls.core.cast
import icu.windea.pls.core.checkCancellation
import icu.windea.pls.core.util.cache.CacheBuilder
import icu.windea.pls.core.util.createKey
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.model.presentation.ParadoxDefinitionPresentation
import icu.windea.pls.model.presentation.ParadoxDefinitionPresentationBase

/**
 * 支持符合以下条件的定义的数据：
 * - 其类型继承自 [ParadoxDefinitionPresentationBase]。
 * - 其类型注有适当的注解（[ForGameType]、[ForDefinitionType]）。
 */
class ParadoxBaseDefinitionPresentationProvider : ParadoxDefinitionPresentationProvider {
    private val keyCache = CacheBuilder().build<Class<out ParadoxDefinitionPresentation>, Key<CachedValue<ParadoxDefinitionPresentation>>> {
        val shortKey = it.name.removePrefix("icu.windea.pls.model.presentation.")
        createKey("cached.paradox.definition.presentation:$shortKey")
    }

    override fun <T : ParadoxDefinitionPresentation> supports(element: ParadoxDefinitionElement, type: Class<T>, lenient: Boolean): Boolean {
        if (lenient) return true
        val definitionInfo = element.definitionInfo ?: return false
        if (!ChronicleAnnotationService.check(type, definitionInfo.gameType)) return false
        if (!ChronicleAnnotationService.check(type, definitionInfo)) return false
        return true
    }

    override fun <T : ParadoxDefinitionPresentation> get(element: ParadoxDefinitionElement, type: Class<T>): T? {
        return getFromCache(element, type)
    }

    private fun <T : ParadoxDefinitionPresentation> getFromCache(element: ParadoxDefinitionElement, type: Class<T>): T? {
        val key = getKey(type)
        return CachedValuesManager.getCachedValue(element, key) {
            ProgressManager.checkCanceled()
            val value = getPresentation(element, type)
            val trackers = with(ChronicleModificationTrackers) {
                listOf(element, ScriptFile, LocalisationFile)
            }
            CachedValueProvider.Result.create<T?>(value, trackers)
        }
    }

    private fun <T : ParadoxDefinitionPresentation> getKey(type: Class<T>): Key<CachedValue<T>> {
        return keyCache.get(type).cast()
    }

    private fun <T : ParadoxDefinitionPresentation> getPresentation(element: ParadoxDefinitionElement, type: Class<T>): T? {
        try {
            val presentation = type.getConstructor(ParadoxDefinitionElement::class.java).newInstance(element)
            return presentation
        } catch (e: Exception) {
            checkCancellation(e)
            thisLogger().warn("Cannot create definition presentation (type: $type)", e)
            return null
        }
    }
}
