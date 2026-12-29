package icu.windea.pls.lang.index

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxComplexEnumValueIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexEnumValueIndexTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun test_Basic_TopLevelValues() {
        // Arrange
        markFileInfo(gameType, "common/grimoires/categories/00_grimoire_categories.txt")
        myFixture.configureByFile("features/index/common/grimoires/categories/00_grimoire_categories.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("grimoire_category")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        // Assert
        val expectedNames = setOf("elemental_art", "spirit_art", "narrative", "guide", "encyclopedia")
        Assert.assertEquals(expectedNames, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "grimoire_category" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
        Assert.assertTrue(values.all { it.gameType == gameType })
    }

    @Test
    fun test_Nested_ByScalarMatch() {
        // Arrange
        markFileInfo(gameType, "common/solved_mysteries/01_nested_tags.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/01_nested_tags.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("mystery_tag")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        // Assert
        val expectedNames = setOf("physics", "engineering", "society", "computing")
        Assert.assertEquals(expectedNames, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "mystery_tag" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    // endregion

    // region Config Flags

    @Test
    fun test_CaseInsensitiveFlags() {
        // Arrange
        markFileInfo(gameType, "common/empty_tome/echoes/00_echoes.txt")
        myFixture.configureByFile("features/index/common/empty_tome/echoes/00_echoes.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("ecclesia_echo")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        // Assert
        Assert.assertEquals(listOf("Ecclesia", "ecclesia", "Dominus"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "ecclesia_echo" })
        Assert.assertTrue(values.all { it.caseInsensitive })
    }

    @Test
    fun test_PerDefinitionAndSkipParameterized() {
        // Arrange
        markFileInfo(gameType, "common/solved_mysteries/02_per_entry.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/02_per_entry.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("mystery_keyword")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        // Assert
        Assert.assertEquals(listOf("alpha", "alpha"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "mystery_keyword" })
        Assert.assertTrue(values.all { it.definitionElementOffset != -1 })
        Assert.assertEquals(2, values.map { it.definitionElementOffset }.toSet().size)
    }

    // endregion

    // region Enum Name Source

    @Test
    fun test_StartFromRootNo_ValueInBlockOnly() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("list_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("list_enum_entry"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "list_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_EnumNameAsPropertyKey() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("key_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("key_enum_entry"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "key_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    // endregion

    // region Structural Constraints

    @Test
    fun test_DeepEnum_MultiLevelBlockAndFilterProperty() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("deep_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("deep_enum_value"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "deep_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_EnumNameAsPropertyValue() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("prop_value_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("prop_value_enum_value"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "prop_value_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_SiblingEnum_MultiPropertyConstraints() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("sibling_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("sibling_enum_value"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "sibling_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_KeyBlockEnum_PropertyKeyWithBlockConstraint() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("key_block_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("key_block_enum_value"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "key_block_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_MixEnum_MixedKeyValueBlock() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("mix_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("mix_key", "mix_value", "mix_member")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "mix_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_TypeComboEnum_TypedConstraints() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("type_combo_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("type_combo_value"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "type_combo_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_MultiEnum_MultipleEnumNameConfigs() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("multi_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("multi_first", "multi_second")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "multi_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_ValueMixEnum_ValueEnumNameAndTypedConstraints() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("value_mix_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("value_mix_entry"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "value_mix_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    // endregion

    // region Combined Features

    @Test
    fun test_CaseInsensitiveEnum_ComplexStructure() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("case_insensitive_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        Assert.assertEquals(listOf("Ci_Entry"), values.map { it.name })
        Assert.assertTrue(values.all { it.enumName == "case_insensitive_enum" })
        Assert.assertTrue(values.all { it.caseInsensitive })
    }

    @Test
    fun test_MultiLevelEnum_MultipleLevels() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("multi_level_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("outer_entry", "inner_entry")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "multi_level_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_CrossLevelMixEnum_CrossLevelConstraints() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("cross_level_mix_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("cross_outer", "cross_inner")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "cross_level_mix_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_CaseInsensitiveMultiEnum_ComplexAndTyped() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("case_insensitive_multi_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("Ci_Multi_Outer", "Ci_Multi_Inner")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "case_insensitive_multi_enum" })
        Assert.assertTrue(values.all { it.caseInsensitive })
    }

    @Test
    fun test_MultiLevelMultiEnum_MultipleLevels() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("multi_level_multi_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("level_a_entry", "level_b_entry", "level_c_entry")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "multi_level_multi_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_CrossPvbEnum_CrossLevelPropertyValueBlock() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("cross_pvb_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("pvb_key", "pvb_label", "pvb_member")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "cross_pvb_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    @Test
    fun test_CaseInsensitiveDeepEnum_MultipleLevels() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("case_insensitive_deep_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("Ci_Deep_Outer", "Ci_Deep_Middle", "Ci_Deep_Inner")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "case_insensitive_deep_enum" })
        Assert.assertTrue(values.all { it.caseInsensitive })
    }

    @Test
    fun test_RepeatTypedEnum_RepeatedEnumNameAndTypedConstraints() {
        markFileInfo(gameType, "common/solved_mysteries/00_entries.txt")
        myFixture.configureByFile("features/index/common/solved_mysteries/00_entries.txt")

        val scope = GlobalSearchScope.projectScope(project)
        val key = ChronicleIndexUtil.createTypeKey("repeat_typed_enum")
        val values = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

        val expected = setOf("repeat_first", "repeat_second")
        Assert.assertEquals(expected, values.map { it.name }.toSet())
        Assert.assertTrue(values.all { it.enumName == "repeat_typed_enum" })
        Assert.assertTrue(values.all { it.definitionElementOffset == -1 })
    }

    // endregion

    // region Grimoires

    @Test
    fun testGrimoireIndexes_FromColumn() {
        markFileInfo(gameType, "common/grimoires/indexes/00_grimoire_indexes.csv")
        myFixture.configureByFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val key = ChronicleIndexUtil.createTypeKey("grimoire_index_id")
        val scope = GlobalSearchScope.projectScope(project)
        val results = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.ComplexEnumValue, key, scope).flatten()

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
        Assert.assertEquals(expected.sorted(), magicNames.sorted())
    }

    // endregion
}
