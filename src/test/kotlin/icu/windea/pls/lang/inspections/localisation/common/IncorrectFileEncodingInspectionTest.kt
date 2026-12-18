package icu.windea.pls.lang.inspections.localisation.common

import com.intellij.openapi.application.WriteAction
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
    fun validUtf8WithBom_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key: \"value\"")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)

        val expected = ChronicleInspectionBundle.message("lang.incorrectFileEncoding.desc", "UTF-8 NO BOM", "UTF-8 BOM")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description == expected })
    }

    @Test
    fun missingBom_reportsWarningAndRegistersFix() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key: \"value\"")
        WriteAction.run<RuntimeException> {
            file.virtualFile.setBinaryContent("l_english:\n key: \"value\"".toByteArray())
        }

        val expected = ChronicleInspectionBundle.message("lang.incorrectFileEncoding.desc", "UTF-8 NO BOM", "UTF-8 BOM")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })

        val fixName = ChronicleInspectionBundle.message("fix.changeFileEncoding.name")
        val fixAction = myFixture.getAllQuickFixes().find { it.text == fixName }
        assertNotNull(fixAction)
    }

    @Test
    fun nonUtf8Charset_reportsWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key: \"value\"")
        FileDocumentManager.getInstance().saveAllDocuments()
        file.virtualFile.charset = Charsets.ISO_8859_1

        val expected = ChronicleInspectionBundle.message("lang.incorrectFileEncoding.desc", "ISO-8859-1 NO BOM", "UTF-8 BOM")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })
    }

    @Test
    fun emptyFile_skipped() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "")

        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description?.startsWith("Incorrect file encoding") == true })
    }

    @Test
    fun ignoredFilePaths_skipped() {
        inspection.ignoredFilePaths = "localisation/ignored/**"
        markFileInfo(ParadoxGameType.Stellaris, "localisation/ignored/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key: \"value\"")
        WriteAction.run<RuntimeException> {
            file.virtualFile.setBinaryContent("l_english:\n key: \"value\"".toByteArray())
        }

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
