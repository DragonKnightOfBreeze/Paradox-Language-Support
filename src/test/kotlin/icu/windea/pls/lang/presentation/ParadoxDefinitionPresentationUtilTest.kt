package icu.windea.pls.lang.presentation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.FileContentUtilCore
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.Color
import java.nio.file.Files
import java.nio.file.Path

/**
 * @see ParadoxDefinitionPresentationUtil
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionPresentationUtilTest : BasePlatformTestCase(), ChronicleTestScope {
    private var addedContentRoot: VirtualFile? = null
    private var tempRootPath: Path? = null

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() {
        addedContentRoot?.let { root ->
            ModuleRootModificationUtil.updateModel(myFixture.module) { model ->
                model.contentEntries.find { it.file == root }?.let { model.removeContentEntry(it) }
            }
            addedContentRoot = null
        }
        tempRootPath?.deleteQuietly(recursive = true)
        tempRootPath = null
        clearIntegrationTest()
    }

    // region Localisation and Property Presentation

    @Test
    fun nameLocalisationAndHtmlText_extractsResolvedTextOrFallsBackToKey() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            with_loc_item = { hp = 1 }
            no_loc_item = { hp = 2 }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText("00_test_l_english.yml", "l_english:\n with_loc_item: \"Alpha Display\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val withLoc = scriptFile.findElementAt(scriptFile.text.indexOf("with_loc_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val noLoc = scriptFile.findElementAt(scriptFile.text.indexOf("no_loc_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val locProp = locFile.findElementAt(locFile.text.indexOf("with_loc_item"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        assertEquals(locProp, ParadoxDefinitionPresentationUtil.getNameLocalisation(withLoc))
        assertEquals("with_loc_item", ParadoxDefinitionPresentationUtil.getNameLocalisationKey(withLoc))
        assertTrue(ParadoxDefinitionPresentationUtil.getNameText(withLoc)!!.contains("Alpha Display"))
        assertTrue(ParadoxDefinitionPresentationUtil.getNameTextOrKey(withLoc)!!.contains("Alpha Display"))

        assertNull(ParadoxDefinitionPresentationUtil.getNameLocalisation(noLoc))
        assertNull(ParadoxDefinitionPresentationUtil.getNameText(noLoc))
        assertEquals("no_loc_item", ParadoxDefinitionPresentationUtil.getNameTextOrKey(noLoc))

        assertTrue(ParadoxDefinitionPresentationUtil.getText(locProp).contains("Alpha Display"))
        assertTrue(ParadoxDefinitionPresentationUtil.getText("with_loc_item", project, withLoc)!!.contains("Alpha Display"))
        assertNull(ParadoxDefinitionPresentationUtil.getText("missing_key", project, withLoc))
    }

    @Test
    fun getPropertiesAndPropertyText_extractsOrderedPropertiesAndScriptedVarSuffix() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            @base_hp = 50
            alpha_item = {
                target = beta_item
                hp = @base_hp
                extra = 1
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val alphaDef = scriptFile.findElementAt(scriptFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val props = ParadoxDefinitionPresentationUtil.getProperties(alphaDef, listOf("hp", "target")).toList()
        assertEquals(listOf("hp", "target"), props.map { it.name })

        val hpText = ParadoxDefinitionPresentationUtil.getPropertyText(props[0], detail = true).toString()
        assertTrue(hpText.contains("hp = 50"))
        assertTrue(hpText.contains("by @base_hp"))
    }

    @Test
    fun getLabelHtml_formatsPlainAndColoredHtml() {
        assertEquals("<html><span>Hello</span></html>", ParadoxDefinitionPresentationUtil.getLabelHtml("Hello"))
        val colored = ParadoxDefinitionPresentationUtil.getLabelHtml("Hello", Color(0x11, 0x22, 0x33))
        assertTrue(colored.startsWith("<html><span style='color: #112233"))
        assertTrue(colored.endsWith(">Hello</span></html>"))
    }

    // endregion

    // region Icon Resolution

    @Test
    fun resolveIcon_resolvesImageDescriptorForDefinition() {
        // `ParadoxImageService.doResolve` 需要可映射为 `nio.Path` 的本地文件系统文件
        val rootPath = Files.createTempDirectory("paradox-presentation-util-test").toAbsolutePath().normalize()
        tempRootPath = rootPath
        val ddsPath = rootPath.resolve("gfx/test/alpha_item.dds")
        val scriptPath = rootPath.resolve("common/test_items/00_items.txt")
        Files.createDirectories(ddsPath.parent)
        Files.createDirectories(scriptPath.parent)
        Files.write(ddsPath, ByteArray(0))
        Files.writeString(scriptPath, "alpha_item = { hp = 1 }")

        addAdditionalAllowedRoots(rootPath)
        val rootVFile = ApplicationManager.getApplication().runWriteAction<VirtualFile> {
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(rootPath)!!
        }
        val ddsVFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(ddsPath)!!
        val scriptVFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(scriptPath)!!
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris)
        ddsVFile.injectFileInfo(rootInfo, "gfx/test/alpha_item.dds")
        scriptVFile.injectFileInfo(rootInfo, "common/test_items/00_items.txt")

        PsiTestUtil.addContentRoot(myFixture.module, rootVFile)
        addedContentRoot = rootVFile
        FileContentUtilCore.reparseFiles(listOf(ddsVFile, scriptVFile))
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val (imageFile, scriptFile) = ReadAction.computeBlocking<Pair<PsiFile, ParadoxScriptFile>, RuntimeException> {
            val psiManager = PsiManager.getInstance(project)
            psiManager.findFile(ddsVFile)!! to (psiManager.findFile(scriptVFile) as ParadoxScriptFile)
        }
        val alphaDef = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val descriptor = ParadoxDefinitionPresentationUtil.resolveIcon(alphaDef)
        assertNotNull(descriptor)
        assertEquals(ddsPath.toAbsolutePath().normalize(), descriptor!!.sourcePath.toAbsolutePath().normalize())
        assertEquals(descriptor.sourcePath, descriptor.targetPath)

        val fileDescriptor = ParadoxDefinitionPresentationUtil.resolveIcon(imageFile)
        assertNotNull(fileDescriptor)
        assertEquals(ddsPath.toAbsolutePath().normalize(), fileDescriptor!!.sourcePath.toAbsolutePath().normalize())

        val fileWithDefinitionDescriptor = ParadoxDefinitionPresentationUtil.resolveIcon(alphaDef, imageFile)
        assertNotNull(fileWithDefinitionDescriptor)
        assertEquals(ddsPath.toAbsolutePath().normalize(), fileWithDefinitionDescriptor!!.sourcePath.toAbsolutePath().normalize())
    }

    // endregion
}
