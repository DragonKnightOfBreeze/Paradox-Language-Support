package icu.windea.pls.lang.resolve

import com.intellij.psi.util.elementType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.base.settings.ChronicleConfigSettings
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxSyntaxService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSyntaxServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun doTearDown() {
        ChronicleConfigSettings.getInstance().state.features.checkComparisonOperators = false
        clearIntegrationTest()
    }

    private fun configureScriptProperty(text: String, relPath: String = "common/any_items/00_syntax.txt"): ParadoxScriptProperty {
        markFileInfo(gameType, relPath)
        val file = myFixture.configureByText("00_syntax.txt", text) as ParadoxScriptFile
        return file.block!!.propertyList.first()
    }

    // region Script Operators

    @Test
    fun operators_classifyAssignSafeAssignAndComparisonTokens() {
        val fileText = """
            a = 1
            b ?= 2
            c != 3
            d < 4
            e > 5
            f <= 6
            g >= 7
        """.trimIndent()
        val file = myFixture.configureByText("ops.txt", fileText) as ParadoxScriptFile
        val props = file.block!!.propertyList
        // Find actual separator tokens inside each property
        val tokens = props.map { p ->
            var sep = p.firstChild
            while (sep != null && !ParadoxSyntaxService.isPropertySeparator(sep)) {
                sep = sep.nextSibling
            }
            sep!!
        }

        // a = 1
        assertTrue(ParadoxSyntaxService.isAssignOperator(tokens[0]))
        assertTrue(ParadoxSyntaxService.isNormalAssignOperator(tokens[0]))
        assertFalse(ParadoxSyntaxService.isSafeAssignOperator(tokens[0]))
        assertFalse(ParadoxSyntaxService.isComparisonOperator(tokens[0]))

        // b ?= 2
        assertTrue(ParadoxSyntaxService.isAssignOperator(tokens[1]))
        assertFalse(ParadoxSyntaxService.isNormalAssignOperator(tokens[1]))
        assertTrue(ParadoxSyntaxService.isSafeAssignOperator(tokens[1]))
        assertFalse(ParadoxSyntaxService.isComparisonOperator(tokens[1]))

        // c != 3 ... g >= 7
        for (i in 2..6) {
            assertTrue("Expected property separator at index $i", ParadoxSyntaxService.isPropertySeparator(tokens[i]))
            assertFalse("Did not expect assign operator at index $i", ParadoxSyntaxService.isAssignOperator(tokens[i]))
            assertTrue("Expected comparison operator at index $i", ParadoxSyntaxService.isComparisonOperator(tokens[i]))
        }
    }

    // endregion

    // region Literals & Number Representability

    @Test
    fun literalsAndNumberRepresentable_distinguishTypesAndResolvedVariables() {
        markFileInfo(gameType, "common/any_items/00_literals.txt")
        val file = myFixture.configureByText(
            "00_literals.txt",
            """
            @num_var = 42
            @str_var = "hello"
            p_num = 10
            p_float = 12.5
            p_str = foo
            p_math = @[ 1 + 2 ]
            p_block = { 10 }
            p_ref_num = @num_var
            p_ref_str = @str_var
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val props = file.block!!.propertyList.associateBy { it.name }

        assertTrue(ParadoxSyntaxService.isNumberLiteral(props["p_num"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberLiteral(props["p_float"]!!.propertyValue!!))
        assertFalse(ParadoxSyntaxService.isNumberLiteral(props["p_str"]!!.propertyValue!!))
        assertFalse(ParadoxSyntaxService.isNumberLiteral(props["p_block"]!!.propertyValue!!))

        assertTrue(ParadoxSyntaxService.isStringLiteral(props["p_str"]!!.propertyValue!!))
        assertFalse(ParadoxSyntaxService.isStringLiteral(props["p_num"]!!.propertyValue!!))
        assertFalse(ParadoxSyntaxService.isStringLiteral(props["p_block"]!!.propertyValue!!))

        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_num"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_str"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_math"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_block"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_ref_num"]!!.propertyValue!!))
        assertTrue(ParadoxSyntaxService.isNumberRepresentable(props["p_ref_str"]!!.propertyValue!!))
    }

    // endregion

    // region Comparison & Safe Assign Checks

    @Test
    fun isComparisonOperatorAllowed_checksKeyAndValueRepresentability() {
        val file = myFixture.configureByText(
            "cmp.txt",
            """
            a < 1
            a > rgb { 10 20 30 }
            a <= @[ 1 + 1 ]
            a >=
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        assertEquals(true, ParadoxSyntaxService.isComparisonOperatorAllowed(props[0]))
        assertEquals(false, ParadoxSyntaxService.isComparisonOperatorAllowed(props[1]))
        assertEquals(true, ParadoxSyntaxService.isComparisonOperatorAllowed(props[2]))
        assertNull(ParadoxSyntaxService.isComparisonOperatorAllowed(props[3]))
    }

    @Test
    fun isComparisonOperatorValid_configChecksDoubleEqualSeparator() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val anyItemConfig = configGroup.declarations["any_item"]!!.config
        val propConfigs = anyItemConfig.configs!!.filterIsInstance<CwtPropertyConfig>().associateBy { it.key }

        assertTrue(ParadoxSyntaxService.isComparisonOperatorValid(propConfigs["cmp_val"]!!))
        assertFalse(ParadoxSyntaxService.isComparisonOperatorValid(propConfigs["int_prop"]!!))
    }

    @Test
    fun isComparisonOperatorValid_propertyRespectsSettingsAndConfigs() {
        val prop = configureScriptProperty(
            """
            my_any = {
                cmp_val < 1
                int_prop = 2
            }
            """.trimIndent(),
        )
        markFileInfo(gameType, "common/misc/00_unmatched.txt")
        val unmatchedFile = myFixture.configureByText("00_unmatched.txt", "unknown_prop < 3") as ParadoxScriptFile
        val children = prop.block!!.propertyList
        // Setting disabled -> always null
        ChronicleConfigSettings.getInstance().state.features.checkComparisonOperators = false
        assertNull(ParadoxSyntaxService.isComparisonOperatorValid(children[0]))

        // Setting enabled -> checks matched config separator
        ChronicleConfigSettings.getInstance().state.features.checkComparisonOperators = true
        assertEquals(true, ParadoxSyntaxService.isComparisonOperatorValid(children[0]))
        assertEquals(false, ParadoxSyntaxService.isComparisonOperatorValid(children[1]))
        assertNull(ParadoxSyntaxService.isComparisonOperatorValid(unmatchedFile.block!!.propertyList[0]))
    }

    @Test
    fun isSafeAssignOperatorAllowed_andValid_checkStringLiteralAndLinkedExpression() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val prop = configureScriptProperty(
            """
            my_any = {
                owner.owner ?= { flag_action = yes }
                str_prop ?= yes
                123 ?= yes
            }
            """.trimIndent(),
        )
        val children = prop.block!!.propertyList
        assertTrue(ParadoxSyntaxService.isSafeAssignOperatorAllowed(children[0]))
        assertTrue(ParadoxSyntaxService.isSafeAssignOperatorAllowed(children[1]))
        assertFalse(ParadoxSyntaxService.isSafeAssignOperatorAllowed(children[2]))

        assertTrue(ParadoxSyntaxService.isSafeAssignOperatorValid(children[0], configGroup))
        assertFalse(ParadoxSyntaxService.isSafeAssignOperatorValid(children[1], configGroup))
    }

    // endregion

    // region Localisation Syntax

    @Test
    fun isDanglingColorfulTextEndMarker_distinguishesPairedVsDangling() {
        val file = myFixture.configureByText(
            "l_english.yml",
            """
            l_english:
             k1: "§Rvalid§!"
             k2: "dangling§!tail"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val props = file.properties

        val validMarker = com.intellij.psi.util.PsiTreeUtil.collectElementsOfType(props[0], com.intellij.psi.PsiElement::class.java)
            .first { it.elementType == ParadoxLocalisationElementTypes.COLORFUL_TEXT_END }
        val danglingMarker = com.intellij.psi.util.PsiTreeUtil.collectElementsOfType(props[1], com.intellij.psi.PsiElement::class.java)
            .first { it.elementType == ParadoxLocalisationElementTypes.COLORFUL_TEXT_END }

        assertFalse(ParadoxSyntaxService.isDanglingColorfulTextEndMarker(validMarker))
        assertTrue(ParadoxSyntaxService.isDanglingColorfulTextEndMarker(danglingMarker))
        assertFalse(ParadoxSyntaxService.isDanglingColorfulTextEndMarker(props[0]))
    }

    @Test
    fun isDanglingTextFormatEndMarker_distinguishesPairedVsDangling() {
        val file = myFixture.configureByText(
            "l_english_fmt.yml",
            """
            l_english:
             k1: "#bold valid#!"
             k2: "dangling#!tail"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val props = file.properties
        val validMarker = com.intellij.psi.util.PsiTreeUtil.collectElementsOfType(props[0], com.intellij.psi.PsiElement::class.java)
            .first { it.elementType == ParadoxLocalisationElementTypes.TEXT_FORMAT_END }
        val danglingMarker = com.intellij.psi.util.PsiTreeUtil.collectElementsOfType(props[1], com.intellij.psi.PsiElement::class.java)
            .first { it.elementType == ParadoxLocalisationElementTypes.TEXT_FORMAT_END }

        assertFalse(ParadoxSyntaxService.isDanglingTextFormatEndMarker(validMarker))
        assertTrue(ParadoxSyntaxService.isDanglingTextFormatEndMarker(danglingMarker))
        assertFalse(ParadoxSyntaxService.isDanglingTextFormatEndMarker(props[0]))
    }

    @Test
    fun getIncorrectLeftBracketEscapeIndices_detectsEscapedBracketInRealFileOnly() {
        val file = myFixture.configureByText(
            "l_english_esc.yml",
            """
            l_english:
             k1: "hello \\[world] and \\[x]"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val textToken = com.intellij.psi.util.PsiTreeUtil.collectElementsOfType(file, com.intellij.psi.PsiElement::class.java)
            .first { it.elementType == ParadoxLocalisationElementTypes.TEXT_TOKEN && it.text.contains("\\[") }

        val indices = ParadoxSyntaxService.getIncorrectLeftBracketEscapeIndices(textToken)
        assertEquals(listOf(7, 21), indices)
        assertEquals(emptyList<Int>(), ParadoxSyntaxService.getIncorrectLeftBracketEscapeIndices(file.properties.first()))
    }

    // endregion
}
