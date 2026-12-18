package icu.windea.pls.config.config.internal

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtContextConfigsType
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.extended.CwtExtendedDefinitionConfig
import icu.windea.pls.config.config.extended.CwtExtendedInlineScriptConfig
import icu.windea.pls.config.config.extended.CwtExtendedParameterConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtSchemaConfig
 * @see CwtFoldingSettingsConfig
 * @see CwtPostfixTemplateSettingsConfig
 * @see CwtExtendedDefinitionConfig
 * @see CwtExtendedParameterConfig
 * @see CwtExtendedInlineScriptConfig
 */
@RunWith(JUnit4::class)
class CwtInternalAndExtendedConfigTest : BasePlatformTestCase() {
    // region Internal Configs

    @Test
    fun schemaConfig_resolveInFile_partitionsPropertiesEnumsAndConstraints() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Core)
        val fileConfig = resolveFileConfig(
            configGroup,
            "internal/schema.cwt",
            """
            types = scalar
            ${'$'}enum:test_enum${'$'} = { a b }
            ${'$'}${'$'}test_constraint = { c = d }
            """.trimIndent()
        )

        CwtSchemaConfig.resolveInFile(fileConfig)

        val schema = configGroup.initializer.schemas.single()
        assertEquals(listOf("types"), schema.properties.map { it.key })
        assertEquals(setOf("test_enum"), schema.enums.keys)
        assertEquals(setOf("test_constraint"), schema.constraints.keys)
    }

    @Test
    fun foldingSettingsConfig_resolveInFile_collectsValidAndSkipsInvalidEntries() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Core)
        val fileConfig = resolveFileConfig(
            configGroup,
            "internal/folding_settings.cwt",
            """
            script = {
                valid_entry = {
                    key = cost
                    keys = { a b }
                    placeholder = "..."
                }
                missing_placeholder = {
                    key = cost
                }
                empty_entry = {}
            }
            """.trimIndent()
        )

        CwtFoldingSettingsConfig.resolveInFile(fileConfig)

        val group = configGroup.initializer.foldingSettings["script"]!!
        assertEquals(1, group.size)
        val valid = group["valid_entry"]!!
        assertEquals("cost", valid.key)
        assertEquals(listOf("a", "b"), valid.keys)
        assertEquals("...", valid.placeholder)
    }

    @Test
    fun postfixTemplateSettingsConfig_resolveInFile_collectsVariablesAndSkipsIncompleteEntries() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Core)
        val fileConfig = resolveFileConfig(
            configGroup,
            "internal/postfix_template_settings.cwt",
            """
            scope = {
                if_template = {
                    key = if
                    example = "if = { limit = { ... } }"
                    variables = {
                        COND = "always = yes"
                    }
                    expression = "if = { limit = { ${'$'}COND${'$'} } ${'$'}END${'$'} }"
                }
                missing_key = {
                    expression = "x = y"
                }
                empty_entry = {}
            }
            """.trimIndent()
        )

        CwtPostfixTemplateSettingsConfig.resolveInFile(fileConfig)

        val group = configGroup.initializer.postfixTemplateSettings["scope"]!!
        assertEquals(1, group.size)
        val template = group["if_template"]!!
        assertEquals("if", template.key)
        assertEquals("if = { limit = { ... } }", template.example)
        assertEquals(mapOf("COND" to "always = yes"), template.variables)
    }

    // endregion

    // region Extended Configs

    @Test
    fun extendedDefinitionConfig_resolve_requiresTypeOptionAndReadsHint() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = resolveFileConfig(
            configGroup,
            "extended/definitions.cwt",
            """
            definitions = {
                ## type = scripted_trigger
                ## hint = "Test hint"
                my_trigger
                missing_type
            }
            """.trimIndent()
        )
        val members = fileConfig.properties.single().configs!!

        val resolved = CwtExtendedDefinitionConfig.resolve(members[0])
        assertNotNull(resolved)
        assertEquals("my_trigger", resolved!!.name)
        assertEquals("scripted_trigger", resolved.type)
        assertEquals("Test hint", resolved.hint)

        assertNull(CwtExtendedDefinitionConfig.resolve(members[1]))
    }

    @Test
    fun extendedParameterConfig_resolve_handlesSingleAndMultipleContextModes() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = resolveFileConfig(
            configGroup,
            "extended/parameters.cwt",
            """
            parameters = {
                ## context_key = inline_script@sample
                ## context_configs_type = single
                ## inherit
                SINGLE_PARAM = int
                ## context_key = inline_script@sample
                ## context_configs_type = multiple
                MULTI_PARAM = {
                    flag = bool
                }
                VALUE_ONLY
                ## inherit
                MISSING_CONTEXT = bool
            }
            """.trimIndent()
        )
        val members = fileConfig.properties.single().configs!!

        val single = CwtExtendedParameterConfig.resolve(members[0])!!
        assertEquals("SINGLE_PARAM", single.name)
        assertEquals("inline_script@sample", single.contextKey)
        assertEquals(CwtContextConfigsType.Single, single.contextConfigsType)
        assertTrue(single.inherit)
        assertEquals(1, single.getContextConfigs().size)

        val multi = CwtExtendedParameterConfig.resolve(members[1])!!
        assertEquals(CwtContextConfigsType.Multiple, multi.contextConfigsType)
        assertFalse(multi.inherit)
        assertEquals(1, multi.getContextConfigs().size)

        assertNull(CwtExtendedParameterConfig.resolve(members[2]))
        assertNull(CwtExtendedParameterConfig.resolve(members[3]))
    }

    @Test
    fun extendedInlineScriptConfig_resolve_buildsSingleAndMultipleContextConfigs() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = resolveFileConfig(
            configGroup,
            "extended/inline_scripts.cwt",
            """
            inline_scripts = {
                "jobs/simple_job" = int
                ## context_configs_type = multiple
                "jobs/block_job" = {
                    count = int
                }
                "jobs/value_only"
            }
            """.trimIndent()
        )
        val members = fileConfig.properties.single().configs!!

        val single = CwtExtendedInlineScriptConfig.resolve(members[0])
        assertEquals("jobs/simple_job", single.name)
        assertEquals(CwtContextConfigsType.Single, single.contextConfigsType)
        assertEquals(1, single.getContextConfigs().size)

        val multi = CwtExtendedInlineScriptConfig.resolve(members[1])
        assertEquals(CwtContextConfigsType.Multiple, multi.contextConfigsType)
        assertEquals(1, multi.getContextConfigs().size)

        val valueOnly = CwtExtendedInlineScriptConfig.resolve(members[2])
        assertTrue(valueOnly.getContextConfigs().isEmpty())
    }

    // endregion

    private fun resolveFileConfig(configGroup: CwtConfigGroup, path: String, text: String): CwtFileConfig {
        myFixture.configureByText(path.substringAfterLast('/'), text)
        val file = myFixture.file as CwtFile
        return CwtFileConfig.resolve(file, configGroup, path)
    }
}
