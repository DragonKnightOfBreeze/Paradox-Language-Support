package icu.windea.pls.config.config.delegated

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.scope.ParadoxScopeConstants
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtModifierConfig
 * @see CwtModifierCategoryConfig
 */
@RunWith(JUnit4::class)
class CwtModifierConfigTest : BasePlatformTestCase() {
    @Test
    fun modifierCategoryConfig_resolve_parsesSupportedScopesAndRejectsEmptyProperties() {
        val fileConfig = resolveFileConfig(
            """
            modifier_categories = {
                Planets = {
                    supported_scopes = { planet sector }
                }
                Single = {
                    supported_scopes = country
                }
                Empty = {}
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val planets = CwtModifierCategoryConfig.resolve(props[0])!!
        assertEquals("Planets", planets.name)
        assertEquals(setOf("planet", "sector"), planets.supportedScopes)

        val single = CwtModifierCategoryConfig.resolve(props[1])!!
        assertEquals(setOf("country"), single.supportedScopes)

        assertNull(CwtModifierCategoryConfig.resolve(props[2]))
    }

    @Test
    fun modifierConfig_resolve_parsesCategoriesAndSupportedScopes() {
        val fileConfig = resolveFileConfig(
            """
            root = {
                modifier_categories = {
                    Planets = { supported_scopes = { planet } }
                    Sectors = { supported_scopes = { sector } }
                }
                modifiers = {
                    ## scopes = { country }
                    country_food_mult = Countries
                    planet_minerals_add = { Planets Sectors }
                    empty_categories = {}
                }
            }
            """.trimIndent()
        )
        val categoryProps = fileConfig.properties.single().properties!![0].properties!!
        val modifierProps = fileConfig.properties.single().properties!![1].properties!!
        val planetsCategory = CwtModifierCategoryConfig.resolve(categoryProps[0])!!
        val sectorsCategory = CwtModifierCategoryConfig.resolve(categoryProps[1])!!

        val fallbackScopesModifier = CwtModifierConfig.resolve(modifierProps[0], modifierProps[0].key)!!
        assertEquals(setOf("Countries"), fallbackScopesModifier.categories)
        assertEquals(setOf("country"), fallbackScopesModifier.supportedScopes)

        val boundModifier = CwtModifierConfig.resolve(modifierProps[1], modifierProps[1].key)!!
        assertEquals(setOf("Planets", "Sectors"), boundModifier.categories)
        boundModifier.bindCategoryConfig("Planets", planetsCategory)
        boundModifier.bindCategoryConfig("Sectors", sectorsCategory)
        assertEquals(setOf("planet", "sector"), boundModifier.supportedScopes)

        val unboundModifier = CwtModifierConfig.resolve(modifierProps[1], modifierProps[1].key)!!
        assertEquals(ParadoxScopeConstants.anyScopes, unboundModifier.supportedScopes)

        assertNull(CwtModifierConfig.resolve(modifierProps[2], modifierProps[2].key))
    }

    @Test
    fun modifierConfig_resolveFromDefinitionModifier_expandsTypeExpressionTemplate() {
        val fileConfig = resolveFileConfig(
            """
            modifiers = {
                job_${'$'}_add = { Planets }
            }
            """.trimIndent()
        )
        val prop = fileConfig.properties.single().properties!!.single()
        val modifier = CwtModifierConfig.resolveFromDefinitionModifier(prop, prop.key, "job.clerks")

        assertNotNull(modifier)
        modifier!!
        assertEquals("job_<job.clerks>_add", modifier.name)
        assertEquals("job_<job.clerks>_add", modifier.template.expressionString)
        assertEquals(setOf("Planets"), modifier.categories)
    }

    private fun resolveFileConfig(text: String): CwtFileConfig {
        myFixture.configureByText("modifiers.cwt", text)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return CwtFileConfig.resolve(file, configGroup, "common/modifiers.cwt")
    }
}
