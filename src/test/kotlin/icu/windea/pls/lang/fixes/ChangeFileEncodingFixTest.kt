package icu.windea.pls.lang.fixes

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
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
 * @see ChangeFileEncodingFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ChangeFileEncodingFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun metadata_matchesExpectedNamePreviewAndWriteAction() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        val fix = ChangeFileEncodingFix(file, Charsets.UTF_8, false)

        assertEquals(ChronicleInspectionBundle.message("fix.changeFileEncoding.name"), fix.familyName)
        assertEquals(fix.familyName, fix.text)
        assertFalse(fix.startInWriteAction())
        assertEquals(IntentionPreviewInfo.EMPTY, fix.generatePreview(project, myFixture.editor, file))
    }

    @Test
    fun removeBom_removesUtf8Bom() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)
        assertTrue(VirtualFileBomService.hasBom(file.virtualFile, VirtualFileBomService.utf8Bom))

        val fix = ChangeFileEncodingFix(file, Charsets.UTF_8, false)
        fix.invoke(project, file, myFixture.editor, file, file)

        assertFalse(VirtualFileBomService.hasBom(file.virtualFile, VirtualFileBomService.utf8Bom))
        assertEquals(Charsets.UTF_8, file.virtualFile.charset)
    }

    @Test
    fun addBom_addsUtf8Bom() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val file = myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"value\"")
        if (VirtualFileBomService.hasBom(file.virtualFile, VirtualFileBomService.utf8Bom)) {
            VirtualFileBomService.removeBom(file.virtualFile, VirtualFileBomService.utf8Bom)
        }
        assertFalse(VirtualFileBomService.hasBom(file.virtualFile, VirtualFileBomService.utf8Bom))

        val fix = ChangeFileEncodingFix(file, Charsets.UTF_8, true)
        fix.invoke(project, file, myFixture.editor, file, file)

        assertTrue(VirtualFileBomService.hasBom(file.virtualFile, VirtualFileBomService.utf8Bom))
        assertEquals(Charsets.UTF_8, file.virtualFile.charset)
    }

    @Test
    fun changeCharset_updatesVirtualFileCharsetToUtf8() {
        markFileInfo(ParadoxGameType.Eu5, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        file.virtualFile.charset = Charsets.ISO_8859_1

        val fix = ChangeFileEncodingFix(file, Charsets.UTF_8, null)
        fix.invoke(project, file, myFixture.editor, file, file)

        assertEquals(Charsets.UTF_8, file.virtualFile.charset)
    }
}
