package icu.windea.pls.lang.resolve.util

import com.intellij.codeInsight.highlighting.ReadWriteAccessDetector.Access
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxParameterLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptConditionParameter
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxReadWriteAccessFactory
 */
@RunWith(Enclosed::class)
class ParadoxReadWriteAccessFactoryTest {
    class UnitTests {
        @Test
        fun fromConfigExpression_mapsDataTypesToExpectedAccess() {
            val cases = listOf(
                "enum[test]" to CwtDataTypes.EnumValue to Access.Read,
                "value[test]" to CwtDataTypes.Value to Access.Read,
                "value_set[test]" to CwtDataTypes.ValueSet to Access.Write,
                "dynamic_value[test]" to CwtDataTypes.DynamicValue to Access.ReadWrite,
                "\$parameter" to CwtDataTypes.Parameter to Access.Write,
                "\$localisation_parameter" to CwtDataTypes.LocalisationParameter to Access.Write,
                "\$shader_effect" to CwtDataTypes.ShaderEffect to Access.Read,
                "\$mesh_locator" to CwtDataTypes.MeshLocator to Access.Read,
                "int" to CwtDataTypes.Int to Access.ReadWrite,
                "scalar" to CwtDataTypes.Scalar to Access.ReadWrite,
            )

            collectMatrixFailures("ParadoxReadWriteAccessFactory.from(CwtDataExpression)") {
                for ((input, expectedAccess) in cases) {
                    val (exprString, expectedType) = input
                    runCase("$exprString ($expectedType)") {
                        val expr = CwtDataExpression.resolve(exprString, CwtDataExpressionRole.Value)
                        Assert.assertEquals(expectedType, expr.type)
                        Assert.assertEquals(expectedAccess, ParadoxReadWriteAccessFactory.from(expr))
                    }
                }
            }
        }
    }

    @RunWith(JUnit4::class)
    @TestDataPath("\$CONTENT_ROOT/testData")
    class PlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        override fun getTestDataPath() = "src/test/testData"

        @Before
        fun doSetUp() = markIntegrationTest()

        @After
        fun doTearDown() = clearIntegrationTest()

        @Test
        fun fromElement_distinguishesAwareElementsParametersAndDefaultWrite() {
            val file = myFixture.configureByText(
                "rw_access.txt",
                """
                trigger_a = {
                    val = ${'$'}PARAM${'$'}
                    [[COND_P]
                        flag = yes
                    ]
                }
                """.trimIndent(),
            ) as ParadoxScriptFile
            val param = PsiTreeUtil.findChildOfType(file, ParadoxScriptParameter::class.java)!!
            val condParam = PsiTreeUtil.findChildOfType(file, ParadoxScriptConditionParameter::class.java)!!
            val prop = file.block!!.propertyList[0]

            assertEquals(ReadWriteAccess.Read, ParadoxReadWriteAccessFactory.from(param))
            assertEquals(ReadWriteAccess.Read, ParadoxReadWriteAccessFactory.from(condParam))
            assertEquals(ReadWriteAccess.Write, ParadoxReadWriteAccessFactory.from(prop))

            val lightRead = ParadoxParameterLightElement(prop, "P", "ctx", null, "k", ReadWriteAccess.Read, ParadoxGameType.Stellaris, project)
            val lightWrite = ParadoxParameterLightElement(prop, "P", "ctx", null, "k", ReadWriteAccess.Write, ParadoxGameType.Stellaris, project)
            assertEquals(ReadWriteAccess.Read, ParadoxReadWriteAccessFactory.from(lightRead))
            assertEquals(ReadWriteAccess.Write, ParadoxReadWriteAccessFactory.from(lightWrite))
        }
    }
}
