package icu.windea.pls.lang.util

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocaleManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocaleManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldPreferredLocale: String? = null

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
        oldPreferredLocale = ChronicleSettings.getInstance().state.preferredLocale
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.preferredLocale = oldPreferredLocale
        clearIntegrationTest()
    }

    @Test
    fun getPreferredAndResolvedLocaleConfig_handlesExplicitAutoAndUnknown() {
        val settings = ChronicleSettings.getInstance().state
        settings.preferredLocale = "l_english"
        assertEquals("l_english", ParadoxLocaleManager.getPreferredLocaleConfig().name)

        assertEquals("l_english", ParadoxLocaleManager.getResolvedLocaleConfig("l_english")?.name)
        assertNotNull(ParadoxLocaleManager.getResolvedLocaleConfig(ParadoxLocaleManager.ID_AUTO))
        assertNotNull(ParadoxLocaleManager.getResolvedLocaleConfig(ParadoxLocaleManager.ID_AUTO_OS))
        assertNotNull(ParadoxLocaleManager.getResolvedLocaleConfig(""))
        assertNull(ParadoxLocaleManager.getResolvedLocaleConfig("l_nonexistent"))

        settings.preferredLocale = "l_nonexistent"
        assertEquals(ParadoxLocaleManager.ID_FALLBACK, ParadoxLocaleManager.getPreferredLocaleConfig().name)
    }

    @Test
    fun getLocaleConfig_respectsIncludeAutoAndIncludeDefaultFlags() {
        assertNull(ParadoxLocaleManager.getLocaleConfig(ParadoxLocaleManager.ID_AUTO, includeAuto = false))
        assertEquals(ParadoxLocaleManager.ID_AUTO, ParadoxLocaleManager.getLocaleConfig(ParadoxLocaleManager.ID_AUTO, includeAuto = true)?.name)
        assertEquals(ParadoxLocaleManager.ID_AUTO_OS, ParadoxLocaleManager.getLocaleConfig(ParadoxLocaleManager.ID_AUTO_OS, includeAuto = true)?.name)

        assertNull(ParadoxLocaleManager.getLocaleConfig(ParadoxLocaleManager.ID_DEFAULT, includeDefault = false))
        assertEquals(ParadoxLocaleManager.ID_DEFAULT, ParadoxLocaleManager.getLocaleConfig(ParadoxLocaleManager.ID_DEFAULT, includeDefault = true)?.name)
    }

    @Test
    fun documentationLocaleUserData_resolvesGlobalAndEffectiveLocale() {
        val file = myFixture.configureByText("doc_locale.txt", "a = 1")
        ChronicleSettings.getInstance().state.preferredLocale = "l_english"

        assertNull(ParadoxLocaleManager.getGlobalLocaleConfigInDocumentation(file))
        assertEquals("l_english", ParadoxLocaleManager.getResolvedLocaleConfigInDocumentation(file).name)

        file.putUserData(ParadoxLocaleManager.Keys.documentationLocale, ParadoxLocaleManager.ID_AUTO)
        assertEquals(ParadoxLocaleManager.ID_AUTO, ParadoxLocaleManager.getGlobalLocaleConfigInDocumentation(file)?.name)

        file.putUserData(ParadoxLocaleManager.Keys.documentationLocale, "l_simp_chinese")
        assertEquals("l_simp_chinese", ParadoxLocaleManager.getGlobalLocaleConfigInDocumentation(file)?.name)
        assertEquals("l_simp_chinese", ParadoxLocaleManager.getResolvedLocaleConfigInDocumentation(file).name)
    }

    @Test
    fun getGlobalAndSupportedLocales_respectsIncludeAutoDefaultAndPinPreferred() {
        ChronicleSettings.getInstance().state.preferredLocale = "l_simp_chinese"

        val defaultList = ParadoxLocaleManager.getGlobalLocales(includeAuto = false, includeDefault = false, pinPreferred = true)
        assertFalse(defaultList.any { it.name == ParadoxLocaleManager.ID_AUTO || it.name == ParadoxLocaleManager.ID_DEFAULT })
        assertEquals("l_simp_chinese", defaultList.first().name)

        val fullList = ParadoxLocaleManager.getSupportedLocales(includeAuto = true, includeDefault = true, pinPreferred = false)
        assertTrue(fullList.any { it.name == ParadoxLocaleManager.ID_AUTO })
        assertTrue(fullList.any { it.name == ParadoxLocaleManager.ID_AUTO_OS })
        assertTrue(fullList.any { it.name == ParadoxLocaleManager.ID_DEFAULT })
    }
}
