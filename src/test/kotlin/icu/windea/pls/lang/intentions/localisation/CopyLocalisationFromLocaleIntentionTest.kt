package icu.windea.pls.lang.intentions.localisation

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * @see CopyLocalisationFromLocaleIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyLocalisationFromLocaleIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val intention = CopyLocalisationFromLocaleIntention()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions_copy")
        markConfigDirectory("features/intentions_copy/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testIsAvailable_andPreview() {
        myFixture.configureByText("not_loc_from_locale.test.txt", "a = 1")
        Assert.assertFalse(intention.isAvailable(project, myFixture.editor, myFixture.file))

        myFixture.configureByText(
            "from_locale_avail_l_english.test.yml",
            """
            l_english:
             k1:0 "<caret>Hello"
            """.trimIndent()
        )
        Assert.assertTrue(intention.isAvailable(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(IntentionPreviewInfo.EMPTY, intention.generatePreview(project, myFixture.editor, myFixture.file))
        Assert.assertEquals(ChronicleIntentionBundle.message("intention.copyLocalisationFromLocale"), intention.familyName)
    }

    @Test
    fun testDoHandle_searchesSelectedLocaleAndCopiesJoinedText() {
        CopyPasteManager.getInstance().setContents(StringSelection(""))
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/copy_from_locale_l_simp_chinese.test.yml")
        myFixture.configureByText(
            "copy_from_locale_l_simp_chinese.test.yml",
            """
            l_simp_chinese:
             k1:0 "你好"
             k2:0 "世界"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/copy_from_locale_l_english.test.yml")
        val enFile = myFixture.configureByText(
            "copy_from_locale_l_english.test.yml",
            """
            <caret>l_english:
             k1:0 "Hello"
             k2:0 "World"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
        val elements = ParadoxLocalisationFileManipulationService.selectedLocalisations(myFixture.editor, enFile)
        val context = ManipulateLocalisationIntentionBase.WithLocalePopup.Context(elements, targetLocale)

        val method = CopyLocalisationFromLocaleIntention::class.java.getDeclaredMethod(
            "doHandle",
            Project::class.java,
            PsiFile::class.java,
            ManipulateLocalisationIntentionBase.WithLocalePopup.Context::class.java,
            Continuation::class.java,
        )
        method.isAccessible = true
        runBlocking {
            suspendCoroutineUninterceptedOrReturn<Any?> { cont ->
                method.invoke(intention, project, enFile, context, cont)
            }
        }

        val copied = CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor)
        Assert.assertEquals("k1:0 \"你好\"\nk2:0 \"世界\"", copied)
    }
}
