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
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptName
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.ParadoxExpressionRole
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptBoolean
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptInlineConditionalBlock
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.script.psi.ParadoxScriptInt
import icu.windea.pls.script.psi.ParadoxScriptParameter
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

    // region Common Methods

    @Test
    fun getExpressionText_handlesScriptStringBlockInlineMathAndCsv() {
        val scriptFile = myFixture.configureByText(
            "expr_text.txt",
            """
            "k_q" = "hello_world"
            k_u = unquoted_val
            e = ""
            n = 42
            flag = yes
            b = { a = 1 }
            m = @[ 1 + 2 ]
            uq = "unclosed
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = scriptFile.block!!.propertyList
        val keyQuoted = props[0].propertyKey
        val strQuoted = props[0].propertyValue as ParadoxScriptString
        val keyUnquoted = props[1].propertyKey
        val strUnquoted = props[1].propertyValue as ParadoxScriptString
        val strEmpty = props[2].propertyValue as ParadoxScriptString
        val intVal = props[3].propertyValue as ParadoxScriptInt
        val boolVal = props[4].propertyValue as ParadoxScriptBoolean
        val blockVal = props[5].propertyValue as ParadoxScriptBlock
        val mathVal = props[6].propertyValue as ParadoxScriptInlineMath
        val strLeftQuoted = props[7].propertyValue as ParadoxScriptString

        assertEquals("k_q", ParadoxExpressionService.getExpressionText(keyQuoted))
        assertEquals("k_q", ParadoxExpressionService.getExpressionText(keyQuoted, TextRange.create(1, 4)))
        assertEquals("hello_world", ParadoxExpressionService.getExpressionText(strQuoted))
        assertEquals("hello", ParadoxExpressionService.getExpressionText(strQuoted, TextRange.create(1, 6)))
        assertEquals("\"hello_world\"", ParadoxExpressionService.getExpressionText(strQuoted, TextRange.create(0, 13)))
        assertEquals("k_u", ParadoxExpressionService.getExpressionText(keyUnquoted))
        assertEquals("unquoted_val", ParadoxExpressionService.getExpressionText(strUnquoted))
        assertEquals("unq", ParadoxExpressionService.getExpressionText(strUnquoted, TextRange.create(0, 3)))
        assertEquals("", ParadoxExpressionService.getExpressionText(strEmpty))
        assertEquals("", ParadoxExpressionService.getExpressionText(strEmpty, TextRange.create(1, 1)))
        assertEquals("unclosed", ParadoxExpressionService.getExpressionText(strLeftQuoted))
        assertEquals("unclosed", ParadoxExpressionService.getExpressionText(strLeftQuoted, TextRange.create(1, 9)))

        // Non-string fallback elements
        assertEquals("42", ParadoxExpressionService.getExpressionText(intVal))
        assertEquals("4", ParadoxExpressionService.getExpressionText(intVal, TextRange.create(0, 1)))
        assertEquals("yes", ParadoxExpressionService.getExpressionText(boolVal))
        assertEquals("", ParadoxExpressionService.getExpressionText(blockVal))
        assertEquals("", ParadoxExpressionService.getExpressionText(blockVal, TextRange.create(0, 1)))
        assertEquals("", ParadoxExpressionService.getExpressionText(mathVal))
        assertEquals("", ParadoxExpressionService.getExpressionText(mathVal, TextRange.create(0, 2)))

        // Localisation command text & concept name (fallback branch)
        val locFile = myFixture.configureByText(
            "expr_text_l_english.yml",
            "l_english:\n k1: \"[Owner.GetName] ['concept_id']\"\n",
        ) as ParadoxLocalisationFile
        val cmdText = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        val conceptName = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationConceptName::class.java)!!
        assertEquals("Owner.GetName", ParadoxExpressionService.getExpressionText(cmdText))
        assertEquals("Owner", ParadoxExpressionService.getExpressionText(cmdText, TextRange.create(0, 5)))
        assertEquals("concept_id", ParadoxExpressionService.getExpressionText(conceptName))
        assertEquals("concept", ParadoxExpressionService.getExpressionText(conceptName, TextRange.create(0, 7)))

        // CSV columns (quoted, unquoted, right-quoted, empty middle column)
        val csvFile = myFixture.configureByText(
            "expr_text.csv",
            "id;rq;empty;count\n\"row_1\";right\";;42\n",
        ) as ParadoxCsvFile
        val cols = csvFile.rows.first().columnList
        assertEquals("row_1", ParadoxExpressionService.getExpressionText(cols[0]))
        assertEquals("row", ParadoxExpressionService.getExpressionText(cols[0], TextRange.create(1, 4)))
        assertEquals("right", ParadoxExpressionService.getExpressionText(cols[1]))
        assertEquals("ight", ParadoxExpressionService.getExpressionText(cols[1], TextRange.create(1, 5)))
        assertEquals("", ParadoxExpressionService.getExpressionText(cols[2]))
        assertEquals("42", ParadoxExpressionService.getExpressionText(cols[3]))
    }

    @Test
    fun getExpressionOffset_handlesQuotedUnquotedAndFallbackElements() {
        val file = myFixture.configureByText(
            "elem_offset.txt",
            """
            "kq" = "abc"
            ku = abc
            empty_q = ""
            n = 10
            b = { x = 1 }
            m = @[ 1 + 1 ]
            rq = abc"
            lq = "abc
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(props[0].propertyKey))
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(props[0].propertyValue as ParadoxScriptString))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[1].propertyKey))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[1].propertyValue as ParadoxScriptString))
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(props[2].propertyValue as ParadoxScriptString))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[3].propertyValue as ParadoxScriptInt))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[4].propertyValue as ParadoxScriptBlock))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[5].propertyValue as ParadoxScriptInlineMath))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(props[6].propertyValue as ParadoxScriptString))
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(props[7].propertyValue as ParadoxScriptString))

        val singleQuoteFile = myFixture.configureByText("elem_offset_sq.txt", "sq = \"") as ParadoxScriptFile
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(singleQuoteFile.block!!.propertyList[0].propertyValue as ParadoxScriptString))

        val csvFile = myFixture.configureByText("elem_offset.csv", "a;b;c;d;e\n\"v1\";v2;v3\";;end\n") as ParadoxCsvFile
        val cols = csvFile.rows[0].columnList
        assertEquals(1, ParadoxExpressionService.getExpressionOffset(cols[0]))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(cols[1]))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(cols[2]))
        assertEquals(0, ParadoxExpressionService.getExpressionOffset(cols[3]))
    }

    @Test
    fun getExpressionRangeInElement_handlesQuotedUnquotedBlockInlineMathAndCsv() {
        val file = myFixture.configureByText(
            "elem_range.txt",
            """
            "kq" = "abc"
            u = abc
            empty_q = ""
            n = 123
            b = { x = 1 }
            m1 = @[ 1 + 1 ]
            m2 = @\[ 1 + 1 ]
            rq = abc"
            lq = "abc
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        val quotedKey = props[0].propertyKey
        val quoted = props[0].propertyValue as ParadoxScriptString
        val unquoted = props[1].propertyValue as ParadoxScriptString
        val emptyQuoted = props[2].propertyValue as ParadoxScriptString
        val intVal = props[3].propertyValue as ParadoxScriptInt
        val block = props[4].propertyValue as ParadoxScriptBlock
        val math1 = props[5].propertyValue as ParadoxScriptInlineMath
        val math2 = props[6].propertyValue as ParadoxScriptInlineMath
        val rightQuoted = props[7].propertyValue as ParadoxScriptString
        val leftQuoted = props[8].propertyValue as ParadoxScriptString

        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInElement(quotedKey))
        assertEquals(TextRange.create(1, 4), ParadoxExpressionService.getExpressionRangeInElement(quoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInElement(unquoted))
        assertEquals(TextRange.create(1, 1), ParadoxExpressionService.getExpressionRangeInElement(emptyQuoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInElement(intVal))
        assertEquals(TextRange.create(0, 1), ParadoxExpressionService.getExpressionRangeInElement(block))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInElement(math1))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInElement(math2))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInElement(rightQuoted))
        assertEquals(TextRange.create(1, 4), ParadoxExpressionService.getExpressionRangeInElement(leftQuoted))

        val singleQuoteFile = myFixture.configureByText("elem_range_sq.txt", "sq = \"") as ParadoxScriptFile
        val singleQuote = singleQuoteFile.block!!.propertyList[0].propertyValue as ParadoxScriptString
        assertEquals(TextRange.create(1, 1), ParadoxExpressionService.getExpressionRangeInElement(singleQuote))

        val csvFile = myFixture.configureByText("elem_range.csv", "a;b;c;d;e;f\n\"v1\";v2;v3\";\"\";;end\n") as ParadoxCsvFile
        val cols = csvFile.rows[0].columnList
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInElement(cols[0]))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInElement(cols[1]))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInElement(cols[2]))
        assertEquals(TextRange.create(1, 1), ParadoxExpressionService.getExpressionRangeInElement(cols[3]))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInElement(cols[4]))
    }

    @Test
    fun getExpressionRangeInExpression_handlesNonStringAndFallbackElements() {
        val scriptFile = myFixture.configureByText(
            "expr_range_fallback.txt",
            """
            b = { x = 1 }
            m = @[ 1 + 1 ]
            n = 1234
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = scriptFile.block!!.propertyList
        val block = props[0].propertyValue as ParadoxScriptBlock
        val math = props[1].propertyValue as ParadoxScriptInlineMath
        val intVal = props[2].propertyValue as ParadoxScriptInt

        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(block))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(block, TextRange.create(0, 1)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(math))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(math, TextRange.create(0, 2)))

        assertEquals(TextRange.create(0, 4), ParadoxExpressionService.getExpressionRangeInExpression(intVal))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(intVal, TextRange.create(1, 3)))

        val locFile = myFixture.configureByText(
            "expr_range_fallback_l_english.yml",
            "l_english:\n k1: \"[Owner.GetName]\"\n",
        ) as ParadoxLocalisationFile
        val cmdText = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        assertEquals(TextRange.create(0, 13), ParadoxExpressionService.getExpressionRangeInExpression(cmdText))
        assertEquals(TextRange.create(6, 13), ParadoxExpressionService.getExpressionRangeInExpression(cmdText, TextRange.create(6, 13)))
    }

    @Test
    fun getExpressionRangeInExpression_handlesScriptQuoteAndRangeCombinations() {
        val file = myFixture.configureByText(
            "expr_range_script.txt",
            """
            "MAX" = ${'$'}MAX${'$'}
            q = "abc"
            u = abc
            eq = ""
            rq = abc"
            lq = "abc
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        val quotedKey = props[0].propertyKey // "\"MAX\"" (length 5, value "MAX")
        val quoted = props[1].propertyValue as ParadoxScriptString // "\"abc\"" (length 5, value "abc")
        val unquoted = props[2].propertyValue as ParadoxScriptString // "abc" (length 3, value "abc")
        val emptyQuoted = props[3].propertyValue as ParadoxScriptString // "\"\"" (length 2, value "")
        val rightQuoted = props[4].propertyValue as ParadoxScriptString // "abc\"" (length 4, value "abc")
        val leftQuoted = props[5].propertyValue as ParadoxScriptString // "\"abc" (length 4, value "abc")

        // Quoted property key ("MAX" = $MAX$ regression shape)
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quotedKey))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quotedKey, TextRange.create(0, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quotedKey, TextRange.create(1, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quotedKey, TextRange.create(1, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quotedKey, TextRange.create(0, 4)))

        // Both-quoted "abc" (length 5, unquoted expression [1, 4) -> "abc")
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 4)))
        // Subranges inside quoted string (partial / quote-crossing / quote-only / empty)
        assertEquals(TextRange.create(1, 2), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(2, 3)))
        assertEquals(TextRange.create(0, 1), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 2)))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 3)))
        assertEquals(TextRange.create(2, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(3, 5)))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(2, 4)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 1)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(4, 5)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(2, 2)))

        // Unquoted abc (length 3, expression [0, 3) -> "abc")
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(0, 3)))
        assertEquals(TextRange.create(1, 2), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(1, 2)))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(0, 2)))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(1, 3)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(1, 1)))

        // Left-quoted only "abc (length 4, unquoted expression [1, 4) -> "abc")
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(0, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(1, 4)))
        assertEquals(TextRange.create(0, 1), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(0, 2)))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(2, 4)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(0, 1)))

        // Right-quoted only abc" (length 4, unquoted expression [0, 3) -> "abc")
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(0, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(0, 3)))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(1, 4)))
        assertEquals(TextRange.create(0, 2), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(0, 2)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(3, 4)))

        // Empty quoted "" (length 2, value "") & single quote " (length 1, value "")
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted, TextRange.create(0, 2)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted, TextRange.create(1, 1)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted, TextRange.create(0, 1)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted, TextRange.create(1, 2)))

        val singleQuoteFile = myFixture.configureByText("expr_range_sq.txt", "sq = \"") as ParadoxScriptFile
        val singleQuote = singleQuoteFile.block!!.propertyList[0].propertyValue as ParadoxScriptString
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(singleQuote))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(singleQuote, TextRange.create(0, 1)))
    }

    @Test
    fun getExpressionRangeInExpression_handlesCsvQuoteAndRangeCombinations() {
        val csvFile = myFixture.configureByText(
            "expr_range_csv.csv",
            "h1;h2;h3;h4;h5;h6\n\"abc\";abc;abc\";\"\";;end\n\"abc\n",
        ) as ParadoxCsvFile
        val row1 = csvFile.rows[0].columnList
        val quoted = row1[0]      // "\"abc\""
        val unquoted = row1[1]    // "abc"
        val rightQuoted = row1[2] // "abc\""
        val emptyQuoted = row1[3] // "\"\""
        val emptyCol = row1[4]    // ""
        val leftQuoted = csvFile.rows[1].columnList[0] // "\"abc"

        // Both-quoted
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(1, 5)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 4)))
        assertEquals(TextRange.create(1, 2), ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(2, 3)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(0, 1)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(quoted, TextRange.create(4, 5)))

        // Unquoted
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(unquoted))
        assertEquals(TextRange.create(1, 2), ParadoxExpressionService.getExpressionRangeInExpression(unquoted, TextRange.create(1, 2)))

        // Left-quoted only & right-quoted only
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(leftQuoted, TextRange.create(2, 4)))
        assertEquals(TextRange.create(0, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted))
        assertEquals(TextRange.create(1, 3), ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(1, 4)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(rightQuoted, TextRange.create(3, 4)))

        // Empty quoted & empty unquoted column
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyQuoted, TextRange.create(0, 2)))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyCol))
        assertEquals(TextRange.EMPTY_RANGE, ParadoxExpressionService.getExpressionRangeInExpression(emptyCol, TextRange.EMPTY_RANGE))
    }

    @Test
    fun getParameterRangesInExpression_collectsScriptAndLocalisationParameters() {
        val scriptFile = myFixture.configureByText(
            "param_ranges.txt",
            """
            "${'$'}KEY_P${'$'}" = "pre_${'$'}P1${'$'}_mid_[[C]x]_[[!D]y]_end"
            plain = "no_params"
            b = { k = 1 }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = scriptFile.block!!.propertyList
        val keyWithParam = props[0].propertyKey
        val strWithParams = props[0].propertyValue as ParadoxScriptString
        val strPlain = props[1].propertyValue as ParadoxScriptString
        val block = props[2].propertyValue as ParadoxScriptBlock

        val keyRanges = ParadoxExpressionService.getParameterRangesInExpression(keyWithParam)
        assertEquals(1, keyRanges.size)
        assertEquals("\$KEY_P$", keyRanges[0].substring(scriptFile.text))

        val ranges = ParadoxExpressionService.getParameterRangesInExpression(strWithParams)
        assertEquals(3, ranges.size)
        assertEquals("\$P1$", ranges[0].substring(scriptFile.text))
        assertEquals("[[C]x]", ranges[1].substring(scriptFile.text))
        assertEquals("[[!D]y]", ranges[2].substring(scriptFile.text))
        assertEquals(emptyList<TextRange>(), ParadoxExpressionService.getParameterRangesInExpression(strPlain))
        assertEquals(emptyList<TextRange>(), ParadoxExpressionService.getParameterRangesInExpression(block))

        val locFile = myFixture.configureByText(
            "param_ranges_l_english.yml",
            "l_english:\n k1: \"[Owner.${'$'}LOC_P${'$'}] [Owner.GetName]\"\n",
        ) as ParadoxLocalisationFile
        val cmdTexts = PsiTreeUtil.findChildrenOfType(locFile, ParadoxLocalisationCommandText::class.java).toList()
        val locRanges = ParadoxExpressionService.getParameterRangesInExpression(cmdTexts[0])
        assertEquals(1, locRanges.size)
        assertEquals("\$LOC_P$", locRanges[0].substring(locFile.text))
        assertEquals(emptyList<TextRange>(), ParadoxExpressionService.getParameterRangesInExpression(cmdTexts[1]))
    }

    @Test
    fun isParameterElementInExpression_identifiesParameterAndNonParameterElements() {
        val scriptFile = myFixture.configureByText(
            "is_param_elem.txt",
            """
            k = "pre_${'$'}P1${'$'}_[[C]x]"
            b = { x = 1 }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val strVal = scriptFile.block!!.propertyList[0].propertyValue as ParadoxScriptString
        val blockVal = scriptFile.block!!.propertyList[1].propertyValue as ParadoxScriptBlock
        val scriptParam = PsiTreeUtil.findChildOfType(strVal, ParadoxScriptParameter::class.java)!!
        val condBlock = PsiTreeUtil.findChildOfType(strVal, ParadoxScriptInlineConditionalBlock::class.java)!!

        assertTrue(ParadoxExpressionService.isParameterElementInExpression(scriptParam))
        assertTrue(ParadoxExpressionService.isParameterElementInExpression(condBlock))
        assertFalse(ParadoxExpressionService.isParameterElementInExpression(strVal))
        assertFalse(ParadoxExpressionService.isParameterElementInExpression(blockVal))

        val locFile = myFixture.configureByText(
            "is_param_elem_l_english.yml",
            "l_english:\n k1: \"[Owner.${'$'}LOC_P${'$'}]\"\n",
        ) as ParadoxLocalisationFile
        val cmdText = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        val locParam = PsiTreeUtil.findChildOfType(cmdText, ParadoxLocalisationParameter::class.java)!!

        assertTrue(ParadoxExpressionService.isParameterElementInExpression(locParam))
        assertFalse(ParadoxExpressionService.isParameterElementInExpression(cmdText))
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
