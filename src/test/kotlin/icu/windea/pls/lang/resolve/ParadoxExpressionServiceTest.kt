package icu.windea.pls.lang.resolve

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configGroup.mockConfigs
import icu.windea.pls.core.emptyPointer
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.lang.psi.light.CwtMemberConfigLightElement
import icu.windea.pls.lang.references.ParadoxComplexEnumValuePsiReference
import icu.windea.pls.lang.references.csv.ParadoxCsvExpressionPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationExpressionPsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptExpressionPsiReference
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.ParadoxExpressionRole
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxExpressionService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExpressionServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Text, Range & Parameter Offsets

    @Test
    fun getExpressionText_handlesScriptStringBlockInlineMathAndCsv() {
        val scriptFile = myFixture.configureByText(
            "expr_text.txt",
            """
            s = "hello_world"
            b = { a = 1 }
            m = @[ 1 + 2 ]
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = scriptFile.block!!.propertyList
        val strVal = props[0].propertyValue as ParadoxScriptString
        val blockVal = props[1].propertyValue as ParadoxScriptBlock
        val mathVal = props[2].propertyValue as ParadoxScriptInlineMath

        assertEquals("hello_world", ParadoxExpressionService.getExpressionText(strVal))
        assertEquals("hello", ParadoxExpressionService.getExpressionText(strVal, TextRange.create(1, 6)))
        assertEquals("", ParadoxExpressionService.getExpressionText(blockVal))
        assertEquals("", ParadoxExpressionService.getExpressionText(mathVal))

        val csvFile = myFixture.configureByText(
            "expr_text.csv",
            "id;count\n\"row_1\";42\n",
        ) as ParadoxCsvFile
        val col = csvFile.rows.first().columnList[0]
        assertEquals("row_1", ParadoxExpressionService.getExpressionText(col))
        assertEquals("row", ParadoxExpressionService.getExpressionText(col, TextRange.create(1, 4)))
    }

    @Test
    fun getExpressionRangeInExpression_handlesQuoteOffsets() {
        val file = myFixture.configureByText(
            "expr_range.txt",
            """
            q = "abc"
            u = abc
            b = { x = 1 }
            m = @[ 1 + 1 ]
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        val quoted = props[0].propertyValue as ParadoxScriptString
        val unquoted = props[1].propertyValue as ParadoxScriptString
        val block = props[2].propertyValue as ParadoxScriptBlock
        val math = props[3].propertyValue as ParadoxScriptInlineMath

        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(block))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(math))

        // Unquoted
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(0, 3)))

        // Quoted "abc" (text length 5, value length 3)
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted))
        assertEquals(TextRange.create(1, 4), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 5)))
        assertEquals(TextRange.create(0, 4), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 5)))
        assertEquals(TextRange.create(1, 5), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 4)))
    }

    @Test
    fun getExpressionRangeInElement_andOffset_handleQuotedUnquotedBlockAndCsv() {
        val file = myFixture.configureByText(
            "elem_range.txt",
            """
            q = "abc"
            u = abc
            b = { x = 1 }
            m = @[ 1 + 1 ]
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        val quoted = props[0].propertyValue as ParadoxScriptString
        val unquoted = props[1].propertyValue as ParadoxScriptString
        val block = props[2].propertyValue as ParadoxScriptBlock
        val math = props[3].propertyValue as ParadoxScriptInlineMath

        assertEquals(TextRange.create(1, 4), ParadoxExpressionService.getExpressionRangeInElement(quoted))
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(quoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInElement(unquoted))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(unquoted))
        assertEquals(TextRange.create(0, 1), ParadoxExpressionService.getExpressionRangeInElement(block))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInElement(math))

        val csvFile = myFixture.configureByText("elem_range.csv", "id\n\"v1\"\nv2\n") as ParadoxCsvFile
        val rows = csvFile.rows
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInElement(rows[0].columnList[0]))
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(rows[0].columnList[0]))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInElement(rows[1].columnList[0]))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(rows[1].columnList[0]))
    }

    @Test
    fun getParameterRangesInExpression_collectsScriptAndLocalisationParameters() {
        val scriptFile = myFixture.configureByText(
            "param_ranges.txt",
            """
            k = "pre_${'$'}P1${'$'}_mid_[[C]x]_end"
            plain = "no_params"
            """.trimIndent(),
        ) as ParadoxScriptFile
        val strWithParams = scriptFile.block!!.propertyList[0].propertyValue as ParadoxScriptString
        val strPlain = scriptFile.block!!.propertyList[1].propertyValue as ParadoxScriptString

        val ranges = ParadoxExpressionService.getParameterRangesInExpression(strWithParams)
        assertEquals(2, ranges.size)
        assertEquals("\$P1$", ranges[0].substring(scriptFile.text))
        assertEquals("[[C]x]", ranges[1].substring(scriptFile.text))
        assertEquals(emptyList<TextRange>(), ParadoxExpressionService.getParameterRangesInExpression(strPlain))

        val locFile = myFixture.configureByText(
            "param_ranges_l_english.yml",
            "l_english:\n k1: \"[Owner.${'$'}LOC_P${'$'}] text\"\n",
        ) as ParadoxLocalisationFile
        val locCmdText = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        val locRanges = ParadoxExpressionService.getParameterRangesInExpression(locCmdText)
        assertEquals(1, locRanges.size)
        assertEquals("\$LOC_P$", locRanges[0].substring(locFile.text))
    }

    // endregion

    // region Config Element & Script/Localisation/CSV Resolution

    @Test
    fun getResolvedConfigElement_handlesConstantSyntheticAndNonConstantConfigs() {
        val file = myFixture.configureByText("cfg_elem.txt", "k = v") as ParadoxScriptFile
        val valueElement = file.block!!.propertyList[0].propertyValue as ParadoxScriptString
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        val anyItemConfig = configGroup.declarations["any_item"]!!.config
        val intPropConfig = anyItemConfig.configs!!.filterIsInstance<CwtPropertyConfig>().first { it.key == "int_prop" }
        assertNotNull(ParadoxExpressionService.getResolvedConfigElement(valueElement, intPropConfig, configGroup))
        assertNull(ParadoxExpressionService.getResolvedConfigElement(valueElement, intPropConfig.valueConfig!!, configGroup))

        // Synthetic config with empty pointer -> CwtMemberConfigLightElement
        assertNull(ParadoxExpressionService.getResolvedConfigElement(valueElement, configGroup.mockConfigs.anyProperty, configGroup))
        val detachedConst = CwtValueConfig.create(
            emptyPointer(),
            configGroup,
            CwtDataExpression.resolve("detached_kw", CwtDataExpressionRole.Value),
        )
        val light = ParadoxExpressionService.getResolvedConfigElement(valueElement, detachedConst, configGroup)
        assertTrue(light is CwtMemberConfigLightElement)
    }

    @Test
    fun resolveScriptExpression_handlesEmptyParameterizedEnumAndKeyConstantFallback() {
        markFileInfo(gameType, "common/test_items/00_expr.txt")
        val file = myFixture.configureByText(
            "00_expr.txt",
            """
            alpha_item = {
                enum_ref = alpha
                param_ref = ${'$'}P${'$'}
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val itemProps = file.block!!.propertyList[0].block!!.propertyList
        val enumProp = itemProps[0]
        val enumVal = enumProp.propertyValue as ParadoxScriptString
        val paramVal = itemProps[1].propertyValue as ParadoxScriptString

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val itemDecl = configGroup.declarations["test_item"]!!.config
        val enumPropConfig = itemDecl.configs!!.filterIsInstance<CwtPropertyConfig>().first { it.key == "enum_ref" }

        // Empty / parameterized short-circuit
        assertNull(ParadoxExpressionService.resolveScriptExpression(enumVal, "", TextRange.EMPTY_RANGE, enumPropConfig.valueConfig!!, ParadoxExpressionRole.Value))
        assertNull(ParadoxExpressionService.resolveScriptExpression(paramVal, "\$P$", TextRange.create(0, 3), enumPropConfig.valueConfig!!, ParadoxExpressionRole.Value))
        assertEquals(emptyList<Any>(), ParadoxExpressionService.resolveAllScriptExpression(paramVal, "\$P$", TextRange.create(0, 3), enumPropConfig.valueConfig!!, ParadoxExpressionRole.Value))

        // Static enum resolve & key constant fallback
        val resolvedEnum = ParadoxExpressionService.resolveScriptExpression(enumVal, "alpha", TextRange.create(0, 5), enumPropConfig.valueConfig!!, ParadoxExpressionRole.Value)
        assertNotNull(resolvedEnum)
        val resolvedAllEnum = ParadoxExpressionService.resolveAllScriptExpression(enumVal, "alpha", TextRange.create(0, 5), enumPropConfig.valueConfig!!, ParadoxExpressionRole.Value)
        assertEquals(1, resolvedAllEnum.size)

        val resolvedKey = ParadoxExpressionService.resolveScriptExpression(enumProp.propertyKey, "enum_ref", TextRange.create(0, 8), enumPropConfig, ParadoxExpressionRole.Key)
        assertSame(enumPropConfig.pointer.element, resolvedKey)
        val resolvedAllKey = ParadoxExpressionService.resolveAllScriptExpression(enumProp.propertyKey, "enum_ref", TextRange.create(0, 8), enumPropConfig, ParadoxExpressionRole.Key)
        assertEquals(listOf(enumPropConfig.pointer.element), resolvedAllKey)
    }

    @Test
    fun resolveScriptExpressionReferences_createsComplexEnumAndScriptExpressionReferences() {
        markFileInfo(gameType, "common/ce_items/00_ce.txt")
        val ceFile = myFixture.configureByText("00_ce.txt", "ce_one = { value = 1 }") as ParadoxScriptFile
        markFileInfo(gameType, "common/test_items/01_refs.txt")
        val itemFile = myFixture.configureByText("01_refs.txt", "item_x = { enum_ref = alpha }") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val ceKey = ceFile.block!!.propertyList[0].propertyKey
        val ceRefs = ParadoxExpressionService.resolveScriptExpressionReferences(ceKey)
        assertTrue(ceRefs.any { it is ParadoxComplexEnumValuePsiReference })

        val enumVal = itemFile.block!!.propertyList[0].block!!.propertyList[0].propertyValue as ParadoxScriptString
        val exprRefs = ParadoxExpressionService.resolveScriptExpressionReferences(enumVal)
        assertTrue(exprRefs.any { it is ParadoxScriptExpressionPsiReference })
    }

    @Test
    fun resolveLocalisationAndCsvExpressions_dispatchToSupportsAndCreateReferences() {
        markFileInfo(gameType, "common/test_items/00_target.txt")
        val defFile = myFixture.configureByText("00_target.txt", "item_a = {}") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_l_english.yml",
            "l_english:\n target_loc: \"Target\"\n holder_loc: \"[Owner.GetName]\"\n",
        ) as ParadoxLocalisationFile
        markFileInfo(gameType, "common/csv_items/00_items.csv")
        val csvFile = myFixture.configureByText(
            "00_items.csv",
            "id;count;enum_col;ref_item\nr1;1;csv_val;item_a\n",
        ) as ParadoxCsvFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val cmdText = PsiTreeUtil.findChildOfType(locFile.properties[1], ParadoxLocalisationCommandText::class.java)!!
        val cmdRange = ParadoxExpressionService.getExpressionRangeInExpression(cmdText)
        assertNull(ParadoxExpressionService.resolveLocalisationExpression(cmdText, cmdText.text, cmdRange))
        assertEquals(emptyList<Any>(), ParadoxExpressionService.resolveAllLocalisationExpression(cmdText, cmdText.text, cmdRange))
        val directRefs = ParadoxExpressionService.getLocalisationExpressionReferences(cmdText, cmdText.text, cmdRange)
        assertTrue(directRefs.isNotEmpty())
        val unrolledRefs = ParadoxExpressionService.resolveLocalisationExpressionReferences(cmdText)
        assertEquals(directRefs.size, unrolledRefs.size)
        assertTrue(unrolledRefs.none { it is ParadoxLocalisationExpressionPsiReference })
        assertNull(ParadoxExpressionService.resolveLocalisationExpression(cmdText, "", TextRange.EMPTY_RANGE))

        val dataRow = csvFile.rows[0]
        val enumCol = dataRow.columnList[2]
        val refCol = dataRow.columnList[3]
        assertTrue(ParadoxExpressionService.resolveCsvExpressionReferences(enumCol).any { it is ParadoxComplexEnumValuePsiReference })
        val refColRefs = ParadoxExpressionService.resolveCsvExpressionReferences(refCol)
        assertTrue(refColRefs.any { it is ParadoxCsvExpressionPsiReference })

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val rowConfig = configGroup.rows["test_csv_row"]!!
        val refColConfig = rowConfig.columns.first { it.key == "ref_item" }.valueConfig!!
        assertEquals(CwtDataTypes.Definition, refColConfig.configExpression.type)
        assertSame(defFile.block!!.propertyList[0], ParadoxExpressionService.resolveCsvExpression(refCol, "item_a", TextRange.create(0, 6), refColConfig))
        assertEquals(listOf(defFile.block!!.propertyList[0]), ParadoxExpressionService.resolveAllCsvExpression(refCol, "item_a", TextRange.create(0, 6), refColConfig))
        assertNull(ParadoxExpressionService.resolveCsvExpression(refCol, "", TextRange.EMPTY_RANGE, refColConfig))
    }

    // endregion
}
