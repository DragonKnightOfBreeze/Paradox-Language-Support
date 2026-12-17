package icu.windea.pls.lang.references

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.lang.psi.light.CwtConfigSymbolLightElement
import icu.windea.pls.lang.references.csv.ParadoxCsvExpressionPsiReference
import icu.windea.pls.lang.references.cwt.CwtConfigSymbolPsiReference
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CSV 与 CWT 语言 PSI 引用解析、作用域过滤与重命名测试。
 *
 * @see ParadoxCsvExpressionPsiReference
 * @see CwtConfigSymbolPsiReference
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvAndCwtPsiReferenceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region ParadoxCsvExpressionPsiReference

    @Test
    fun csvExpression_headerAndDataColumns_resolveMultiResolveQuotedRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_csv_targets.txt")
        val targetFileA = myFixture.configureByText("00_csv_targets.txt", "csv_alpha = {}") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_csv_targets.txt")
        val targetFileB = myFixture.configureByText("01_csv_targets.txt", "csv_alpha = { is_special = yes }") as ParadoxScriptFile
        val defA = targetFileA.block!!.propertyList.single()
        val defB = targetFileB.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_data.csv")
        val csvFile = myFixture.configureByText(
            "00_data.csv",
            """
            id;kind;item_ref;union_ref
            row_1;alpha;"csv_alpha";csv_alpha
            """.trimIndent(),
        ) as ParadoxCsvFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val headerItemRefCol = csvFile.header!!.columnList[2]
        val headerRef = headerItemRefCol.references.filterIsInstance<ParadoxCsvExpressionPsiReference>().single()
        assertEquals(TextRange.create(0, "item_ref".length), headerRef.rangeInElement)
        val headerResolved = headerRef.resolve()
        assertTrue(headerResolved is CwtProperty)
        assertEquals(listOf(headerResolved), headerRef.multiResolve(false).mapNotNull { it.element })

        val dataCols = csvFile.rows[0].columnList
        val enumColRef = dataCols[1].references.filterIsInstance<ParadoxCsvExpressionPsiReference>().single()
        assertTrue(enumColRef.resolve() is CwtValue)

        val itemColRef = dataCols[2].references.filterIsInstance<ParadoxCsvExpressionPsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "csv_alpha".length), itemColRef.rangeInElement)
        val resolvedItem = itemColRef.resolve() as? ParadoxScriptProperty
        assertNotNull(resolvedItem)
        val multi = itemColRef.multiResolve(false).mapNotNull { it.element }
        assertEquals(setOf(defA, defB), multi.toSet())
        assertTrue(itemColRef.isReferenceTo(resolvedItem!!))

        assertTrue(itemColRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertFalse(itemColRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))

        // union[test_union] expands to { <test_item> value[test_flag] }
        val unionColRef = dataCols[3].references.filterIsInstance<ParadoxCsvExpressionPsiReference>().single()
        assertTrue(unionColRef.canResolveFor(ParadoxReferenceConstraint.Definition))
        assertTrue(unionColRef.canResolveFor(ParadoxReferenceConstraint.DynamicValue))
        assertFalse(unionColRef.canResolveFor(ParadoxReferenceConstraint.Localisation))

        WriteCommandAction.runWriteCommandAction(project) {
            itemColRef.handleElementRename("csv_beta")
        }
        assertTrue(csvFile.text.contains("row_1;alpha;csv_beta;csv_alpha"))
    }

    @Test
    fun csvExpression_indexRowType_resolvesColumnByIndex() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_idx_target.txt")
        val targetFile = myFixture.configureByText("00_idx_target.txt", "idx_target = {}") as ParadoxScriptFile
        val targetDef = targetFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv_indexed/00_indexed.csv")
        val csvFile = myFixture.configureByText(
            "00_indexed.csv",
            """
            col_0;col_1;col_2
            row_1;beta;idx_target
            """.trimIndent(),
        ) as ParadoxCsvFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val cols = PsiTreeUtil.findChildrenOfType(csvFile.rows[0], ParadoxCsvColumn::class.java).toList()
        val itemRef = cols[2].references.filterIsInstance<ParadoxCsvExpressionPsiReference>().single()
        assertSame(targetDef, itemRef.resolve())
    }

    // endregion

    // region CwtConfigSymbolPsiReference

    @Test
    fun cwtConfigSymbol_resolveIsReferenceToQuotedRangeAndRename() {
        val cwtFile = myFixture.addFileToProject(
            "features/references/.config/core/symbol_refs.test.cwt",
            """
            types = {
                type[sym_item] = {
                    subtype[sub_sym] = {}
                    subtype[a] = {}
                    subtype[b] = {}
                }
            }
            sym_item = {
                subtype[sub_sym] = {
                    p1 = int
                }
                subtype[a&!b] = {
                    p2 = int
                }
            }
            enums = {
                enum[sym_enum] = { v1 }
            }
            holder = {
                ref_type = "<sym_item>"
                ref_subtype = <sym_item.sub_sym>
                ref_enum = enum[sym_enum]
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declKey = cwtFile.findElementAt(cwtFile.text.indexOf("type[sym_item]"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val refTypeVal = cwtFile.findElementAt(cwtFile.text.indexOf("\"<sym_item>\""))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val refSubtypeVal = cwtFile.findElementAt(cwtFile.text.indexOf("<sym_item.sub_sym>"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val refEnumVal = cwtFile.findElementAt(cwtFile.text.indexOf("enum[sym_enum]"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!

        val declRef = declKey.references.filterIsInstance<CwtConfigSymbolPsiReference>().single()
        assertEquals(TextRange.create("type[".length, "type[sym_item".length), declRef.rangeInElement)
        val declLight = declRef.resolve() as? CwtConfigSymbolLightElement
        assertNotNull(declLight)
        assertEquals("sym_item", declLight!!.name)
        assertEquals(CwtConfigTypes.Type, declLight.configType)
        assertEquals(ReadWriteAccess.Write, declLight.readWriteAccess)

        // Quoted reference `<sym_item>` inside `"..."` shifts range past opening quote and `<`
        val refTypeRef = refTypeVal.references.filterIsInstance<CwtConfigSymbolPsiReference>().single()
        assertEquals(TextRange.create(2, 2 + "sym_item".length), refTypeRef.rangeInElement)
        val refLight = refTypeRef.resolve() as? CwtConfigSymbolLightElement
        assertNotNull(refLight)
        assertEquals(ReadWriteAccess.Read, refLight!!.readWriteAccess)

        // Equality / isReferenceTo ignores readWriteAccess
        assertTrue(refTypeRef.isReferenceTo(declLight))
        assertTrue(declRef.isReferenceTo(refLight))

        // Unrelated CwtProperty / CwtPropertyKey is not treated as reference target
        val holderProp = PsiTreeUtil.findChildrenOfType(cwtFile, CwtProperty::class.java)
            .first { it.name == "holder" }
        assertFalse(refTypeRef.isReferenceTo(holderProp))
        assertFalse(refTypeRef.isReferenceTo(holderProp.propertyKey))

        val refEnumRef = refEnumVal.references.filterIsInstance<CwtConfigSymbolPsiReference>().single()
        assertEquals(CwtConfigTypes.Enum, (refEnumRef.resolve() as CwtConfigSymbolLightElement).configType)

        // Regression: `<type.subtype>` emits exactly one Type ref and one Subtype ref (no duplicate Type refs)
        val subtypeRefs = refSubtypeVal.references.filterIsInstance<CwtConfigSymbolPsiReference>()
        assertEquals(2, subtypeRefs.size)
        assertEquals(CwtConfigTypes.Type, (subtypeRefs[0].resolve() as CwtConfigSymbolLightElement).configType)
        assertEquals(CwtConfigTypes.Subtype, (subtypeRefs[1].resolve() as CwtConfigSymbolLightElement).configType)

        // Regression: `subtype[sub_sym]` and compound `subtype[a&!b]` emit Subtype Read references
        val subDeclKey = cwtFile.findElementAt(cwtFile.text.indexOf("subtype[sub_sym]"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val subDeclLight = subDeclKey.references.filterIsInstance<CwtConfigSymbolPsiReference>().single().resolve() as CwtConfigSymbolLightElement
        assertEquals(ReadWriteAccess.Write, subDeclLight.readWriteAccess)

        val subRefKey = cwtFile.findElementAt(cwtFile.text.lastIndexOf("subtype[sub_sym]"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val subRef = subRefKey.references.filterIsInstance<CwtConfigSymbolPsiReference>().single()
        assertEquals(TextRange.create("subtype[".length, "subtype[sub_sym".length), subRef.rangeInElement)
        val subRefLight = subRef.resolve() as CwtConfigSymbolLightElement
        assertEquals("sub_sym", subRefLight.name)
        assertEquals(CwtConfigTypes.Subtype, subRefLight.configType)
        assertEquals(ReadWriteAccess.Read, subRefLight.readWriteAccess)
        assertTrue(subRef.isReferenceTo(subDeclLight))

        val compoundSubKey = cwtFile.findElementAt(cwtFile.text.indexOf("subtype[a&!b]"))!!
            .let { PsiTreeUtil.getParentOfType(it, CwtStringExpressionElement::class.java, false) }!!
        val compoundSubRefs = compoundSubKey.references.filterIsInstance<CwtConfigSymbolPsiReference>()
        assertEquals(2, compoundSubRefs.size)
        assertEquals(TextRange.create("subtype[".length, "subtype[a".length), compoundSubRefs[0].rangeInElement)
        val compoundLightA = compoundSubRefs[0].resolve() as CwtConfigSymbolLightElement
        assertEquals("a", compoundLightA.name)
        assertEquals(CwtConfigTypes.Subtype, compoundLightA.configType)
        assertEquals(ReadWriteAccess.Read, compoundLightA.readWriteAccess)
        assertEquals(TextRange.create("subtype[a&!".length, "subtype[a&!b".length), compoundSubRefs[1].rangeInElement)
        val compoundLightB = compoundSubRefs[1].resolve() as CwtConfigSymbolLightElement
        assertEquals("b", compoundLightB.name)
        assertEquals(CwtConfigTypes.Subtype, compoundLightB.configType)
        assertEquals(ReadWriteAccess.Read, compoundLightB.readWriteAccess)

        WriteCommandAction.runWriteCommandAction(project) {
            refTypeRef.handleElementRename("sym_item_renamed")
        }
        assertTrue(cwtFile.text.contains("ref_type = <sym_item_renamed>"))
    }

    // endregion
}
