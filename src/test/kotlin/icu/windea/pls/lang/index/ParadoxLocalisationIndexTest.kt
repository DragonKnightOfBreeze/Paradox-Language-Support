package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.stubs.StubIndex
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationNameIndex
 * @see ParadoxSyncedLocalisationNameIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Normal Localisation

    @Test
    fun testNormalLocalisation_Basic() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationName,
            "UI_OK",
            project,
            scope,
            ParadoxLocalisationProperty::class.java
        )
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("UI_OK", elements.single().name)
    }

    // endregion

    // region Synced Localisation

    @Test
    fun testSyncedLocalisation_Basic() {
        configureMarkedFile("features/index/localisation_synced/merchant_ledger/merchant_ledger_l_english.test.yml")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(
            ChronicleIndexKeys.SyncedLocalisationName,
            "SYNC_LEDGER_TITLE",
            project,
            scope,
            ParadoxLocalisationProperty::class.java
        )
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("SYNC_LEDGER_TITLE", elements.single().name)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
