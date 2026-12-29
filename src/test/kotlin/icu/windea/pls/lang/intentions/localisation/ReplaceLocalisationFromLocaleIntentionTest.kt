package icu.windea.pls.lang.intentions.localisation

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * @see ReplaceLocalisationFromLocaleIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceLocalisationFromLocaleIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val intention = ReplaceLocalisationFromLocaleIntention()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions_copy")
        markConfigDirectory("features/intentions_copy/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun invokeDoHandle(file: ParadoxLocalisationFile, localeId: String) {
        val targetLocale = ParadoxLocaleManager.getLocaleConfig(localeId)!!
        val elements = ParadoxLocalisationFileManipulationService.selectedLocalisations(myFixture.editor, file)
        val context = ManipulateLocalisationIntentionBase.WithLocalePopup.Context(elements, targetLocale)

        val method = ReplaceLocalisationFromLocaleIntention::class.java.getDeclaredMethod(
            "doHandle",
            Project::class.java,
            PsiFile::class.java,
            ManipulateLocalisationIntentionBase.WithLocalePopup.Context::class.java,
            Continuation::class.java,
        )
        method.isAccessible = true
        val errorRef = AtomicReference<Throwable?>()
        val job = ChronicleFacade.getCoroutineScope(project).launch {
            try {
                suspendCoroutineUninterceptedOrReturn<Any?> { cont ->
                    method.invoke(intention, project, file, context, cont)
                }
            } catch (e: Throwable) {
                errorRef.set(e)
            }
        }
        val deadline = System.currentTimeMillis() + 10_000L
        while (!job.isCompleted && System.currentTimeMillis() < deadline) {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            Thread.sleep(20)
        }
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        if (!job.isCompleted) {
            job.cancel()
            Assert.fail("Timed out waiting for doHandle coroutine to finish")
        }
        errorRef.get()?.let { throw it }
    }

    // region Availability

    @Test
    fun testIsAvailable_negativeBoundaries() {
        myFixture.configureByText("not_loc_replace_from_locale.test.txt", "a = 1")
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "replace_from_locale_comment_l_english.test.yml",
            """
            # comment
            <caret>
            l_english:
             k1:0 "Hello"
            """.trimIndent(),
        )
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "replace_from_locale_comment_line_l_english.test.yml",
            """
            l_english:
             # <caret>comment line
             k1:0 "Hello"
            """.trimIndent(),
        )
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))
    }

    @Test
    fun testIsAvailable_positiveBoundariesAndPreview() {
        myFixture.configureByText(
            "replace_from_locale_entry_l_english.test.yml",
            """
            l_english:
             k1:0 "<caret>Hello"
            """.trimIndent(),
        )
        Assert.assertTrue(intention.isAvailable(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(IntentionPreviewInfo.EMPTY, intention.generatePreview(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(ChronicleIntentionBundle.message("intention.replaceLocalisationFromLocale"), intention.familyName)

        myFixture.configureByText(
            "replace_from_locale_header_l_english.test.yml",
            """
            <caret>l_english:
             k1:0 "Hello"
            """.trimIndent(),
        )
        Assert.assertTrue(intention.isAvailable(project, myFixture.editor, myFixture.file))
    }

    // endregion

    // region Handle Replacement

    @Test
    fun testDoHandle_replacesMatchingKeysAndKeepsMissingKeys() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/replace_from_locale_l_simp_chinese.test.yml")
        myFixture.configureByText(
            "replace_from_locale_l_simp_chinese.test.yml",
            """
            l_simp_chinese:
             k1:0 "你好"
             k2:0 "世界"
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/replace_from_locale_l_english.test.yml")
        val enFile = myFixture.configureByText(
            "replace_from_locale_l_english.test.yml",
            """
            <caret>l_english:
             k1:0 "Hello"
             k2:0 "World"
             k3:0 "Keep me"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        invokeDoHandle(enFile, "l_simp_chinese")

        myFixture.checkResult(
            """
            l_english:
             k1:0 "你好"
             k2:0 "世界"
             k3:0 "Keep me"
            """.trimIndent(),
        )
    }

    @Test
    fun testDoHandle_replacesSingleSelectedEntryOnly() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/replace_single_l_simp_chinese.test.yml")
        myFixture.configureByText(
            "replace_single_l_simp_chinese.test.yml",
            """
            l_simp_chinese:
             k1:0 "你好"
             k2:0 "世界"
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/replace_single_l_english.test.yml")
        val enFile = myFixture.configureByText(
            "replace_single_l_english.test.yml",
            """
            l_english:
             k1:0 "<caret>Hello"
             k2:0 "World"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        invokeDoHandle(enFile, "l_simp_chinese")

        myFixture.checkResult(
            """
            l_english:
             k1:0 "你好"
             k2:0 "World"
            """.trimIndent(),
        )
    }

    // endregion
}
