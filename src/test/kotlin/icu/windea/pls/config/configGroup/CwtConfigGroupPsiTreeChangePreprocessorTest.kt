package icu.windea.pls.config.configGroup

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicInteger

/**
 * @see CwtConfigGroupPsiTreeChangePreprocessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigGroupPsiTreeChangePreprocessorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        ParadoxAnalysisInjectionManager.useOnlyInjectedConfigFiles(true)
    }

    @After
    fun doTearDown() {
        ParadoxAnalysisInjectionManager.useOnlyInjectedConfigFiles(false)
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }
        clearIntegrationTest()
    }

    @Test
    fun treeChanged_ignoresCwtFileOutsideConfigDirectory() {
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }

        myFixture.configureByText("plain.cwt", "a = b\n")
        WriteCommandAction.runWriteCommandAction(project) {
            myFixture.editor.document.insertString(0, "# comment\n")
        }

        assertFalse(service.getConfigGroup(ParadoxGameType.Core).changed)
        assertFalse(service.getConfigGroup(ParadoxGameType.Stellaris).changed)
    }

    @Test
    fun treeChanged_marksInjectedSpecificGameGroupOnCwtPsiEdit() {
        markConfigDirectory("injected_psi_cfg")
        myFixture.addFileToProject("injected_psi_cfg/stellaris/test.cwt", "a = b\n")
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }

        val notifications = AtomicInteger(0)
        project.messageBus.connect(testRootDisposable).subscribe(
            CwtConfigGroupRefreshStatusListener.TOPIC,
            object : CwtConfigGroupRefreshStatusListener {
                override fun onChange(project: Project) {
                    notifications.incrementAndGet()
                }
            },
        )

        val vFile = myFixture.findFileInTempDir("injected_psi_cfg/stellaris/test.cwt")
        myFixture.configureFromExistingVirtualFile(vFile)
        service.getConfigGroups().values.forEach { it.changed = false }
        WriteCommandAction.runWriteCommandAction(project) {
            myFixture.editor.document.insertString(0, "# edited\n")
        }
        PsiDocumentManager.getInstance(project).commitAllDocuments()

        val coreGroup = service.getConfigGroup(ParadoxGameType.Core)
        val stellarisGroup = service.getConfigGroup(ParadoxGameType.Stellaris)
        assertFalse("Core should not be changed; core=${coreGroup.changed}, stellaris=${stellarisGroup.changed}, notifications=${notifications.get()}", coreGroup.changed)
        assertTrue("Stellaris should be changed; core=${coreGroup.changed}, stellaris=${stellarisGroup.changed}, notifications=${notifications.get()}", stellarisGroup.changed)
        assertTrue(notifications.get() >= 1)
    }
}
