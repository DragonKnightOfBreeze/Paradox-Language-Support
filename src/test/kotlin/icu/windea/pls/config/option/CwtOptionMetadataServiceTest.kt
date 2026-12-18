package icu.windea.pls.config.option

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtConfigApiStatus
import icu.windea.pls.config.CwtConfigThreadContext
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.CwtOptionConfig
import icu.windea.pls.config.config.CwtOptionMemberConfig
import icu.windea.pls.config.config.CwtOptionValueConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import icu.windea.pls.model.type.CwtSeparatorType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtOptionMetadataService
 * @see CwtOptionMetadataBase
 */
@RunWith(JUnit4::class)
class CwtOptionMetadataServiceTest : BasePlatformTestCase() {
    private val configGroup: CwtConfigGroup by lazy { CwtConfigGroup.create(project, ParadoxGameType.Stellaris) }

    private fun option(key: String, value: String, separatorType: CwtSeparatorType = CwtSeparatorType.Equal): CwtOptionConfig {
        return CwtOptionConfig.create(key, value, CwtExpressionType.String, separatorType)
    }

    private fun process(vararg configs: CwtOptionMemberConfig<*>): CwtOptionMetadataBase {
        val metadata = CwtOptionMetadataBase()
        CwtOptionMetadataService.process(metadata, configs.toList(), configGroup)
        return metadata
    }

    // region Option Keys

    @Test
    fun processOptionConfig_apiStatus() {
        assertEquals(CwtConfigApiStatus.Obsolete, process(option("api_status", "obsolete")).apiStatus)
        assertEquals(CwtConfigApiStatus.Removed, process(option("api_status", "removed")).apiStatus)
        assertEquals(CwtConfigApiStatus.Kept, process(option("api_status", "kept")).apiStatus)
    }

    @Test
    fun processOptionConfig_cardinality() {
        assertNotNull(process(option("cardinality", "1..3")).cardinality)
    }

    @Test
    fun processOptionConfig_cardinalityMinAndMaxDefine() {
        val metadata = process(option("cardinality_min_define", "minKey"), option("cardinality_max_define", "maxKey"))
        assertEquals("minKey", metadata.cardinalityMinDefine)
        assertEquals("maxKey", metadata.cardinalityMaxDefine)
    }

    @Test
    fun processOptionConfig_predicateSetsMetadataAndAttribute() {
        val block = CwtOptionConfig.create(
            "predicate", "", CwtExpressionType.Block, CwtSeparatorType.Equal,
            listOf(option("a", "1")),
        )
        val metadata = process(block)
        assertNotNull(metadata.predicate)
        assertTrue(configGroup.initializer.attributes.usePredicateBasedMatch)
    }

    @Test
    fun processOptionConfig_pushScopeNormalizesAndBuildsScopeContext() {
        val metadata = process(option("push_scope", "Country"))
        assertEquals("country", metadata.pushScope)
        assertNotNull(metadata.scopeContext)
    }

    @Test
    fun processOptionConfig_replaceScopes() {
        val block = CwtOptionConfig.create(
            "replace_scopes", "", CwtExpressionType.Block, CwtSeparatorType.Equal,
            listOf(option("Country", "empire")),
        )
        val metadata = process(block)
        assertEquals("empire", metadata.replaceScopes?.get("country"))
    }

    @Test
    fun processOptionConfig_scopesNormalizesSupportedScopes() {
        assertEquals(setOf("country"), process(option("scopes", "Country")).supportedScopes)
    }

    @Test
    fun processOptionConfig_typeHintEventTypeContextKeysAndGroup() {
        assertEquals("t", process(option("type", "t")).type)
        assertEquals("h", process(option("hint", "h")).hint)
        assertEquals("e", process(option("event_type", "e")).eventType)
        assertEquals("ck", process(option("context_key", "ck")).contextKey)
        assertEquals("single", process(option("context_configs_type", "single")).contextConfigsType)
        assertEquals("g", process(option("group", "g")).group)
        assertEquals("pre", process(option("starts_with", "pre")).startsWith)
    }

    @Test
    fun processOptionConfig_typeKeyFilterAndRegex() {
        val filter = process(option("type_key_filter", "Alpha")).typeKeyFilter
        assertNotNull(filter)
        assertTrue("ALPHA" in filter!!.value)

        val regex = process(option("type_key_regex", "a.*b")).typeKeyRegex
        assertNotNull(regex)
        assertTrue(regex!!.matches("AxxB"))
    }

    @Test
    fun processOptionConfig_onlyIfNotAndGraphRelatedTypes() {
        assertEquals(setOf("foo"), process(option("only_if_not", "foo")).onlyIfNot)
        assertEquals(setOf("bar"), process(option("graph_related_types", "bar")).graphRelatedTypes)
    }

    @Test
    fun processOptionConfig_declareComplexEnumSeverityColorTypeInject() {
        assertEquals("flag", process(option("declare_complex_enum", "flag")).declareComplexEnum)
        assertEquals("warning", process(option("severity", "warning")).severity)
        assertEquals("rgb", process(option("color_type", "rgb")).colorType)
        assertEquals("inject", process(option("inject", "inject")).inject)
    }

    @Test
    fun processOptionConfig_fileExtensionsAndModifierCategories() {
        assertEquals(setOf("png"), process(option("file_extensions", ".png")).fileExtensions)
        assertEquals(setOf("civ"), process(option("modifier_categories", "civ")).modifierCategories)
    }

    // endregion

    // region Value Flags

    @Test
    fun processOptionValueConfig_flagsAreMapped() {
        assertTrue(process(CwtOptionValueConfig.create("required")).required)
        assertTrue(process(CwtOptionValueConfig.create("primary")).primary)
        assertTrue(process(CwtOptionValueConfig.create("tag")).tag)
        assertTrue(process(CwtOptionValueConfig.create("case_insensitive")).caseInsensitive)
        assertTrue(process(CwtOptionValueConfig.create("per_definition")).perDefinition)
    }

    @Test
    fun processOptionValueConfig_inheritFlagSetsInherit() {
        // Regression guard: `inherit` used to be mis-assigned to `primary` in an earlier version.
        val metadata = process(CwtOptionValueConfig.create("inherit"))
        assertTrue(metadata.inherit)
        assertFalse(metadata.primary)
    }

    @Test
    fun processOptionValueConfig_unknownFlagIsIgnored() {
        val metadata = process(CwtOptionValueConfig.create("unknown_flag"))
        assertFalse(metadata.required)
        assertFalse(metadata.inherit)
    }

    @Test
    fun process_flagOptions_setDistinctFlags() {
        myFixture.configureByText(
            "options.cwt",
            """
            ## inherit
            inherit_prop = int
            ## primary
            primary_prop = int
            ## required
            required_prop = int
            """.trimIndent(),
        )
        val file = myFixture.file as CwtFile
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/options.cwt")
        val props = fileConfig.properties.associateBy { it.key }

        val inheritMeta = props.getValue("inherit_prop").optionMetadata
        assertTrue(inheritMeta.inherit)
        assertFalse(inheritMeta.primary)

        val primaryMeta = props.getValue("primary_prop").optionMetadata
        assertTrue(primaryMeta.primary)
        assertFalse(primaryMeta.inherit)

        val requiredMeta = props.getValue("required_prop").optionMetadata
        assertTrue(requiredMeta.required)
    }

    // endregion

    // region Skip Processing

    @Test
    fun process_skipsWhenThreadContextFlagIsSetButKeepsOptionConfigs() {
        val configs = listOf<CwtOptionMemberConfig<*>>(option("type", "t"))
        val metadata = CwtOptionMetadataBase()
        try {
            CwtConfigThreadContext.skipProcessingOptionMetadata.set(true)
            CwtOptionMetadataService.process(metadata, configs, configGroup)
        } finally {
            CwtConfigThreadContext.skipProcessingOptionMetadata.remove()
        }
        assertNull(metadata.type)
        assertEquals(configs, metadata.optionConfigs)
    }

    // endregion
}
