package icu.windea.pls.lang.manipulation

import com.intellij.notification.NotificationType
import com.intellij.openapi.util.TextRange
import com.intellij.psi.SmartPointerManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 共享本地化操纵进度格式化与状态通知构建逻辑集成测试。
 *
 * @see ParadoxLocalisationManipulationService
 */
@RunWith(JUnit4::class)
class ParadoxLocalisationManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun progressFormattingHandlesSingleAndMultiCountsConsistently() {
        Assert.assertEquals("Preparing...", ParadoxLocalisationManipulationService.formatProgressText("Preparing..."))
        Assert.assertEquals("Step — Preparing...", ParadoxLocalisationManipulationService.formatProgressText("Preparing...", "Step"))
        Assert.assertEquals("file.yml", ParadoxLocalisationManipulationService.formatProgressDetails("file.yml", 1, 1))
        Assert.assertEquals("file.yml (2/3)", ParadoxLocalisationManipulationService.formatProgressDetails("file.yml", 2, 3))
        Assert.assertEquals("file.yml: k1", ParadoxLocalisationManipulationService.formatEntryProgressDetails("file.yml", "k1", 1, 1))
        Assert.assertEquals("file.yml: k1 (2/4)", ParadoxLocalisationManipulationService.formatEntryProgressDetails("file.yml", "k1", 2, 4))
    }

    @Test
    fun statusNotificationCoversSuccessWarningFailureAndRevertActions() {
        val file = myFixture.configureByText("status_l_english.yml", "l_english:\n k1: \"Hello\"") as ParadoxLocalisationFile
        val pointer = runSmartReadAction {
            val prop = ParadoxLocalisationFileManipulationService.localisations(file).first()
            SmartPointerManager.getInstance(project).createSmartPsiElementPointer(prop)
        }
        val context = ParadoxLocalisationManipulationContext(
            elementPointer = pointer,
            key = "k1",
            prefix = "k1:",
            text = "Hello",
            textRange = TextRange(0, 5),
            needProcess = true,
        )

        val ok = ParadoxLocalisationManipulationService.createStatusNotification(
            error = null,
            withWarnings = false,
            contextsToModify = listOf(context),
        ) { isSuccess, _ -> if (isSuccess) "Done" else "Fail" }
        Assert.assertEquals(NotificationType.INFORMATION, ok.type)
        Assert.assertEquals("Done", ok.content)
        Assert.assertEquals(2, ok.actions.size)

        val partial = ParadoxLocalisationManipulationService.createStatusNotification(
            error = null,
            withWarnings = true,
        ) { _, isPartial -> if (isPartial) "Partial" else "Other" }
        Assert.assertEquals(NotificationType.WARNING, partial.type)
        Assert.assertEquals("Partial", partial.content)
        Assert.assertTrue(partial.actions.isEmpty())

        val failed = ParadoxLocalisationManipulationService.createStatusNotification(
            error = IllegalStateException("secret-leak"),
            errorMessageProvider = { "redacted" },
        ) { _, _ -> "Failed" }
        Assert.assertEquals(NotificationType.WARNING, failed.type)
        Assert.assertTrue(failed.content.startsWith("Failed"))
        Assert.assertTrue(failed.content.contains("redacted"))
        Assert.assertFalse(failed.content.contains("secret-leak"))
    }
}
