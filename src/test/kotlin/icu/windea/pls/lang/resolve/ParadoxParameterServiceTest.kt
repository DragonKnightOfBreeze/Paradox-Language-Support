package icu.windea.pls.lang.resolve

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.core.util.DefaultStrings
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxParameterContextReferenceInfo
import icu.windea.pls.script.psi.ParadoxScriptConditionParameter
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxParameterService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Context Checks & GetContextInfo Regression

    @Test
    fun isContext_and_getContextInfo_distinguishValidContextsFromNonContexts() {
        markFileInfo(gameType, "common/scripted_triggers/00_trig.txt")
        val trigFile = myFixture.configureByText(
            "00_trig.txt",
            """
            valid_trig = {
                flag_action = ${'$'}P1${'$'}
                [[COND]
                    value_action = ${'$'}P2${'$'}
                ]
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(gameType, "common/inline_scripts/sub/valid_is.txt")
        val inlineFile = myFixture.configureByText("valid_is.txt", "int_prop = ${'$'}IP${'$'}") as ParadoxScriptFile
        markFileInfo(gameType, "common/test_items/00_non_ctx.txt")
        val nonCtxFile = myFixture.configureByText("00_non_ctx.txt", "plain_item = { is_special = yes }") as ParadoxScriptFile

        val trigDef = trigFile.block!!.propertyList[0]
        val nonCtxDef = nonCtxFile.block!!.propertyList[0]

        assertTrue(ParadoxParameterService.isContext(trigDef))
        assertTrue(ParadoxParameterService.isContext(inlineFile))
        assertFalse(ParadoxParameterService.isContext(nonCtxDef))

        // Regression for inverted isContext() check in ParadoxParameterSupports.getContextInfo
        assertNull(ParadoxParameterService.getContextInfo(nonCtxDef))
        val trigInfo = ParadoxParameterService.getContextInfo(trigDef)!!
        assertEquals(setOf("P1", "P2", "COND"), trigInfo.parameters.keys)
        val inlineInfo = ParadoxParameterService.getContextInfo(inlineFile)!!
        assertEquals(setOf("IP"), inlineInfo.parameters.keys)
    }

    // endregion

    // region Resolve, Process & Context Keys

    @Test
    fun resolveParameter_conditionParameter_argument_and_processContext() {
        markFileInfo(gameType, "common/scripted_triggers/00_param_trig.txt")
        val trigFile = myFixture.configureByText(
            "00_param_trig.txt",
            """
            param_trigger = {
                flag_action = ${'$'}P1${'$'}
                [[COND_P]
                    value_action = 1
                ]
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(gameType, "common/any_items/00_call.txt")
        val callFile = myFixture.configureByText(
            "00_call.txt",
            """
            caller = {
                param_trigger = {
                    P1 = yes
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val trigDef = trigFile.block!!.propertyList[0]
        val param = PsiTreeUtil.findChildOfType(trigDef, ParadoxScriptParameter::class.java)!!
        val condParam = PsiTreeUtil.findChildOfType(trigDef, ParadoxScriptConditionParameter::class.java)!!

        assertSame(trigDef, ParadoxParameterService.findContext(param))
        assertEquals("scripted_trigger@param_trigger", ParadoxParameterService.getContextKeyFromContext(trigDef))

        val lightParam = ParadoxParameterService.resolveParameter(param)!!
        assertEquals("P1", lightParam.name)
        assertEquals(ReadWriteAccess.Read, lightParam.readWriteAccess)

        val lightCond = ParadoxParameterService.resolveConditionParameter(condParam)!!
        assertEquals("COND_P", lightCond.name)

        val contexts = mutableListOf<Any>()
        ParadoxParameterService.processContext(lightParam, onlyMostRelevant = true) {
            contexts += it
            true
        }
        assertEquals(listOf(trigDef), contexts)

        val trigCallProp = callFile.block!!.propertyList[0].block!!.propertyList[0]
        val argProp = trigCallProp.block!!.propertyList[0]
        val argConfig = ParadoxConfigManager.getConfigs(argProp).first()
        val resolvedArg = ParadoxParameterService.resolveArgument(argProp.propertyKey, null, argConfig)!!
        assertEquals("P1", resolvedArg.name)
        assertEquals(ReadWriteAccess.Write, resolvedArg.readWriteAccess)

        val refInfo = ParadoxParameterService.getContextReferenceInfo(
            trigCallProp,
            ParadoxParameterContextReferenceInfo.From.ContextReference,
            ParadoxConfigManager.getConfigs(trigCallProp).first(),
        )!!
        val processedRefs = mutableListOf<Any>()
        ParadoxParameterService.processContextReference(trigCallProp, refInfo, onlyMostRelevant = true) {
            processedRefs += it
            true
        }
        assertEquals(listOf(trigDef), processedRefs)
    }

    // endregion

    // region Config & Usage Inference

    @Test
    fun getInferredContextConfigsFromConfig_andUsages_and_getInferredType() {
        markFileInfo(gameType, "common/scripted_triggers/00_inf.txt")
        val trigFile = myFixture.configureByText(
            "00_inf.txt",
            """
            param_trigger = {
                value_action = ${'$'}FIXED_PARAM${'$'}
                flag_action = ${'$'}USAGE_PARAM${'$'}
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val params = PsiTreeUtil.collectElementsOfType(trigFile, ParadoxScriptParameter::class.java).toList()
        val fixedLight = ParadoxParameterService.resolveParameter(params[0])!!
        val usageLight = ParadoxParameterService.resolveParameter(params[1])!!

        // Extended parameter config (`FIXED_PARAM = int`)
        val fromConfig = ParadoxParameterService.getInferredContextConfigsFromConfig(fixedLight)
        assertEquals("int", ParadoxParameterService.getInferredType(fromConfig))
        assertEquals(1, ParadoxParameterService.getInferredConfigsForLiteral(fromConfig).size)

        // Usage inference (`flag_action = $USAGE_PARAM$` -> `bool`)
        val fromUsages = ParadoxParameterService.getInferredContextConfigsFromUsages(usageLight)
        assertEquals("bool", ParadoxParameterService.getInferredType(fromUsages))
        assertNull(ParadoxParameterService.getInferredType(emptyList()))

        // Complex block context -> DefaultStrings.complex
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val blockConfig = configGroup.declarations["any_item"]!!.config.configs!!.take(1)
        assertEquals(DefaultStrings.complex, ParadoxParameterService.getInferredType(listOf(configGroup.declarations["any_item"]!!.config)))
        assertEquals(emptyList<Any>(), ParadoxParameterService.getInferredConfigsForLiteral(blockConfig))
    }

    // endregion
}
