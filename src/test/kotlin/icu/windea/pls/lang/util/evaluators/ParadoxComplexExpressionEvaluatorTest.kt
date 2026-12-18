package icu.windea.pls.lang.util.evaluators

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.resolve.complexExpression.ParadoxArrayDefineReferenceExpression
import icu.windea.pls.lang.resolve.complexExpression.ParadoxDefineReferenceExpression
import icu.windea.pls.lang.resolve.complexExpression.ParadoxScopeFieldExpression
import icu.windea.pls.lang.resolve.complexExpression.ParadoxValueFieldExpression
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxComplexExpressionEvaluator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexExpressionEvaluatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun findExpression_handlesDirectLinkedAndNonEvaluatableExpressions() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val evaluator = ParadoxComplexExpressionEvaluator()

        val defineExpr = ParadoxDefineReferenceExpression.resolve("define:NGameplay|BASE_COST", null, configGroup)!!
        assertSame(defineExpr, evaluator.findExpression(defineExpr))

        val arrayDefineExpr = ParadoxArrayDefineReferenceExpression.resolve("array_define:NGameplay|ARR|0", null, configGroup)!!
        assertSame(arrayDefineExpr, evaluator.findExpression(arrayDefineExpr))

        val linkedDefineExpr = ParadoxValueFieldExpression.resolve("owner.define:NGameplay|BASE_COST", null, configGroup)!!
        val found = evaluator.findExpression(linkedDefineExpr)
        assertTrue(found is ParadoxDefineReferenceExpression)

        val nonEvalExpr = ParadoxScopeFieldExpression.resolve("owner", null, configGroup)
        assertNotNull("Expected a non-evaluatable scope field expression", nonEvalExpr)
        assertNull(evaluator.findExpression(nonEvalExpr!!))
    }

    @Test
    fun evaluate_defineArrayDefineAndLinkedDefine_returnsResolvedScriptValues() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NCustom = {
                BASE_COST = 42
                TIERS = { 10 20 30 }
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            eval_item = {
                eval_value = "define:NCustom|BASE_COST"
                eval_value = "array_define:NCustom|TIERS|1"
                eval_value = "owner.define:NCustom|BASE_COST"
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val evaluator = ParadoxComplexExpressionEvaluator()
        val defExprElement = scriptFile.findElementAt(scriptFile.text.indexOf("define:NCustom|BASE_COST"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val arrExprElement = scriptFile.findElementAt(scriptFile.text.indexOf("array_define:NCustom|TIERS|1"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val linkedExprElement = scriptFile.findElementAt(scriptFile.text.indexOf("owner.define:NCustom|BASE_COST"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        assertEquals("42", evaluator.evaluate(defExprElement)?.value)
        assertEquals("20", evaluator.evaluate(arrExprElement)?.value)
        assertEquals("42", evaluator.evaluate(linkedExprElement)?.value)
    }

    @Test
    fun evaluate_withoutSemanticConfigs_returnsNull() {
        val plainFile = myFixture.configureByText("plain.txt", "a = \"define:NCustom|BASE_COST\"")
        val str = plainFile.findElementAt(plainFile.text.indexOf("define:NCustom|BASE_COST"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        assertNull(ParadoxComplexExpressionEvaluator().evaluate(str))
    }
}
