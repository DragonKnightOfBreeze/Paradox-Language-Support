package icu.windea.pls.lang.fixes.error

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleStrings
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptErrorQuickFixProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptErrorQuickFixProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun unclosedParameter_insertsParameterEndMarker() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        myFixture.configureByText("test.txt", "key = \$PARAM<caret>")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.parameterEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("key = \$PARAM$")
    }

    @Test
    fun unclosedInlineMath_insertsInlineMathEnd() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = @[ 1 + 1<caret>")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.inlineMathEnd)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("key = @[ 1 + 1]")
    }
}
