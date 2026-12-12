package icu.windea.pls.model.type

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptBoolean
import icu.windea.pls.script.psi.ParadoxScriptFloat
import icu.windea.pls.script.psi.ParadoxScriptInt
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTypeResolver
 */
@RunWith(Enclosed::class)
class ParadoxTypeResolverTest {
    class UnitTests {
        @Test
        fun resolveType_fromText() {
            Assert.assertEquals(ParadoxType.String, ParadoxTypeResolver.resolveType(""))
            Assert.assertEquals(ParadoxType.String, ParadoxTypeResolver.resolveType("\"123\""))
            Assert.assertEquals(ParadoxType.Boolean, ParadoxTypeResolver.resolveType("yes"))
            Assert.assertEquals(ParadoxType.Boolean, ParadoxTypeResolver.resolveType("no"))
            Assert.assertEquals(ParadoxType.Int, ParadoxTypeResolver.resolveType("-42"))
            Assert.assertEquals(ParadoxType.Float, ParadoxTypeResolver.resolveType("3.14"))
            Assert.assertEquals(ParadoxType.String, ParadoxTypeResolver.resolveType("foo"))
        }

        @Test
        fun resolveExpressionType_fromText() {
            Assert.assertEquals(ParadoxExpressionType.Boolean, ParadoxTypeResolver.resolveExpressionType("yes"))
            Assert.assertEquals(ParadoxExpressionType.Int, ParadoxTypeResolver.resolveExpressionType("10"))
            Assert.assertEquals(ParadoxExpressionType.Float, ParadoxTypeResolver.resolveExpressionType("0.5"))
            Assert.assertEquals(ParadoxExpressionType.String, ParadoxTypeResolver.resolveExpressionType("bar"))
        }

        @Test
        fun resolveSeparatorType_fromText() {
            Assert.assertEquals(ParadoxSeparatorType.Equal, ParadoxTypeResolver.resolveSeparatorType("="))
            Assert.assertEquals(ParadoxSeparatorType.NotEqual, ParadoxTypeResolver.resolveSeparatorType("!="))
            Assert.assertEquals(ParadoxSeparatorType.NotEqual, ParadoxTypeResolver.resolveSeparatorType("<>"))
            Assert.assertEquals(ParadoxSeparatorType.Le, ParadoxTypeResolver.resolveSeparatorType("<="))
            Assert.assertEquals(ParadoxSeparatorType.Ge, ParadoxTypeResolver.resolveSeparatorType(">="))
            Assert.assertEquals(ParadoxSeparatorType.Lt, ParadoxTypeResolver.resolveSeparatorType("<"))
            Assert.assertEquals(ParadoxSeparatorType.Gt, ParadoxTypeResolver.resolveSeparatorType(">"))
            Assert.assertEquals(ParadoxSeparatorType.SafeAssign, ParadoxTypeResolver.resolveSeparatorType("?="))
            Assert.assertEquals(ParadoxSeparatorType.SafeCallAssign, ParadoxTypeResolver.resolveSeparatorType("? ="))
            Assert.assertNull(ParadoxTypeResolver.resolveSeparatorType("=="))
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        @Before
        fun doSetUp() = markIntegrationTest()

        @After
        fun doTearDown() = clearIntegrationTest()

        @Test
        fun resolveType_and_roles_fromPsiElements() {
            myFixture.configureByText(
                "test.txt",
                """
                @my_var = 7
                p_int = 1
                p_float = 1.25
                p_bool = yes
                p_str = "hello"
                p_block = { direct_val }
                """.trimIndent()
            )
            val file = myFixture.file
            val scriptedVar = PsiTreeUtil.findChildOfType(file, ParadoxScriptScriptedVariable::class.java)!!
            val props = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java).associateBy { it.name }

            Assert.assertEquals(ParadoxType.Int, ParadoxTypeResolver.resolveType(scriptedVar))
            Assert.assertEquals(ParadoxType.Int, ParadoxTypeResolver.resolveType(props.getValue("p_int").propertyValue as ParadoxScriptInt))
            Assert.assertEquals(ParadoxType.Float, ParadoxTypeResolver.resolveType(props.getValue("p_float").propertyValue as ParadoxScriptFloat))
            Assert.assertEquals(ParadoxType.Boolean, ParadoxTypeResolver.resolveType(props.getValue("p_bool").propertyValue as ParadoxScriptBoolean))
            Assert.assertEquals(ParadoxType.String, ParadoxTypeResolver.resolveType(props.getValue("p_str").propertyValue as ParadoxScriptString))
            val block = props.getValue("p_block").propertyValue as ParadoxScriptBlock
            Assert.assertEquals(ParadoxType.Block, ParadoxTypeResolver.resolveType(block))

            Assert.assertEquals(ParadoxExpressionRole.Key, ParadoxTypeResolver.resolveExpressionRole(props.getValue("p_int").propertyKey))
            Assert.assertEquals(ParadoxExpressionRole.Value, ParadoxTypeResolver.resolveExpressionRole(props.getValue("p_int").propertyValue!!))

            Assert.assertEquals(ParadoxMemberRole.Property, ParadoxTypeResolver.resolveMemberRole(props.getValue("p_int")))
            Assert.assertEquals(ParadoxMemberRole.PropertyValue, ParadoxTypeResolver.resolveMemberRole(props.getValue("p_int").propertyValue!!))
            Assert.assertEquals(ParadoxMemberRole.ScriptedVariableValue, ParadoxTypeResolver.resolveMemberRole(scriptedVar.scriptedVariableValue!!))
            val directVal = PsiTreeUtil.findChildOfType(block, ParadoxScriptValue::class.java)!!
            Assert.assertEquals(ParadoxMemberRole.DirectValue, ParadoxTypeResolver.resolveMemberRole(directVal))
        }
    }
}
