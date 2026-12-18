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
 * @see CwtLocationConfig
 * @see CwtTypeImagesConfig
 * @see CwtTypeLocalisationConfig
 */
@RunWith(JUnit4::class)
class CwtTypePresentationConfigTest : BasePlatformTestCase() {
    @Test
    fun locationConfig_resolve_extractsValueRequiredPrimaryAndRejectsNonString() {
        val fileConfig = resolveFileConfig(
            """
            loc = {
                ## required
                ## primary
                name = "$"
                invalid = { nested = yes }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val valid = CwtLocationConfig.resolve(props[0])
        assertNotNull(valid)
        assertEquals("name", valid!!.key)
        assertEquals("$", valid.value)
        assertTrue(valid.required)
        assertTrue(valid.primary)

        assertNull(CwtLocationConfig.resolve(props[1]))
    }

    @Test
    fun typeImagesConfig_resolve_expandsSubtypesAndFiltersByMatchedSubtypes() {
        val fileConfig = resolveFileConfig(
            """
            type_def = {
                images = {
                    ## primary
                    icon = "icon|icon_frame"
                    subtype[rare] = {
                        badge = "rare_badge"
                    }
                }
                empty_images = {
                    invalid = { nested = yes }
                }
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val imagesConfig = CwtTypeImagesConfig.resolve(props[0])
        assertNotNull(imagesConfig)
        assertEquals(listOf("icon"), imagesConfig!!.getLocationConfigs(emptyList()).map { it.key })
        assertEquals(listOf("icon", "badge"), imagesConfig.getLocationConfigs(listOf("rare")).map { it.key })

        assertNull(CwtTypeImagesConfig.resolve(props[1]))
    }

    @Test
    fun typeLocalisationConfig_resolve_expandsSubtypesAndFiltersByMatchedSubtypes() {
        val fileConfig = resolveFileConfig(
            """
            type_def = {
                localisation = {
                    ## primary
                    name = "$"
                    subtype[hidden&!obsolete] = {
                        desc = "${'$'}_desc"
                    }
                }
                empty_loc = {}
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val locConfig = CwtTypeLocalisationConfig.resolve(props[0])
        assertNotNull(locConfig)
        assertFalse(locConfig!!.locationConfigGroup.isEmpty())
        assertEquals(listOf("name"), locConfig.getLocationConfigs(listOf("obsolete", "hidden")).map { it.key })
        assertEquals(listOf("name", "desc"), locConfig.getLocationConfigs(listOf("hidden")).map { it.key })

        assertNull(CwtTypeLocalisationConfig.resolve(props[1]))
    }

    private fun resolveFileConfig(text: String): CwtFileConfig {
        myFixture.configureByText("presentation.cwt", text)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return CwtFileConfig.resolve(file, configGroup, "common/presentation.cwt")
    }
}
