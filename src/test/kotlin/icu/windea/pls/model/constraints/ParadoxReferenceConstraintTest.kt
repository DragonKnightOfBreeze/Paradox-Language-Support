package icu.windea.pls.model.constraints

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.lang.psi.ParadoxScriptedVariableReference
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxReferenceConstraint
 */
@RunWith(JUnit4::class)
class ParadoxReferenceConstraintTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun test_dataTypes() {
        Assert.assertFalse(ParadoxReferenceConstraint.ScriptedVariable.test(CwtDataTypes.Definition))
        Assert.assertTrue(ParadoxReferenceConstraint.Definition.test(CwtDataTypes.Definition))
        Assert.assertFalse(ParadoxReferenceConstraint.Definition.test(CwtDataTypes.Localisation))
        Assert.assertTrue(ParadoxReferenceConstraint.Localisation.test(CwtDataTypes.Localisation))
        Assert.assertTrue(ParadoxReferenceConstraint.LocalisationReference.test(CwtDataTypes.SyncedLocalisation))
        Assert.assertTrue(ParadoxReferenceConstraint.ComplexEnumValue.test(CwtDataTypes.EnumValue))
        Assert.assertTrue(ParadoxReferenceConstraint.DynamicValue.test(CwtDataTypes.Value))
        Assert.assertTrue(ParadoxReferenceConstraint.Parameter.test(CwtDataTypes.Parameter))
        Assert.assertTrue(ParadoxReferenceConstraint.LocalisationParameter.test(CwtDataTypes.LocalisationParameter))
        Assert.assertTrue(ParadoxReferenceConstraint.ShaderEffect.test(CwtDataTypes.ShaderEffect))
        Assert.assertTrue(ParadoxReferenceConstraint.MeshLocator.test(CwtDataTypes.MeshLocator))
    }

    @Test
    fun canResolveReference_scriptedVariableReference() {
        myFixture.configureByText("test.txt", "k = <caret>@var_1")
        val refElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptedVariableReference>(withSelf = true)!!
        Assert.assertTrue(ParadoxReferenceConstraint.ScriptedVariable.canResolveReference(refElement))
        Assert.assertFalse(ParadoxReferenceConstraint.Definition.canResolveReference(refElement))
    }

    @Test
    fun canResolveReference_localisationNodes() {
        myFixture.configureByText("test.yml", "l_english:\n k:0 \"<caret>\u00A3gfx_icon\u00A3 \u0024param\u0024\"")
        val icon = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationIcon>(withSelf = true)!!
        Assert.assertTrue(ParadoxReferenceConstraint.Definition.canResolveReference(icon))

        val file = myFixture.file
        val param = com.intellij.psi.util.PsiTreeUtil.findChildOfType(file, ParadoxLocalisationParameter::class.java)!!
        Assert.assertTrue(ParadoxReferenceConstraint.Localisation.canResolveReference(param))
        Assert.assertTrue(ParadoxReferenceConstraint.LocalisationParameter.canResolveReference(param))
    }
}
