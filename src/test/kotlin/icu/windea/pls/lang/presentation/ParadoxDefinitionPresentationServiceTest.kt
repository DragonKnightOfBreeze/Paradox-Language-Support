package icu.windea.pls.lang.presentation

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ep.util.presentation.StellarisTechnologyCardPresentation
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionPresentationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionPresentationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun get_returnsTechnologyPresentationForMatchingDefinitionAndNullOtherwise() {
        markFileInfo(ParadoxGameType.Stellaris, "common/technology/00_techs.txt")
        val techFile = myFixture.configureByText(
            "00_techs.txt",
            """
            tech_alpha = {
                tier = 1
                area = physics
                cost = 100
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/other/00_other.txt")
        val otherFile = myFixture.configureByText("00_other.txt", "non_def = { a = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val techProp = techFile.findElementAt(techFile.text.indexOf("tech_alpha"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val otherProp = otherFile.findElementAt(otherFile.text.indexOf("non_def"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val presentation = ParadoxDefinitionPresentationService.get<StellarisTechnologyCardPresentation>(techProp)
        assertNotNull(presentation)
        assertSame(techProp, presentation!!.element)

        assertNull(ParadoxDefinitionPresentationService.get<StellarisTechnologyCardPresentation>(otherProp, lenient = false))
        assertNotNull(ParadoxDefinitionPresentationService.get<StellarisTechnologyCardPresentation>(otherProp, lenient = true))
    }
}
