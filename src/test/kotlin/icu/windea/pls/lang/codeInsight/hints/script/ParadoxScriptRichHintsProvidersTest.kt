package icu.windea.pls.lang.codeInsight.hints.script

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.codeInsight.hints.presentation.InlayPresentation
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.FileContentUtilCore
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.images.ImageContext
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsProvider
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories

/**
 * @see ParadoxLocalisationReferenceHintsProvider
 * @see ParadoxModifierIconHintsProvider
 * @see ParadoxModifierPresentableNameHintsProvider
 * @see ParadoxScopeContextInfoHintsProvider
 */
@Suppress("UnstableApiUsage")
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptRichHintsProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val localIconRoot = Path.of("build/tmp/hints-mod-icon-test").toAbsolutePath().normalize()
    private var addedContentRoot: VirtualFile? = null

    private data class CollectedHint(val offset: Int, val presentation: InlayPresentation)

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        ImageContext.init()
        localIconRoot.deleteQuietly(recursive = true)
        localIconRoot.createDirectories()
        addAdditionalAllowedRoots(localIconRoot, Path.of("src/test/testData/images"))
    }

    @After
    fun doTearDown() {
        addedContentRoot?.let { PsiTestUtil.removeContentEntry(myFixture.module, it) }
        addedContentRoot = null
        localIconRoot.deleteQuietly(recursive = true)
        clearIntegrationTest()
    }

    private fun collectHints(provider: ParadoxHintsProvider, settings: ParadoxHintsSettings = provider.createSettings()): List<CollectedHint> {
        val result = mutableListOf<CollectedHint>()
        val sink = Proxy.newProxyInstance(
            InlayHintsSink::class.java.classLoader,
            arrayOf(InlayHintsSink::class.java),
        ) { _, method, args ->
            if (method.name == "addInlineElement" && args != null) {
                val offset = args[0] as Int
                val presentation = args.filterIsInstance<InlayPresentation>().firstOrNull()
                if (presentation != null) result += CollectedHint(offset, presentation)
            }
            Unit
        } as InlayHintsSink
        val collector = provider.getCollectorFor(myFixture.file, myFixture.editor, settings, sink) ?: return emptyList()
        SyntaxTraverser.psiTraverser(myFixture.file).forEach { element ->
            collector.collect(element, myFixture.editor, sink)
        }
        return result
    }

    // region LocalisationReference

    @Test
    fun localisationReferenceHints_rendersReferencedText() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_refs_l_english.yml")
        myFixture.configureByText("00_refs_l_english.yml", "l_english:\n LOC_ALPHA: \"Rendered Alpha\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n loc_ref = LOC_ALPHA\n loc_ref = LOC_MISSING\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxLocalisationReferenceHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Rendered Alpha"))
    }

    // endregion

    // region ModifierIcon & ModifierPresentableName

    @Test
    fun modifierIconHints_collectsAsyncIconForExistingModifierIcon() {
        val iconFilePath = localIconRoot.resolve("gfx/interface/icons/modifiers/mod_pop_happiness.png")
        Files.createDirectories(iconFilePath.parent)
        Files.copy(Path.of("src/test/testData/images/mod_unknown.png"), iconFilePath)
        val rootVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(localIconRoot)!!
        }
        val iconVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(iconFilePath)!!
        }
        iconVFile.injectFileInfo(ParadoxGameType.Stellaris, "gfx/interface/icons/modifiers/mod_pop_happiness.png")
        PsiTestUtil.addContentRoot(myFixture.module, rootVFile)
        addedContentRoot = rootVFile
        FileContentUtilCore.reparseFiles(iconVFile)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n mod_ref = pop_happiness\n mod_ref = missing_modifier\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxModifierIconHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("AsyncIconPresentation("))
    }

    @Test
    fun modifierPresentableNameHints_collectsModifierNameLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_mods_l_english.yml")
        myFixture.configureByText("00_mods_l_english.yml", "l_english:\n mod_pop_happiness: \"Pop Happiness\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n mod_ref = pop_happiness\n mod_ref = missing_modifier\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxModifierPresentableNameHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Pop Happiness"))
    }

    @Test
    fun modifierHints_skipsParameterizedNames() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_param_items.txt")
        myFixture.configureByText("00_param_items.txt", "item_a = {\n mod_ref = pop_\$TYPE\$\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertTrue(collectHints(ParadoxModifierIconHintsProvider()).isEmpty())
        assertTrue(collectHints(ParadoxModifierPresentableNameHintsProvider()).isEmpty())
    }

    @Test
    fun modifierPresentableNameAndScopeContext_multiGameTypesSupported() = collectMatrixFailures {
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "localisation/english/00_mods_l_english.yml")
                myFixture.configureByText("00_mods_l_english.yml", "l_english:\n mod_pop_happiness: \"Pop Happiness\"")
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                markFileInfo(gameType, "common/hint_items/00_items.txt")
                myFixture.configureByText("00_items.txt", "item_a = {\n mod_ref = pop_happiness\n to_fleet = {\n  fleet_flag = yes\n }\n}")
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                assertEquals(1, collectHints(ParadoxModifierPresentableNameHintsProvider()).size)
                assertEquals(2, collectHints(ParadoxScopeContextInfoHintsProvider()).size)
            }
        }
    }

    // endregion

    // region ScopeContextInfo

    @Test
    fun scopeContextInfoHints_collectsScopeContextAndRespectsOnlyIfChangedSetting() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText(
            "00_items.txt",
            """
            item_a = {
                same_scope_block = {
                    fleet_flag = yes
                }
                to_fleet = {
                    fleet_flag = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val provider = ParadoxScopeContextInfoHintsProvider()
        val settingsAll = provider.createSettings().apply { showScopeContextOnlyIfIsChanged = false }
        val allHints = collectHints(provider, settingsAll)
        assertEquals(3, allHints.size)
        val firstPresentation = allHints[0].presentation.toString()
        val unchangedPresentation = allHints[1].presentation.toString()
        val fleetPresentation = allHints[2].presentation.toString()
        assertTrue(firstPresentation, firstPresentation.contains("this") && firstPresentation.contains("country"))
        assertTrue(unchangedPresentation, unchangedPresentation.contains("this") && unchangedPresentation.contains("country"))
        assertTrue(fleetPresentation, fleetPresentation.contains("this") && fleetPresentation.contains("fleet"))

        val settingsChangedOnly = provider.createSettings().apply { showScopeContextOnlyIfIsChanged = true }
        val changedHints = collectHints(provider, settingsChangedOnly)
        assertEquals(2, changedHints.size)
        assertEquals(listOf(allHints[0].offset, allHints[2].offset), changedHints.map { it.offset })
        val changedFirst = changedHints[0].presentation.toString()
        val changedSecond = changedHints[1].presentation.toString()
        assertTrue(changedFirst, changedFirst.contains("this") && changedFirst.contains("country"))
        assertTrue(changedSecond, changedSecond.contains("this") && changedSecond.contains("fleet"))
    }

    // endregion
}
