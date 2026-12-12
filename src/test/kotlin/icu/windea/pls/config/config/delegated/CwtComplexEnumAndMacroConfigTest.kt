package icu.windea.pls.config.config.delegated

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtComplexEnumConfig
 * @see CwtMacroConfig
 */
@RunWith(JUnit4::class)
class CwtComplexEnumAndMacroConfigTest : BasePlatformTestCase() {
    @Test
    fun complexEnumConfig_resolve_extractsFieldsAndEnumNameAnchors() {
        val fileConfig = resolveFileConfig(
            """
            complex_enums = {
                ## case_insensitive
                ## per_definition
                complex_enum[component_tags] = {
                    path = "game/common/component_tags"
                    path_extension = .txt
                    start_from_root = yes
                    name = {
                        enum_name
                        nested = {
                            enum_name = scalar
                        }
                    }
                }
                complex_enum[no_name] = {
                    path = "game/common/missing"
                }
                complex_enum[empty] = {}
                not_complex_enum = { name = { enum_name } }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val valid = CwtComplexEnumConfig.resolve(props[0])
        assertNotNull(valid)
        valid!!
        assertEquals("component_tags", valid.name)
        assertEquals(setOf("common/component_tags"), valid.paths)
        assertEquals("txt", valid.pathExtension)
        assertTrue(valid.startFromRoot)
        assertTrue(valid.caseInsensitive)
        assertTrue(valid.perDefinition)
        assertEquals("definition", valid.searchScopeType)
        assertEquals(2, valid.enumNameConfigs.size)

        assertNull(CwtComplexEnumConfig.resolve(props[1]))
        assertNull(CwtComplexEnumConfig.resolve(props[2]))
        assertNull(CwtComplexEnumConfig.resolve(props[3]))
    }

    @Test
    fun complexEnumConfig_resolveFromColumnConfig_readsDeclareComplexEnumOption() {
        val fileConfig = resolveFileConfig(
            """
            columns = {
                ## declare_complex_enum = trade_goods_column
                col_a = scalar
                col_b = scalar
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val resolved = CwtComplexEnumConfig.resolveFromColumnConfig(props[0])
        assertNotNull(resolved)
        assertEquals("trade_goods_column", resolved!!.name)
        assertFalse(resolved.startFromRoot)
        assertNull(resolved.searchScopeType)
        assertNull(resolved.nameConfig)
        assertTrue(resolved.enumNameConfigs.isEmpty())

        assertNull(CwtComplexEnumConfig.resolveFromColumnConfig(props[1]))
    }

    @Test
    fun macroConfig_resolve_handlesDefinitionInjectionAndGenericMacros() {
        val fileConfig = resolveFileConfig(
            """
            macros = {
                macro[definition_injection] = {
                    modes = { INJECT REPLACE }
                    lenient_modes = { TRY_INJECT }
                    replace_modes = { REPLACE }
                    create_modes = { INJECT }
                }
                macro[custom_macro] = {
                    foo = bar
                }
                not_a_macro = {
                    foo = bar
                }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val injectionMacro = CwtMacroConfig.resolve(props[0])
        assertTrue(injectionMacro is CwtMacroConfig.DefinitionInjection)
        injectionMacro as CwtMacroConfig.DefinitionInjection
        assertEquals("definition_injection", injectionMacro.name)
        assertEquals(setOf("INJECT", "REPLACE"), injectionMacro.modeConfigs.keys)
        assertEquals(setOf("TRY_INJECT"), injectionMacro.lenientModes)
        assertEquals(setOf("REPLACE"), injectionMacro.replaceModes)
        assertEquals(setOf("INJECT"), injectionMacro.createModes)

        val genericMacro = CwtMacroConfig.resolve(props[1])
        assertNotNull(genericMacro)
        assertEquals("custom_macro", genericMacro!!.name)

        assertNull(CwtMacroConfig.resolve(props[2]))
    }

    private fun resolveFileConfig(text: String): CwtFileConfig {
        myFixture.configureByText("complex_and_macro.cwt", text)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return CwtFileConfig.resolve(file, configGroup, "common/complex_and_macro.cwt")
    }
}
