package icu.windea.pls.lang.findUsages

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.csv.ParadoxCsvLanguage
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.lang.psi.light.ParadoxDynamicValueLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCsvFindUsagesProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvFindUsagesProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxCsvFindUsagesProvider()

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
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_rows.csv")
        val file = myFixture.configureByText("00_rows.csv", "id;hp\nrow_1;10")
        val col = file.findElementAt(file.text.indexOf("row_1"))!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val csvLight = ParadoxDynamicValueLightElement(col, "my_flag", "test_flag", ReadWriteAccess.Write, ParadoxGameType.Stellaris, project)
        assertEquals(ParadoxCsvLanguage, csvLight.language)

        assertTrue(provider.canFindUsagesFor(csvLight))
        assertFalse(provider.canFindUsagesFor(col))
        assertFalse(provider.canFindUsagesFor(file))
    }

    @Test
    fun getWordsScannerAndHelpId() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_rows.csv")
        val file = myFixture.configureByText("00_rows.csv", "id;hp\nrow_1;10")

        assertEquals(ParadoxCsvWordScanner::class.java, provider.wordsScanner::class.java)
        assertEquals("reference.dialogs.findUsages.other", provider.getHelpId(file))
    }

    @Test
    fun descriptions_forCsvLightAndUnsupportedElements() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_rows.csv")
        val file = myFixture.configureByText("00_rows.csv", "id;hp\nrow_1;10")
        val col = file.findElementAt(file.text.indexOf("row_1"))!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val csvLight = ParadoxDynamicValueLightElement(col, "my_flag", "test_flag", ReadWriteAccess.Write, ParadoxGameType.Stellaris, project)

        assertEquals(ChronicleBundle.message("description.type.dynamicValue"), provider.getType(csvLight))
        assertEquals("my_flag", provider.getDescriptiveName(csvLight))
        assertEquals("${ChronicleBundle.message("description.type.dynamicValue")} my_flag", provider.getNodeText(csvLight, false))

        assertEquals("", provider.getType(col))
        assertEquals("", provider.getDescriptiveName(col))
        assertEquals("", provider.getNodeText(col, false))
    }
}
