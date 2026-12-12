package icu.windea.pls.lang.usages

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
import com.intellij.usages.UsageInfo2UsageAdapter
import com.intellij.usages.UsageTarget
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionFileStructureGroupRuleProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionFileStructureGroupRuleProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxDefinitionFileStructureGroupRuleProvider()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getParentGroupFor_elementInsideDefinition_returnsDefinitionGroup() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText("00_items.txt", "alpha_item = {\n    hp = 10\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hpProp = file.findElementAt(file.text.indexOf("hp"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val rule = provider.getUsageGroupingRule(project)
        val group = rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(hpProp)), UsageTarget.EMPTY_ARRAY).singleOrNull()

        assertNotNull(group)
        assertEquals("alpha_item", group!!.presentableGroupText)

        val group2 = rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(hpProp)), UsageTarget.EMPTY_ARRAY).singleOrNull()
        assertEquals(group, group2)
        assertEquals(group.hashCode(), group2!!.hashCode())
    }

    @Test
    fun getParentGroupFor_nonDefinitionOrNonScript_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/other/00_other.txt")
        val plainScript = myFixture.configureByText("00_other.txt", "plain = { hp = 10 }")
        val hpProp = plainScript.findElementAt(plainScript.text.indexOf("hp"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val cwtFile = myFixture.configureByText("plain.cwt", "a = b")

        val rule = provider.getUsageGroupingRule(project)
        assertNull(rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(hpProp)), UsageTarget.EMPTY_ARRAY).singleOrNull())
        assertNull(rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(cwtFile)), UsageTarget.EMPTY_ARRAY).singleOrNull())
    }
}
