package icu.windea.pls.lang.navigation

import com.intellij.navigation.ChooseByNameContributorEx
import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.Processor
import com.intellij.util.indexing.FindSymbolParameters
import com.intellij.util.indexing.IdFilter
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.config.CwtConfigType
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.config.util.CwtConfigManager
import icu.windea.pls.core.getCurrentProject
import icu.windea.pls.core.process
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.analysis.ParadoxAnalysisManager
import icu.windea.pls.lang.search.CwtConfigSymbolSearch

// com.intellij.ide.util.gotoByName.JavaModuleNavigationContributor

/**
 * 用于在 *随处搜索（Search Everywhere）* 中查找规则符号。
 *
 * 进行搜索时会尝试推断当前项目以及当前的游戏类型。
 */
class CwtConfigSymbolChooseByNameContributor : ChooseByNameContributorEx {
    // NOTE 3.1.1 `complex_enum` 与 `enum` 在构建索引时共用 `enum` 索引键，因此查询遍历时需要做特殊处理

    private fun getTypes(): Set<String> = buildSet {
        val settings = ChronicleSettings.getInstance().state.navigation
        if (settings.seForTypeConfigs) add(CwtConfigTypes.Type.id)
        if (settings.seForComplexEnumConfigs) add(CwtConfigTypes.Enum.id)
        if (settings.seForTriggerConfigs) add(CwtConfigTypes.Trigger.id)
        if (settings.seForEffectConfigs) add(CwtConfigTypes.Effect.id)
    }

    override fun processNames(processor: Processor<in String>, scope: GlobalSearchScope, filter: IdFilter?) {
        val types = getTypes()
        if (types.isEmpty()) return
        val project = scope.project ?: getCurrentProject() ?: return
        val gameType = ParadoxAnalysisManager.getSelectedGameType(project)
        CwtConfigSymbolSearch.search(null, types, gameType, project, scope).process p@{
            if (it.readWriteAccess != ReadWriteAccess.Write) return@p true // declarations only
            if (it.type == CwtConfigTypes.Enum.id) {
                val element = it.element ?: return@p true
                if (CwtConfigManager.getConfigType(element) != CwtConfigTypes.ComplexEnum) return@p true
            }
            val name = it.name
            processor.process(name)
        }
    }

    override fun processElementsWithName(name: String, processor: Processor<in NavigationItem>, parameters: FindSymbolParameters) {
        val types = getTypes()
        if (types.isEmpty()) return
        val nameToSearch = ChronicleChooseByNameUtil.getNameToSearch(name, parameters) // adjust name if necessary
        val project = parameters.project
        val scope = parameters.searchScope
        val gameType = ParadoxAnalysisManager.getSelectedGameType(project)
        CwtConfigSymbolSearch.search(nameToSearch, types, gameType, project, scope).process p@{
            if (it.readWriteAccess != ReadWriteAccess.Write) return@p true // declarations only
            val name = it.name
            val element = it.element ?: return@p true
            val configType = if (it.type == CwtConfigTypes.Enum.id) {
                if (CwtConfigManager.getConfigType(element) != CwtConfigTypes.ComplexEnum) return@p true
                CwtConfigTypes.ComplexEnum
            } else {
                CwtConfigType.entries.get(it.type) ?: return@p true
            }
            val navigationElement = CwtConfigNavigationElement(element, name, configType) // show correct name and icon in navigation view
            processor.process(navigationElement)
        }
    }
}
