package icu.windea.pls.lang.codeInsight.hints

import com.intellij.openapi.project.Project
import icu.windea.pls.lang.codeInsight.hints.csv.ParadoxDefinitionReferenceInfoSettingsProvider as CsvDefinitionReferenceInfoSettingsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxArrayDefineReferenceResultSettingsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefineReferenceResultSettingsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionInfoSettingsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionInjectionInfoSettingsProvider
import icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionReferenceInfoSettingsProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * 验证各声明式内嵌提示自定义设置提供器的 [com.intellij.codeInsight.hints.declarative.InlayHintsCustomSettingsProvider.isDifferentFrom] 语义。
 *
 * 任意单个设置项变更都应判定为存在差异，完全一致时应判定为无差异。
 */
class ParadoxHintsCustomSettingsProvidersTest {
    private val project: Project = Proxy.newProxyInstance(
        Project::class.java.classLoader,
        arrayOf(Project::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to Project.${method.name}")
    } as Project

    @Test
    fun definitionInfoSettingsProvider_detectsAnySingleFieldChange() {
        val provider = ParadoxDefinitionInfoSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showName = !base.showName)))
        assertTrue(provider.isDifferentFrom(project, base.copy(showSubtypes = !base.showSubtypes)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateSubtypes = base.truncateSubtypes + 1)))
    }

    @Test
    fun definitionReferenceInfoSettingsProvider_detectsAnySingleFieldChange() {
        val provider = ParadoxDefinitionReferenceInfoSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showSubtypes = !base.showSubtypes)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateSubtypes = base.truncateSubtypes + 1)))
    }

    @Test
    fun definitionInjectionInfoSettingsProvider_detectsAnySingleFieldChange() {
        val provider = ParadoxDefinitionInjectionInfoSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showSubtypes = !base.showSubtypes)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateSubtypes = base.truncateSubtypes + 1)))
    }

    @Test
    fun defineReferenceResultSettingsProvider_detectsAnySingleFieldChange() {
        val provider = ParadoxDefineReferenceResultSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showArrayValue = !base.showArrayValue)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateArrayValue = base.truncateArrayValue + 1)))
    }

    @Test
    fun arrayDefineReferenceResultSettingsProvider_detectsAnySingleFieldChange() {
        val provider = ParadoxArrayDefineReferenceResultSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showArrayValue = !base.showArrayValue)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateArrayValue = base.truncateArrayValue + 1)))
    }

    @Test
    fun csvDefinitionReferenceInfoSettingsProvider_detectsAnySingleFieldChange() {
        val provider = CsvDefinitionReferenceInfoSettingsProvider()
        val base = provider.getSettingsCopy()
        assertFalse(provider.isDifferentFrom(project, base))
        assertTrue(provider.isDifferentFrom(project, base.copy(showSubtypes = !base.showSubtypes)))
        assertTrue(provider.isDifferentFrom(project, base.copy(truncateSubtypes = base.truncateSubtypes + 1)))
    }
}
