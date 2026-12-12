package icu.windea.pls.lang.inspections.script.common

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see UnmatchedFileInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnmatchedFileInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: UnmatchedFileInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = UnmatchedFileInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun matchedTypePath_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_entities/test.txt")
        myFixture.configureByText("test.txt", "entity_1 = {}")
        val expected = ChronicleInspectionBundle.message("lang.unmatchedFile.desc.script")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description == expected })
    }

    @Test
    fun specialScriptPaths_ignored() {
        val expected = ChronicleInspectionBundle.message("lang.unmatchedFile.desc.script")
        val paths = listOf(
            "common/defines/00_defines.txt",
            "common/scripted_variables/00_vars.txt",
            "common/inline_scripts/test_inline.txt",
        )
        for (path in paths) {
            markFileInfo(ParadoxGameType.Stellaris, path)
            myFixture.configureByText("test.txt", "a = 1")
            val highlights = myFixture.doHighlighting()
            assertTrue("Should ignore special path: $path", highlights.none { it.description == expected })
        }
    }

    @Test
    fun topFromRootFile_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "top_level.txt")
        val file = myFixture.configureByText("top_level.txt", "a = 1")
        assertFalse(inspection.isAvailableForFile(file))
    }

    @Test
    fun unmatchedPath_reportsProblemWithFixes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/unmatched_dir/test.txt")
        myFixture.configureByText("test.txt", "a = 1")

        val expected = ChronicleInspectionBundle.message("lang.unmatchedFile.desc.script")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description == expected })

        val fix1 = ChronicleInspectionBundle.message("lang.unmatchedFile.fix.1")
        val fix2 = ChronicleInspectionBundle.message("lang.unmatchedFile.fix.2")
        val fixNames = myFixture.getAllQuickFixes().map { it.text }
        assertTrue(fix1 in fixNames)
        assertTrue(fix2 in fixNames)
    }

    @Test
    fun ignoredFilePaths_skipped() {
        inspection.ignoredFilePaths = "common/unmatched_dir/**"
        markFileInfo(ParadoxGameType.Stellaris, "common/unmatched_dir/test.txt")
        myFixture.configureByText("test.txt", "a = 1")

        val expected = ChronicleInspectionBundle.message("lang.unmatchedFile.desc.script")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.none { it.description == expected })
    }
}
