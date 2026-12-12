package icu.windea.pls.config.config.delegated

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.detached.CwtOverrideConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.overrides.ParadoxOverrideStrategy
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtLocaleConfig
 * @see CwtOverrideConfig
 */
@RunWith(JUnit4::class)
class CwtLocaleAndOverrideConfigTest : BasePlatformTestCase() {
    @Test
    fun localeConfig_specialConfigs_resolveFieldsAndRejectRawConfigAccess() {
        val auto = CwtLocaleConfig.resolveAuto()
        val autoOs = CwtLocaleConfig.resolveAutoOs()
        val fallback = CwtLocaleConfig.resolveFallback()

        assertEquals("auto", auto.name)
        assertEquals("auto.os", autoOs.name)
        assertEquals("l_english", fallback.name)
        assertEquals("english", fallback.shortId)
        assertFalse(fallback.supports)
        assertEquals(fallback, CwtLocaleConfig.resolveFallback())
        Assert.assertNotEquals(auto, autoOs)
        Assert.assertThrows(UnsupportedOperationException::class.java) { auto.config }
        Assert.assertThrows(UnsupportedOperationException::class.java) { fallback.config }
    }

    @Test
    fun localeConfig_resolve_parsesCodesSupportsAndRejectsEmptyProperties() {
        val fileConfig = resolveFileConfig(
            """
            locales = {
                l_simp_chinese = {
                    codes = { "zh-CN" "zh" }
                    supports = yes
                }
                l_custom = {
                    supports = no
                }
                l_empty = {}
                l_invalid = yes
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val simpChinese = CwtLocaleConfig.resolve(props[0])!!
        assertEquals("l_simp_chinese", simpChinese.name)
        assertEquals("simp_chinese", simpChinese.shortId)
        assertEquals(listOf("zh-CN", "zh"), simpChinese.codes)
        assertTrue(simpChinese.supports)

        val custom = CwtLocaleConfig.resolve(props[1])!!
        assertEquals("custom", custom.shortId)
        assertFalse(custom.supports)

        val empty = CwtLocaleConfig.resolve(props[2])!!
        assertEquals("l_empty", empty.name)
        assertTrue(empty.codes.isEmpty())
        assertTrue(empty.supports)

        assertNull(CwtLocaleConfig.resolve(props[3]))
    }

    @Test
    fun overrideConfig_resolve_parsesStrategyAndRejectsInvalidInputs() {
        val fileConfig = resolveFileConfig(
            """
            overrides = {
                "common/scripted_variables" = fios
                "common/technologies" = LIOS
                "common/missing_strategy" = invalid_strategy
                "common/missing_value" = {}
            }
            """.trimIndent()
        )
        val props = fileConfig.properties.single().properties!!

        val fios = CwtOverrideConfig.resolve(props[0])
        assertNotNull(fios)
        assertEquals("common/scripted_variables", fios!!.filePath)
        assertEquals(ParadoxOverrideStrategy.FIOS, fios.strategy)

        val lios = CwtOverrideConfig.resolve(props[1])
        assertNotNull(lios)
        assertEquals("common/technologies", lios!!.filePath)
        assertEquals(ParadoxOverrideStrategy.LIOS, lios.strategy)

        assertNull(CwtOverrideConfig.resolve(props[2]))
        assertNull(CwtOverrideConfig.resolve(props[3]))
    }

    private fun resolveFileConfig(text: String): CwtFileConfig {
        myFixture.configureByText("locale_override.cwt", text)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        return CwtFileConfig.resolve(file, configGroup, "common/locale_override.cwt")
    }
}
