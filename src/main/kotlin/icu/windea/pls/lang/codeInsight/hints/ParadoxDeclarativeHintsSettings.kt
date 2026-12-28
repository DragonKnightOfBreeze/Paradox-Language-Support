package icu.windea.pls.lang.codeInsight.hints

import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import icu.windea.pls.model.constants.ChronicleConstants
import kotlinx.serialization.Serializable

// org.jetbrains.plugins.github.pullrequest.ui.filters.GHPRListPersistentSearchHistory

@Service(Service.Level.PROJECT)
@State(name = "ParadoxDeclarativeHintsSettings", storages = [Storage(ChronicleConstants.pluginSettingsFileName)])
class ParadoxDeclarativeHintsSettings : SerializablePersistentStateComponent<ParadoxDeclarativeHintsSettings.State>(State()) {
    companion object {
        @JvmStatic
        fun getInstance(project: Project): ParadoxDeclarativeHintsSettings = project.service()
    }

    var showDefinitionName: Boolean // region
        get() = state.showDefinitionName
        set(value) = run { updateState { it.copy(showDefinitionName = value) } } // endregion
    var showDefinitionSubtypes: Boolean // region
        get() = state.showDefinitionSubtypes
        set(value) = run { updateState { it.copy(showDefinitionSubtypes = value) } } // endregion
    var truncateDefinitionSubtypes: Int // region
        get() = state.truncateDefinitionSubtypes
        set(value) = run { updateState { it.copy(truncateDefinitionSubtypes = value) } } // endregion
    var showDefinitionSubtypesForReferences: Boolean // region
        get() = state.showDefinitionSubtypesForReferences
        set(value) = run { updateState { it.copy(showDefinitionSubtypesForReferences = value) } } // endregion
    var truncateDefinitionSubtypesForReferences: Int // region
        get() = state.truncateDefinitionSubtypesForReferences
        set(value) = run { updateState { it.copy(truncateDefinitionSubtypesForReferences = value) } } // endregion
    var showDefinitionSubtypesForInjections: Boolean // region
        get() = state.showDefinitionSubtypesForInjections
        set(value) = run { updateState { it.copy(showDefinitionSubtypesForInjections = value) } } // endregion
    var truncateDefinitionSubtypesForInjections: Int // region
        get() = state.truncateDefinitionSubtypesForInjections
        set(value) = run { updateState { it.copy(truncateDefinitionSubtypesForInjections = value) } } // endregion
    var showArrayValueForDefines: Boolean // region
        get() = state.showArrayValueForDefines
        set(value) = run { updateState { it.copy(showArrayValueForDefines = value) } } // endregion
    var truncateArrayValueForDefines: Int // region
        get() = state.truncateArrayValueForDefines
        set(value) = run { updateState { it.copy(truncateArrayValueForDefines = value) } } // endregion

    // NOTE 3.1.0 since IDEA-263, use kotlin-serialization `@Serializable` without `@JvmField` is feasible

    @Serializable
    data class State(
        val showDefinitionName: Boolean = true,
        val showDefinitionSubtypes: Boolean = true,
        val truncateDefinitionSubtypes: Int = -1,
        val showDefinitionSubtypesForReferences: Boolean = true,
        val truncateDefinitionSubtypesForReferences: Int = -1,
        val showDefinitionSubtypesForInjections: Boolean = true,
        val truncateDefinitionSubtypesForInjections: Int = -1,
        val showArrayValueForDefines: Boolean = true,
        val truncateArrayValueForDefines: Int = -1,
    )
}
