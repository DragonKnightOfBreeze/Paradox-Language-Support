package icu.windea.pls.ai.localisation.context

import icu.windea.pls.ai.context.AiContextContributor

/**
 * 本地化上下文贡献者默认组件组合。
 */
object LocalisationAiContextContributors {
    val DEFAULT: List<AiContextContributor> = listOf(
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
