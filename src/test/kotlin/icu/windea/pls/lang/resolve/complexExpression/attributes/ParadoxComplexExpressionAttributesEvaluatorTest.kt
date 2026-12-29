package icu.windea.pls.lang.resolve.complexExpression.attributes

import com.intellij.openapi.util.TextRange
import icu.windea.pls.config.config.delegated.CwtLinkConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.lang.resolve.complexExpression.ParadoxLinkedExpression
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxComplexExpressionNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxComplexExpressionNodeBase
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxDynamicDataNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxIdentifierNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxLinkNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxLinkValueNode
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * 纯内存节点树测试 [ParadoxComplexExpressionAttributesEvaluator] 的动态数据与宽容动态数据判定逻辑。
 *
 * @see ParadoxComplexExpressionAttributesEvaluator
 * @see ParadoxComplexExpressionAttributes
 */
@RunWith(JUnit4::class)
class ParadoxComplexExpressionAttributesEvaluatorTest {
    private val evaluator = ParadoxComplexExpressionAttributesEvaluator.DEFAULT

    private val dummyConfigGroup: CwtConfigGroup = Proxy.newProxyInstance(
        CwtConfigGroup::class.java.classLoader,
        arrayOf(CwtConfigGroup::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getGameType" -> ParadoxGameType.Core
            "toString" -> "DummyCwtConfigGroup"
            "hashCode" -> 0
            "equals" -> false
            else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
        }
    } as CwtConfigGroup

    private open class PlainNode(
        override val text: String,
        override val nodes: List<ParadoxComplexExpressionNode> = emptyList(),
        configGroup: CwtConfigGroup,
    ) : ParadoxComplexExpressionNodeBase() {
        override val rangeInExpression: TextRange = TextRange.create(0, text.length)
        override val configGroup: CwtConfigGroup = configGroup
    }

    private class DynamicDataNodeStub(
        override val text: String,
        configGroup: CwtConfigGroup,
    ) : ParadoxComplexExpressionNodeBase(), ParadoxDynamicDataNode {
        override val rangeInExpression: TextRange = TextRange.create(0, text.length)
        override val configGroup: CwtConfigGroup = configGroup
        override fun getReference(element: ParadoxExpressionElement): ParadoxIdentifierNode.Reference? = null
    }

    private class LinkValueNodeStub(
        override val text: String,
        override val nodes: List<ParadoxComplexExpressionNode>,
        configGroup: CwtConfigGroup,
    ) : ParadoxComplexExpressionNodeBase(), ParadoxLinkValueNode {
        override val rangeInExpression: TextRange = TextRange.create(0, text.length)
        override val configGroup: CwtConfigGroup = configGroup
        override val linkConfigs: List<CwtLinkConfig> = emptyList()
    }

    private class LinkNodeStub(
        override val text: String,
        override val nodes: List<ParadoxComplexExpressionNode>,
        configGroup: CwtConfigGroup,
    ) : ParadoxComplexExpressionNodeBase(), ParadoxLinkNode {
        override val rangeInExpression: TextRange = TextRange.create(0, text.length)
        override val configGroup: CwtConfigGroup = configGroup
    }

    private class LinkedExpressionStub(
        override val text: String,
        override val nodes: List<ParadoxComplexExpressionNode>,
        configGroup: CwtConfigGroup,
    ) : ParadoxComplexExpressionNodeBase(), ParadoxLinkedExpression {
        override val rangeInExpression: TextRange = TextRange.create(0, text.length)
        override val configGroup: CwtConfigGroup = configGroup
        override val linkNodes: List<ParadoxLinkNode> get() = nodes.filterIsInstance<ParadoxLinkNode>()
    }

    private fun bindParents(node: ParadoxComplexExpressionNode) {
        for (child in node.nodes) {
            if (child is ParadoxComplexExpressionNodeBase) {
                child.parent = node
            }
            bindParents(child)
        }
    }

    // region Static & Isolated Nodes

    @Test
    fun evaluate_staticTree_bothFalse() {
        val root = LinkedExpressionStub(
            "root.owner",
            listOf(
                LinkNodeStub("root", emptyList(), dummyConfigGroup),
                PlainNode(".", configGroup = dummyConfigGroup),
                LinkNodeStub("owner", emptyList(), dummyConfigGroup),
            ),
            dummyConfigGroup,
        )
        bindParents(root)

        val attrs = evaluator.evaluate(root)
        assertFalse(attrs.dynamicDataInvolved)
        assertFalse(attrs.lenientDynamicDataInvolved)
        assertEquals(
            "ParadoxComplexExpressionAttributes(dynamicDataInvolved=false, lenientDynamicDataInvolved=false)",
            attrs.toString(),
        )
    }

    @Test
    fun evaluate_isolatedDynamicDataNode_onlyDynamicTrue() {
        val node = DynamicDataNodeStub("var", dummyConfigGroup)
        val attrs = evaluator.evaluate(node)
        assertTrue(attrs.dynamicDataInvolved)
        assertFalse(attrs.lenientDynamicDataInvolved)
    }

    // endregion

    // region Lenient Dynamic Data Positive & Negative Boundaries

    @Test
    fun evaluate_trailingSingleChildLinkNode_bothTrue() {
        val dyn = DynamicDataNodeStub("var", dummyConfigGroup)
        val linkValue = LinkValueNodeStub("var", listOf(dyn), dummyConfigGroup)
        val link = LinkNodeStub("var", listOf(linkValue), dummyConfigGroup)
        val root = LinkedExpressionStub(
            "root.var",
            listOf(
                LinkNodeStub("root", emptyList(), dummyConfigGroup),
                PlainNode(".", configGroup = dummyConfigGroup),
                link,
            ),
            dummyConfigGroup,
        )
        bindParents(root)

        val attrs = evaluator.evaluate(root)
        assertTrue(attrs.dynamicDataInvolved)
        assertTrue(attrs.lenientDynamicDataInvolved)
    }

    @Test
    fun evaluate_linkNodeWithPrefix_onlyDynamicTrue() {
        // 类似 `root.event_target:target`，`LinkNode` 同时含 prefix 与 value 两个子节点
        val dyn = DynamicDataNodeStub("target", dummyConfigGroup)
        val linkValue = LinkValueNodeStub("target", listOf(dyn), dummyConfigGroup)
        val link = LinkNodeStub(
            "event_target:target",
            listOf(PlainNode("event_target:", configGroup = dummyConfigGroup), linkValue),
            dummyConfigGroup,
        )
        val root = LinkedExpressionStub("root.event_target:target", listOf(link), dummyConfigGroup)
        bindParents(root)

        val attrs = evaluator.evaluate(root)
        assertTrue(attrs.dynamicDataInvolved)
        assertFalse(attrs.lenientDynamicDataInvolved)
    }

    @Test
    fun evaluate_nonTrailingLinkNode_onlyDynamicTrue() {
        val dyn = DynamicDataNodeStub("var", dummyConfigGroup)
        val linkValue = LinkValueNodeStub("var", listOf(dyn), dummyConfigGroup)
        val varLink = LinkNodeStub("var", listOf(linkValue), dummyConfigGroup)
        val root = LinkedExpressionStub(
            "var.owner",
            listOf(
                varLink,
                PlainNode(".", configGroup = dummyConfigGroup),
                LinkNodeStub("owner", emptyList(), dummyConfigGroup),
            ),
            dummyConfigGroup,
        )
        bindParents(root)

        val attrs = evaluator.evaluate(root)
        assertTrue(attrs.dynamicDataInvolved)
        assertFalse(attrs.lenientDynamicDataInvolved)
    }

    @Test
    fun evaluate_brokenParentChain_onlyDynamicTrue() {
        // `parent1` 非 `ParadoxLinkValueNode`
        run {
            val dyn = DynamicDataNodeStub("var", dummyConfigGroup)
            val p1 = PlainNode("var", listOf(dyn), dummyConfigGroup)
            val p2 = LinkNodeStub("var", listOf(p1), dummyConfigGroup)
            val root = LinkedExpressionStub("var", listOf(p2), dummyConfigGroup)
            bindParents(root)
            val attrs = evaluator.evaluate(root)
            assertTrue(attrs.dynamicDataInvolved)
            assertFalse(attrs.lenientDynamicDataInvolved)
        }

        // `parent2` 非 `ParadoxLinkNode`
        run {
            val dyn = DynamicDataNodeStub("var", dummyConfigGroup)
            val p1 = LinkValueNodeStub("var", listOf(dyn), dummyConfigGroup)
            val p2 = PlainNode("var", listOf(p1), dummyConfigGroup)
            val root = LinkedExpressionStub("var", listOf(p2), dummyConfigGroup)
            bindParents(root)
            val attrs = evaluator.evaluate(root)
            assertTrue(attrs.dynamicDataInvolved)
            assertFalse(attrs.lenientDynamicDataInvolved)
        }

        // `parent3` 非 `ParadoxLinkedExpression`
        run {
            val dyn = DynamicDataNodeStub("var", dummyConfigGroup)
            val p1 = LinkValueNodeStub("var", listOf(dyn), dummyConfigGroup)
            val p2 = LinkNodeStub("var", listOf(p1), dummyConfigGroup)
            val root = PlainNode("var", listOf(p2), dummyConfigGroup)
            bindParents(root)
            val attrs = evaluator.evaluate(root)
            assertTrue(attrs.dynamicDataInvolved)
            assertFalse(attrs.lenientDynamicDataInvolved)
        }
    }

    // endregion

    // region Nested Combinations

    @Test
    fun evaluate_nestedLenientDynamicInsideNonTrailingOuterLink_bothTrue() {
        val innerDyn = DynamicDataNodeStub("var", dummyConfigGroup)
        val innerValue = LinkValueNodeStub("var", listOf(innerDyn), dummyConfigGroup)
        val innerLink = LinkNodeStub("var", listOf(innerValue), dummyConfigGroup)
        val innerExpr = LinkedExpressionStub("root.var", listOf(innerLink), dummyConfigGroup)

        val outerFirstLink = LinkNodeStub("outer_first", listOf(innerExpr), dummyConfigGroup)
        val outerLastLink = LinkNodeStub("owner", emptyList(), dummyConfigGroup)
        val outerRoot = LinkedExpressionStub(
            "outer_first.owner",
            listOf(outerFirstLink, PlainNode(".", configGroup = dummyConfigGroup), outerLastLink),
            dummyConfigGroup,
        )
        bindParents(outerRoot)

        val attrs = evaluator.evaluate(outerRoot)
        assertTrue(attrs.dynamicDataInvolved)
        assertTrue(attrs.lenientDynamicDataInvolved)
    }

    @Test
    fun evaluate_nestedStrictDynamicInsideStaticOuter_onlyDynamicTrue() {
        val innerDyn = DynamicDataNodeStub("target", dummyConfigGroup)
        val innerValue = LinkValueNodeStub("target", listOf(innerDyn), dummyConfigGroup)
        val innerLink = LinkNodeStub(
            "scope:target",
            listOf(PlainNode("scope:", configGroup = dummyConfigGroup), innerValue),
            dummyConfigGroup,
        )
        val outerRoot = PlainNode("wrapper", listOf(innerLink), dummyConfigGroup)
        bindParents(outerRoot)

        val attrs = evaluator.evaluate(outerRoot)
        assertTrue(attrs.dynamicDataInvolved)
        assertFalse(attrs.lenientDynamicDataInvolved)
    }

    // endregion
}
