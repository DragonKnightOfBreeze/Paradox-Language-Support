package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.search.ParadoxComplexEnumValueSearch
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.lang.search.util.withSearchScopeType
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxComplexEnumValueSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexEnumValueSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Basic

    @Test
    fun test_ByEnumName() {
        // Arrange
        configureMarkedFile("features/index/common/grimoires/categories/00_grimoire_categories.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search(null, "grimoire_category", selector).findAll()

        // Assert
        Assert.assertEquals(setOf("elemental_art", "spirit_art", "narrative", "guide", "encyclopedia"), results.map { it.name }.toSet())
    }

    @Test
    fun test_ByName_CaseInsensitive() {
        // Arrange
        configureMarkedFile("features/index/common/empty_tome/echoes/00_echoes.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("ecclesia", "ecclesia_echo", selector).findAll()

        // Assert
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("Ecclesia", "ecclesia"), results.map { it.name }.toSet())
    }

    // endregion

    // region Config Flags

    @Test
    fun test_NestedMatch() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/01_nested_tags.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxComplexEnumValueSearch.search("physics", "mystery_tag", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        Assert.assertEquals("physics", result!!.name)
        Assert.assertEquals("mystery_tag", result.enumName)
    }

    @Test
    fun test_PerDefinition_WithDefinitionScope() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/02_per_entry.txt")

        val text = myFixture.file.text
        val alphaIndex = text.indexOf("alpha")
        Assert.assertTrue(alphaIndex >= 0)
        val contextElement = myFixture.file.findElementAt(alphaIndex + 1)!!

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, contextElement)
            .withSearchScope(GlobalSearchScope.projectScope(project))
            .withSearchScopeType("definition")
        val results = ParadoxComplexEnumValueSearch.search("alpha", "mystery_keyword", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("alpha", results.single().name)
        Assert.assertEquals("mystery_keyword", results.single().enumName)
        Assert.assertTrue(results.single().definitionElementOffset != -1)
    }

    @Test
    fun test_PerDefinition_AllDefinitions() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/02_per_entry.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("alpha", "mystery_keyword", selector).findAll()

        // Assert
        Assert.assertEquals(2, results.size)
        Assert.assertTrue(results.all { it.definitionElementOffset != -1 })
        Assert.assertEquals(2, results.map { it.definitionElementOffset }.toSet().size)
    }

    // endregion

    // region Enum Name Source

    @Test
    fun test_StartFromRootNo_ValueInBlockOnly() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("list_enum_entry", "list_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("list_enum_entry", results.single().name)
        Assert.assertEquals("list_enum", results.single().enumName)
    }

    @Test
    fun test_EnumNameAsPropertyKey() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("key_enum_entry", "key_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("key_enum_entry", results.single().name)
        Assert.assertEquals("key_enum", results.single().enumName)
    }

    // endregion

    // region Structural Constraints

    @Test
    fun test_DeepEnum_MultiLevelBlockAndFilterProperty() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("deep_enum_value", "deep_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("deep_enum_value", results.single().name)
        Assert.assertEquals("deep_enum", results.single().enumName)
    }

    @Test
    fun test_EnumNameAsPropertyValue() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("prop_value_enum_value", "prop_value_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("prop_value_enum_value", results.single().name)
        Assert.assertEquals("prop_value_enum", results.single().enumName)
    }

    @Test
    fun test_SiblingEnum_MultiPropertyConstraints() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("sibling_enum_value", "sibling_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("sibling_enum_value", results.single().name)
        Assert.assertEquals("sibling_enum", results.single().enumName)
    }

    @Test
    fun test_KeyBlockEnum_PropertyKeyWithBlockConstraint() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("key_block_enum_value", "key_block_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("key_block_enum_value", results.single().name)
        Assert.assertEquals("key_block_enum", results.single().enumName)
    }

    @Test
    fun test_MixEnum_MixedKeyValueBlock() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("mix_key", "mix_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("mix_key", results.single().name)
        Assert.assertEquals("mix_enum", results.single().enumName)
    }

    @Test
    fun test_TypeComboEnum_TypedConstraints() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("type_combo_value", "type_combo_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("type_combo_value", results.single().name)
        Assert.assertEquals("type_combo_enum", results.single().enumName)
    }

    @Test
    fun test_MultiEnum_MultipleEnumNameConfigs() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("multi_first", "multi_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("multi_first", results.single().name)
        Assert.assertEquals("multi_enum", results.single().enumName)
    }

    @Test
    fun test_ValueMixEnum_ValueEnumNameAndTypedConstraints() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("value_mix_entry", "value_mix_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("value_mix_entry", results.single().name)
        Assert.assertEquals("value_mix_enum", results.single().enumName)
    }

    // endregion

    // region Combined Features

    @Test
    fun test_CaseInsensitiveEnum_ComplexStructure() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("ci_entry", "case_insensitive_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("Ci_Entry", results.single().name)
        Assert.assertEquals("case_insensitive_enum", results.single().enumName)
    }

    @Test
    fun test_MultiLevelEnum_MultipleLevels() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("outer_entry", "multi_level_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("outer_entry", results.single().name)
        Assert.assertEquals("multi_level_enum", results.single().enumName)
    }

    @Test
    fun test_CrossLevelMixEnum_CrossLevelConstraints() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("cross_outer", "cross_level_mix_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("cross_outer", results.single().name)
        Assert.assertEquals("cross_level_mix_enum", results.single().enumName)
    }

    @Test
    fun test_CaseInsensitiveMultiEnum_ComplexAndTyped() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("ci_multi_outer", "case_insensitive_multi_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("Ci_Multi_Outer", results.single().name)
        Assert.assertEquals("case_insensitive_multi_enum", results.single().enumName)
    }

    @Test
    fun test_MultiLevelMultiEnum_MultipleLevels() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("level_a_entry", "multi_level_multi_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("level_a_entry", results.single().name)
        Assert.assertEquals("multi_level_multi_enum", results.single().enumName)
    }

    @Test
    fun test_CrossPvbEnum_CrossLevelPropertyValueBlock() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("pvb_key", "cross_pvb_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("pvb_key", results.single().name)
        Assert.assertEquals("cross_pvb_enum", results.single().enumName)
    }

    @Test
    fun test_CaseInsensitiveDeepEnum_MultipleLevels() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("ci_deep_outer", "case_insensitive_deep_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("Ci_Deep_Outer", results.single().name)
        Assert.assertEquals("case_insensitive_deep_enum", results.single().enumName)
    }

    @Test
    fun test_RepeatTypedEnum_RepeatedEnumNameAndTypedConstraints() {
        // Arrange
        configureMarkedFile("features/index/common/solved_mysteries/00_entries.txt")

        // Act
        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("repeat_first", "repeat_typed_enum", selector).findAll()

        // Assert
        Assert.assertEquals(1, results.size)
        Assert.assertEquals("repeat_first", results.single().name)
        Assert.assertEquals("repeat_typed_enum", results.single().enumName)
    }

    // endregion

    // region Grimoires

    @Test
    fun testGrimoireIndexes_FromColumn() {
        markFileInfo(gameType, "common/grimoires/indexes/00_grimoire_indexes.csv")
        myFixture.configureByFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search("ew1", "grimoire_index_id", selector).findAll()

        Assert.assertEquals(1, results.size)
        Assert.assertEquals("ew1", results.single().name)
        Assert.assertEquals("grimoire_index_id", results.single().enumName)
    }

    @Test
    fun testGrimoireIndexes_FromColumn_FindAll() {
        markFileInfo(gameType, "common/grimoires/indexes/00_grimoire_indexes.csv")
        myFixture.configureByFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxComplexEnumValueSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxComplexEnumValueSearch.search(null, "grimoire_index_id", selector).findAll()

        val magicNames = results.map { it.name }.toSet()
        assertNotEmpty(magicNames)

        val expected = setOf(
            "ew1", "ew2", "ew3", "ew4", "ew5", "ew6",
            "ee1", "ee2", "ee5", "ee6",
            "ce1", "ce2", "ce3", "ce4", "ce5", "ce6",
            "sr2", "sr5", "sr6",
            "sc3", "sc5", "sc6",
            "fg1", "fg6",
        )
        Assert.assertEquals(expected, magicNames)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
