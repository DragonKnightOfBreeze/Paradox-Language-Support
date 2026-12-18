package icu.windea.pls.config

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtConfigService
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.config.manipulation.CwtConfigManipulationService
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.ep.config.config.CwtConfigPostProcessor
import icu.windea.pls.ep.config.config.CwtInjectConfigPostProcessor
import icu.windea.pls.ep.config.config.CwtInjectedConfigProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleStrings
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicBoolean

/**
 * @see CwtConfigService
 * @see CwtConfigPostProcessor
 * @see CwtInjectConfigPostProcessor
 * @see CwtInjectedConfigProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigInjectionTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    // region Basic & Edge Cases

    @Test
    fun testInjection_appendsIntoPopulatedBlockAndUpdatesParentChain() {
        val context = prepareStandardInjection()
        val p = context.targetProps.getValue("target_block")
        val children = p.properties.orEmpty()

        assertEquals(listOf("existing", "injected1", "injected2"), children.map { it.key })
        assertEquals("0", children[0].value)
        assertInjectedCopy(children[1], "1", p, context.sourceChildren.getValue("injected1"), context.sourceFile.name)
        assertInjectedCopy(children[2], "2", p, context.sourceChildren.getValue("injected2"), context.sourceFile.name)
    }

    @Test
    fun testInjection_populatesEmptyBlockAndPreservesSourcePointers() {
        val context = prepareStandardInjection()
        val p = context.targetProps.getValue("empty_target")
        val children = p.properties.orEmpty()

        assertEquals(listOf("injected1", "injected2"), children.map { it.key })
        assertInjectedCopy(children[0], "1", p, context.sourceChildren.getValue("injected1"), context.sourceFile.name)
        assertInjectedCopy(children[1], "2", p, context.sourceChildren.getValue("injected2"), context.sourceFile.name)
    }

    @Test
    fun testInjection_leavesUnmatchedTargetUnchanged() {
        val context = prepareStandardInjection()
        val p = context.targetProps.getValue("unmatched_target")
        val existing = p.properties.orEmpty().single()

        assertEquals("existing", existing.key)
        assertEquals("0", existing.value)
    }

    @Test
    fun testInjection_skipsNonBlockTargetProperty() {
        val context = prepareStandardInjection()
        val p = context.targetProps.getValue("non_block")

        assertEquals("1", p.value)
        assertNull(p.configs)
        assertEquals("common/test/injection_source.cwt@injected_group/*", p.optionMetadata.inject)
    }

    @Test
    fun testInjection_appendsDuplicateKeysWithoutDeduplication() {
        val context = prepareStandardInjection()
        val p = context.targetProps.getValue("duplicate_target")
        val children = p.properties.orEmpty()

        assertEquals(listOf("injected1", "injected1", "injected2"), children.map { it.key })
        assertEquals("0", children[0].value)
        assertEquals("1", children[1].value)
        assertEquals("2", children[2].value)
        children.forEach { assertSame(p, it.parentConfig) }
        assertEquals(context.targetFile.name, children[0].pointer.element!!.containingFile.name)
        assertEquals(context.sourceFile.name, children[1].pointer.element!!.containingFile.name)
        assertEquals(context.sourceFile.name, children[2].pointer.element!!.containingFile.name)
    }

    @Test
    fun testInjection_injectsIntoTopLevelEmptyBlockValue() {
        val context = prepareStandardInjection()
        val v = context.targetFileConfig.values.single()

        assertEquals(ChronicleStrings.blockFolder, v.value)
        assertNotNull(v.configs)
        assertTrue(v.configs!!.isNotEmpty())
        assertTrue(v.properties.orEmpty().isNotEmpty())
        assertNull(v.parentConfig)
        assertEquals(context.targetFile.name, v.pointer.element!!.containingFile.name)
        assertEquals("common/test/injection_source.cwt@injected_group/*", v.optionMetadata.inject)
    }

    // endregion

    // region Recursion Guard

    @Test
    fun testInjection_deepRecursive_ignored() {
        val recursionPrevented = AtomicBoolean(false)
        val provider = object : CwtInjectedConfigProvider {
            override fun injectConfigs(parentConfig: CwtMemberConfig<*>, containerConfig: CwtMemberConfig<*>, configs: MutableList<CwtMemberConfig<*>>): Boolean {
                val r = CwtConfigManipulationService.deepCopyConfigs(containerConfig)
                if (r == emptyList<CwtMemberConfig<*>>()) recursionPrevented.set(true)
                return false
            }
        }
        CwtInjectedConfigProvider.EP_NAME.point.registerExtension(provider, testRootDisposable)

        myFixture.configureByFile("features/config/injection_deep_recursive_source.test.cwt")
        val sourceFile = myFixture.file as CwtFile
        myFixture.configureByFile("features/config/injection_deep_recursive_target.test.cwt")
        val targetFile = myFixture.file as CwtFile

        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val sourcePath = "common/test/injection_deep_recursive_source.cwt"
        val targetPath = "common/test/injection_deep_recursive_target.cwt"
        configGroup.initializer.fileConfigs[sourcePath] = CwtFileConfig.resolve(sourceFile, configGroup, sourcePath)
        val targetFileConfig = CwtFileConfig.resolve(targetFile, configGroup, targetPath)
        configGroup.initializer.fileConfigs[targetPath] = targetFileConfig

        runConfigPostProcessActions(configGroup)

        assertTrue(recursionPrevented.get())
        val children = targetFileConfig.properties.associateBy { it.key }.getValue("deep_target").properties.orEmpty()
        assertEquals(listOf("existing", "deep_node"), children.map { it.key })
        assertEquals("0", children[0].value)
        val a = children[1].properties.orEmpty().single()
        assertEquals("a", a.key)
        assertEquals("1", a.value)
    }

    @Test
    fun testInjection_recursive_ignored() {
        myFixture.configureByFile("features/config/injection_recursive_a.test.cwt")
        val fileA = myFixture.file as CwtFile
        myFixture.configureByFile("features/config/injection_recursive_b.test.cwt")
        val fileB = myFixture.file as CwtFile
        myFixture.configureByFile("features/config/injection_recursive_target.test.cwt")
        val fileTarget = myFixture.file as CwtFile

        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val pathA = "common/test/injection_recursive_a.cwt"
        val pathB = "common/test/injection_recursive_b.cwt"
        val pathTarget = "common/test/injection_recursive_target.cwt"
        configGroup.initializer.fileConfigs[pathA] = CwtFileConfig.resolve(fileA, configGroup, pathA)
        configGroup.initializer.fileConfigs[pathB] = CwtFileConfig.resolve(fileB, configGroup, pathB)
        val configTarget = CwtFileConfig.resolve(fileTarget, configGroup, pathTarget)
        configGroup.initializer.fileConfigs[pathTarget] = configTarget

        runConfigPostProcessActions(configGroup)

        val children = configTarget.properties.single { it.key == "cycle_target" }.properties.orEmpty()
        assertEquals(1, children.size)
        assertEquals("existing", children.single().key)
        assertEquals("0", children.single().value)
    }

    // endregion

    private data class InjectionContext(
        val sourceFile: CwtFile,
        val targetFile: CwtFile,
        val targetFileConfig: CwtFileConfig,
        val sourceChildren: Map<String, CwtPropertyConfig>,
        val targetProps: Map<String, CwtPropertyConfig>,
    )

    private fun prepareStandardInjection(): InjectionContext {
        myFixture.configureByFile("features/config/injection_source.test.cwt")
        val sourceFile = myFixture.file as CwtFile
        myFixture.configureByFile("features/config/injection_target.test.cwt")
        val targetFile = myFixture.file as CwtFile

        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val sourceFilePath = "common/test/injection_source.cwt"
        val targetFilePath = "common/test/injection_target.cwt"
        val sourceFileConfig = CwtFileConfig.resolve(sourceFile, configGroup, sourceFilePath)
        val targetFileConfig = CwtFileConfig.resolve(targetFile, configGroup, targetFilePath)
        configGroup.initializer.fileConfigs[sourceFilePath] = sourceFileConfig
        configGroup.initializer.fileConfigs[targetFilePath] = targetFileConfig

        runConfigPostProcessActions(configGroup)

        val sourceChildren = sourceFileConfig.properties.single { it.key == "injected_group" }.properties.orEmpty().associateBy { it.key }
        val targetProps = targetFileConfig.properties.associateBy { it.key }
        return InjectionContext(sourceFile, targetFile, targetFileConfig, sourceChildren, targetProps)
    }

    private fun assertInjectedCopy(
        actual: CwtPropertyConfig,
        expectedValue: String,
        expectedParent: CwtPropertyConfig,
        sourceOriginal: CwtPropertyConfig,
        expectedSourceFileName: String,
    ) {
        assertEquals(expectedValue, actual.value)
        assertSame(expectedParent, actual.parentConfig)
        assertNotSame(sourceOriginal, actual)
        assertEquals(expectedSourceFileName, actual.pointer.element!!.containingFile.name)
    }

    private fun runConfigPostProcessActions(configGroup: CwtConfigGroup) {
        val configPostProcessActions = configGroup.initializer.configPostProcessActions
        while (configPostProcessActions.isNotEmpty()) {
            val action = configPostProcessActions.removeAt(0)
            action.run()
        }
    }
}
