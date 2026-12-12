package icu.windea.pls.lang.usages

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
import com.intellij.usages.UsageInfo2UsageAdapter
import com.intellij.usages.UsageTarget
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationLocaleFileStructureGroupRuleProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationLocaleFileStructureGroupRuleProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxLocalisationLocaleFileStructureGroupRuleProvider()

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
    fun getParentGroupFor_elementInsideLocaleBlock_returnsLocaleGroup() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText("00_test_l_english.yml", "l_english:\n greeting: \"Hello\"")

        val locProp = file.findElementAt(file.text.indexOf("greeting"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val rule = provider.getUsageGroupingRule(project)
        val group = rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(locProp)), UsageTarget.EMPTY_ARRAY).singleOrNull()

        assertNotNull(group)
        assertEquals("l_english", group!!.presentableGroupText)

        val group2 = rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(locProp)), UsageTarget.EMPTY_ARRAY).singleOrNull()
        assertEquals(group, group2)
        assertEquals(group.hashCode(), group2!!.hashCode())
    }

    @Test
    fun getParentGroupFor_nonLocalisationElement_returnsNull() {
        val scriptFile = myFixture.configureByText("plain.txt", "a = b")
        val rule = provider.getUsageGroupingRule(project)
        assertNull(rule.getParentGroupsFor(UsageInfo2UsageAdapter(UsageInfo(scriptFile)), UsageTarget.EMPTY_ARRAY).singleOrNull())
    }
}
