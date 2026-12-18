package icu.windea.pls.lang.references

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiReference
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.IncorrectOperationException
import icu.windea.pls.base.settings.ChronicleExtensionSettings
import icu.windea.pls.ep.resolve.ReferenceLinkProvider
import icu.windea.pls.lang.psi.light.ParadoxModifierLightElement
import icu.windea.pls.lang.references.paths.ParadoxPathReference
import icu.windea.pls.lang.references.paths.ParadoxPathReferenceProvider
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 路径与特殊链接 PSI 引用测试。
 *
 * @see ParadoxPathReference
 * @see ParadoxPathReferenceProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPathReferenceTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldResolveLinks = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        oldResolveLinks = ChronicleExtensionSettings.getInstance().state.markdown.resolveLinks
        ChronicleExtensionSettings.getInstance().state.markdown.resolveLinks = true
        markIntegrationTest()
        markRootDirectory("features/references")
        markConfigDirectory("features/references/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() {
        ChronicleExtensionSettings.getInstance().state.markdown.resolveLinks = oldResolveLinks
        clearIntegrationTest()
    }

    // region Resolve & Rename Rejection

    @Test
    fun pathReference_resolve_supportsScriptedVariableDefinitionLocalisationFileAndModifierLinks() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_link_vars.txt")
        val varFile = myFixture.configureByText("00_link_vars.txt", "@link_var = 5") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_link_items.txt")
        val defFile = myFixture.configureByText("00_link_items.txt", "link_item = {}") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_link_l_english.yml")
        val locFile = myFixture.configureByText("00_link_l_english.yml", "l_english:\n link_loc:0 \"Link\"") as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sv = varFile.block!!.scriptedVariableList.single()
        val def = defFile.block!!.propertyList.single()
        val loc = locFile.properties.single()
        val range = TextRange.create(0, 1)

        assertSame(sv, ParadoxPathReference(defFile, range, "pdx.sv:link_var").resolve())
        assertSame(def, ParadoxPathReference(defFile, range, "pdx.d:test_item/link_item").resolve())
        assertSame(loc, ParadoxPathReference(defFile, range, "pdx.l:link_loc").resolve())
        assertSame(defFile, ParadoxPathReference(defFile, range, "pdx.p:common/test_items/00_link_items.txt").resolve())

        val modifier = ParadoxPathReference(defFile, range, "pdx.m:predef_mod").resolve()
        assertTrue(modifier is ParadoxModifierLightElement)
        assertNull(ParadoxPathReference(defFile, range, "pdx.d:missing_item").resolve())
    }

    @Test
    fun pathReference_handleElementRename_throwsIncorrectOperationException() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_link_rename.txt")
        val ctxFile = myFixture.configureByText("00_link_rename.txt", "rename_item = {}") as ParadoxScriptFile
        val ref = ParadoxPathReference(ctxFile, TextRange.create(0, 1), "pdx.d:rename_item")

        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                ref.handleElementRename("other_item")
            }
        }
    }

    // endregion

    // region Unresolved Message Pattern & Provider

    @Test
    fun pathReference_getUnresolvedMessagePattern_returnsProviderSpecificOrDefaultMessage() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_link_msg.txt")
        val ctxFile = myFixture.configureByText("00_link_msg.txt", "msg_item = {}") as ParadoxScriptFile
        val range = TextRange.create(0, 1)

        val svLink = "pdx.sv:missing_var"
        val defLink = "pdx.d:missing_def"
        val locLink = "pdx.l:missing_loc"
        val pathLink = "pdx.p:common/missing.txt"
        val unknownLink = "unknown:missing"

        Assert.assertNotEquals(
            ReferenceLinkProvider.getDefaultUnresolvedMessage(svLink),
            ParadoxPathReference(ctxFile, range, svLink).unresolvedMessagePattern,
        )
        Assert.assertNotEquals(
            ReferenceLinkProvider.getDefaultUnresolvedMessage(defLink),
            ParadoxPathReference(ctxFile, range, defLink).unresolvedMessagePattern,
        )
        Assert.assertNotEquals(
            ReferenceLinkProvider.getDefaultUnresolvedMessage(locLink),
            ParadoxPathReference(ctxFile, range, locLink).unresolvedMessagePattern,
        )
        Assert.assertNotEquals(
            ReferenceLinkProvider.getDefaultUnresolvedMessage(pathLink),
            ParadoxPathReference(ctxFile, range, pathLink).unresolvedMessagePattern,
        )
        assertEquals(
            ReferenceLinkProvider.getDefaultUnresolvedMessage(unknownLink),
            ParadoxPathReference(ctxFile, range, unknownLink).unresolvedMessagePattern,
        )
    }

    @Test
    fun pathReferenceProvider_createsReferenceForSupportedLinksAndRespectsHtmlSetting() {
        val htmlFile = myFixture.configureByText("sample.html", "<a href=\"pdx.d:link_target\">link</a>")
        val provider = ParadoxPathReferenceProvider()

        val refs = mutableListOf<PsiReference>()
        val accepted = provider.createReferences(htmlFile, 2, "pdx.d:link_target", refs, false)
        assertTrue(accepted)
        assertEquals(1, refs.size)
        val pathRef = refs.single() as ParadoxPathReference
        assertEquals(TextRange.create(2, 2 + "pdx.d:link_target".length), pathRef.rangeInElement)
        assertEquals("pdx.d:link_target", pathRef.link)

        // Unsupported links are skipped without adding ParadoxPathReference
        val unsupportedRefs = mutableListOf<PsiReference>()
        assertTrue(provider.createReferences(htmlFile, 0, "https://example.com", unsupportedRefs, false))
        assertTrue(unsupportedRefs.isEmpty())

        // Disabled markdown.resolveLinks rejects HTML/Markdown elements
        ChronicleExtensionSettings.getInstance().state.markdown.resolveLinks = false
        val disabledRefs = mutableListOf<PsiReference>()
        assertFalse(provider.createReferences(htmlFile, 0, "pdx.d:link_target", disabledRefs, false))
        assertTrue(disabledRefs.isEmpty())
    }

    // endregion
}
