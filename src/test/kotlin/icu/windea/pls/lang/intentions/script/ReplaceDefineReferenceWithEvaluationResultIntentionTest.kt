package icu.windea.pls.lang.intentions.script

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ReplaceDefineReferenceWithEvaluationResultIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceDefineReferenceWithEvaluationResultIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions")
        markConfigDirectory("features/intentions/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }


    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun smoke_test() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByFile("features/intentions/common/defines/00_defines.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")

        val intentionName = ChronicleIntentionBundle.message("intention.replaceDefineReferenceWithEvaluationResult")
        myFixture.configureByText("define_references.test.txt", "description = <caret>define:NEntrance|INTRODUCE")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("description = here_we_introduce")
    }

    @Test
    fun unresolved_notAvailable_test() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByFile("features/intentions/common/defines/00_defines.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")

        val intentionName = ChronicleIntentionBundle.message("intention.replaceDefineReferenceWithEvaluationResult")
        myFixture.configureByText("define_references.test.txt", "description = <caret>define:NEntrance|INTRODUCE_UNDEFINED")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    // region Negative Boundaries and Value Types

    @Test
    fun nonDefineOrMalformed_notAvailable_test() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByFile("features/intentions/common/defines/00_defines.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")

        val intentionName = ChronicleIntentionBundle.message("intention.replaceDefineReferenceWithEvaluationResult")
        myFixture.configureByText("define_references_plain.test.txt", "description = <caret>plain_value")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }

        myFixture.configureByText("define_references_malformed.test.txt", "description = <caret>define:NEntrance")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    @Test
    fun numericAndBooleanDefineValue_test() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/01_extra_defines.txt")
        myFixture.configureByText(
            "01_extra_defines.test.txt",
            """
            NEntrance = {
                COUNT = 42
                RATIO = 0.75
                ENABLED = yes
            }
            """.trimIndent(),
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")

        val intentionName = ChronicleIntentionBundle.message("intention.replaceDefineReferenceWithEvaluationResult")
        myFixture.configureByText("define_references_int.test.txt", "description = <caret>define:NEntrance|COUNT")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("description = 42")

        myFixture.configureByText("define_references_float.test.txt", "description = <caret>define:NEntrance|RATIO")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("description = 0.75")

        myFixture.configureByText("define_references_bool.test.txt", "description = <caret>define:NEntrance|ENABLED")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("description = yes")
    }

    // endregion
}
