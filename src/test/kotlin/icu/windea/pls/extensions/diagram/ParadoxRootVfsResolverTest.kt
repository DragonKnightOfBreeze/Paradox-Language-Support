package icu.windea.pls.extensions.diagram

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ep.analysis.ParadoxDescriptorModBasedModMetadataProvider
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ParadoxRootVfsResolver
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxRootVfsResolverTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val resolver = ParadoxRootVfsResolver()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        addAdditionalAllowedRoots(Path.of("src", "test", "testData"))
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getQualifiedName_returnsRootPathForMetadataBasedRootAndNullOtherwise() {
        assertNull(resolver.getQualifiedName(null))

        val modRootPath = Path.of("src", "test", "testData", "issues", "396", "tiger-mod").toAbsolutePath().normalize()
        val rootFile = VfsUtil.findFile(modRootPath, true) ?: error("Cannot find tiger-mod root directory")
        val metadata = ParadoxDescriptorModBasedModMetadataProvider().getRootMetadata(modRootPath) as? ParadoxRootMetadata.Mod
            ?: error("Cannot parse mod descriptor under $modRootPath")
        val modRootInfo = ParadoxRootInfo.Mod(rootFile, metadata)

        val scriptVFile = rootFile.findFileByRelativePath("common/scripted_triggers/test_triggers.txt")
            ?: error("Cannot find test_triggers.txt")
        ParadoxAnalysisInjectionManager.injectFileInfo(scriptVFile, modRootInfo, "common/scripted_triggers/test_triggers.txt")
        val scriptPsi = PsiManager.getInstance(project).findFile(scriptVFile)!!
        val metadataRootPath = resolver.getQualifiedName(scriptPsi)
        assertEquals(rootFile.path, metadataRootPath)

        val dir = resolver.resolveElementByFQN(metadataRootPath!!, project)
        assertNotNull(dir)
        assertEquals(metadataRootPath, dir!!.virtualFile.path)

        val injectedFile = myFixture.addFileToProject("other/injected.txt", "a = b\n").virtualFile
        ParadoxAnalysisInjectionManager.injectRootInfo(
            injectedFile,
            ParadoxRootInfo.Injected(injectedFile, ParadoxGameType.Stellaris),
        )
        val injectedPsi = PsiManager.getInstance(project).findFile(injectedFile)!!
        assertNull(resolver.getQualifiedName(injectedPsi))
    }

    @Test
    fun resolveElementByFQN_returnsNullForMissingPath() {
        assertNull(resolver.resolveElementByFQN("/non_existent_diagram_root_path", project))
    }
}
