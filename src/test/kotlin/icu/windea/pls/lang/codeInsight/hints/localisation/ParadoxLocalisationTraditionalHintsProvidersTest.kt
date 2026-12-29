package icu.windea.pls.lang.codeInsight.hints.localisation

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
 * @see ParadoxLocalisationIconHintsProvider
 * @see ParadoxLocalisationReferenceHintsProvider
 */
@Suppress("UnstableApiUsage")
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationTraditionalHintsProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val localIconRoot = Path.of("build/tmp/hints-loc-icon-test").toAbsolutePath().normalize()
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

    // region LocalisationIcon

    @Test
    fun localisationIconHints_collectsAsyncIconForExistingImageFileAndSkipsMissing() {
        val iconFilePath = localIconRoot.resolve("gfx/interface/icons/known_icon.png")
        Files.createDirectories(iconFilePath.parent)
        Files.copy(Path.of("src/test/testData/images/mod_unknown.png"), iconFilePath)
        val rootVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(localIconRoot)!!
        }
        val iconVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(iconFilePath)!!
        }
        iconVFile.injectFileInfo(ParadoxGameType.Stellaris, "gfx/interface/icons/known_icon.png")
        PsiTestUtil.addContentRoot(myFixture.module, rootVFile)
        addedContentRoot = rootVFile
        FileContentUtilCore.reparseFiles(iconVFile)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_icons_l_english.yml")
        myFixture.configureByText(
            "00_icons_l_english.yml",
            """
            l_english:
             KEY_OK: "£known_icon£"
             KEY_MISSING: "£missing_icon£"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxLocalisationIconHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("AsyncIconPresentation("))
    }

    @Test
    fun localisationIconHints_resolvesSpriteDefinitionWithFrameInfo() {
        val iconFilePath = localIconRoot.resolve("gfx/interface/icons/sprite_strip.png")
        Files.createDirectories(iconFilePath.parent)
        Files.copy(Path.of("src/test/testData/images/mod_unknown.png"), iconFilePath)
        val rootVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(localIconRoot)!!
        }
        val iconVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(iconFilePath)!!
        }
        iconVFile.injectFileInfo(ParadoxGameType.Stellaris, "gfx/interface/icons/sprite_strip.png")
        PsiTestUtil.addContentRoot(myFixture.module, rootVFile)
        addedContentRoot = rootVFile
        FileContentUtilCore.reparseFiles(iconVFile)

        markFileInfo(ParadoxGameType.Stellaris, "interface/00_sprites.gfx")
        myFixture.configureByText(
            "00_sprites.gfx",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_text_framed_icon"
                    texturefile = "gfx/interface/icons/sprite_strip.png"
                    noOfFrames = 2
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_sprite_icons_l_english.yml")
        myFixture.configureByText(
            "00_sprite_icons_l_english.yml",
            """
            l_english:
             KEY_FRAMED: "£framed_icon|2£"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxLocalisationIconHintsProvider())
        assertEquals(1, hints.size)
        val text = hints.single().presentation.toString()
        assertTrue(text, text.contains("AsyncIconPresentation("))
    }

    // endregion

    // region LocalisationReference

    @Test
    fun localisationReferenceHints_rendersReferencedTextAndSkipsCommandsAndScriptedVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@var_one = 12")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_refs_l_english.yml")
        myFixture.configureByText(
            "00_refs_l_english.yml",
            $$"""
            l_english:
             BASE_KEY: "Referenced Hello"
             USE_KEY: "$BASE_KEY$ $@var_one$ [Root.GetName]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxLocalisationReferenceHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Referenced Hello"))
    }

    @Test
    fun localisationReferenceHints_multiGameTypesSupported() = collectMatrixFailures {
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3, ParadoxGameType.Ck3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "localisation/english/00_matrix_l_english.yml")
                myFixture.configureByText(
                    "00_matrix_l_english.yml",
                    $$"""
                    l_english:
                     BASE_KEY: "Matrix Hello"
                     USE_KEY: "$BASE_KEY$"
                    """.trimIndent(),
                )
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                val hints = collectHints(ParadoxLocalisationReferenceHintsProvider())
                assertEquals(1, hints.size)
                assertTrue(hints.single().presentation.toString().contains("Matrix Hello"))
            }
        }
    }

    // endregion
}
