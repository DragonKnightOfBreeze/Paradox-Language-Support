package icu.windea.pls.ai.localisation.context

import icu.windea.pls.ai.localisation.context.contributors.LocalisationConceptResolutionContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationKeyNamespaceContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationMemoryContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationMetadataContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationNeighborContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationOtherLocaleContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationParameterResolutionContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationRichTextSyntaxContextContributor

/**
 * 本地化上下文贡献者默认组件组合。
 *
 * @see LocalisationAiContextContributor
 */
object LocalisationAiContextContributorRegistry {
    val entries: List<LocalisationAiContextContributor> = listOf(
        LocalisationMetadataContextContributor.DEFAULT,
        LocalisationRichTextSyntaxContextContributor.DEFAULT,
        LocalisationKeyNamespaceContextContributor.DEFAULT,
        LocalisationMemoryContextContributor.DEFAULT,
        LocalisationOtherLocaleContextContributor.DEFAULT,
        LocalisationParameterResolutionContextContributor.DEFAULT,
        LocalisationConceptResolutionContextContributor.DEFAULT,
        LocalisationNeighborContextContributor.DEFAULT,
    )
}
