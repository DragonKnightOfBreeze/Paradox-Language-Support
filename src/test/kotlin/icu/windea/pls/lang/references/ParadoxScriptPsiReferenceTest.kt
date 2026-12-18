package icu.windea.pls.lang.references

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.IncorrectOperationException
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.lang.psi.ParadoxScriptedVariableReference
import icu.windea.pls.lang.psi.light.ParadoxComplexEnumValueLightElement
import icu.windea.pls.lang.psi.light.ParadoxParameterLightElement
import icu.windea.pls.lang.references.script.ParadoxDefinitionInjectionModePsiReference
import icu.windea.pls.lang.references.script.ParadoxDefinitionInjectionTargetPsiReference
import icu.windea.pls.lang.references.script.ParadoxEventNamespacePsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptConditionParameterPsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptExpressionPsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptParameterPsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptTagAwarePsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptTypeKeyPrefixPsiReference
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint
import icu.windea.pls.script.psi.ParadoxScriptConditionParameter
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 脚本语言 PSI 引用解析、作用域过滤与重命名测试。
 *
 * @see ParadoxScriptExpressionPsiReference
 * @see ParadoxScriptParameterPsiReference
 * @see ParadoxScriptConditionParameterPsiReference
 * @see ParadoxEventNamespacePsiReference
 * @see ParadoxScriptTypeKeyPrefixPsiReference
 * @see ParadoxDefinitionInjectionModePsiReference
 * @see ParadoxDefinitionInjectionTargetPsiReference
 * @see ParadoxScriptTagAwarePsiReference
 * @see ParadoxScriptedVariablePsiReference
 * @see ParadoxComplexEnumValuePsiReference
 * @see ParadoxConstrainedPsiReference
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptPsiReferenceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/references")
        markConfigDirectory("features/references/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ParadoxScriptExpressionPsiReference

    @Test
    fun scriptExpression_definition_resolveMultiResolveIsReferenceToAndQuotedRange() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_targets.txt")
        val targetFileA = myFixture.configureByText("00_targets.txt", "alpha_item = { is_special = yes }") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_targets.txt")
        val targetFileB = myFixture.configureByText("01_targets.txt", "alpha_item = {}") as ParadoxScriptFile

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/02_usage.txt")
        myFixture.configureByText(
            "02_usage.txt",
            """
            caller_item = {
                item_ref = "<caret>alpha_item"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val ref = myFixture.findReferenceAtCaret() as? ParadoxScriptExpressionPsiReference
        assertNotNull(ref)
        assertEquals(TextRange.create(1, 1 + "alpha_item".length), ref!!.rangeInElement)
        assertEquals("alpha_item", ref.canonicalText)

        val resolved = ref.resolve() as? ParadoxScriptProperty
        assertNotNull(resolved)
        assertEquals("alpha_item", resolved!!.name)

        val multiResolved = ref.multiResolve(false).mapNotNull { it.element }
        assertEquals(2, multiResolved.size)

        val defA = targetFileA.block!!.propertyList.single()
        val defB = targetFileB.block!!.propertyList.single()
        assertEquals(setOf(defA, defB), multiResolved.toSet())
        // Compatibility: propertyKey is also accepted as reference target for property definition
        assertTrue(ref.isReferenceTo(resolved))
        assertTrue(ref.isReferenceTo(resolved.propertyKey))

        WriteCommandAction.runWriteCommandAction(project) {
            ref.handleElementRename("renamed_item")
        }
        assertTrue(myFixture.file.text.contains("item_ref = renamed_item"))
    }

    @Test
    fun scriptExpression_pathReferenceRename_andCwtTargetRenameRejection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_file_target.txt")
        val targetFile = myFixture.configureByText("00_file_target.txt", "alpha_item = {}") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_file_ref.txt")
        myFixture.configureByText(
            "01_file_ref.txt",
            """
            holder_item = {
                file_ref = "<caret>00_file_target.txt"
                sa_prop = {
                    sa_flag = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val fileRef = myFixture.findReferenceAtCaret() as? ParadoxScriptExpressionPsiReference
        assertNotNull(fileRef)
        assertSame(targetFile, fileRef!!.resolve())

        WriteCommandAction.runWriteCommandAction(project) {
            fileRef.handleElementRename("02_renamed_file.txt")
        }
        assertTrue(myFixture.file.text.contains("file_ref = 02_renamed_file.txt"))

        val saKey = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxScriptPropertyKey::class.java)
            .first { it.name == "sa_prop" }
        val cwtRef = saKey.references.filterIsInstance<ParadoxScriptExpressionPsiReference>().single()
        val resolvedCwt = cwtRef.resolve()
        assertTrue(resolvedCwt is CwtProperty)
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                cwtRef.handleElementRename("other_prop")
            }
        }
    }

    // endregion

    // region Parameter & ConditionParameter

    @Test
    fun scriptParameter_resolveRangeAndRename_inScriptedTrigger() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/00_param_ref.txt")
        myFixture.configureByText(
            "00_param_ref.txt",
            $$"""
            my_param_trigger = {
                min_count = $<caret>COUNT_PARAM|5$
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val param = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptParameter>(withSelf = true)
        assertNotNull(param)
        val ref = param!!.references.filterIsInstance<ParadoxScriptParameterPsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "COUNT_PARAM".length), ref.rangeInElement)

        val resolved = ref.resolve() as? ParadoxParameterLightElement
        assertNotNull(resolved)
        assertEquals("COUNT_PARAM", resolved!!.name)
        assertEquals("scripted_trigger@my_param_trigger", resolved.contextKey)
        assertEquals(ReadWriteAccess.Read, resolved.readWriteAccess)

        WriteCommandAction.runWriteCommandAction(project) {
            ref.handleElementRename("NEW_COUNT")
        }
        assertTrue(myFixture.file.text.contains($$"$NEW_COUNT|5$"))
    }

    @Test
    fun scriptConditionParameter_resolveRenameAndCrossFileMatching() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/sub/cond_helper.txt")
        val inlineFile = myFixture.configureByText(
            "cond_helper.txt",
            $$"""
            [[<caret>SHOW_FLAG]
                is_test_flag = $SHOW_FLAG$
            ]
            """.trimIndent(),
        ) as ParadoxScriptFile

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_cond_caller.txt")
        val callerFile = myFixture.configureByText(
            "00_cond_caller.txt",
            """
            caller_item = {
                inline_script = {
                    script = "sub/cond_helper"
                    SHOW_FLAG = yes
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // Condition parameter inside inline_script resolves to light parameter element with context key `inline_script@sub/cond_helper`
        val condParam = PsiTreeUtil.findChildOfType(inlineFile, ParadoxScriptConditionParameter::class.java)!!
        val condRef = condParam.references.filterIsInstance<ParadoxScriptConditionParameterPsiReference>().single()
        assertEquals(TextRange.create(0, "SHOW_FLAG".length), condRef.rangeInElement)
        val condLight = condRef.resolve() as? ParadoxParameterLightElement
        assertNotNull(condLight)
        assertEquals("SHOW_FLAG", condLight!!.name)
        assertEquals("inline_script@sub/cond_helper", condLight.contextKey)
        assertEquals(ReadWriteAccess.Read, condLight.readWriteAccess)

        // Cross-file argument in caller resolves to equivalent ParadoxParameterLightElement (Write access)
        val argKey = PsiTreeUtil.findChildrenOfType(callerFile, ParadoxScriptPropertyKey::class.java)
            .single { it.name == "SHOW_FLAG" }
        val argRef = argKey.references.filterIsInstance<ParadoxScriptExpressionPsiReference>().single()
        val argLight = argRef.resolve() as? ParadoxParameterLightElement
        assertNotNull(argLight)
        assertEquals(ReadWriteAccess.Write, argLight!!.readWriteAccess)
        assertTrue("Condition parameter ref should match cross-file argument light element", condRef.isReferenceTo(argLight))
        assertTrue("Argument ref should match cross-file condition parameter light element", argRef.isReferenceTo(condLight))

        WriteCommandAction.runWriteCommandAction(project) {
            condRef.handleElementRename("USE_FLAG")
        }
        assertTrue(inlineFile.text.contains("[[USE_FLAG]"))
    }

    // endregion

    // region EventNamespace, TypeKeyPrefix & TagAware

    @Test
    fun eventNamespace_resolveMultiResolveQuotedRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "events/01_extra_ns.txt")
        myFixture.configureByText(
            "01_extra_ns.txt",
            """
            namespace = test_ns
            country_event = {
                id = other_ns.1
            }
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "events/00_ns_events.txt")
        myFixture.configureByText(
            "00_ns_events.txt",
            """
            namespace = test_ns
            country_event = {
                id = "<caret>test_ns.10"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val idString = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val ref = idString.references.filterIsInstance<ParadoxEventNamespacePsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "test_ns".length), ref.rangeInElement)

        val resolved = ref.resolve() as? ParadoxScriptProperty
        assertNotNull(resolved)
        assertEquals("namespace", resolved!!.name)
        assertEquals("test_ns", resolved.value)
        assertEquals("00_ns_events.txt", resolved.containingFile.name)

        // multiResolve collects both bound namespace and global matching namespace declarations
        val multi = ref.multiResolve(false).mapNotNull { it.element }
        assertEquals(2, multi.size)

        WriteCommandAction.runWriteCommandAction(project) {
            ref.handleElementRename("renamed_ns")
        }
        assertTrue(myFixture.file.text.contains("id = renamed_ns.10"))
    }

    @Test
    fun typeKeyPrefix_andTagAware_resolveRangeAndRenameRejection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_prefixed/00_prefixed.txt")
        myFixture.configureByText(
            "00_prefixed.txt",
            """
            "<caret>prefixed_tag"
            # comment between prefix and definition
            test_prefixed_entry = {
                flag = yes
            }
            "prefixed_tag"
            not_prefixed_def = {}
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val ref = myFixture.findReferenceAtCaret() as? ParadoxScriptTypeKeyPrefixPsiReference
        assertNotNull(ref)
        assertTrue(ref is ParadoxScriptTagAwarePsiReference)
        assertEquals(TextRange.create(1, 1 + "prefixed_tag".length), ref!!.rangeInElement)

        val resolved = ref.resolve()
        assertTrue(resolved is CwtValue)
        assertSame(ref.tagConfig.pointer.element, resolved)

        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                ref.handleElementRename("other_tag")
            }
        }

        // Second "prefixed_tag" precedes a property that is not a `test_prefixed_item` definition? Wait: `not_prefixed_def` is still in path `common/test_prefixed` with type_key_filter = test_prefixed_entry, so it is NOT a `test_prefixed_item`!
        val secondString = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxScriptString::class.java)
            .last { it.value == "prefixed_tag" }
        assertTrue(secondString.references.filterIsInstance<ParadoxScriptTypeKeyPrefixPsiReference>().isEmpty())
    }

    // endregion

    // region DefinitionInjection Mode & Target

    @Test
    fun definitionInjection_modeAndTarget_resolveMultiResolveQuotedRangeAndRename() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/00_base_targets.txt")
        val baseFile = myFixture.configureByText("00_base_targets.txt", "target_alpha = {}") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/01_inject_targets.txt")
        myFixture.configureByText(
            "01_inject_targets.txt",
            """
            "<caret>INJECT:target_alpha" = {
                is_special = yes
            }
            REPLACE: = {
                is_special = no
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val propKeys = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxScriptPropertyKey::class.java).toList()
        val injectKey = propKeys[0]
        val refs = injectKey.references
        val modeRef = refs.filterIsInstance<ParadoxDefinitionInjectionModePsiReference>().single()
        val targetRef = refs.filterIsInstance<ParadoxDefinitionInjectionTargetPsiReference>().single()

        assertEquals(TextRange.create(1, 1 + "INJECT".length), modeRef.rangeInElement)
        assertEquals(TextRange.create(1 + "INJECT:".length, 1 + "INJECT:target_alpha".length), targetRef.rangeInElement)

        val resolvedMode = modeRef.resolve() as? CwtValue
        assertNotNull(resolvedMode)
        assertEquals("INJECT", resolvedMode!!.value)
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                modeRef.handleElementRename("REPLACE")
            }
        }

        val expectedTarget = baseFile.block!!.propertyList.single()
        assertSame(expectedTarget, targetRef.resolve())
        assertEquals(listOf(expectedTarget), targetRef.multiResolve(false).mapNotNull { it.element })

        WriteCommandAction.runWriteCommandAction(project) {
            targetRef.handleElementRename("target_beta")
        }
        assertTrue(myFixture.file.text.contains("INJECT:target_beta"))

        // Empty target keeps only mode reference
        val emptyTargetKey = propKeys.single { it.name == "REPLACE:" }
        val emptyRefs = emptyTargetKey.references
        assertEquals(1, emptyRefs.size)
        assertTrue(emptyRefs.single() is ParadoxDefinitionInjectionModePsiReference)
    }

    // endregion

    // region ScriptedVariable & ComplexEnumValue

    @Test
    fun scriptedVariable_resolveLocalPriorityMultiResolveAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_global_vars.txt")
        val globalFile = myFixture.configureByText("00_global_vars.txt", "@shared_rate = 10") as ParadoxScriptFile

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_sv_usage.txt")
        val usageFile = myFixture.configureByText(
            "00_sv_usage.txt",
            """
            @shared_rate = 20
            @shared_rate = 30
            item_with_sv = {
                min_count = @<caret>shared_rate
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val svRefElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptedVariableReference>(withSelf = true)
        assertNotNull(svRefElement)
        val ref = svRefElement!!.references.filterIsInstance<ParadoxScriptedVariablePsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "shared_rate".length), ref.rangeInElement)

        // resolve() prefers the last local declaration in the same file
        val localVars = PsiTreeUtil.findChildrenOfType(usageFile, ParadoxScriptScriptedVariable::class.java).toList()
        val globalVar = PsiTreeUtil.findChildOfType(globalFile, ParadoxScriptScriptedVariable::class.java)!!
        assertSame(localVars.last(), ref.resolve())

        // multiResolve() collects local declarations followed by global declarations
        val multi = ref.multiResolve(false).mapNotNull { it.element }
        assertEquals(3, multi.size)
        assertTrue(localVars.all { it in multi })
        assertTrue(globalVar in multi)

        WriteCommandAction.runWriteCommandAction(project) {
            ref.handleElementRename("updated_rate")
        }
        assertTrue(myFixture.file.text.contains("@updated_rate"))
    }

    @Test
    fun complexEnumValue_writeAndReadReferences_resolveIsReferenceToAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_ce_usage.txt")
        val usageFile = myFixture.configureByText(
            "00_ce_usage.txt",
            """
            item_ce_user = {
                ce_ref = ce_alpha
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/00_enums.txt")
        myFixture.configureByText(
            "00_enums.txt",
            """
            enum_holder = {
                "<caret>ce_alpha"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val writeRef = myFixture.findReferenceAtCaret() as? ParadoxComplexEnumValuePsiReference
        assertNotNull(writeRef)
        assertEquals(TextRange.create(1, 1 + "ce_alpha".length), writeRef!!.rangeInElement)
        val writeLight = writeRef.resolve() as? ParadoxComplexEnumValueLightElement
        assertNotNull(writeLight)
        assertEquals("ce_alpha", writeLight!!.name)
        assertEquals("test_complex_enum", writeLight.enumName)
        assertEquals(ReadWriteAccess.Write, writeLight.readWriteAccess)

        val readExpr = PsiTreeUtil.findChildrenOfType(usageFile, ParadoxScriptString::class.java)
            .single { it.value == "ce_alpha" }
        val readRef = readExpr.references.filterIsInstance<ParadoxScriptExpressionPsiReference>().single()
        val readLight = readRef.resolve() as? ParadoxComplexEnumValueLightElement
        assertNotNull(readLight)
        assertEquals(ReadWriteAccess.Read, readLight!!.readWriteAccess)
        assertTrue(readRef.isReferenceTo(writeLight))
        assertTrue(writeRef.isReferenceTo(readLight))

        WriteCommandAction.runWriteCommandAction(project) {
            writeRef.handleElementRename("ce_beta")
        }
        assertTrue(myFixture.file.text.contains("ce_beta"))
    }

    // endregion

    // region ParadoxConstrainedPsiReference.canResolveFor

    @Test
    fun constrainedPsiReference_canResolveFor_filtersDirectAndExpandedUnionConfigs() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_constrained_targets.txt")
        myFixture.configureByText("00_constrained_targets.txt", "alpha_item = {}")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/00_constrained_enums.txt")
        myFixture.configureByText("00_constrained_enums.txt", "enum_holder = { ce_alpha }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_constrained_l_english.yml")
        myFixture.configureByText("00_constrained_l_english.yml", "l_english:\n loc_key:0 \"Loc\"")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_constrained.txt")
        myFixture.configureByText(
            "00_constrained.txt",
            """
            constrained_holder = {
                item_ref = alpha_item
                loc_ref = loc_key
                ce_ref = ce_alpha
                dyn_get = predefined_flag
                union_ref = alpha_item
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        fun refForKey(key: String): ParadoxConstrainedPsiReference {
            val prop = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxScriptProperty::class.java)
                .single { it.name == key }
            return prop.propertyValue!!.references.filterIsInstance<ParadoxConstrainedPsiReference>().single()
        }

        val itemRef = refForKey("item_ref")
        assertTrue(itemRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(itemRef.canResolveFor(ParadoxReferenceConstraint.Localisation))

        val locRef = refForKey("loc_ref")
        assertTrue(locRef.canResolveFor(ParadoxReferenceConstraint.Localisation))
        assertTrue(locRef.canResolveFor(ParadoxReferenceConstraint.LocalisationReference))
        assertFalse(locRef.canResolveFor(ParadoxReferenceConstraint.Definition))

        val ceRef = refForKey("ce_ref")
        assertTrue(ceRef.canResolveFor(ParadoxReferenceConstraint.ComplexEnumValue))
        assertFalse(ceRef.canResolveFor(ParadoxReferenceConstraint.Definition))

        val dynRef = refForKey("dyn_get")
        assertTrue(dynRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))
        assertFalse(dynRef.canResolveFor(ParadoxReferenceConstraint.ComplexEnumValue))

        // union[test_union] expands to { <test_item> value[test_flag] }
        val unionRef = refForKey("union_ref")
        assertTrue(unionRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertTrue(unionRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))
        assertFalse(unionRef.canResolveFor(ParadoxReferenceConstraint.Localisation))
        assertFalse(unionRef.canResolveFor(ParadoxReferenceConstraint.ComplexEnumValue))
    }

    // endregion
}
