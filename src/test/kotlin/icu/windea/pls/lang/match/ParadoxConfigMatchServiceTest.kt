package icu.windea.pls.lang.match

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtRowType
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxConfigMatchService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxConfigMatchServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/match_service")
        markConfigDirectory("features/match_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureScriptFile(relPath: String, text: String): ParadoxScriptFile {
        markFileInfo(ParadoxGameType.Stellaris, relPath)
        return myFixture.configureByText(relPath.substringAfterLast('/'), text) as ParadoxScriptFile
    }

    // region Type & Injection Matching

    @Test
    fun matchesType_startsWithIsCaseSensitivePrefix() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val typeConfig = configGroup.types["starts_with_item"]!!
        val file = configureScriptFile(
            "common/match_type_starts/00_starts.txt",
            """
            pre_valid = {}
            PRE_wrong_case = {}
            other_key = {}
            """.trimIndent(),
        )
        val props = file.block!!.propertyList
        val path = ParadoxPath.resolve("common/match_type_starts/00_starts.txt")

        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "pre_valid"), props[0], typeConfig))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "PRE_wrong_case"), props[1], typeConfig))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "other_key"), props[2], typeConfig))
    }

    @Test
    fun matchesType_typeKeyRegexFiltersByRegex() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val typeConfig = configGroup.types["regex_item"]!!
        val file = configureScriptFile(
            "common/match_type_regex/00_regex.txt",
            """
            reg_123 = {}
            reg_abc = {}
            """.trimIndent(),
        )
        val props = file.block!!.propertyList
        val path = ParadoxPath.resolve("common/match_type_regex/00_regex.txt")

        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "reg_123"), props[0], typeConfig))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "reg_abc"), props[1], typeConfig))
    }

    @Test
    fun matchesType_typeKeyFilterIncludeAndExcludeCaseInsensitive() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val includeType = configGroup.types["filter_include_item"]!!
        val excludeType = configGroup.types["filter_exclude_item"]!!

        val incFile = configureScriptFile("common/match_type_filter/00_inc.txt", "INC_A = {}\nother = {}")
        val incPath = ParadoxPath.resolve("common/match_type_filter/00_inc.txt")
        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, incPath, "INC_A"), incFile.block!!.propertyList[0], includeType))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, incPath, "other"), incFile.block!!.propertyList[1], includeType))

        val excFile = configureScriptFile("common/match_type_filter_ex/00_exc.txt", "BLOCKED_KEY = {}\nallowed_key = {}")
        val excPath = ParadoxPath.resolve("common/match_type_filter_ex/00_exc.txt")
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, excPath, "BLOCKED_KEY"), excFile.block!!.propertyList[0], excludeType))
        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, excPath, "allowed_key"), excFile.block!!.propertyList[1], excludeType))
    }

    @Test
    fun matchesType_nameFieldChecksPossibleTypeKeysFromSubtypes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val typeConfig = configGroup.types["name_field_sub_item"]!!
        val file = configureScriptFile("common/match_name_field/00_nf.txt", "allowed_key = {}\nother_key = {}")
        val path = ParadoxPath.resolve("common/match_name_field/00_nf.txt")

        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "allowed_key"), file.block!!.propertyList[0], typeConfig))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, path, "other_key"), file.block!!.propertyList[1], typeConfig))
    }

    @Test
    fun matchesTypeFast_skipRootKeyMultiLevelAndWildcardAndEmptyMismatch() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val typeConfig = configGroup.types["root_skip_item"]!!
        val path = ParadoxPath.resolve("common/match_skip_root/00_skip.txt")

        val nestedCtx = CwtTypeConfigMatchContext(configGroup, path, "my_def", lazyRootKeys = lazyOf(listOf("wrapper", "sub_a")))
        val wildcardCtx = CwtTypeConfigMatchContext(configGroup, path, "my_def", lazyRootKeys = lazyOf(listOf("anything")))
        val emptyRootCtx = CwtTypeConfigMatchContext(configGroup, path, "my_def", lazyRootKeys = lazyOf(emptyList()))
        val wrongNestedCtx = CwtTypeConfigMatchContext(configGroup, path, "my_def", lazyRootKeys = lazyOf(listOf("wrapper", "other")))

        assertNull(ParadoxConfigMatchService.matchesTypeFast(nestedCtx, typeConfig))
        assertNull(ParadoxConfigMatchService.matchesTypeFast(wildcardCtx, typeConfig))
        assertEquals(false, ParadoxConfigMatchService.matchesTypeFast(emptyRootCtx, typeConfig))
        assertEquals(false, ParadoxConfigMatchService.matchesTypeFast(wrongNestedCtx, typeConfig))
    }

    @Test
    fun matchesTypeFast_typeKeyPrefixAwareMatchesOrRejectsPrefix() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val prefixedType = configGroup.types["prefix_item"]!!
        val plainType = configGroup.types["plain_prefix_item"]!!
        val path = ParadoxPath.resolve("common/match_prefix/00_prefix.txt")

        val withPrefix = CwtTypeConfigMatchContext(configGroup, path, "k", lazyTypeKeyPrefix = lazyOf("PREF_"))
        val withoutPrefix = CwtTypeConfigMatchContext(configGroup, path, "k", lazyTypeKeyPrefix = lazyOf(null))

        assertNull(ParadoxConfigMatchService.matchesTypeFast(withPrefix, prefixedType))
        assertEquals(false, ParadoxConfigMatchService.matchesTypeFast(withoutPrefix, prefixedType))
        assertEquals(false, ParadoxConfigMatchService.matchesTypeFast(withPrefix, plainType))
        assertNull(ParadoxConfigMatchService.matchesTypeFast(withoutPrefix, plainType))
    }

    @Test
    fun matchesType_typePerFileAndDeclarationBlockCheck() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val fileType = configGroup.types["file_item"]!!
        val blockType = configGroup.types["block_expect_item"]!!

        val perFile = configureScriptFile("common/match_per_file/00_file.txt", "key = val")
        val perFilePath = ParadoxPath.resolve("common/match_per_file/00_file.txt")
        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, perFilePath, "00_file"), perFile, fileType))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, perFilePath, "key"), perFile.block!!.propertyList[0], fileType))

        val blockFile = configureScriptFile("common/match_block/00_block.txt", "item_block = { value = 1 }\nitem_scalar = yes\nincomplete = ")
        val blockPath = ParadoxPath.resolve("common/match_block/00_block.txt")
        val blockProps = blockFile.block!!.propertyList
        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, blockPath, "item_block"), blockProps[0], blockType))
        assertFalse(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, blockPath, "item_scalar"), blockProps[1], blockType))
        // Property without value yet stops early at `propertyValue == null` without failing declaration block expectation.
        assertTrue(ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext(configGroup, blockPath, "incomplete"), blockProps[2], blockType))
    }

    @Test
    fun matchesTypeForInjection_checksCapabilityRestrictionsAndTypePerFile() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        assertTrue(ParadoxConfigMatchService.canApplyForInjection(configGroup.types["starts_with_item"]!!))
        assertFalse(ParadoxConfigMatchService.canApplyForInjection(configGroup.types["root_skip_item"]!!))
        assertFalse(ParadoxConfigMatchService.canApplyForInjection(configGroup.types["filter_include_item"]!!))
        assertFalse(ParadoxConfigMatchService.canApplyForInjection(configGroup.types["prefix_item"]!!))

        val injPath = ParadoxPath.resolve("common/match_type_starts/00_inj.txt")
        val matched = ParadoxConfigMatchService.getMatchedTypeConfigForInjection(CwtTypeConfigMatchContext(configGroup, injPath, "pre_injected"))
        assertEquals("starts_with_item", matched?.name)

        val perFilePath = ParadoxPath.resolve("common/match_per_file/00_file.txt")
        assertNull(ParadoxConfigMatchService.getMatchedTypeConfigForInjection(CwtTypeConfigMatchContext(configGroup, perFilePath, "00_file")))
    }

    // endregion

    // region Subtype Matching

    @Test
    fun getFastMatchedSubtypeConfigs_handlesStartsWithRegexFilterAndOnlyIfNot() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val composite = configGroup.types["composite_item"]!!

        assertEquals(
            listOf("fast_starts", "fast_regex"),
            ParadoxConfigMatchService.getFastMatchedSubtypeConfigs(composite, "fast_reg_01").map { it.name },
        )
        assertEquals(
            listOf("fast_starts", "fast_filter"),
            ParadoxConfigMatchService.getFastMatchedSubtypeConfigs(composite, "fast_only").map { it.name },
        )
        assertEquals(
            listOf("fast_excl"),
            ParadoxConfigMatchService.getFastMatchedSubtypeConfigs(composite, "slow_item").map { it.name },
        )
    }

    @Test
    fun matchesSubtype_nestedBlockChecksBlockPropertiesRatherThanDefinitionProperties() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val composite = configGroup.types["composite_item"]!!
        val nestedSub = composite.subtypes["nested_block_sub"]!!

        val file = configureScriptFile(
            "common/composite_items/00_nested.txt",
            """
            valid_nested = {
                tier = 1
                details = {
                    tier = 2
                    enabled = yes
                }
            }
            distractor_on_root_only = {
                tier = 1
                details = {
                    wrong = nope
                }
            }
            """.trimIndent(),
        )
        val validProp = file.block!!.propertyList[0]
        val invalidNestedProp = file.block!!.propertyList[1]

        assertTrue(
            ParadoxConfigMatchService.matchesSubtype(
                CwtSubtypeConfigMatchContext(configGroup, emptyList(), "valid_nested"),
                validProp,
                nestedSub,
            ),
        )
        // Regression guard for ParadoxConfigMatchService.matchesPropertiesForSubtype:
        // top-level `tier = 1` must not satisfy nested `details = { tier = int }` when `details` lacks `tier`.
        assertFalse(
            ParadoxConfigMatchService.matchesSubtype(
                CwtSubtypeConfigMatchContext(configGroup, emptyList(), "distractor_on_root_only"),
                invalidNestedProp,
                nestedSub,
            ),
        )
    }

    @Test
    fun matchesSubtype_nestedAliasAndSingleAlias() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val composite = configGroup.types["composite_item"]!!
        val aliasSub = composite.subtypes["alias_and_sa_sub"]!!

        val file = configureScriptFile(
            "common/composite_items/00_alias_sa.txt",
            """
            with_valid_alias = {
                rule_flag = yes
                meta = { tag = ok }
            }
            with_bad_sa = {
                rule_flag = yes
                meta = { wrong = nope }
            }
            """.trimIndent(),
        )
        val validProp = file.block!!.propertyList[0]
        val badSaProp = file.block!!.propertyList[1]

        assertTrue(ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext(configGroup, emptyList(), "with_valid_alias"), validProp, aliasSub))
        assertFalse(ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext(configGroup, emptyList(), "with_bad_sa"), badSaProp, aliasSub))
    }

    @Test
    fun matchesSubtype_valuesAndCardinalityConstraints() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val composite = configGroup.types["composite_item"]!!
        val valuesSub = composite.subtypes["values_sub"]!!

        val file = configureScriptFile(
            "common/composite_items/00_values.txt",
            """
            one_val = { val_a }
            empty_val = {}
            """.trimIndent(),
        )
        val oneVal = file.block!!.propertyList[0]
        val emptyVal = file.block!!.propertyList[1]

        assertTrue(ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext(configGroup, emptyList(), "one_val"), oneVal, valuesSub))
        assertFalse(ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext(configGroup, emptyList(), "empty_val"), emptyVal, valuesSub))
        // Ensure definitionInfo picks up fast subtypes as well.
        val validNested = configureScriptFile("common/composite_items/00_definfo.txt", "<caret>fast_item = { v1 }").block!!.propertyList[0]
        assertTrue("fast_starts" in validNested.definitionInfo!!.subtypes)
    }

    // endregion

    // region Complex Enum Matching

    @Test
    fun matchesComplexEnum_startFromRootWithSiblingPropertiesAndNestedBlock() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val rootEnum = configGroup.complexEnums["root_enum"]!!
        val path = ParadoxPath.resolve("common/ce_root/00_ce.txt")
        val ctx = CwtComplexEnumConfigMatchContext(configGroup, path)

        val file = configureScriptFile(
            "common/ce_root/00_ce.txt",
            """
            valid_entry = {
                level = 3
                nested = { kind = crystal }
                flag_tag
            }
            missing_nested_entry = {
                level = 3
                flag_tag
            }
            wrapper = {
                nested_disallowed = {
                    level = 3
                    nested = { kind = crystal }
                    flag_tag
                }
            }
            """.trimIndent(),
        )
        val props = file.block!!.propertyList
        assertTrue(ParadoxConfigMatchService.matchesComplexEnum(ctx, props[0].propertyKey, rootEnum))
        assertFalse(ParadoxConfigMatchService.matchesComplexEnum(ctx, props[1].propertyKey, rootEnum))
        val nonRootKey = props[2].block!!.propertyList[0].propertyKey
        assertFalse(ParadoxConfigMatchService.matchesComplexEnum(ctx, nonRootKey, rootEnum))
    }

    @Test
    fun matchesComplexEnum_nestedWrapperWithSiblingConstraintAndRhsEnumName() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val nestedEnum = configGroup.complexEnums["nested_enum"]!!
        val path = ParadoxPath.resolve("common/ce_nested/00_ce.txt")

        val file = configureScriptFile(
            "common/ce_nested/00_ce.txt",
            """
            wrapper_def = {
                container_a = {
                    tag = some_tag
                    id = <caret>enum_member_1
                }
            }
            at_root_container = {
                tag = some_tag
                id = enum_at_root_disallowed
            }
            deep_wrapper = {
                level_1 = {
                    container_b = {
                        tag = some_tag
                        id = too_deep_member
                    }
                }
            }
            """.trimIndent(),
        )
        val validValue = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptString>(withSelf = true)!!
        assertEquals(nestedEnum, ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext(configGroup, path), validValue))

        val props = file.block!!.propertyList
        val rootContainerValue = props[1].block!!.propertyList[1].propertyValue as ParadoxScriptString
        assertFalse(ParadoxConfigMatchService.matchesComplexEnum(CwtComplexEnumConfigMatchContext(configGroup, path), rootContainerValue, nestedEnum))

        val tooDeepValue = props[2].block!!.propertyList[0].block!!.propertyList[0].block!!.propertyList[1].propertyValue as ParadoxScriptString
        assertFalse(ParadoxConfigMatchService.matchesComplexEnum(CwtComplexEnumConfigMatchContext(configGroup, path), tooDeepValue, nestedEnum))
    }

    // endregion

    // region CSV Row & File-Level Matching

    @Test
    fun rowConfig_matchesKeyedAndIndexedColumns() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val keyedPath = ParadoxPath.resolve("common/csv_keyed/table.csv")
        val keyedRow = ParadoxConfigMatchService.getMatchedRowConfig(CwtRowConfigMatchContext(configGroup, keyedPath))!!
        assertEquals("keyed_row", keyedRow.name)
        assertEquals(CwtRowType.Key, keyedRow.type)

        val headers = listOf("col_b", "col_a")
        assertEquals("col_b", ParadoxConfigMatchService.getColumnConfig(keyedRow, headers, 0)?.key)
        assertEquals("col_a", ParadoxConfigMatchService.getColumnConfig(keyedRow, headers, 1)?.key)
        assertNull(ParadoxConfigMatchService.getColumnConfig(keyedRow, headers, 2))
        assertNull(ParadoxConfigMatchService.getColumnConfig(keyedRow, headers, -1))
        assertNull(ParadoxConfigMatchService.getColumnConfig(keyedRow, listOf("unknown_col"), 0))

        val indexedPath = ParadoxPath.resolve("common/csv_indexed/table.csv")
        val indexedRow = ParadoxConfigMatchService.getMatchedRowConfig(CwtRowConfigMatchContext(configGroup, indexedPath))!!
        assertEquals("indexed_row", indexedRow.name)
        assertEquals(CwtRowType.Index, indexedRow.type)
        assertEquals("first_col", ParadoxConfigMatchService.getColumnConfig(indexedRow, listOf("ignored_0", "ignored_1"), 0)?.key)
        assertEquals("second_col", ParadoxConfigMatchService.getColumnConfig(indexedRow, listOf("ignored_0", "ignored_1"), 1)?.key)
    }

    @Test
    fun isMatchedOnFileLevel_checksScriptAndCsvPaths() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val scriptFile = configureScriptFile("common/match_type_starts/00_s.txt", "")
        assertTrue(ParadoxConfigMatchService.isMatchedOnFileLevel(scriptFile, configGroup, ParadoxPath.resolve("common/match_type_starts/00_s.txt")))
        assertTrue(ParadoxConfigMatchService.isMatchedOnFileLevel(scriptFile, configGroup, ParadoxPath.resolve("common/ce_root/00_ce.txt")))
        assertFalse(ParadoxConfigMatchService.isMatchedOnFileLevel(scriptFile, configGroup, ParadoxPath.resolve("common/unmatched_dir/00_none.txt")))

        markFileInfo(ParadoxGameType.Stellaris, "common/csv_keyed/00_table.csv")
        val csvFile = myFixture.configureByText("00_table.csv", "col_a;col_b\n1;x") as ParadoxCsvFile
        assertTrue(ParadoxConfigMatchService.isMatchedOnFileLevel(csvFile, configGroup, ParadoxPath.resolve("common/csv_keyed/00_table.csv")))
        assertFalse(ParadoxConfigMatchService.isMatchedOnFileLevel(csvFile, configGroup, ParadoxPath.resolve("common/csv_unknown/00_table.csv")))
    }

    // endregion
}
