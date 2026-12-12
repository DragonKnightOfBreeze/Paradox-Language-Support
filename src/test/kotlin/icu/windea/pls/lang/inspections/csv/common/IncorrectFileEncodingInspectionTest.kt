package icu.windea.pls.lang.inspections.csv.common

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.vfs.VirtualFileBomService
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectFileEncodingInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectFileEncodingInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: IncorrectFileEncodingInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        inspection = IncorrectFileEncodingInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validUtf8NoBom_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/test.csv")
        myFixture.configureByText("test.csv", "id;number\na;1")
        myFixture.checkHighlighting()
    }

    @Test
    fun unexpectedBom_reportsWarningAndRegistersFix() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/test.csv")
        val file = myFixture.configureByText("test.csv", "id;number\na;1")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)

        val expected = ChronicleInspectionBundle.message("lang.incorrectFileEncoding.desc", "UTF-8 BOM", "UTF-8 NO BOM")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })

        val fixName = ChronicleInspectionBundle.message("fix.changeFileEncoding.name")
        assertNotNull(myFixture.getAllQuickFixes().find { it.text == fixName })
    }

    @Test
    fun nonUtf8Charset_reportsWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/test.csv")
        val file = myFixture.configureByText("test.csv", "id;number\na;1")
        FileDocumentManager.getInstance().saveAllDocuments()
        file.virtualFile.charset = Charsets.ISO_8859_1

        val expected = ChronicleInspectionBundle.message("lang.incorrectFileEncoding.desc", "ISO-8859-1 NO BOM", "UTF-8 NO BOM")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })
    }

    @Test
    fun emptyFile_skipped() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/test.csv")
        val file = myFixture.configureByText("test.csv", "")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)

        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description?.startsWith("Incorrect file encoding") == true })
    }

    @Test
    fun ignoredFilePaths_skipped() {
        inspection.ignoredFilePaths = "common/ignored/**"
        markFileInfo(ParadoxGameType.Stellaris, "common/ignored/test.csv")
        val file = myFixture.configureByText("test.csv", "id;number\na;1")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)

        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description?.startsWith("Incorrect file encoding") == true })
    }

    @Test
    fun scriptFile_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
