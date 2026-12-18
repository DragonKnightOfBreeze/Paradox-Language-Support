package icu.windea.pls.lang.resolve.util

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxParameterContextReferenceInfo
import icu.windea.pls.model.definitionName
import icu.windea.pls.model.definitionTypes
import icu.windea.pls.model.inlineScriptExpression
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxParameterSupportFactory
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterSupportFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Resolve Parameter & Argument

    @Test
    fun resolveParameterForDefinition_and_inlineScript() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_triggers/00_inj.txt")
        val injFile = myFixture.configureByText(
            "00_inj.txt",
            """
            REPLACE_OR_CREATE:target_trig = {
                flag_action = ${'$'}P_INJ${'$'}
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val injDef = injFile.block!!.propertyList[0]
        val injParam = PsiTreeUtil.findChildOfType(injDef, ParadoxScriptParameter::class.java)!!
        val resolvedInjParam = ParadoxParameterSupportFactory.resolveParameterForDefinition(injParam, "P_INJ", injDef)!!
        assertEquals("P_INJ", resolvedInjParam.name)
        assertEquals("target_trig", resolvedInjParam.definitionName) // #429 uses definitionInfo.name, not raw expression
        assertEquals(listOf("scripted_trigger"), resolvedInjParam.definitionTypes)
        assertEquals("scripted_trigger@target_trig", resolvedInjParam.contextKey)
        assertEquals(ReadWriteAccess.Read, resolvedInjParam.readWriteAccess)

        markFileInfo(gameType, "common/inline_scripts/sub/p_script.txt")
        val inlineFile = myFixture.configureByText("p_script.txt", "flag_action = ${'$'}P_IS${'$'}") as ParadoxScriptFile
        val inlineParam = PsiTreeUtil.findChildOfType(inlineFile, ParadoxScriptParameter::class.java)!!
        val resolvedInline = ParadoxParameterSupportFactory.resolveParameterForInlineScript(inlineParam, "P_IS", inlineFile)!!
        assertEquals("sub/p_script", resolvedInline.inlineScriptExpression)
        assertEquals("inline_script@sub/p_script", resolvedInline.contextKey)
        assertEquals(ReadWriteAccess.Read, resolvedInline.readWriteAccess)
    }

    @Test
    fun resolveArguments_forDefinitionInlineScriptAndScriptValueReference() {
        markFileInfo(gameType, "common/scripted_triggers/00_trigs.txt")
        myFixture.configureByText("00_trigs.txt", "my_trig = { flag_action = ${'$'}ARG_DEF${'$'} }")
        markFileInfo(gameType, "common/script_values/00_svs.txt")
        myFixture.configureByText("00_svs.txt", "my_sv = { base = ${'$'}SV_ARG${'$'} }")
        markFileInfo(gameType, "common/any_items/00_args.txt")
        val file = myFixture.configureByText(
            "00_args.txt",
            """
            my_any = {
                my_trig = {
                    ARG_DEF = yes
                }
                inline_script = {
                    script = "sub/is_args"
                    ARG_IS = 1
                }
                val_field = "value:my_sv|SV_ARG|10|"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val props = file.block!!.propertyList[0].block!!.propertyList
        val defArgProp = props[0].block!!.propertyList[0]
        val defArgConfig = ParadoxConfigManager.getConfigs(defArgProp).first()
        val resolvedDefArg = ParadoxParameterSupportFactory.resolveArgumentForDefinition(defArgProp.propertyKey, null, defArgConfig)!!
        assertEquals("ARG_DEF", resolvedDefArg.name)
        assertEquals("my_trig", resolvedDefArg.definitionName)
        assertEquals(ReadWriteAccess.Write, resolvedDefArg.readWriteAccess)

        val isScriptProp = props[1].block!!.propertyList[0]
        val isArgProp = props[1].block!!.propertyList[1]
        val isScriptConfig = ParadoxConfigManager.getConfigs(isScriptProp).first()
        val isArgConfig = ParadoxConfigManager.getConfigs(isArgProp).first()
        assertNull(ParadoxParameterSupportFactory.resolveArgumentForInlineScript(isScriptProp.propertyKey, null, isScriptConfig)) // skips "script"
        val resolvedIsArg = ParadoxParameterSupportFactory.resolveArgumentForInlineScript(isArgProp.propertyKey, null, isArgConfig)!!
        assertEquals("ARG_IS", resolvedIsArg.name)
        assertEquals("sub/is_args", resolvedIsArg.inlineScriptExpression)
        assertEquals(ReadWriteAccess.Write, resolvedIsArg.readWriteAccess)

        val svVal = props[2].propertyValue as ParadoxScriptString
        val svConfig = ParadoxConfigManager.getConfigs(props[2]).first() as CwtPropertyConfig
        val argOffset = svVal.value.indexOf("SV_ARG")
        val argRange = TextRange.from(argOffset, "SV_ARG".length)
        val resolvedSvArg = ParadoxParameterSupportFactory.resolveArgumentForScriptValueReference(svVal, argRange, svConfig.valueConfig!!)!!
        assertEquals("SV_ARG", resolvedSvArg.name)
        assertEquals("my_sv", resolvedSvArg.definitionName)
        assertEquals("script_value@my_sv", resolvedSvArg.contextKey)
        assertEquals(ReadWriteAccess.Write, resolvedSvArg.readWriteAccess)
    }

    // endregion

    // region Context Info & Context Reference Info

    @Test
    fun getContextInfo_collectsSortedParametersDefaultsAndConditionStack() {
        markFileInfo(gameType, "common/scripted_triggers/00_ctx_info.txt")
        val file = myFixture.configureByText(
            "00_ctx_info.txt",
            """
            my_trig = {
                a = ${'$'}Z_PARAM|fallback${'$'}
                [[COND_FLAG]
                    b = ${'$'}A_PARAM${'$'}
                ]
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val def = file.block!!.propertyList[0]

        val info = ParadoxParameterSupportFactory.getContextInfo(def)!!
        assertEquals(listOf("A_PARAM", "COND_FLAG", "Z_PARAM"), info.parameters.keys.toList())
        assertEquals("fallback", info.parameters["Z_PARAM"]!!.single().defaultValue)
        assertEquals(1, info.parameters["A_PARAM"]!!.single().conditionalExpressions?.size)
        assertNull(info.parameters["COND_FLAG"]!!.single().conditionalExpressions)
    }

    @Test
    fun getContextReferenceInfo_coversAllThreeFromModesForDefinitionInlineScriptAndScriptValue() {
        markFileInfo(gameType, "common/scripted_triggers/01_ref_trigs.txt")
        myFixture.configureByText("01_ref_trigs.txt", "my_trig = { flag_action = ${'$'}P1${'$'} value_action = ${'$'}P2${'$'} }")
        markFileInfo(gameType, "common/script_values/01_ref_svs.txt")
        myFixture.configureByText("01_ref_svs.txt", "my_sv = { base = ${'$'}SV1${'$'} add = ${'$'}SV2${'$'} }")
        markFileInfo(gameType, "common/any_items/00_ref_ctx.txt")
        val file = myFixture.configureByText(
            "00_ref_ctx.txt",
            """
            my_any = {
                my_trig = {
                    P1 = 1
                    P2 = "two"
                }
                inline_script = {
                    script = "sub/ref_is"
                    IP1 = yes
                }
                val_field = "value:my_sv|SV1|10|SV2|20|"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val props = file.block!!.propertyList[0].block!!.propertyList

        // Definition: ContextReference, Argument, InContextReference + completionOffset filtering
        val trigProp = props[0]
        val trigConfig = ParadoxConfigManager.getConfigs(trigProp).first() as CwtPropertyConfig
        val p1Prop = trigProp.block!!.propertyList[0]
        val p1Config = ParadoxConfigManager.getConfigs(p1Prop).first()

        val defFromRef = ParadoxParameterSupportFactory.getContextReferenceInfoForDefinition(trigProp, ParadoxParameterContextReferenceInfo.From.ContextReference, trigConfig)!!
        assertEquals("scripted_trigger@my_trig", defFromRef.contextKey)
        assertEquals(listOf("P1", "P2"), defFromRef.arguments.map { it.argumentName })

        val defFromArg = ParadoxParameterSupportFactory.getContextReferenceInfoForDefinition(
            p1Prop.propertyKey,
            ParadoxParameterContextReferenceInfo.From.Argument,
            p1Config,
            p1Prop.textRange.startOffset,
        )!!
        assertEquals(listOf("P2"), defFromArg.arguments.map { it.argumentName })

        val defFromIn = ParadoxParameterSupportFactory.getContextReferenceInfoForDefinition(p1Prop, ParadoxParameterContextReferenceInfo.From.InContextReference)!!
        assertEquals("my_trig", defFromIn.contextName)

        // Inline Script: ContextReference, Argument, InContextReference
        val isProp = props[1]
        val isConfig = ParadoxConfigManager.getConfigs(isProp).first() as CwtPropertyConfig
        val ip1Prop = isProp.block!!.propertyList[1]
        val ip1Config = ParadoxConfigManager.getConfigs(ip1Prop).first()

        val isFromRef = ParadoxParameterSupportFactory.getContextReferenceInfoForInlineScript(isProp, ParadoxParameterContextReferenceInfo.From.ContextReference, isConfig)!!
        assertEquals("inline_script@sub/ref_is", isFromRef.contextKey)
        assertEquals(listOf("IP1"), isFromRef.arguments.map { it.argumentName })

        val isFromArg = ParadoxParameterSupportFactory.getContextReferenceInfoForInlineScript(ip1Prop.propertyKey, ParadoxParameterContextReferenceInfo.From.Argument, ip1Config)!!
        assertEquals("sub/ref_is", isFromArg.inlineScriptExpression)

        val isFromIn = ParadoxParameterSupportFactory.getContextReferenceInfoForInlineScript(ip1Prop, ParadoxParameterContextReferenceInfo.From.InContextReference)!!
        assertEquals("sub/ref_is", isFromIn.contextName)

        // Script Value Reference: ContextReference, Argument, InContextReference (pipe offset boundary)
        val svProp = props[2]
        val svVal = svProp.propertyValue as ParadoxScriptString
        val svValConfig = (ParadoxConfigManager.getConfigs(svProp).first() as CwtPropertyConfig).valueConfig!!

        val svFromRef = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(svVal, ParadoxParameterContextReferenceInfo.From.ContextReference, svValConfig)!!
        assertEquals("script_value@my_sv", svFromRef.contextKey)
        assertEquals(listOf("SV1", "SV2"), svFromRef.arguments.map { it.argumentName })

        val sv1Start = svVal.textOffset + svVal.text.indexOf("SV1")
        val svFromArg = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(svVal, ParadoxParameterContextReferenceInfo.From.Argument, svValConfig, sv1Start)!!
        assertEquals(listOf("SV2"), svFromArg.arguments.map { it.argumentName })

        val pipeOffset = svVal.textOffset + svVal.text.indexOf('|')
        assertNull(ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(svVal, ParadoxParameterContextReferenceInfo.From.InContextReference, pipeOffset - 1))
        val afterPipe = pipeOffset + 2
        val svFromIn = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(svVal, ParadoxParameterContextReferenceInfo.From.InContextReference, afterPipe)!!
        assertEquals("my_sv", svFromIn.contextName)
    }

    @Test
    fun getContextReferenceInfo_forScriptValueReference_checksQuotedAndUnquotedPipeOffsetBoundary() {
        markFileInfo(gameType, "common/script_values/02_pipe_svs.txt")
        myFixture.configureByText("02_pipe_svs.txt", "my_sv = { base = ${'$'}SV1${'$'} add = ${'$'}SV2${'$'} }")
        markFileInfo(gameType, "common/any_items/02_pipe_ctx.txt")
        val file = myFixture.configureByText(
            "02_pipe_ctx.txt",
            """
            my_any = {
                val_field = "value:my_sv|SV1|10|SV2|20|"
                val_field = value:my_sv|SV1|10|SV2|20|
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val props = file.block!!.propertyList[0].block!!.propertyList
        val quotedSv = props[0].propertyValue as ParadoxScriptString
        val quotedPipeOffset = quotedSv.textOffset + quotedSv.text.indexOf('|')
        assertNull(ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(quotedSv, ParadoxParameterContextReferenceInfo.From.InContextReference, quotedPipeOffset))
        val quotedAfterPipe = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(quotedSv, ParadoxParameterContextReferenceInfo.From.InContextReference, quotedPipeOffset + 1)!!
        assertEquals("my_sv", quotedAfterPipe.contextName)

        val unquotedSv = props[1].propertyValue as ParadoxScriptString
        val unquotedPipeOffset = unquotedSv.textOffset + unquotedSv.text.indexOf('|')
        assertNull(ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(unquotedSv, ParadoxParameterContextReferenceInfo.From.InContextReference, unquotedPipeOffset))
        val unquotedAfterPipe = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(unquotedSv, ParadoxParameterContextReferenceInfo.From.InContextReference, unquotedPipeOffset + 1)!!
        assertEquals("my_sv", unquotedAfterPipe.contextName)
    }

    @Test
    fun getContextReferenceInfo_forScriptValueReference_withPriorParameterInterpolation_computesExactRanges() {
        markFileInfo(gameType, "common/script_values/03_interp_svs.txt")
        myFixture.configureByText("03_interp_svs.txt", "my_sv = { base = ${'$'}SV1${'$'} add = ${'$'}SV2${'$'} }")
        markFileInfo(gameType, "common/any_items/03_interp_ctx.txt")
        val file = myFixture.configureByText(
            "03_interp_ctx.txt",
            """
            my_any = {
                val_field = "value:my_sv|SV1|${'$'}X${'$'}|SV2|20|"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val svVal = file.block!!.propertyList[0].block!!.propertyList[0].propertyValue as ParadoxScriptString
        val sv2Offset = svVal.textOffset + svVal.text.indexOf("SV2")
        val leafAfterInterp = file.findElementAt(sv2Offset)!!
        assertNotSame(svVal, leafAfterInterp)

        val info = ParadoxParameterSupportFactory.getContextReferenceInfoForScriptValueReference(
            leafAfterInterp,
            ParadoxParameterContextReferenceInfo.From.InContextReference,
            sv2Offset,
        )!!
        assertEquals("my_sv", info.contextName)
        val svStart = svVal.textOffset + 1
        assertEquals(TextRange.from(svStart + "value:".length, "my_sv".length), info.contextNameRange)
        assertEquals(listOf("SV1", "SV2"), info.arguments.map { it.argumentName })
        assertEquals(
            listOf(
                TextRange.from(svStart + "value:my_sv|".length, "SV1".length),
                TextRange.from(svStart + "value:my_sv|SV1|\$X\$|".length, "SV2".length),
            ),
            info.arguments.map { it.argumentNameRange },
        )
    }

    @Test
    fun getContextReferenceInfo_fromArgumentSupportsBareScriptStringDuringCompletion() {
        markFileInfo(gameType, "common/scripted_triggers/02_bare_arg_trigs.txt")
        myFixture.configureByText("02_bare_arg_trigs.txt", "my_trig = { flag_action = ${'$'}P1${'$'} }")
        markFileInfo(gameType, "common/any_items/02_bare_arg_ctx.txt")
        val file = myFixture.configureByText(
            "02_bare_arg_ctx.txt",
            """
            my_any = {
                my_trig = {
                    P1 = 1
                    windea
                }
                inline_script = {
                    script = "sub/ref_is"
                    IP1 = yes
                    windea
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val props = file.block!!.propertyList[0].block!!.propertyList
        val trigProp = props[0]
        val p1Prop = trigProp.block!!.propertyList[0]
        val p1Config = ParadoxConfigManager.getConfigs(p1Prop).first()
        val bareDefArg = trigProp.block!!.valueList.single() as ParadoxScriptString
        val defFromBareArg = ParadoxParameterSupportFactory.getContextReferenceInfoForDefinition(
            bareDefArg,
            ParadoxParameterContextReferenceInfo.From.Argument,
            p1Config,
            bareDefArg.textRange.startOffset,
        )!!
        assertEquals("scripted_trigger@my_trig", defFromBareArg.contextKey)
        assertEquals(listOf("P1"), defFromBareArg.arguments.map { it.argumentName })

        val isProp = props[1]
        val ip1Prop = isProp.block!!.propertyList[1]
        val ip1Config = ParadoxConfigManager.getConfigs(ip1Prop).first()
        val bareIsArg = isProp.block!!.valueList.single() as ParadoxScriptString
        val isFromBareArg = ParadoxParameterSupportFactory.getContextReferenceInfoForInlineScript(
            bareIsArg,
            ParadoxParameterContextReferenceInfo.From.Argument,
            ip1Config,
            bareIsArg.textRange.startOffset,
        )!!
        assertEquals("sub/ref_is", isFromBareArg.inlineScriptExpression)
        assertEquals(listOf("IP1"), isFromBareArg.arguments.map { it.argumentName })
    }

    // endregion
}
