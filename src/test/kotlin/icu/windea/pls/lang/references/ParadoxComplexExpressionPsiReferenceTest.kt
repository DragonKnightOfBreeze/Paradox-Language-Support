package icu.windea.pls.lang.references

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.IncorrectOperationException
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.lang.psi.light.ParadoxDynamicValueLightElement
import icu.windea.pls.lang.resolve.complexExpression.nodes.*
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 复杂表达式节点 PSI 引用（`resolve`、`multiResolve`、`isReferenceTo`、`rangeInElement`、`handleElementRename`、`canResolveFor`）测试。
 *
 * @see ParadoxStaticScopeNode.Reference
 * @see ParadoxSystemScopeNode.Reference
 * @see ParadoxScopePrefixNode.Reference
 * @see ParadoxStaticValueFieldNode.Reference
 * @see ParadoxValueFieldPrefixNode.Reference
 * @see ParadoxStaticCommandScopeNode.Reference
 * @see ParadoxSystemCommandScopeNode.Reference
 * @see ParadoxCommandScopePrefixNode.Reference
 * @see ParadoxStaticCommandFieldNode.Reference
 * @see ParadoxCommandFieldPrefixNode.Reference
 * @see ParadoxDataSourceNode.Reference
 * @see ParadoxDynamicValueNode.Reference
 * @see ParadoxScriptValueNode.Reference
 * @see ParadoxScriptValueArgumentNameNode.Reference
 * @see ParadoxDefineNamespaceNode.Reference
 * @see ParadoxDefineVariableNode.Reference
 * @see ParadoxDatabaseObjectTypeNode.Reference
 * @see ParadoxDatabaseObjectNode.Reference
 * @see ParadoxTemplateSnippetNode.Reference
 * @see ParadoxNameFormatDefinitionNode.Reference
 * @see ParadoxNameFormatLocalisationNode.Reference
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexExpressionPsiReferenceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/references")
        markConfigDirectory("features/references/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun propertyValueString(file: ParadoxScriptFile, propName: String): ParadoxScriptString {
        return PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
            .first { it.name == propName }
            .propertyValue as ParadoxScriptString
    }

    // region ScopeField, ValueField & VariableField

    @Test
    fun scopeField_chainedAndDynamicLinkArguments_resolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_scope_targets.txt")
        val targetFile = myFixture.configureByText("00_scope_targets.txt", "alpha_item = {}") as ParadoxScriptFile
        val targetDef = targetFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_scope_field.txt")
        val file = myFixture.configureByText(
            "00_scope_field.txt",
            """
            complex_scope_holder = {
                scope_prop = "dyn_scope:alpha_item.owner"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val valueElement = propertyValueString(file, "scope_prop")
        val refs = valueElement.references
        val prefixRef = refs.filterIsInstance<ParadoxScopePrefixNode.Reference>().single()
        val dsRef = refs.filterIsInstance<ParadoxDataSourceNode.Reference>().single()
        val staticScopeRef = refs.filterIsInstance<ParadoxStaticScopeNode.Reference>().single()

        // Quoted boundaries: `"dyn_scope:alpha_item.owner"` -> offset +1 for opening quote
        assertEquals(TextRange.create(1, 1 + "dyn_scope:".length), prefixRef.rangeInElement)
        assertEquals(TextRange.create(1 + "dyn_scope:".length, 1 + "dyn_scope:alpha_item".length), dsRef.rangeInElement)
        assertEquals(TextRange.create(1 + "dyn_scope:alpha_item.".length, 1 + "dyn_scope:alpha_item.owner".length), staticScopeRef.rangeInElement)

        assertTrue(prefixRef.resolve() is CwtProperty)
        assertEquals(1, prefixRef.multiResolve(false).size)
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) { prefixRef.handleElementRename("other:") }
        }

        assertSame(targetDef, dsRef.resolve())
        assertEquals(listOf(targetDef), dsRef.multiResolve(false).mapNotNull { it.element })
        assertTrue(dsRef.isReferenceTo(targetDef))
        assertTrue(dsRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(dsRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))

        assertTrue(staticScopeRef.resolve() is CwtProperty)

        WriteCommandAction.runWriteCommandAction(project) {
            dsRef.handleElementRename("renamed_item")
        }
        assertTrue(file.text.contains("dyn_scope:renamed_item.owner"))
    }

    @Test
    fun scopeField_parenthesizedArgumentLink_resolvesNestedScopeAndStaticValueField() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/01_arg_value_field.txt")
        val file = myFixture.configureByText(
            "01_arg_value_field.txt",
            """
            complex_arg_holder = {
                value_prop = arg_scope(fleet_link).fleet_val
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val valueElement = propertyValueString(file, "value_prop")
        val refs = valueElement.references
        val prefixRef = refs.filterIsInstance<ParadoxScopePrefixNode.Reference>().single()
        val innerScopeRef = refs.filterIsInstance<ParadoxStaticScopeNode.Reference>().single()
        val valueFieldRef = refs.filterIsInstance<ParadoxStaticValueFieldNode.Reference>().single()

        assertEquals(TextRange.create(0, "arg_scope".length), prefixRef.rangeInElement)
        assertEquals(TextRange.create("arg_scope(".length, "arg_scope(fleet_link".length), innerScopeRef.rangeInElement)
        assertEquals(TextRange.create("arg_scope(fleet_link).".length, "arg_scope(fleet_link).fleet_val".length), valueFieldRef.rangeInElement)

        assertTrue(prefixRef.resolve() is CwtProperty)
        assertTrue(innerScopeRef.resolve() is CwtProperty)
        assertTrue(valueFieldRef.resolve() is CwtProperty)
    }

    @Test
    fun valueField_andVariableField_resolveDynamicPrefixAndVariableDataSource() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/02_var_field.txt")
        val file = myFixture.configureByText(
            "02_var_field.txt",
            """
            complex_var_holder = {
                value_prop = dyn_val:alpha
                var_prop = root.owner.my_custom_var
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val valueElement = propertyValueString(file, "value_prop")
        val vfPrefixRef = valueElement.references.filterIsInstance<ParadoxValueFieldPrefixNode.Reference>().single()
        val vfDsRef = valueElement.references.filterIsInstance<ParadoxDataSourceNode.Reference>().single()
        assertEquals(TextRange.create(0, "dyn_val:".length), vfPrefixRef.rangeInElement)
        assertEquals(TextRange.create("dyn_val:".length, "dyn_val:alpha".length), vfDsRef.rangeInElement)
        assertTrue(vfPrefixRef.resolve() is CwtProperty)
        assertTrue(vfDsRef.resolve() is CwtValue)

        val varElement = propertyValueString(file, "var_prop")
        val varRefs = varElement.references
        val sysRef = varRefs.filterIsInstance<ParadoxSystemScopeNode.Reference>().single()
        val ownerRef = varRefs.filterIsInstance<ParadoxStaticScopeNode.Reference>().single()
        val varDsRef = varRefs.filterIsInstance<ParadoxDataSourceNode.Reference>().single()

        assertEquals(TextRange.create(0, "root".length), sysRef.rangeInElement)
        assertEquals(TextRange.create("root.".length, "root.owner".length), ownerRef.rangeInElement)
        assertEquals(TextRange.create("root.owner.".length, "root.owner.my_custom_var".length), varDsRef.rangeInElement)

        assertTrue(sysRef.resolve() is CwtProperty)
        assertTrue(ownerRef.resolve() is CwtProperty)
        val varLight = varDsRef.resolve() as? ParadoxDynamicValueLightElement
        assertNotNull(varLight)
        assertEquals("my_custom_var", varLight!!.name)
        assertEquals(setOf("variable"), varLight.types)
        assertTrue(varDsRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))

        WriteCommandAction.runWriteCommandAction(project) {
            varDsRef.handleElementRename("renamed_var")
        }
        assertTrue(file.text.contains("var_prop = root.owner.renamed_var"))
    }

    // endregion

    // region Localisation Command

    @Test
    fun command_chainedScopesArgumentAndField_resolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_cmd_items.txt")
        val itemFile = myFixture.configureByText("00_cmd_items.txt", "cmd_alpha = {}") as ParadoxScriptFile
        val itemDef = itemFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_loc/00_cmd_sloc.txt")
        val slocFile = myFixture.configureByText(
            "00_cmd_sloc.txt",
            """
            defined_text = {
                name = GetTestTitle
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val slocDef = slocFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_cmd_l_english.yml")
        myFixture.configureByText(
            "00_cmd_l_english.yml",
            """
            l_english:
             cmd_chained:0 "[Root.GetFleet.GetCountryCap]"
             cmd_dyn_arg:0 "[GetDynItem(cmd_alpha).GetName]"
             cmd_dyn_val:0 "[the_var@root]"
             cmd_sloc:0 "[GetTestTitle]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val cmds = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxLocalisationCommandText::class.java).toList()

        // 1. Chained scopes + static field
        val chainedRefs = cmds[0].references
        val sysCmdRef = chainedRefs.filterIsInstance<ParadoxSystemCommandScopeNode.Reference>().single()
        val scopeCmdRef = chainedRefs.filterIsInstance<ParadoxStaticCommandScopeNode.Reference>().single()
        val fieldCmdRef = chainedRefs.filterIsInstance<ParadoxStaticCommandFieldNode.Reference>().single()
        assertEquals(TextRange.create(0, "Root".length), sysCmdRef.rangeInElement)
        assertEquals(TextRange.create("Root.".length, "Root.GetFleet".length), scopeCmdRef.rangeInElement)
        assertEquals(TextRange.create("Root.GetFleet.".length, "Root.GetFleet.GetCountryCap".length), fieldCmdRef.rangeInElement)
        assertTrue(sysCmdRef.resolve() is CwtProperty)
        assertTrue(scopeCmdRef.resolve() is CwtProperty)
        assertTrue(fieldCmdRef.resolve() is CwtProperty)

        // 2. Dynamic argument link in command
        val dynArgRefs = cmds[1].references
        val cmdPrefixRef = dynArgRefs.filterIsInstance<ParadoxCommandScopePrefixNode.Reference>().single()
        val cmdDsRef = dynArgRefs.filterIsInstance<ParadoxDataSourceNode.Reference>().single()
        assertEquals(TextRange.create(0, "GetDynItem".length), cmdPrefixRef.rangeInElement)
        assertEquals(TextRange.create("GetDynItem(".length, "GetDynItem(cmd_alpha".length), cmdDsRef.rangeInElement)
        assertTrue(cmdPrefixRef.resolve() is CwtProperty)
        assertSame(itemDef, cmdDsRef.resolve())

        // 3. DynamicValueNode in command (`the_var@root`)
        val dynValRefs = cmds[2].references
        val cmdDynValRef = dynValRefs.filterIsInstance<ParadoxDynamicValueNode.Reference>().single()
        val cmdDynScopeRef = dynValRefs.filterIsInstance<ParadoxSystemScopeNode.Reference>().single()
        assertEquals(TextRange.create(0, "the_var".length), cmdDynValRef.rangeInElement)
        assertEquals(TextRange.create("the_var@".length, "the_var@root".length), cmdDynScopeRef.rangeInElement)
        val cmdDynLight = cmdDynValRef.resolve() as? ParadoxDynamicValueLightElement
        assertNotNull(cmdDynLight)
        assertEquals("the_var", cmdDynLight!!.name)

        // 4. Scripted loc field (`GetTestTitle`)
        val slocRef = cmds[3].references.filterIsInstance<ParadoxDataSourceNode.Reference>().single()
        assertSame(slocDef, slocRef.resolve())

        WriteCommandAction.runWriteCommandAction(project) {
            cmdDsRef.handleElementRename("cmd_beta")
        }
        assertTrue(myFixture.file.text.contains("[GetDynItem(cmd_beta).GetName]"))
    }

    // endregion

    // region DynamicValue & ScriptValueReference

    @Test
    fun dynamicValue_resolveRangeCanResolveForAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/03_dyn_val.txt")
        val file = myFixture.configureByText(
            "03_dyn_val.txt",
            """
            complex_dyn_holder = {
                dyn_prop = "my_flag@root"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val valueElement = propertyValueString(file, "dyn_prop")
        val dynRef = valueElement.references.filterIsInstance<ParadoxDynamicValueNode.Reference>().single()
        val scopeRef = valueElement.references.filterIsInstance<ParadoxSystemScopeNode.Reference>().single()

        assertEquals(TextRange.create(1, 1 + "my_flag".length), dynRef.rangeInElement)
        assertEquals(TextRange.create(1 + "my_flag@".length, 1 + "my_flag@root".length), scopeRef.rangeInElement)

        val resolved = dynRef.resolve() as? ParadoxDynamicValueLightElement
        assertNotNull(resolved)
        assertEquals("my_flag", resolved!!.name)
        assertEquals(setOf("test_flag"), resolved.types)
        assertTrue(dynRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))
        assertTrue(dynRef.canResolveFor(ParadoxReferenceConstraint.DynamicValueReference))
        assertFalse(dynRef.canResolveFor(ParadoxReferenceConstraint.Definition))

        WriteCommandAction.runWriteCommandAction(project) {
            dynRef.handleElementRename("other_flag")
        }
        assertTrue(file.text.contains("dyn_prop = other_flag@root"))
    }

    @Test
    fun scriptValueReference_withArguments_resolveMultiResolveRangeCanResolveForAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/script_values/00_sv_defs.txt")
        val svFile = myFixture.configureByText(
            "00_sv_defs.txt",
            $$"""
            my_calc_sv = {
                base = $ARG_A$
                add = $ARG_B$
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val svDef = svFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/04_sv_ref.txt")
        val file = myFixture.configureByText(
            "04_sv_ref.txt",
            """
            complex_sv_holder = {
                value_prop = "value:my_calc_sv|ARG_A|10|ARG_B|20|"
                sv_prop = "my_calc_sv|ARG_A|10|"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val valueElement = propertyValueString(file, "value_prop")
        val refs = valueElement.references
        val vfPrefixRef = refs.filterIsInstance<ParadoxValueFieldPrefixNode.Reference>().single()
        val svRef = refs.filterIsInstance<ParadoxScriptValueNode.Reference>().single()
        val argRefs = refs.filterIsInstance<ParadoxScriptValueArgumentNameNode.Reference>()

        assertEquals(TextRange.create(1, 1 + "value:".length), vfPrefixRef.rangeInElement)
        assertEquals(TextRange.create(1 + "value:".length, 1 + "value:my_calc_sv".length), svRef.rangeInElement)
        assertSame(svDef, svRef.resolve())
        assertEquals(listOf(svDef), svRef.multiResolve(false).mapNotNull { it.element })
        assertTrue(svRef.isReferenceTo(svDef))
        assertTrue(svRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(svRef.canResolveFor(ParadoxReferenceConstraint.Parameter))

        assertEquals(2, argRefs.size)
        val argARef = argRefs[0]
        assertEquals(TextRange.create(1 + "value:my_calc_sv|".length, 1 + "value:my_calc_sv|ARG_A".length), argARef.rangeInElement)
        val argALight = argARef.resolve()
        assertNotNull(argALight)
        assertEquals("ARG_A", argALight!!.name)
        assertEquals("script_value@my_calc_sv", argALight.contextKey)
        assertEquals(ReadWriteAccess.Write, argALight.readWriteAccess)
        assertTrue(argARef.canResolveFor(ParadoxReferenceConstraint.Parameter))
        assertFalse(argARef.canResolveFor(ParadoxReferenceConstraint.Definition))

        WriteCommandAction.runWriteCommandAction(project) {
            argARef.handleElementRename("ARG_X")
        }
        assertTrue(file.text.contains("value_prop = value:my_calc_sv|ARG_X|10|ARG_B|20|"))

        val updatedSvRef = propertyValueString(file, "value_prop").references.filterIsInstance<ParadoxScriptValueNode.Reference>().single()
        WriteCommandAction.runWriteCommandAction(project) {
            updatedSvRef.handleElementRename("other_sv")
        }
        assertTrue(file.text.contains("value_prop = value:other_sv|ARG_X|10|ARG_B|20|"))

        // Direct $script_value_reference property also exposes ParadoxScriptValueNode.Reference
        val directSvRef = propertyValueString(file, "sv_prop").references.filterIsInstance<ParadoxScriptValueNode.Reference>().single()
        assertSame(svDef, directSvRef.resolve())
    }

    // endregion

    // region DefineReference & ArrayDefineReference

    @Test
    fun defineAndArrayDefine_resolveMultiResolveRangeAndRenameRejection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_test_defines.txt")
        val definesFile = myFixture.configureByText(
            "00_test_defines.txt",
            """
            NTestGroup = {
                TEST_SCALAR = 42
                TEST_ARRAY = { 10 20 30 }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val nsProp = definesFile.block!!.propertyList.single()
        val scalarProp = nsProp.block!!.propertyList[0]
        val arrayProp = nsProp.block!!.propertyList[1]

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/05_defines_ref.txt")
        val file = myFixture.configureByText(
            "05_defines_ref.txt",
            """
            complex_define_holder = {
                def_prop = "NTestGroup|TEST_SCALAR"
                arr_def_prop = "NTestGroup|TEST_ARRAY|1"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val defElement = propertyValueString(file, "def_prop")
        val defNsRef = defElement.references.filterIsInstance<ParadoxDefineNamespaceNode.Reference>().single()
        val defVarRef = defElement.references.filterIsInstance<ParadoxDefineVariableNode.Reference>().single()

        assertEquals(TextRange.create(1, 1 + "NTestGroup".length), defNsRef.rangeInElement)
        assertEquals(TextRange.create(1 + "NTestGroup|".length, 1 + "NTestGroup|TEST_SCALAR".length), defVarRef.rangeInElement)
        assertSame(nsProp, defNsRef.resolve())
        assertEquals(listOf(nsProp), defNsRef.multiResolve(false).mapNotNull { it.element })
        assertSame(scalarProp, defVarRef.resolve())
        assertEquals(listOf(scalarProp), defVarRef.multiResolve(false).mapNotNull { it.element })

        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) { defNsRef.handleElementRename("NOther") }
        }
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) { defVarRef.handleElementRename("OTHER_VAR") }
        }

        val arrElement = propertyValueString(file, "arr_def_prop")
        val arrNsRef = arrElement.references.filterIsInstance<ParadoxDefineNamespaceNode.Reference>().single()
        val arrVarRef = arrElement.references.filterIsInstance<ParadoxDefineVariableNode.Reference>().single()
        assertSame(nsProp, arrNsRef.resolve())
        assertSame(arrayProp, arrVarRef.resolve())
    }

    // endregion

    // region DatabaseObject, Template & NameFormat

    @Test
    fun databaseObject_baseSwapAndLocalisationBacked_resolveRangeCanResolveForAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/civics/00_civics.txt")
        val civicFile = myFixture.configureByText(
            "00_civics.txt",
            """
            civic_one = {
                civic_two = {
                    is_swapped = yes
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val baseCivic = civicFile.block!!.propertyList.single()
        val swapCivic = baseCivic.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_db_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_db_l_english.yml",
            """
            l_english:
             item_loc_alpha:0 "Item Alpha"
            """.trimIndent(),
        )
        val locProp = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationProperty::class.java)!!

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/06_db_obj.txt")
        val file = myFixture.configureByText(
            "06_db_obj.txt",
            """
            complex_db_holder = {
                db_prop = "civic:civic_one:civic_two"
                tags_prop = { tag_alpha }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile

        markFileInfo(ParadoxGameType.Stellaris, "localisation/01_db_ref_l_english.yml")
        myFixture.configureByText(
            "01_db_ref_l_english.yml",
            """
            l_english:
             db_loc_usage:0 "['item_loc:item_loc_alpha', 'text']"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val dbElement = propertyValueString(file, "db_prop")
        val dbRefs = dbElement.references
        val typeRef = dbRefs.filterIsInstance<ParadoxDatabaseObjectTypeNode.Reference>().single()
        val nodeRefs = dbRefs.filterIsInstance<ParadoxDatabaseObjectNode.Reference>()
        assertEquals(2, nodeRefs.size)
        val baseRef = nodeRefs[0]
        val swapRef = nodeRefs[1]

        assertEquals(TextRange.create(1, 1 + "civic".length), typeRef.rangeInElement)
        assertEquals(TextRange.create(1 + "civic:".length, 1 + "civic:civic_one".length), baseRef.rangeInElement)
        assertEquals(TextRange.create(1 + "civic:civic_one:".length, 1 + "civic:civic_one:civic_two".length), swapRef.rangeInElement)

        assertTrue(typeRef.resolve() is CwtProperty)
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) { typeRef.handleElementRename("job") }
        }

        assertSame(baseCivic, baseRef.resolve())
        assertSame(swapCivic, swapRef.resolve())
        assertTrue(baseRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(baseRef.canResolveFor(ParadoxReferenceConstraint.Localisation))

        WriteCommandAction.runWriteCommandAction(project) {
            swapRef.handleElementRename("civic_three")
        }
        assertTrue(file.text.contains("db_prop = civic:civic_one:civic_three"))

        // Localisation-backed database object inside Concept command
        val conceptExpr = PsiTreeUtil.findChildrenOfType(myFixture.file, icu.windea.pls.localisation.psi.ParadoxLocalisationExpressionElement::class.java)
            .first { it.value == "item_loc:item_loc_alpha" }
        val locDbTypeRef = conceptExpr.references.filterIsInstance<ParadoxDatabaseObjectTypeNode.Reference>().single()
        val locDbNodeRef = conceptExpr.references.filterIsInstance<ParadoxDatabaseObjectNode.Reference>().single()
        assertTrue(locDbTypeRef.resolve() is CwtProperty)
        assertSame(locProp, locDbNodeRef.resolve())
        assertTrue(locDbNodeRef.canResolveFor(ParadoxReferenceConstraint.Localisation))
        assertFalse(locDbNodeRef.canResolveFor(ParadoxReferenceConstraint.Definition))
    }

    @Test
    fun template_andNameFormat_resolveMultiResolveQuotedRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_tpl_items.txt")
        val itemFile = myFixture.configureByText("00_tpl_items.txt", "alpha_tpl = {}") as ParadoxScriptFile
        val itemDef = itemFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/name_parts/00_name_parts.txt")
        val partsFile = myFixture.configureByText("00_name_parts.txt", "test_parts_one = {}") as ParadoxScriptFile
        val partsDef = partsFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_nf_l_english.yml")
        myFixture.configureByText(
            "00_nf_l_english.yml",
            """
            l_english:
             nf_loc_key:0 "Name Part"
            """.trimIndent(),
        )
        val nfLocProp = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationProperty::class.java)!!

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/07_tpl_nf.txt")
        val file = myFixture.configureByText(
            "07_tpl_nf.txt",
            """
            complex_tpl_holder = {
                tpl_prop = "pre_alpha_tpl_post"
                tpl_prop = pre_alpha_tpl_post
                nf_prop = "{<test_parts_one>} {nf_loc_key}"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val tplProps = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
            .filter { it.name == "tpl_prop" }
        val tplElement = tplProps[0].propertyValue as ParadoxScriptString
        val unquotedTplElement = tplProps[1].propertyValue as ParadoxScriptString
        val tplRef = tplElement.references.filterIsInstance<ParadoxTemplateSnippetNode.Reference>().single()
        val unquotedTplRef = unquotedTplElement.references.filterIsInstance<ParadoxTemplateSnippetNode.Reference>().single()
        assertEquals(TextRange.create(1 + "pre_".length, 1 + "pre_alpha_tpl".length), tplRef.rangeInElement)
        assertEquals(TextRange.create("pre_".length, "pre_alpha_tpl".length), unquotedTplRef.rangeInElement)
        assertSame(itemDef, tplRef.resolve())
        assertEquals(listOf(itemDef), tplRef.multiResolve(false).mapNotNull { it.element })
        assertTrue(tplRef.isReferenceTo(itemDef))
        assertTrue(tplRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(tplRef.canResolveFor(ParadoxReferenceConstraint.Localisation))

        WriteCommandAction.runWriteCommandAction(project) {
            tplRef.handleElementRename("beta_tpl")
        }
        assertTrue(file.text.contains("tpl_prop = pre_beta_tpl_post"))

        val nfElement = propertyValueString(file, "nf_prop")
        val nfDefRef = nfElement.references.filterIsInstance<ParadoxNameFormatDefinitionNode.Reference>().single()
        val nfLocRef = nfElement.references.filterIsInstance<ParadoxNameFormatLocalisationNode.Reference>().single()
        assertEquals(TextRange.create(3, 3 + "test_parts_one".length), nfDefRef.rangeInElement)
        assertEquals(TextRange.create(1 + "{<test_parts_one>} {".length, 1 + "{<test_parts_one>} {nf_loc_key".length), nfLocRef.rangeInElement)
        assertSame(partsDef, nfDefRef.resolve())
        assertSame(nfLocProp, nfLocRef.resolve())
        assertTrue(nfDefRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertTrue(nfLocRef.canResolveFor(ParadoxReferenceConstraint.Localisation))
    }

    // endregion
}
