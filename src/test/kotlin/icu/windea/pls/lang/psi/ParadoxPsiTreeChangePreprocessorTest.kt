package icu.windea.pls.lang.psi

import com.intellij.psi.PsiFile
import com.intellij.psi.PsiTreeChangeEvent
import com.intellij.psi.impl.PsiTreeChangeEventImpl
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.ChronicleModificationTrackers
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptElementFactory
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxPsiTreeChangePreprocessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPsiTreeChangePreprocessorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val preprocessor = ParadoxPsiTreeChangePreprocessor()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun fireChildrenChanged(file: PsiFile) {
        val event = PsiTreeChangeEventImpl(myFixture.psiManager)
        event.setFile(file)
        event.code = PsiTreeChangeEventImpl.PsiEventType.CHILDREN_CHANGED
        event.setGenericChange(true)
        preprocessor.treeChanged(event)
    }

    // region Script File Patterns

    @Test
    fun treeChanged_scriptedVariablesPath_incrementsScriptFileAndScriptedVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val file = myFixture.configureByText("00_vars.txt", "@a = 1")

        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val varsBefore = ChronicleModificationTrackers.ScriptedVariables.modificationCount
        val inlineBefore = ChronicleModificationTrackers.InlineScripts.modificationCount
        val locBefore = ChronicleModificationTrackers.LocalisationFile.modificationCount
        val csvBefore = ChronicleModificationTrackers.CsvFile.modificationCount

        fireChildrenChanged(file)

        assertEquals(scriptBefore + 1, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(varsBefore + 1, ChronicleModificationTrackers.ScriptedVariables.modificationCount)
        assertEquals(inlineBefore, ChronicleModificationTrackers.InlineScripts.modificationCount)
        assertEquals(locBefore, ChronicleModificationTrackers.LocalisationFile.modificationCount)
        assertEquals(csvBefore, ChronicleModificationTrackers.CsvFile.modificationCount)
    }

    @Test
    fun treeChanged_inlineScriptsPath_incrementsScriptFileAndInlineScripts() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/sub/test.txt")
        val file = myFixture.configureByText("test.txt", "a = 1")

        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val varsBefore = ChronicleModificationTrackers.ScriptedVariables.modificationCount
        val inlineBefore = ChronicleModificationTrackers.InlineScripts.modificationCount

        fireChildrenChanged(file)

        assertEquals(scriptBefore + 1, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(varsBefore, ChronicleModificationTrackers.ScriptedVariables.modificationCount)
        assertEquals(inlineBefore + 1, ChronicleModificationTrackers.InlineScripts.modificationCount)
    }

    @Test
    fun treeChanged_unrelatedScriptPath_incrementsOnlyScriptFile() {
        markFileInfo(ParadoxGameType.Stellaris, "events/00_events.txt")
        val file = myFixture.configureByText("00_events.txt", "namespace = test")

        val customTracker = ChronicleModificationTrackers.scriptFileFromFilePathPatterns("common/psi_test_only/**/*.txt")
        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val varsBefore = ChronicleModificationTrackers.ScriptedVariables.modificationCount
        val inlineBefore = ChronicleModificationTrackers.InlineScripts.modificationCount
        val customBefore = customTracker.modificationCount

        fireChildrenChanged(file)

        assertEquals(scriptBefore + 1, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(varsBefore, ChronicleModificationTrackers.ScriptedVariables.modificationCount)
        assertEquals(inlineBefore, ChronicleModificationTrackers.InlineScripts.modificationCount)
        assertEquals(customBefore, customTracker.modificationCount)
    }

    @Test
    fun treeChanged_overlappingPatterns_incrementsTrackerOnlyOnce() {
        val customTracker = ChronicleModificationTrackers.scriptFileFromFilePathPatterns(
            "common/psi_overlap/**/*.txt",
            "common/psi_overlap/sub/*.txt",
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/psi_overlap/sub/item.txt")
        val file = myFixture.configureByText("item.txt", "a = 1")

        val customBefore = customTracker.modificationCount
        fireChildrenChanged(file)
        assertEquals(customBefore + 1, customTracker.modificationCount)
    }

    // endregion

    // region Localisation & CSV Files

    @Test
    fun treeChanged_localisationFile_incrementsOnlyLocalisationFile() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/main_l_english.yml")
        val file = myFixture.configureByText("main_l_english.yml", "l_english:\n k: \"v\"")

        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val locBefore = ChronicleModificationTrackers.LocalisationFile.modificationCount
        val csvBefore = ChronicleModificationTrackers.CsvFile.modificationCount

        fireChildrenChanged(file)

        assertEquals(scriptBefore, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(locBefore + 1, ChronicleModificationTrackers.LocalisationFile.modificationCount)
        assertEquals(csvBefore, ChronicleModificationTrackers.CsvFile.modificationCount)
    }

    @Test
    fun treeChanged_csvFile_incrementsOnlyCsvFile() {
        markFileInfo(ParadoxGameType.Stellaris, "common/data/table.csv")
        val file = myFixture.configureByText("table.csv", "a;b")

        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val locBefore = ChronicleModificationTrackers.LocalisationFile.modificationCount
        val csvBefore = ChronicleModificationTrackers.CsvFile.modificationCount

        fireChildrenChanged(file)

        assertEquals(scriptBefore, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(locBefore, ChronicleModificationTrackers.LocalisationFile.modificationCount)
        assertEquals(csvBefore + 1, ChronicleModificationTrackers.CsvFile.modificationCount)
    }

    // endregion

    // region Ignored Events & Boundaries

    @Test
    fun treeChanged_nonParadoxOrNullFileOrWithoutFileInfo_noOp() {
        val cwtFile = myFixture.configureByText("test.cwt", "a = b")
        val scriptWithoutInfo = ParadoxScriptElementFactory.createFileFromText(project, "a = 1")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/01_inert.txt")
        val scriptWithInfoFile = myFixture.configureByText("01_inert.txt", "@x = 1")
        val scriptBefore = ChronicleModificationTrackers.ScriptFile.modificationCount
        val locBefore = ChronicleModificationTrackers.LocalisationFile.modificationCount
        val csvBefore = ChronicleModificationTrackers.CsvFile.modificationCount

        // 事件无 file
        val emptyEvent = PsiTreeChangeEventImpl(myFixture.psiManager)
        emptyEvent.code = PsiTreeChangeEventImpl.PsiEventType.CHILDREN_CHANGED
        emptyEvent.setGenericChange(true)
        preprocessor.treeChanged(emptyEvent)

        // 非 ParadoxFile
        fireChildrenChanged(cwtFile)

        // 无 `fileInfo` 的脚本文件
        fireChildrenChanged(scriptWithoutInfo)

        // `BEFORE_PROPERTY_CHANGE` 不会影响 PSI
        val beforePropEvent = PsiTreeChangeEventImpl(myFixture.psiManager)
        beforePropEvent.setFile(scriptWithInfoFile)
        beforePropEvent.code = PsiTreeChangeEventImpl.PsiEventType.BEFORE_PROPERTY_CHANGE
        preprocessor.treeChanged(beforePropEvent)

        // `PROPERTY_CHANGED` + `PROP_WRITABLE` 不会影响 PSI
        val writableEvent = PsiTreeChangeEventImpl(myFixture.psiManager)
        writableEvent.setFile(scriptWithInfoFile)
        writableEvent.code = PsiTreeChangeEventImpl.PsiEventType.PROPERTY_CHANGED
        writableEvent.propertyName = PsiTreeChangeEvent.PROP_WRITABLE
        preprocessor.treeChanged(writableEvent)

        assertEquals(scriptBefore, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(locBefore, ChronicleModificationTrackers.LocalisationFile.modificationCount)
        assertEquals(csvBefore, ChronicleModificationTrackers.CsvFile.modificationCount)
    }

    // endregion
}
