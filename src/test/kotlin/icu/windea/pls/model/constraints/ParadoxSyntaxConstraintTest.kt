package icu.windea.pls.model.constraints

import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxSyntaxConstraint
 */
class ParadoxSyntaxConstraintTest {
    @Test
    fun safeAssignOperator_supportsCoreAndJomini() {
        Assert.assertTrue(ParadoxSyntaxConstraint.SafeAssignOperator.test(null))
        Assert.assertTrue(ParadoxSyntaxConstraint.SafeAssignOperator.test(ParadoxGameType.Core))
        Assert.assertTrue(ParadoxSyntaxConstraint.SafeAssignOperator.test(ParadoxGameType.Ck3))
        Assert.assertFalse(ParadoxSyntaxConstraint.SafeAssignOperator.test(ParadoxGameType.Stellaris))
    }

    @Test
    fun safeCallAssignOperator_checksStellarisSinceVersion() {
        Assert.assertTrue(ParadoxSyntaxConstraint.SafeCallAssignOperator.test(ParadoxGameType.Stellaris))
        Assert.assertFalse(ParadoxSyntaxConstraint.SafeCallAssignOperator.test(ParadoxGameType.Ck3))

        val rOld = ParadoxSyntaxConstraint.SafeCallAssignOperator.getTestResult(ParadoxGameType.Stellaris, "4.3.0")
        Assert.assertTrue(rOld.value)
        Assert.assertFalse(rOld.strictValue)
        Assert.assertEquals("4.4", rOld.sinceGameVersion)

        val rNew = ParadoxSyntaxConstraint.SafeCallAssignOperator.getTestResult(ParadoxGameType.Stellaris, "4.4.0")
        Assert.assertTrue(rNew.value)
        Assert.assertTrue(rNew.strictValue)

        val rNullVersion = ParadoxSyntaxConstraint.SafeCallAssignOperator.getTestResult(ParadoxGameType.Stellaris, null)
        Assert.assertTrue(rNullVersion.strictValue)
    }

    @Test
    fun localisationSyntaxConstraints_matchExpectedGames() {
        Assert.assertTrue(ParadoxSyntaxConstraint.LocalisationConceptCommand.test(ParadoxGameType.Stellaris))
        Assert.assertFalse(ParadoxSyntaxConstraint.LocalisationConceptCommand.test(ParadoxGameType.Ck3))

        Assert.assertTrue(ParadoxSyntaxConstraint.LocalisationTextFormat.test(ParadoxGameType.Vic3))
        Assert.assertFalse(ParadoxSyntaxConstraint.LocalisationTextFormat.test(ParadoxGameType.Stellaris))

        Assert.assertTrue(ParadoxSyntaxConstraint.LocalisationTextIcon.test(ParadoxGameType.Eu5))
        Assert.assertFalse(ParadoxSyntaxConstraint.LocalisationTextIcon.test(ParadoxGameType.Hoi4))
    }

    @Test
    fun testTarget_handlesGameTypeAndUnsupportedTargets() {
        Assert.assertTrue(ParadoxSyntaxConstraint.LocalisationConceptCommand.testTarget(ParadoxGameType.Stellaris))
        Assert.assertFalse(ParadoxSyntaxConstraint.LocalisationConceptCommand.testTarget("unsupported"))
    }
}
