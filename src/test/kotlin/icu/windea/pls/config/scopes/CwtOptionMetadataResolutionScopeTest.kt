package icu.windea.pls.config.scopes

import icu.windea.pls.config.config.CwtOptionConfig
import icu.windea.pls.config.config.CwtOptionMemberConfig
import icu.windea.pls.config.config.CwtOptionValueConfig
import icu.windea.pls.model.type.CwtExpressionType
import icu.windea.pls.model.type.CwtSeparatorType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 纯单测：通过 [CwtOptionConfig.create] / [CwtOptionValueConfig.create] 构造选项，不依赖 PSI 与平台夹具。
 *
 * @see CwtOptionMetadataResolutionScope
 */
@RunWith(JUnit4::class)
class CwtOptionMetadataResolutionScopeTest {
    private val scope = CwtOptionMetadataResolutionScope.INSTANCE

    private fun option(key: String, value: String, separatorType: CwtSeparatorType = CwtSeparatorType.Equal): CwtOptionConfig {
        return CwtOptionConfig.create(key, value, CwtExpressionType.String, separatorType)
    }

    private fun block(key: String, optionConfigs: List<CwtOptionMemberConfig<*>>): CwtOptionConfig {
        return CwtOptionConfig.create(key, "", CwtExpressionType.Block, CwtSeparatorType.Equal, optionConfigs)
    }

    private fun valueConfig(value: String): CwtOptionValueConfig {
        return CwtOptionValueConfig.create(value, CwtExpressionType.String)
    }

    // region resolveValue / resolveValues / resolveValueOrValues

    @Test
    fun resolveValue_returnsStringValue() {
        Assert.assertEquals("country", with(scope) { option("scope", "country").resolveValue() })
    }

    @Test
    fun resolveValue_nullForNonStringType() {
        val config = CwtOptionConfig.create("count", "1", CwtExpressionType.Int)
        Assert.assertNull(with(scope) { config.resolveValue() })
    }

    @Test
    fun resolveValues_nullWhenNotNested() {
        Assert.assertNull(with(scope) { option("scope", "country").resolveValues() })
    }

    @Test
    fun resolveValues_emptySetForEmptyBlock() {
        val config = CwtOptionConfig.create("scope", "", CwtExpressionType.Block)
        Assert.assertEquals(emptySet<String>(), with(scope) { config.resolveValues() })
    }

    @Test
    fun resolveValues_collectsNestedValueConfigs() {
        val config = block("scope", listOf(valueConfig("country"), valueConfig("empire")))
        Assert.assertEquals(setOf("country", "empire"), with(scope) { config.resolveValues() })
    }

    @Test
    fun resolveValueOrValues_usesSingleValue() {
        Assert.assertEquals(setOf("country"), with(scope) { option("scope", "country").resolveValueOrValues() })
    }

    @Test
    fun resolveValueOrValues_usesNestedValues() {
        val config = block("scope", listOf(valueConfig("country"), valueConfig("empire")))
        Assert.assertEquals(setOf("country", "empire"), with(scope) { config.resolveValueOrValues() })
    }

    @Test
    fun resolveValueOrValues_emptySetWhenNoValue() {
        val config = CwtOptionConfig.create("scope", "1", CwtExpressionType.Int)
        Assert.assertEquals(emptySet<String>(), with(scope) { config.resolveValueOrValues() })
    }

    // endregion

    // region resolvePredicate

    @Test
    fun resolvePredicate_mapsNestedOptionsWithOperator() {
        val config = block(
            "predicate",
            listOf(
                option("a", "1", CwtSeparatorType.Equal),
                option("b", "2", CwtSeparatorType.NotEqual),
            ),
        )
        val predicate = with(scope) { config.resolvePredicate() }!!
        Assert.assertEquals("1", predicate.getValue("a").value)
        Assert.assertTrue(predicate.getValue("a").operator)
        Assert.assertEquals("2", predicate.getValue("b").value)
        Assert.assertFalse(predicate.getValue("b").operator)
    }

    @Test
    fun resolvePredicate_nullWhenNotNested() {
        Assert.assertNull(with(scope) { option("predicate", "x").resolvePredicate() })
    }

    // endregion

    // region resolveReplaceScopes / resolvePushScope / resolveSupportedScopes

    @Test
    fun resolveReplaceScopes_lowercasesKeysAndNormalizesValues() {
        val config = block(
            "replace_scopes",
            listOf(
                option("Country", "empire"),
                option("ALL", "all"),
            ),
        )
        val scopes = with(scope) { config.resolveReplaceScopes() }!!
        Assert.assertEquals("empire", scopes.getValue("country"))
        Assert.assertEquals("any", scopes.getValue("all"))
    }

    @Test
    fun resolvePushScope_normalizesScopeId() {
        Assert.assertEquals("country", with(scope) { option("push_scope", "Country").resolvePushScope() })
    }

    @Test
    fun resolveSupportedScopes_normalizesSingleScope() {
        Assert.assertEquals(setOf("country"), with(scope) { option("scope", "Country").resolveSupportedScopes() })
    }

    @Test
    fun resolveSupportedScopes_normalizesNestedScopes() {
        val config = block("scopes", listOf(valueConfig("country"), valueConfig("all")))
        Assert.assertEquals(setOf("country", "any"), with(scope) { config.resolveSupportedScopes() })
    }

    @Test
    fun resolveSupportedScopes_nullWhenNoValue() {
        val config = CwtOptionConfig.create("scope", "1", CwtExpressionType.Int)
        Assert.assertNull(with(scope) { config.resolveSupportedScopes() })
    }

    // endregion

    // region resolveTypeKeyFilter / resolveTypeKeyRegex / resolveFileExtensions

    @Test
    fun resolveTypeKeyFilter_equalOperatorAndCaseInsensitiveSet() {
        val filter = with(scope) { option("type_key_filter", "Alpha").resolveTypeKeyFilter() }!!
        Assert.assertTrue(filter.operator)
        Assert.assertTrue("alpha" in filter.value)
        Assert.assertTrue("ALPHA" in filter.value)
    }

    @Test
    fun resolveTypeKeyFilter_notEqualOperator() {
        val filter = with(scope) { option("type_key_filter", "Alpha", CwtSeparatorType.NotEqual).resolveTypeKeyFilter() }!!
        Assert.assertFalse(filter.operator)
        Assert.assertTrue("ALPHA" in filter.value)
    }

    @Test
    fun resolveTypeKeyRegex_isCaseInsensitive() {
        val regex = with(scope) { option("type_key_regex", "a.*b").resolveTypeKeyRegex() }!!
        Assert.assertTrue(regex.matches("AxxB"))
        Assert.assertFalse(regex.matches("xxb"))
    }

    @Test
    fun resolveFileExtensions_stripsLeadingDot() {
        Assert.assertEquals(setOf("png"), with(scope) { option("file_extensions", ".png").resolveFileExtensions() })
    }

    @Test
    fun resolveFileExtensions_collectsNestedValues() {
        val config = block("file_extensions", listOf(valueConfig("png"), valueConfig(".jpg")))
        Assert.assertEquals(setOf("png", "jpg"), with(scope) { config.resolveFileExtensions() })
    }

    // endregion
}
