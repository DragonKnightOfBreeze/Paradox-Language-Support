package icu.windea.pls.lang.findUsages

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationLocale
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationFindUsagesProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationFindUsagesProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxLocalisationFindUsagesProvider()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun canFindUsagesFor_supportedAndUnsupportedElements() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText(
            "00_test_l_english.yml",
            """
            # comment
            l_english:
             greeting: "Hello"
            """.trimIndent()
        )
        val comment = file.findElementAt(file.text.indexOf("# comment")) as PsiComment
        val locale = file.findElementAt(file.text.indexOf("l_english"))!!.parentOfType<ParadoxLocalisationLocale>(withSelf = true)!!
        val prop = file.findElementAt(file.text.indexOf("greeting"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val light = ParadoxLocalisationParameterLightElement(prop, "KEY", "greeting", null, ReadWriteAccess.Read, ParadoxGameType.Stellaris, project)

        assertTrue(provider.canFindUsagesFor(prop))
        assertTrue(provider.canFindUsagesFor(light))
        assertFalse(provider.canFindUsagesFor(locale))
        assertFalse(provider.canFindUsagesFor(comment))
    }

    @Test
    fun getWordsScannerAndHelpId() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText("00_test_l_english.yml", "l_english:\n greeting: \"Hello\"")
        val prop = file.findElementAt(file.text.indexOf("greeting"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        assertEquals(ParadoxLocalisationWordScanner::class.java, provider.wordsScanner::class.java)
        assertEquals("reference.dialogs.findUsages.other", provider.getHelpId(prop))
    }

    @Test
    fun descriptions_forNormalSyncedPlainAndLightElements() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val normalFile = myFixture.configureByText("00_test_l_english.yml", "l_english:\n greeting: \"Hello\"")
        val normalProp = normalFile.findElementAt(normalFile.text.indexOf("greeting"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/00_synced.yml")
        val syncedFile = myFixture.configureByText("00_synced.yml", "l_default:\n synced_key: \"Synced\"")
        val syncedProp = syncedFile.findElementAt(syncedFile.text.indexOf("synced_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        markFileInfo(ParadoxGameType.Stellaris, "common/other.yml")
        val plainFile = myFixture.configureByText("other.yml", "l_english:\n plain_key: \"Plain\"")
        val plainProp = plainFile.findElementAt(plainFile.text.indexOf("plain_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val light = ParadoxLocalisationParameterLightElement(normalProp, "KEY", "greeting", null, ReadWriteAccess.Read, ParadoxGameType.Stellaris, project)

        assertEquals(ChronicleBundle.message("description.type.localisation"), provider.getType(normalProp))
        assertEquals("greeting", provider.getDescriptiveName(normalProp))
        assertEquals("${ChronicleBundle.message("description.type.localisation")} greeting", provider.getNodeText(normalProp, false))

        assertEquals(ChronicleBundle.message("description.type.syncedLocalisation"), provider.getType(syncedProp))
        assertEquals("synced_key", provider.getDescriptiveName(syncedProp))
        assertEquals("${ChronicleBundle.message("description.type.syncedLocalisation")} synced_key", provider.getNodeText(syncedProp, false))

        assertEquals(ChronicleBundle.message("localisation.description.type.property"), provider.getType(plainProp))
        assertEquals("plain_key", provider.getDescriptiveName(plainProp))
        assertEquals("${ChronicleBundle.message("localisation.description.type.property")} plain_key", provider.getNodeText(plainProp, false))

        assertEquals(ChronicleBundle.message("description.type.localisationParameter"), provider.getType(light))
        assertEquals("KEY", provider.getDescriptiveName(light))
        assertEquals("${ChronicleBundle.message("description.type.localisationParameter")} KEY", provider.getNodeText(light, false))

        assertEquals("", provider.getType(normalFile))
        assertEquals("", provider.getDescriptiveName(normalFile))
        assertEquals("", provider.getNodeText(normalFile, false))
    }
}
