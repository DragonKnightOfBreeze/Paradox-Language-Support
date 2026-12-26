package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.stubs.StubIndex
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxInlineScriptUsageIndex
 * @see ParadoxInlineScriptArgumentIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineScriptIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        initConfigGroups(project, gameType) // required (depends on `macro[inline_script]` configs)
        markIntegrationTest()
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Usage Index

    @Test
    fun test_UsageIndex_DirectForm() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_direct_stellaris.test.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(ChronicleIndexKeys.InlineScriptUsage, "solved_mystery_entry", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(1, elements.size)
        val p = elements.single()
        Assert.assertEquals("inline_script", p.name)
    }

    @Test
    fun test_UsageIndex_BlockForm() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_block_stellaris.test.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(ChronicleIndexKeys.InlineScriptUsage, "solved_mystery_entry", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(1, elements.size)
        val p = elements.single()
        Assert.assertEquals("inline_script", p.name)
    }

    // endregion

    // region Argument Index

    @Test
    fun test_ArgumentIndex_BlockForm_All() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_block_stellaris.test.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(ChronicleIndexKeys.InlineScriptArgument, "solved_mystery_entry", project, scope, ParadoxScriptProperty::class.java)
        val names = elements.map { it.name }.sorted()
        Assert.assertEquals(listOf("EVENT_ID", "SOME_FLAG"), names)
    }

    // endregion

    // region Edge Cases

    @Test
    fun testEdge_UsageIndex_Parameterized_ShouldSkip() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_parameterized_stellaris.test.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(ChronicleIndexKeys.InlineScriptUsage, "solved_mystery_\$PARAM$", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(0, elements.size)
        val arguments = StubIndex.getElements(ChronicleIndexKeys.InlineScriptArgument, "solved_mystery_\$PARAM$", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(0, arguments.size)
    }

    @Test
    fun testEdge_UsageIndex_VariableRef_ShouldSkip() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_variable_ref_stellaris.test.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val elements = StubIndex.getElements(ChronicleIndexKeys.InlineScriptUsage, "solved_mystery_entry", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(0, elements.size)
        val arguments = StubIndex.getElements(ChronicleIndexKeys.InlineScriptArgument, "solved_mystery_entry", project, scope, ParadoxScriptProperty::class.java)
        Assert.assertEquals(0, arguments.size)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
