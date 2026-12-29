package icu.windea.pls.ep.index

import com.intellij.psi.util.startOffset
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.config.aliasConfig
import icu.windea.pls.config.config.containingDirectConfig
import icu.windea.pls.config.match.CwtConfigExpressionMatchService
import icu.windea.pls.config.select.selectConfigScope
import icu.windea.pls.core.castOrNull
import icu.windea.pls.core.collections.findFast
import icu.windea.pls.core.orNull
import icu.windea.pls.core.select.one
import icu.windea.pls.core.util.io.readIntFast
import icu.windea.pls.core.util.io.readOrReadFrom
import icu.windea.pls.core.util.io.readUTFFast
import icu.windea.pls.core.util.io.writeIntFast
import icu.windea.pls.core.util.io.writeOrWriteFrom
import icu.windea.pls.core.util.io.writeUTFFast
import icu.windea.pls.lang.index.ParadoxMergedIndexScriptContext
import icu.windea.pls.lang.index.ParadoxMergedIndexTypes
import icu.windea.pls.lang.isParameterized
import icu.windea.pls.lang.select.selectScope
import icu.windea.pls.lang.util.ParadoxEventManager
import icu.windea.pls.model.ParadoxDefinitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ParadoxDefinitionTypes
import icu.windea.pls.model.index.ParadoxEventInEventIndexInfo
import icu.windea.pls.model.index.ParadoxEventInOnActionIndexInfo
import icu.windea.pls.model.index.ParadoxOnActionInEventIndexInfo
import icu.windea.pls.model.index.ParadoxScopeInferrableDefinitionIndexInfo
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import java.io.DataInput
import java.io.DataOutput

class ParadoxScopeInferrableDefinitionMergedIndexSupport : ParadoxMergedIndexSupportBase<ParadoxScopeInferrableDefinitionIndexInfo>() {
    private val compressComparator = compareBy<ParadoxScopeInferrableDefinitionIndexInfo> { it.typeExpression }

    override val type = ParadoxMergedIndexTypes.ScopeInferrableDefinition

    override fun buildDataForExpression(element: ParadoxScriptStringExpressionElement, context: ParadoxMergedIndexScriptContext) {
        val expression = element.value
        if (expression.isEmpty() || expression.isParameterized()) return // skip if expression is empty or parameterized
        val config = context.configs.findFast { matchesConfig(it) }
        if (config == null) return

        val definitionName = element.value
        val typeExpression = config.configExpression.metadata.value ?: return
        val gameType = config.configGroup.gameType
        val info = ParadoxScopeInferrableDefinitionIndexInfo(definitionName, typeExpression, element.startOffset, gameType)
        addToFileData(info, context)
    }

    private fun matchesConfig(config: CwtMemberConfig<*>): Boolean {
        return CwtConfigExpressionMatchService.matchesScopeInferrableDefinitionReference(config.configExpression, config.configGroup)
    }

    override fun compressData(value: List<ParadoxScopeInferrableDefinitionIndexInfo>): List<ParadoxScopeInferrableDefinitionIndexInfo> {
        return value.sortedWith(compressComparator) // 3.0.0 not very necessary to distinct here
    }

    override fun saveData(storage: DataOutput, info: ParadoxScopeInferrableDefinitionIndexInfo, previousInfo: ParadoxScopeInferrableDefinitionIndexInfo?, gameType: ParadoxGameType) {
        storage.writeUTFFast(info.definitionName)
        storage.writeOrWriteFrom(info, previousInfo, { it.typeExpression }, { storage.writeUTFFast(it) })
        storage.writeIntFast(info.definitionElementOffset)
    }

    override fun readData(storage: DataInput, previousInfo: ParadoxScopeInferrableDefinitionIndexInfo?, gameType: ParadoxGameType): ParadoxScopeInferrableDefinitionIndexInfo {
        val definitionName = storage.readUTFFast()
        val typeExpression = storage.readOrReadFrom(previousInfo, { it.typeExpression }, { storage.readUTFFast() })
        val elementOffset = storage.readIntFast()
        return ParadoxScopeInferrableDefinitionIndexInfo(definitionName, typeExpression, elementOffset, gameType)
    }
}

class ParadoxEventInOnActionMergedIndexSupport : ParadoxMergedIndexSupportBase<ParadoxEventInOnActionIndexInfo>() {
    private val compressComparator = compareBy<ParadoxEventInOnActionIndexInfo> { it.containingOnActionName }

    override val type = ParadoxMergedIndexTypes.EventInOnAction

    override fun buildDataForExpression(element: ParadoxScriptStringExpressionElement, context: ParadoxMergedIndexScriptContext) {
        val definitionInfo = context.definitionCandidateInfo?.castOrNull<ParadoxDefinitionInfo>() ?: return
        if (definitionInfo.type != ParadoxDefinitionTypes.onAction) return

        val expression = element.value
        if (expression.isEmpty() || expression.isParameterized()) return // skip if expression is empty or parameterized
        val config = context.configs.findFast { matchesConfig(it) }
        if (config == null) return

        val eventName = element.value
        val typeExpression = config.configExpression.metadata.value ?: return
        val containingOnActionName = definitionInfo.name
        val info = ParadoxEventInOnActionIndexInfo(eventName, typeExpression, containingOnActionName, definitionInfo.gameType)
        addToFileData(info, context)
    }

    private fun matchesConfig(config: CwtMemberConfig<*>): Boolean {
        return CwtConfigExpressionMatchService.matchesEventReference(config.configExpression)
    }

    override fun compressData(value: List<ParadoxEventInOnActionIndexInfo>): List<ParadoxEventInOnActionIndexInfo> {
        return value.sortedWith(compressComparator).distinct()
    }

    override fun saveData(storage: DataOutput, info: ParadoxEventInOnActionIndexInfo, previousInfo: ParadoxEventInOnActionIndexInfo?, gameType: ParadoxGameType) {
        storage.writeUTFFast(info.eventName)
        storage.writeUTFFast(info.typeExpression)
        storage.writeOrWriteFrom(info, previousInfo, { it.containingOnActionName }, { storage.writeUTFFast(it) })
    }

    override fun readData(storage: DataInput, previousInfo: ParadoxEventInOnActionIndexInfo?, gameType: ParadoxGameType): ParadoxEventInOnActionIndexInfo {
        val eventName = storage.readUTFFast()
        val typeExpression = storage.readUTFFast()
        val containingOnActionName = storage.readOrReadFrom(previousInfo, { it.containingOnActionName }, { storage.readUTFFast() })
        return ParadoxEventInOnActionIndexInfo(eventName, typeExpression, containingOnActionName, gameType)
    }
}

class ParadoxEventInEventMergedIndexSupport : ParadoxMergedIndexSupportBase<ParadoxEventInEventIndexInfo>() {
    private val compressComparator = compareBy<ParadoxEventInEventIndexInfo> { it.containingEventName }

    override val type = ParadoxMergedIndexTypes.EventInEvent

    override fun buildDataForExpression(element: ParadoxScriptStringExpressionElement, context: ParadoxMergedIndexScriptContext) {
        val definitionInfo = context.definitionCandidateInfo?.castOrNull<ParadoxDefinitionInfo>() ?: return
        if (definitionInfo.type != ParadoxDefinitionTypes.event) return

        val expression = element.value
        if (expression.isEmpty() || expression.isParameterized()) return // skip if expression is empty or parameterized
        val config = context.configs.findFast { matchesConfig(it) }
        if (config == null) return

        val eventName = element.value
        val containingEventName = definitionInfo.name
        val containingEventScope = ParadoxEventManager.getScope(definitionInfo)
        val scopesElementOffset = getScopesElementOffset(element, config) ?: return
        val info = ParadoxEventInEventIndexInfo(eventName, containingEventName, containingEventScope, scopesElementOffset, definitionInfo.gameType)
        addToFileData(info, context)
    }

    private fun matchesConfig(config: CwtMemberConfig<*>): Boolean {
        return CwtConfigExpressionMatchService.matchesEventReference(config.configExpression)
    }

    private fun getScopesElementOffset(element: ParadoxScriptStringExpressionElement, config: CwtMemberConfig<*>): Int? {
        // `__` - caret position
        // `<event_type> = { id = __<id> scopes = { ... } }`
        // -> `<event_type> = { id = <id> __scopes = { ... } }`

        if (element !is ParadoxScriptString) return -1
        // TODO 3.1.0+ [major-refactor]
        val containerConfig = config.takeIf { it is CwtValueConfig }
            ?.containingDirectConfig?.takeIf { it is CwtPropertyConfig && it.key == "id" }
            ?.parentConfig?.takeIf { it is CwtPropertyConfig && it.aliasConfig?.let { c -> c.name == "effect" } ?: false }
        if (containerConfig == null) return null
        val scopesConfig = selectConfigScope { containerConfig.queryBy("scopes").asProperty().one() }
        if (scopesConfig == null) return -1
        val containerElement = selectScope { element.queryParentBy("*/id").asProperty() }
        if (containerElement == null) return -1
        val scopesElement = selectScope { containerElement.queryBy("scopes").asProperty().one() }
        if (scopesElement == null) return -1
        if (scopesElement.block == null) return -1 // extra check
        return scopesElement.startOffset
    }

    override fun compressData(value: List<ParadoxEventInEventIndexInfo>): List<ParadoxEventInEventIndexInfo> {
        return value.sortedWith(compressComparator) // 3.0.0 not very necessary to distinct here
    }

    override fun saveData(storage: DataOutput, info: ParadoxEventInEventIndexInfo, previousInfo: ParadoxEventInEventIndexInfo?, gameType: ParadoxGameType) {
        storage.writeUTFFast(info.eventName)
        storage.writeOrWriteFrom(info, previousInfo, { it.containingEventName }, { storage.writeUTFFast(it) })
        storage.writeUTFFast(info.containingEventScope.orEmpty())
        storage.writeIntFast(info.scopesElementOffset)
    }

    override fun readData(storage: DataInput, previousInfo: ParadoxEventInEventIndexInfo?, gameType: ParadoxGameType): ParadoxEventInEventIndexInfo {
        val eventName = storage.readUTFFast()
        val containingEventName = storage.readOrReadFrom(previousInfo, { it.containingEventName }, { storage.readUTFFast() })
        val containingEventScope = storage.readUTFFast().orNull()
        val scopesElementOffset = storage.readIntFast()
        return ParadoxEventInEventIndexInfo(eventName, containingEventName, containingEventScope, scopesElementOffset, gameType)
    }
}

class ParadoxOnActionInEventMergedIndexSupport : ParadoxMergedIndexSupportBase<ParadoxOnActionInEventIndexInfo>() {
    private val compressComparator = compareBy<ParadoxOnActionInEventIndexInfo> { it.containingEventName }

    override val type = ParadoxMergedIndexTypes.OnActionInEvent

    override fun buildDataForExpression(element: ParadoxScriptStringExpressionElement, context: ParadoxMergedIndexScriptContext) {
        val definitionInfo = context.definitionCandidateInfo?.castOrNull<ParadoxDefinitionInfo>() ?: return
        if (definitionInfo.type != ParadoxDefinitionTypes.event) return

        val expression = element.value
        if (expression.isEmpty() || expression.isParameterized()) return // skip if expression is empty or parameterized
        val config = context.configs.findFast { matchesConfig(it) }
        if (config == null) return

        val onActionName = element.value
        val containingEventName = definitionInfo.name
        val containingEventScope = ParadoxEventManager.getScope(definitionInfo)
        val scopesElementOffset = getScopesElementOffset(element, config) ?: return
        val info = ParadoxOnActionInEventIndexInfo(onActionName, containingEventName, containingEventScope, scopesElementOffset, definitionInfo.gameType)
        addToFileData(info, context)
    }

    private fun matchesConfig(config: CwtMemberConfig<*>): Boolean {
        return CwtConfigExpressionMatchService.matchesOnActionReference(config.configExpression)
    }

    private fun getScopesElementOffset(element: ParadoxScriptStringExpressionElement, config: CwtMemberConfig<*>): Int? {
        // `__` - caret position
        // `fire_on_action = { on_action = __<id> scopes = { ... } }`
        // -> `fire_on_action = { on_action = <id> __scopes = { ... } }`

        if (element !is ParadoxScriptString) return -1
        // TODO 3.1.0+ [major-refactor]
        val containerConfig = config.takeIf { it is CwtValueConfig }
            ?.containingDirectConfig?.takeIf { it is CwtPropertyConfig && it.key == "on_action" }
            ?.parentConfig?.takeIf { it is CwtPropertyConfig && it.aliasConfig?.let { c -> c.name == "effect" && c.subName == "fire_on_action" } ?: false }
        if (containerConfig == null) return null
        val scopesConfig = selectConfigScope { containerConfig.queryBy("scopes").asProperty().one() }
        if (scopesConfig == null) return -1
        val containerElement = selectScope { element.queryParentBy("*/on_action").asProperty() }
        if (containerElement == null) return -1
        val scopesElement = selectScope { containerElement.queryBy("scopes").asProperty().one() }
        if (scopesElement == null) return -1
        if (scopesElement.block == null) return -1 // extra check
        return scopesElement.startOffset
    }

    override fun compressData(value: List<ParadoxOnActionInEventIndexInfo>): List<ParadoxOnActionInEventIndexInfo> {
        return value.sortedWith(compressComparator) // 3.0.0 not very necessary to distinct here
    }

    override fun saveData(storage: DataOutput, info: ParadoxOnActionInEventIndexInfo, previousInfo: ParadoxOnActionInEventIndexInfo?, gameType: ParadoxGameType) {
        storage.writeUTFFast(info.onActionName)
        storage.writeOrWriteFrom(info, previousInfo, { it.containingEventName }, { storage.writeUTFFast(it) })
        storage.writeUTFFast(info.containingEventScope.orEmpty())
        storage.writeIntFast(info.scopesElementOffset)
    }

    override fun readData(storage: DataInput, previousInfo: ParadoxOnActionInEventIndexInfo?, gameType: ParadoxGameType): ParadoxOnActionInEventIndexInfo {
        val onActionName = storage.readUTFFast()
        val containingEventName = storage.readOrReadFrom(previousInfo, { it.containingEventName }, { storage.readUTFFast() })
        val containingEventScope = storage.readUTFFast().orNull()
        val scopesElementOffset = storage.readIntFast()
        return ParadoxOnActionInEventIndexInfo(onActionName, containingEventName, containingEventScope, scopesElementOffset, gameType)
    }
}
