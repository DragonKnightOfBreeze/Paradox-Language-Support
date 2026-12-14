package icu.windea.pls.ep.util.data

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
import icu.windea.pls.lang.data.ParadoxScriptData
import icu.windea.pls.lang.data.ParadoxScriptDataResolver
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.model.data.ParadoxDefinitionData
import icu.windea.pls.model.data.ParadoxDefinitionDataBase

/**
 * 支持符合以下条件的定义的数据：
 * - 其类型继承自 [ParadoxDefinitionDataBase]。
 * - 其类型注有适当的注解（[ForGameType]、[ForDefinitionType]）。
 */
class ParadoxBaseDefinitionDataProvider : ParadoxDefinitionDataProvider {
    private val keyCache = CacheBuilder().build<Class<out ParadoxDefinitionData>, Key<CachedValue<ParadoxDefinitionData>>> {
        val shortKey = it.name.removePrefix("icu.windea.pls.model.data.")
        createKey("cached.paradox.definition.data:$shortKey")
    }

    override fun <T : ParadoxDefinitionData> supports(element: ParadoxDefinitionElement, type: Class<T>, lenient: Boolean): Boolean {
        if (lenient) return true
        val definitionInfo = element.definitionInfo ?: return false
        if (!ChronicleAnnotationService.check(type, definitionInfo.gameType)) return false
        if (!ChronicleAnnotationService.check(type, definitionInfo)) return false
        return true
    }

    override fun <T : ParadoxDefinitionData> get(element: ParadoxDefinitionElement, type: Class<T>): T? {
        return getFromCache(element, type)
    }

    private fun <T : ParadoxDefinitionData> getFromCache(element: ParadoxDefinitionElement, type: Class<T>): T? {
        val key = getKey(type)
        return CachedValuesManager.getCachedValue(element, key) {
            ProgressManager.checkCanceled()
            val value = getData(element, type)
            val trackers = with(ChronicleModificationTrackers) {
                listOf(element, ScriptedVariables, InlineScripts)
            }
            CachedValueProvider.Result.create(value, trackers)
        }
    }

    private fun <T : ParadoxDefinitionData> getKey(type: Class<T>): Key<CachedValue<T>> {
        return keyCache.get(type).cast()
    }

    private fun <T : ParadoxDefinitionData> getData(element: ParadoxDefinitionElement, type: Class<T>): T? {
        try {
            val scriptData = ParadoxScriptDataResolver.INLINE.resolve(element) ?: return null
            val data = type.getConstructor(ParadoxScriptData::class.java).newInstance(scriptData)
            return data
        } catch (e: Exception) {
            checkCancellation(e)
            thisLogger().warn("Cannot create definition data (type: $type)", e)
            return null
        }
    }
}
