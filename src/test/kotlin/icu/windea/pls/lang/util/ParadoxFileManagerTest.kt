package icu.windea.pls.lang.util

import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.csv.ParadoxCsvFileType
import icu.windea.pls.localisation.ParadoxLocalisationFileType
import icu.windea.pls.model.ParadoxFileGroup
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.ParadoxScriptFileType
import icu.windea.pls.script.ParadoxScriptLanguage
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFileManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun canReference_blocksMainEntryReferencingSecondaryEntry() {
        val mainFile = LightVirtualFile("main.txt", "a = 1").apply {
            injectFileInfo(ParadoxGameType.Stellaris, "common/a.txt", entry = "")
        }
        val otherMainFile = LightVirtualFile("other_main.txt", "b = 2").apply {
            injectFileInfo(ParadoxGameType.Stellaris, "common/b.txt", entry = "")
        }
        val secondaryFile = LightVirtualFile("sec.txt", "c = 3").apply {
            injectFileInfo(ParadoxGameType.Stellaris, "common/c.txt", entry = "secondary")
        }
        val plainFile = LightVirtualFile("plain.txt", "d = 4")

        assertTrue(ParadoxFileManager.canReference(mainFile, otherMainFile))
        assertFalse(ParadoxFileManager.canReference(mainFile, secondaryFile))
        assertTrue(ParadoxFileManager.canReference(secondaryFile, mainFile))
        assertTrue(ParadoxFileManager.canReference(secondaryFile, secondaryFile))
        assertTrue(ParadoxFileManager.canReference(mainFile, plainFile))
        assertTrue(ParadoxFileManager.canReference(null, secondaryFile))
    }

    @Test
    fun isEquivalentFile_checksFileInfoAndFileTypeForVirtualAndPsiFiles() {
        val psiA = myFixture.configureByText("a.txt", "x = 1")
        val psiB = myFixture.configureByText("b.txt", "x = 2")
        val psiDiffPath = myFixture.configureByText("c.txt", "x = 3")
        val psiPlain = myFixture.configureByText("d.txt", "x = 4")

        val rootInfo = createRootInfo(ParadoxGameType.Stellaris)
        psiA.virtualFile.injectFileInfo(rootInfo, "common/shared.txt")
        psiB.virtualFile.injectFileInfo(rootInfo, "common/shared.txt")
        psiDiffPath.virtualFile.injectFileInfo(rootInfo, "common/other.txt")

        assertTrue(ParadoxFileManager.isEquivalentFile(psiA.virtualFile, psiB.virtualFile))
        assertTrue(ParadoxFileManager.isEquivalentFile(psiA, psiB))
        assertFalse(ParadoxFileManager.isEquivalentFile(psiA.virtualFile, psiDiffPath.virtualFile))
        assertFalse(ParadoxFileManager.isEquivalentFile(psiA, psiDiffPath))
        assertFalse(ParadoxFileManager.isEquivalentFile(psiA.virtualFile, psiPlain.virtualFile))
        assertFalse(ParadoxFileManager.isEquivalentFile(psiA, psiPlain))
    }

    @Test
    fun isTestDataFile_matchesTestSegmentInUnitTestMode() {
        assertTrue(ParadoxFileManager.isTestDataFile(LightVirtualFile("test.txt", "")))
        assertTrue(ParadoxFileManager.isTestDataFile(LightVirtualFile("foo.test.txt", "")))
        assertTrue(ParadoxFileManager.isTestDataFile(LightVirtualFile("foo_test.txt", "")))
        assertFalse(ParadoxFileManager.isTestDataFile(LightVirtualFile("testing.txt", "")))
        assertFalse(ParadoxFileManager.isTestDataFile(LightVirtualFile("regular.txt", "")))
    }

    @Test
    fun fileTypeAndLightFileHelpers_returnExpectedMetadata() {
        assertEquals(ParadoxScriptFileType, ParadoxFileManager.getFileType(ParadoxFileGroup.Script))
        assertEquals(ParadoxLocalisationFileType, ParadoxFileManager.getFileType(ParadoxFileGroup.Localisation))
        assertEquals(ParadoxCsvFileType, ParadoxFileManager.getFileType(ParadoxFileGroup.Csv))
        assertEquals(ParadoxScriptFileType, ParadoxFileManager.getFileType(ParadoxFileGroup.ModDescriptor))
        assertNull(ParadoxFileManager.getFileType(ParadoxFileGroup.Other))

        assertEquals(ChronicleIcons.FileTypes.ParadoxScript, ParadoxFileManager.getFileTypeIcon(ParadoxFileGroup.Script))
        assertEquals(ChronicleIcons.FileTypes.ParadoxLocalisation, ParadoxFileManager.getFileTypeIcon(ParadoxFileGroup.Localisation))
        assertEquals(ChronicleIcons.FileTypes.ParadoxCsv, ParadoxFileManager.getFileTypeIcon(ParadoxFileGroup.Csv))
        assertEquals(ChronicleIcons.FileTypes.ModDescriptor, ParadoxFileManager.getFileTypeIcon(ParadoxFileGroup.ModDescriptor))
        assertNull(ParadoxFileManager.getFileTypeIcon(ParadoxFileGroup.Other))

        val light = ParadoxFileManager.createLightFile("sample.txt", "a = 1", ParadoxScriptLanguage)
        assertEquals("sample.txt", light.name)
        assertEquals(ParadoxScriptLanguage, (light as LightVirtualFile).language)
    }
}
