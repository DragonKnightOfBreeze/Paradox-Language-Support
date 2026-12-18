package icu.windea.pls.lang.codeInsight.documentation

import com.intellij.codeInsight.documentation.DocumentationManagerProtocol
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.resolve.ReferenceLinkService
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ReferenceLinkType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDocumentationLinkHandler
 * @see CwtDocumentationLinkHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class DocumentationLinkHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun paradoxDocumentationLinkHandler_resolvesPsiElementLinksAndIgnoresOthers() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n TARGET_LOC: \"Target\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val scriptFile = myFixture.configureByText("00_defs.txt", "target_def = { is_special = yes }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val defProp = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val target = ParadoxDocumentationTarget(defProp, defProp)
        val handler = ParadoxDocumentationLinkHandler()

        val locLink = ReferenceLinkType.Localisation.createLink("TARGET_LOC", ParadoxGameType.Stellaris)
        val locUrl = DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + locLink
        assertTrue(ReferenceLinkService.resolve(locLink, defProp) is ParadoxLocalisationProperty)
        val locResult = handler.resolveLink(target, locUrl)
        assertNotNull(locResult)

        val cwtLink = ReferenceLinkType.CwtConfig.createLink("types", "test_def_block", ParadoxGameType.Stellaris)
        val cwtUrl = DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + cwtLink
        assertNotNull(ReferenceLinkService.resolve(cwtLink, defProp))
        val cwtResult = handler.resolveLink(target, cwtUrl)
        assertNotNull(cwtResult)

        assertNull(handler.resolveLink(target, "https://example.com"))
        assertNull(handler.resolveLink(target, DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + "pdx.l:stellaris:NON_EXISTENT"))
        assertNull(handler.resolveLink(CwtDocumentationTarget(defProp, defProp), locUrl))
    }

    @Test
    fun cwtDocumentationLinkHandler_resolvesPsiElementLinksAndIgnoresOthers() {
        val cwtFile = myFixture.configureByText("sample.cwt", "my_prop = scalar")
        val cwtTarget = CwtDocumentationTarget(cwtFile, cwtFile)
        val handler = CwtDocumentationLinkHandler()

        val cwtUrl = DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + ReferenceLinkType.CwtConfig.createLink("types", "test_def_block", ParadoxGameType.Stellaris)
        val resolved = handler.resolveLink(cwtTarget, cwtUrl)
        assertNotNull(resolved)

        assertNull(handler.resolveLink(cwtTarget, "steam://store/281990"))
        assertNull(handler.resolveLink(cwtTarget, DocumentationManagerProtocol.PSI_ELEMENT_PROTOCOL + "cwt:stellaris:types/non_existent_type"))
        assertNull(handler.resolveLink(ParadoxDocumentationTarget(cwtFile, cwtFile), cwtUrl))
    }
}
