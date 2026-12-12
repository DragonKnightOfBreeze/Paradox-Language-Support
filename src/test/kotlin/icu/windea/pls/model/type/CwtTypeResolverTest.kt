package icu.windea.pls.model.type

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtBlock
import icu.windea.pls.cwt.psi.CwtBoolean
import icu.windea.pls.cwt.psi.CwtFloat
import icu.windea.pls.cwt.psi.CwtInt
import icu.windea.pls.cwt.psi.CwtOption
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtPropertyKey
import icu.windea.pls.cwt.psi.CwtString
import icu.windea.pls.cwt.psi.CwtValue
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeResolver
 */
@RunWith(Enclosed::class)
class CwtTypeResolverTest {
    class UnitTests {
        @Test
        fun resolveSeparatorType_byText() {
            Assert.assertEquals(CwtSeparatorType.Equal, CwtTypeResolver.resolveSeparatorType("="))
            Assert.assertEquals(CwtSeparatorType.NotEqual, CwtTypeResolver.resolveSeparatorType("!="))
            Assert.assertEquals(CwtSeparatorType.NotEqual, CwtTypeResolver.resolveSeparatorType("<>"))
            Assert.assertEquals(CwtSeparatorType.DoubleEqual, CwtTypeResolver.resolveSeparatorType("=="))
            Assert.assertNull(CwtTypeResolver.resolveSeparatorType(">="))
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        @Test
        fun resolveType_and_expressionType_and_roles() {
            myFixture.configureByText(
                "test.cwt",
                """
                ## opt_bool = yes
                ## opt_direct
                prop_int = 1
                prop_float = 1.5
                prop_bool = no
                prop_str = "abc"
                prop_block = { top_val }
                """.trimIndent()
            )
            val file = myFixture.file
            val props = PsiTreeUtil.findChildrenOfType(file, CwtProperty::class.java).associateBy { it.name }
            val pInt = props.getValue("prop_int")
            val key = pInt.propertyKey
            val vInt = pInt.propertyValue as CwtInt
            val vFloat = props.getValue("prop_float").propertyValue as CwtFloat
            val vBool = props.getValue("prop_bool").propertyValue as CwtBoolean
            val vStr = props.getValue("prop_str").propertyValue as CwtString
            val vBlock = props.getValue("prop_block").propertyValue as CwtBlock

            Assert.assertEquals(CwtType.String, CwtTypeResolver.resolveType(key))
            Assert.assertEquals(CwtType.Int, CwtTypeResolver.resolveType(vInt))
            Assert.assertEquals(CwtType.Float, CwtTypeResolver.resolveType(vFloat))
            Assert.assertEquals(CwtType.Boolean, CwtTypeResolver.resolveType(vBool))
            Assert.assertEquals(CwtType.String, CwtTypeResolver.resolveType(vStr))
            Assert.assertEquals(CwtType.Block, CwtTypeResolver.resolveType(vBlock))
            Assert.assertNull(CwtTypeResolver.resolveType(pInt))

            Assert.assertEquals(CwtExpressionType.Int, CwtTypeResolver.resolveExpressionType(vInt))
            Assert.assertEquals(CwtExpressionType.Block, CwtTypeResolver.resolveExpressionType(vBlock))

            Assert.assertEquals(CwtExpressionRole.Key, CwtTypeResolver.resolveExpressionRole(key))
            Assert.assertEquals(CwtExpressionRole.Value, CwtTypeResolver.resolveExpressionRole(vInt))

            Assert.assertEquals(CwtMemberRole.Property, CwtTypeResolver.resolveMemberRole(pInt))
            Assert.assertEquals(CwtMemberRole.PropertyValue, CwtTypeResolver.resolveMemberRole(vInt))
            val innerDirectVal = PsiTreeUtil.findChildOfType(vBlock, CwtValue::class.java)!!
            Assert.assertEquals(CwtMemberRole.DirectValue, CwtTypeResolver.resolveMemberRole(innerDirectVal))

            val optionCommentValue = PsiTreeUtil.findChildrenOfType(file, CwtOption::class.java)
                .first { it.name == "opt_bool" }
            Assert.assertNotNull(optionCommentValue)
        }
    }
}
