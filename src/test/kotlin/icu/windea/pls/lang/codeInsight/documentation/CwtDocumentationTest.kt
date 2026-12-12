@file:Suppress("UnstableApiUsage", "OverrideOnly")

package icu.windea.pls.lang.codeInsight.documentation

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtOption
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtString
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtDocumentationManager
 * @see CwtDocumentationTarget
 * @see CwtPsiDocumentationTargetProvider
 * @see CwtInlineDocumentationProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtDocumentationTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Target Provider & CwtDocumentationManager

    @Test
    fun psiDocumentationTargetProvider_acceptsCwtAndRejectsParadox() {
        val provider = CwtPsiDocumentationTargetProvider()
        val cwtFile = myFixture.configureByText("sample.cwt", "### Doc\nmy_prop = scalar")
        val prop = cwtFile.findElementAt(cwtFile.text.indexOf("my_prop"))!!.parentOfType<CwtProperty>(withSelf = true)!!

        val target = provider.documentationTarget(prop, prop)
        assertTrue(target is CwtDocumentationTarget)
        assertNotNull(target!!.computePresentation().presentableText)
        assertNotNull(target.navigatable)
        assertNotNull(target.computeDocumentation())
        assertSame(prop, (target.createPointer().dereference() as CwtDocumentationTarget).element)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val scriptFile = myFixture.configureByText("00_defs.txt", "my_def = {}")
        assertNull(provider.documentationTarget(scriptFile, scriptFile))
    }

    private fun configureCwtWithPropertyOptionAndFlag(): com.intellij.psi.PsiFile {
        return myFixture.configureByText(
            "sample.cwt",
            """
            ### Property documentation text
            ## cardinality = 0..1
            ## tag
            my_prop = scalar
            """.trimIndent(),
        )
    }

    @Test
    fun compute_cwtProperty_rendersHtml() {
        val cwtFile = configureCwtWithPropertyOptionAndFlag()
        val prop = cwtFile.findElementAt(cwtFile.text.indexOf("my_prop"))!!.parentOfType<CwtProperty>(withSelf = true)!!
        val hintHtml = CwtDocumentationTarget(prop, prop).computeDocumentationHint()!!
        assertTrue(hintHtml.contains("my_prop"))
        val fullHtml = CwtDocumentationManager.compute(prop, prop, hint = false)!!.toString()
        assertTrue(fullHtml.contains("my_prop"))
        assertTrue(fullHtml.contains("Property documentation text"))
    }

    @Test
    fun compute_cwtOption_rendersHtml() {
        val cwtFile = configureCwtWithPropertyOptionAndFlag()
        val option = cwtFile.findElementAt(cwtFile.text.indexOf("cardinality"))!!.parentOfType<CwtOption>(withSelf = true)!!
        val optionHtml = CwtDocumentationManager.compute(option, option, hint = false)!!.toString()
        assertTrue(optionHtml.contains("cardinality"))
    }

    @Test
    fun compute_cwtOptionFlag_rendersHtml() {
        val cwtFile = configureCwtWithPropertyOptionAndFlag()
        val optionFlag = cwtFile.findElementAt(cwtFile.text.indexOf("tag"))!!.parentOfType<CwtString>(withSelf = true)!!
        val optionFlagHtml = CwtDocumentationManager.compute(optionFlag, optionFlag, hint = false)!!.toString()
        assertTrue(optionFlagHtml.contains("tag"))
        assertTrue(optionFlagHtml.contains("option flag"))
    }

    // endregion

    // region CwtInlineDocumentationProvider

    @Test
    fun inlineDocumentationProvider_collectsAndFindsDocComments() {
        val provider = CwtInlineDocumentationProvider()
        val cwtFile = myFixture.configureByText(
            "inline_doc.cwt",
            """
            ### First doc line
            ### Second doc line
            my_prop = scalar

            ### Detached doc comment
            """.trimIndent(),
        )

        val items = provider.inlineDocumentationItems(cwtFile)
        assertEquals(1, items.size)
        val item = items.single()
        assertTrue(item.renderText()!!.contains("First doc line"))
        assertTrue(item.renderText()!!.contains("Second doc line"))
        assertNotNull(item.documentationOwnerRange)
        assertTrue(item.ownerTarget is CwtDocumentationTarget)

        val found = provider.findInlineDocumentation(cwtFile, item.documentationRange)
        assertNotNull(found)
        assertEquals(item.documentationRange, found!!.documentationRange)

        // Mismatched range returns null
        assertNull(provider.findInlineDocumentation(cwtFile, TextRange.create(0, 1)))
        // Null file returns empty list
        assertTrue(provider.inlineDocumentationItems(null).isEmpty())
    }

    // endregion
}
