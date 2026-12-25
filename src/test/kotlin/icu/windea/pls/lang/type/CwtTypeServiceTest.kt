package icu.windea.pls.lang.type

import com.intellij.psi.PsiComment
import com.intellij.psi.util.elementType
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.cwt.psi.CwtElementTypes
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtPropertyKey
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.model.type.CwtType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeService
 */
@RunWith(JUnit4::class)
class CwtTypeServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    // region isTypedElement & findTypedElements Tests

    @Test
    fun isTypedElement_expressionElements_returnsTrue() {
        myFixture.configureByText("test.cwt", "<caret>my_key = \"hello\"")
        val key = myFixture.findElementAtCaret()!!.parentOfType<CwtPropertyKey>()!!
        val value = key.parentOfType<CwtProperty>()!!.propertyValue!!

        Assert.assertTrue(CwtTypeService.isTypedElement(key))
        Assert.assertTrue(CwtTypeService.isTypedElement(value))
    }

    @Test
    fun isTypedElement_nonCwtLanguage_returnsFalse() {
        myFixture.configureByText("test.txt", "<caret>my_key = value")
        val element = myFixture.findElementAtCaret()!!

        Assert.assertFalse(CwtTypeService.isTypedElement(element))
        Assert.assertTrue(CwtTypeService.findTypedElements(element).isEmpty())
    }

    @Test
    fun findTypedElements_expressionLeaf_returnsOwningExpression() {
        myFixture.configureByText("test.cwt", "my_key = \"he<caret>llo\"")
        val leaf = myFixture.findElementAtCaret()!!
        val results = CwtTypeService.findTypedElements(leaf)

        Assert.assertEquals(1, results.size)
        Assert.assertTrue(results.single() is CwtValue)
        Assert.assertEquals("\"hello\"", results.single().text)
    }

    @Test
    fun findTypedElements_commentAndEqualsToken_returnsEmpty() {
        myFixture.configureByText("test.cwt", "# <caret>comment\na = 1")
        val comment = myFixture.findElementAtCaret()!!
        Assert.assertTrue(comment is PsiComment)
        Assert.assertTrue(CwtTypeService.findTypedElements(comment).isEmpty())

        myFixture.configureByText("test_eq.cwt", "a <caret>= 1")
        val eq = myFixture.findElementAtCaret()!!
        Assert.assertEquals(CwtElementTypes.EQUAL_SIGN, eq.elementType)
        Assert.assertTrue(CwtTypeService.findTypedElements(eq).isEmpty())
    }

    // endregion

    // region findTypeDeclarations Tests

    @Test
    fun findTypeDeclarations_enumValue_returnsEnumProperty() {
        myFixture.configureByText(
            "enums.cwt",
            """
            enums = {
                enum[sample_enum] = {
                    <caret>alpha
                }
            }
            """.trimIndent(),
        )
        val value = myFixture.findElementAtCaret()!!.parentOfType<CwtValue>()!!
        val results = CwtTypeService.findTypeDeclarations(value)

        Assert.assertEquals(1, results.size)
        Assert.assertEquals(value.parent, results.single())
        Assert.assertEquals(CwtConfigTypes.EnumValue, CwtTypeService.getConfigType(value))
    }

    @Test
    fun findTypeDeclarations_dynamicValue_returnsValueProperty() {
        myFixture.configureByText(
            "values.cwt",
            """
            values = {
                value[sample_dyn] = {
                    <caret>dyn_one
                }
            }
            """.trimIndent(),
        )
        val value = myFixture.findElementAtCaret()!!.parentOfType<CwtValue>()!!
        val results = CwtTypeService.findTypeDeclarations(value)

        Assert.assertEquals(1, results.size)
        Assert.assertEquals(value.parent, results.single())
        Assert.assertEquals(CwtConfigTypes.DynamicValue, CwtTypeService.getConfigType(value))
    }

    @Test
    fun findTypeDeclarations_otherConfigTypeAndNonValue_returnsEmpty() {
        myFixture.configureByText(
            "other.cwt",
            """
            types = {
                <caret>type[item] = {
                    path = "common/items"
                }
            }
            """.trimIndent(),
        )
        val key = myFixture.findElementAtCaret()!!.parentOfType<CwtPropertyKey>()!!
        Assert.assertTrue(CwtTypeService.findTypeDeclarations(key).isEmpty())

        myFixture.configureByText("plain.cwt", "foo = <caret>bar")
        val value = myFixture.findElementAtCaret()!!.parentOfType<CwtValue>()!!
        Assert.assertTrue(CwtTypeService.findTypeDeclarations(value).isEmpty())
    }

    // endregion

    // region getType / getConfigType / getExpression Tests

    @Test
    fun getTypeAndExpression_valueTypes_returnsExpectedResults() {
        myFixture.configureByText("types.cwt", "my_int = <caret>42")
        val intValue = myFixture.findElementAtCaret()!!.parentOfType<CwtValue>()!!
        Assert.assertEquals(CwtType.Int, CwtTypeService.getType(intValue))
        Assert.assertEquals("42", CwtTypeService.getExpression(intValue))

        myFixture.configureByText("types_str.cwt", "my_str = <caret>\"hello\"")
        val strValue = myFixture.findElementAtCaret()!!.parentOfType<CwtValue>()!!
        Assert.assertEquals(CwtType.String, CwtTypeService.getType(strValue))
        Assert.assertEquals("\"hello\"", CwtTypeService.getExpression(strValue))

        myFixture.configureByText("types_comment.cwt", "# <caret>note")
        val comment = myFixture.findElementAtCaret()!!
        Assert.assertNull(CwtTypeService.getExpression(comment))
        Assert.assertNull(CwtTypeService.getConfigType(comment))
    }

    // endregion
}
