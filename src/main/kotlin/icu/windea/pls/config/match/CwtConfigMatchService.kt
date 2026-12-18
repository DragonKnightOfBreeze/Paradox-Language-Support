@file:Suppress("unused")

package icu.windea.pls.config.match

import com.intellij.util.Processor
import icu.windea.pls.config.CwtConfigType
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtFilePathMatchableConfig
import icu.windea.pls.config.config.CwtIdMatchableConfig
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.delegated.CwtAliasConfig
import icu.windea.pls.config.config.delegated.CwtComplexEnumConfig
import icu.windea.pls.config.config.delegated.CwtDatabaseObjectTypeConfig
import icu.windea.pls.config.config.delegated.CwtDeclarationConfig
import icu.windea.pls.config.config.delegated.CwtDynamicValueTypeConfig
import icu.windea.pls.config.config.delegated.CwtEnumConfig
import icu.windea.pls.config.config.delegated.CwtLinkConfig
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.config.config.delegated.CwtLocalisationCommandConfig
import icu.windea.pls.config.config.delegated.CwtLocalisationPromotionConfig
import icu.windea.pls.config.config.delegated.CwtMacroConfig
import icu.windea.pls.config.config.delegated.CwtModifierCategoryConfig
import icu.windea.pls.config.config.delegated.CwtModifierConfig
import icu.windea.pls.config.config.delegated.CwtRowConfig
import icu.windea.pls.config.config.delegated.CwtScopeConfig
import icu.windea.pls.config.config.delegated.CwtScopeGroupConfig
import icu.windea.pls.config.config.delegated.CwtSingleAliasConfig
import icu.windea.pls.config.config.delegated.CwtSystemScopeConfig
import icu.windea.pls.config.config.delegated.CwtTypeConfig
import icu.windea.pls.config.config.delegated.CwtUnionConfig
import icu.windea.pls.config.config.extended.CwtExtendedComplexEnumValueConfig
import icu.windea.pls.config.config.extended.CwtExtendedDefinitionConfig
import icu.windea.pls.config.config.extended.CwtExtendedDynamicValueConfig
import icu.windea.pls.config.config.extended.CwtExtendedGameRuleConfig
import icu.windea.pls.config.config.extended.CwtExtendedInlineScriptConfig
import icu.windea.pls.config.config.extended.CwtExtendedOnActionConfig
import icu.windea.pls.config.config.extended.CwtExtendedParameterConfig
import icu.windea.pls.config.config.extended.CwtExtendedScriptedVariableConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.core.annotations.Optimized
import icu.windea.pls.core.collections.orNull
import icu.windea.pls.core.collections.process
import icu.windea.pls.core.collections.processFast
import icu.windea.pls.core.collections.processValue
import icu.windea.pls.core.isIdentifier
import icu.windea.pls.core.isNotNullOrEmpty
import icu.windea.pls.core.match.MatchService
import icu.windea.pls.core.matchesPath
import icu.windea.pls.core.orNull
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.paths.ParadoxPath

object CwtConfigMatchService {
    inline fun <reified T : CwtIdMatchableConfig<*>> processMatchedConfigsById(
        id: String?,
        configGroup: CwtConfigGroup,
        processor: Processor<T>,
    ): Boolean {
        return processMatchedConfigsById(id, configGroup, T::class.java, processor)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : CwtIdMatchableConfig<*>> processMatchedConfigsById(
        id: String?,
        configGroup: CwtConfigGroup,
        type: Class<T>,
        processor: Processor<T>,
    ): Boolean {
        val id = id?.trim()?.orNull()
        return when (type) {
            CwtAliasConfig::class.java -> {
                val source = configGroup.aliasGroups
                val aliasName = id?.substringBefore(':')?.trim()?.orNull()
                val aliasSubName = id?.substringAfter(':')?.trim()?.orNull()
                val aliasSubNameMayBeConst = aliasSubName == null || aliasSubName.isIdentifier()
                source.processValue(aliasName) { v1 ->
                    if (aliasSubNameMayBeConst) {
                        // may-be-const alias sub name should ignore case here (but such collection is not a case-insensitive collection)
                        v1.values.process { v2 ->
                            v2.processFast { if (aliasSubName == null || aliasSubName.equals(it.subName, true)) processor.process(it as T) else true }
                        }
                    } else {
                        // non-const alias sub name do not ignore case
                        v1.processValue(aliasSubName) { v2 ->
                            v2.processFast { processor.process(it as T) }
                        }
                    }
                }
            }
            CwtComplexEnumConfig::class.java -> {
                val source = configGroup.complexEnums
                source.processValue(id) { processor.process(it as T) }
            }
            CwtDatabaseObjectTypeConfig::class.java -> {
                val source = configGroup.databaseObjectTypes
                source.processValue(id) { processor.process(it as T) }
            }
            CwtDeclarationConfig::class.java -> {
                val source = configGroup.declarations
                source.processValue(id) { processor.process(it as T) }
            }
            CwtMacroConfig::class.java -> {
                val source = configGroup.macros.orNull() ?: return true
                source.process { if (it.name == id) processor.process(it as T) else true }
            }
            CwtDynamicValueTypeConfig::class.java -> {
                val source = configGroup.dynamicValueTypes
                source.processValue(id) { processor.process(it as T) }
            }
            CwtEnumConfig::class.java -> {
                val source = configGroup.enums
                source.processValue(id) { processor.process(it as T) }
            }
            CwtLinkConfig::class.java -> {
                val source = configGroup.links
                source.processValue(id) { processor.process(it as T) }
            }
            CwtLocaleConfig::class.java -> {
                val source = configGroup.locales
                source.processValue(id) { processor.process(it as T) }
            }
            CwtLocalisationCommandConfig::class.java -> {
                val source = configGroup.localisationCommands
                source.processValue(id) { processor.process(it as T) }
            }
            CwtLocalisationPromotionConfig::class.java -> {
                val source = configGroup.localisationPromotions
                source.processValue(id) { processor.process(it as T) }
            }
            CwtModifierCategoryConfig::class.java -> {
                val source = configGroup.modifierCategories
                source.processValue(id) { processor.process(it as T) }
            }
            CwtModifierConfig::class.java -> {
                val source = configGroup.modifiers
                source.processValue(id) { processor.process(it as T) }
            }
            CwtRowConfig::class.java -> {
                val source = configGroup.rows
                source.processValue(id) { processor.process(it as T) }
            }
            CwtScopeConfig::class.java -> {
                val source = configGroup.scopes
                source.processValue(id) { processor.process(it as T) }
            }
            CwtScopeGroupConfig::class.java -> {
                val source = configGroup.scopeGroups
                source.processValue(id) { processor.process(it as T) }
            }
            CwtSingleAliasConfig::class.java -> {
                val source = configGroup.singleAliases
                source.processValue(id) { processor.process(it as T) }
            }
            CwtSystemScopeConfig::class.java -> {
                val source = configGroup.systemScopes
                source.processValue(id) { processor.process(it as T) }
            }
            CwtTypeConfig::class.java -> {
                val source = configGroup.types
                source.processValue(id) { processor.process(it as T) }
            }
            CwtUnionConfig::class.java -> {
                val source = configGroup.unions
                source.processValue(id) { processor.process(it as T) }
            }
            CwtExtendedScriptedVariableConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedScriptedVariables
                source.processValue(id) { processor.process(it as T) }
            }
            CwtExtendedDefinitionConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedDefinitions
                source.processValue(id) { v -> v.processFast { processor.process(it as T) } }
            }
            CwtExtendedGameRuleConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedGameRules
                source.processValue(id) { processor.process(it as T) }
            }
            CwtExtendedOnActionConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedOnActions
                source.processValue(id) { processor.process(it as T) }
            }
            CwtExtendedParameterConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedParameters
                source.processValue(id) { v -> v.processFast { processor.process(it as T) } }
            }
            CwtExtendedComplexEnumValueConfig::class.java -> {
                val source = configGroup.extendedComplexEnumValues
                val enumName = id?.substringBefore(':')?.trim()?.orNull()
                val name = id?.substringAfter(':')?.trim()?.orNull()
                source.processValue(enumName) { v1 ->
                    v1.processValue(name) {
                        processor.process(it as T)
                    }
                }
            }
            CwtExtendedDynamicValueConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedDynamicValues
                val dynamicValueType = id?.substringBefore(':')?.trim()?.orNull()
                val name = id?.substringAfter(':')?.trim()?.orNull()
                source.processValue(dynamicValueType) { v1 ->
                    v1.processValue(name) {
                        processor.process(it as T)
                    }
                }
            }
            CwtExtendedInlineScriptConfig::class.java -> {
                // TODO 2.1.6+ pattern match
                val source = configGroup.extendedInlineScripts
                source.processValue(id) { processor.process(it as T) }
            }
            else -> throw UnsupportedOperationException()
        }
    }

    inline fun <reified T : CwtFilePathMatchableConfig<*>> processMatchedConfigsByFilePath(
        filePath: String?,
        configGroup: CwtConfigGroup,
        processor: Processor<T>,
    ): Boolean {
        return processMatchedConfigsByFilePath(filePath, configGroup, T::class.java, processor)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : CwtFilePathMatchableConfig<*>> processMatchedConfigsByFilePath(
        filePath: String?,
        configGroup: CwtConfigGroup,
        type: Class<T>,
        processor: Processor<T>,
    ): Boolean {
        return when (type) {
            CwtComplexEnumConfig::class.java -> {
                val source = configGroup.complexEnums
                source.values.process { if (matchesFilePath(it, filePath)) processor.process(it as T) else true }
                true
            }
            CwtRowConfig::class.java -> {
                val source = configGroup.rows
                source.values.process { if (matchesFilePath(it, filePath)) processor.process(it as T) else true }
            }
            CwtTypeConfig::class.java -> {
                val source = configGroup.types
                source.values.process { if (matchesFilePath(it, filePath)) processor.process(it as T) else true }
            }
            else -> throw UnsupportedOperationException()
        }
    }

    fun getConfigToMatchFilePath(
        configName: String,
        configType: CwtConfigType,
        configGroup: CwtConfigGroup,
    ): CwtFilePathMatchableConfig<CwtProperty>? {
        return when (configType) {
            CwtConfigTypes.Type -> configGroup.types[configName]
            CwtConfigTypes.ComplexEnum -> configGroup.complexEnums[configName]
            CwtConfigTypes.Row -> configGroup.rows[configName]
            else -> null
        }
    }

    @Optimized
    fun matchesFilePath(config: CwtFilePathMatchableConfig<*>, filePath: String?): Boolean {
        if (filePath == null) return true
        return matchesFilePath(config, ParadoxPath.resolve(filePath))
    }

    @Optimized
    fun matchesFilePath(config: CwtFilePathMatchableConfig<*>, filePath: ParadoxPath?): Boolean {
        // 1.4.2 this method should be very fast, so use optimized match logic here, instead of checking `config.filePathPatterns`

        if (filePath == null) return true
        val pathPatterns = config.pathPatterns
        if (pathPatterns.isNotEmpty()) {
            if (pathPatterns.any { MatchService.matchesAntPattern(filePath.path, it) }) return true
        }
        val pathFile = config.pathFile
        if (pathFile.isNotNullOrEmpty()) {
            if (pathFile != filePath.fileName) return false
        } else {
            val pathExtension = config.pathExtension
            if (pathExtension.isNotNullOrEmpty()) {
                if (filePath.fileExtension == null || !pathExtension.equals(filePath.fileExtension, true)) return false
            }
        }
        val paths = config.paths
        if (paths.isNotEmpty()) {
            val pathStrict = config.pathStrict
            if (paths.any { it.matchesPath(filePath.path, strict = pathStrict) }) return true
            return false
        } else {
            val pathExtension = config.pathExtension
            if (pathFile.isNullOrEmpty() && pathExtension.isNullOrEmpty()) return false
            return true
        }
    }

    fun isAliasEntry(config: CwtMemberConfig<*>): Boolean {
        if (config !is CwtPropertyConfig) return false
        return config.keyExpression.type == CwtDataTypes.AliasName && config.valueExpression.type == CwtDataTypes.AliasMatchLeft
    }

    fun isSingleAliasEntry(config: CwtMemberConfig<*>): Boolean {
        return config.valueExpression.type == CwtDataTypes.SingleAliasRight
    }
}
