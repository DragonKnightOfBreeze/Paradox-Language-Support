package icu.windea.pls.lang.resolve.complexExpression

import com.intellij.testFramework.TestDataPath
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypeSets
import icu.windea.pls.lang.resolve.complexExpression.dsl.*
import icu.windea.pls.lang.resolve.complexExpression.nodes.*
import icu.windea.pls.model.ParadoxGameType
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDynamicValueExpression
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDynamicValueExpressionTest : ParadoxComplexExpressionTest() {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun resolve(text: String, gameType: ParadoxGameType, incomplete: Boolean = false): ParadoxDynamicValueExpression? {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val configs = configGroup.links.values.filter { it.configExpression?.type in CwtDataTypeSets.DynamicValue }
        if (configs.isEmpty()) error("No dynamic value configs found in links")
        return markIncomplete(incomplete) { ParadoxDynamicValueExpression.resolve(text, null, configGroup, configs) }
    }

    // region Basic

    @Test
    fun basic_withoutScopeSuffix_test() {
        val s = "some_variable"
        val exp = resolve(s, ParadoxGameType.Stellaris)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>(s, 0, s.length) {
            node<ParadoxDynamicValueNode>(s, 0, 13)
        }
        exp.check(dsl)
    }

    @Test
    fun basic_withScopeSuffix_test() {
        val s = "some_variable@root"
        val exp = resolve(s, ParadoxGameType.Stellaris)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>(s, 0, s.length) {
            node<ParadoxDynamicValueNode>("some_variable", 0, 13)
            node<ParadoxMarkerNode>("@", 13, 14)
            node<ParadoxScopeFieldExpression>("root", 14, 18) {
                node<ParadoxScopeNode>("root", 14, 18)
            }
        }
        exp.check(dsl)
    }

    @Test
    fun basic_withScopeSuffix_chained_test() {
        val s = "some_variable@root.owner"
        val exp = resolve(s, ParadoxGameType.Stellaris)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>(s, 0, s.length) {
            node<ParadoxDynamicValueNode>("some_variable", 0, 13)
            node<ParadoxMarkerNode>("@", 13, 14)
            node<ParadoxScopeFieldExpression>("root.owner", 14, 24) {
                node<ParadoxScopeNode>("root", 14, 18)
                node<ParadoxOperatorNode>(".", 18, 19)
                node<ParadoxScopeNode>("owner", 19, 24)
            }
        }
        exp.check(dsl)
    }

    // endregion

    // region Incomplete & Empty

    @Test
    fun incomplete_withFollowingAt_test() {
        val s = "some_variable@"
        val exp = resolve(s, ParadoxGameType.Stellaris)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>("some_variable@", 0, 14) {
            node<ParadoxDynamicValueNode>("some_variable", 0, 13)
            node<ParadoxMarkerNode>("@", 13, 14)
            node<ParadoxErrorTokenNode>("", 14, 14)
        }
        exp.check(dsl)
    }

    @Test
    fun incomplete_withFollowingDot_test() {
        val s = "some_variable@root."
        val exp = resolve(s, ParadoxGameType.Stellaris)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>("some_variable@root.", 0, 19) {
            node<ParadoxDynamicValueNode>("some_variable", 0, 13)
            node<ParadoxMarkerNode>("@", 13, 14)
            node<ParadoxScopeFieldExpression>("root.", 14, 19) {
                node<ParadoxSystemScopeNode>("root", 14, 18)
                node<ParadoxOperatorNode>(".", 18, 19)
                node<ParadoxErrorScopeNode>("", 19, 19)
            }
        }
        exp.check(dsl)
    }

    @Test
    fun empty_test() {
        Assert.assertNull(resolve("", ParadoxGameType.Stellaris, incomplete = false))
        val exp = resolve("", ParadoxGameType.Stellaris, incomplete = true)!!
        exp.renderAndPrintln()
        val dsl = buildComplexExpression<ParadoxDynamicValueExpression>("", 0, 0) {
            node<ParadoxDynamicValueNode>("", 0, 0)
        }
        exp.check(dsl)
    }

    // endregion
}
