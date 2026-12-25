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
}
