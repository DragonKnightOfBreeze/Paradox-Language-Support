package icu.windea.pls.lang.codeInsight.markers

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.csv.psi.ParadoxCsvRow
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxGotoRelatedItem
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxGotoRelatedItemTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_markers")
        markConfigDirectory("features/codeInsight_markers/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun presentation_scriptProperty_returnsScriptIconTextAndContainerName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText("00_items.txt", "alpha_item = { hp = 10 }")
        val prop = file.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val item = ParadoxGotoRelatedItem(prop, "Definitions")
        assertEquals("Definitions", item.group)
        assertNotNull(item.customIcon)
        assertEquals("alpha_item", item.customName)
        assertTrue(item.customContainerName!!.contains("common/test_items/00_items.txt"))
    }

    @Test
    fun presentation_localisationProperty_returnsLocalisationIconAndText() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText("00_test_l_english.yml", "l_english:\n alpha_item: \"Alpha\"")
        val prop = file.findElementAt(file.text.indexOf("alpha_item"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val item = ParadoxGotoRelatedItem(prop, "Localisations")
        assertEquals(ChronicleIcons.Nodes.Localisation, item.customIcon)
        assertEquals("alpha_item", item.customName)
        assertTrue(item.customContainerName!!.contains("localisation/english/00_test_l_english.yml"))
    }

    @Test
    fun presentation_csvRow_returnsCsvTextAndContainerName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_marker_csv/00_rows.csv")
        val file = myFixture.configureByText("00_rows.csv", "id;hp\nrow_1;5")
        val row = file.findElementAt(file.text.indexOf("row_1"))!!.parentOfType<ParadoxCsvRow>(withSelf = true)!!

        val item = ParadoxGotoRelatedItem(row, "CSV")
        assertNotNull(item.customName)
        assertTrue(item.customContainerName!!.contains("common/test_marker_csv/00_rows.csv"))
    }

    @Test
    fun presentation_nonParadoxElement_returnsNullCustomIconAndName() {
        val cwtFile = myFixture.configureByText("plain.cwt", "a = b")
        val item = ParadoxGotoRelatedItem(cwtFile, "Other")
        assertNull(item.customIcon)
        assertNull(item.customName)
        assertNotNull(item.customContainerName)
    }
}
