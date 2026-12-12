package icu.windea.pls.lang.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxMetadataJsonBasedModMetadata
import icu.windea.pls.model.analysis.ParadoxMetadataJsonInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ParadoxGameTypeNotDeclaredInMetadataJsonEditorNotificationProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxGameTypeNotDeclaredInMetadataJsonEditorNotificationProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxGameTypeNotDeclaredInMetadataJsonEditorNotificationProvider()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun collectNotificationData_triggersOnlyWhenGameTypeInfoIsMissingInMetadataJson() {
        val modDir = myFixture.tempDirFixture.findOrCreateDir("undeclared_meta_mod")
        val rootPath = Path.of(modDir.path)
        val file = myFixture.addFileToProject("undeclared_meta_mod/common/a.txt", "a = 1").virtualFile

        val undeclaredMeta = ParadoxMetadataJsonBasedModMetadata(
            rootPath,
            rootPath.resolve(".metadata/metadata.json"),
            ParadoxMetadataJsonInfo(name = "Undeclared", id = "undeclared", gameId = null)
        )
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, undeclaredMeta), "common/a.txt")
        assertNotNull(provider.collectNotificationData(project, file))

        val declaredMeta = ParadoxMetadataJsonBasedModMetadata(
            rootPath,
            rootPath.resolve(".metadata/metadata.json"),
            ParadoxMetadataJsonInfo(name = "Declared", id = "declared", gameId = ParadoxGameType.Vic3.gameId)
        )
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, declaredMeta), "common/a.txt")
        assertNull(provider.collectNotificationData(project, file))
    }
}
