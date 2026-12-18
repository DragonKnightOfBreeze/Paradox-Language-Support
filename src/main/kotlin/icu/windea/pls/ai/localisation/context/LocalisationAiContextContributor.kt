package icu.windea.pls.ai.localisation.context

import icu.windea.pls.ai.context.AiContextContributor
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.context.AiContextRequest

/**
 * 本地化领域上下文贡献者公共契约。
 *
 * 在通用 [AiContextContributor] 之上完成 [LocalisationAiContextOptions] 与 [LocalisationAiContextRequest] 类型收敛，
 * 避免各贡献者实现类重复编写类型判断。
 *
 * @see LocalisationAiContextContributorRegistry
 */
abstract class LocalisationAiContextContributor : AiContextContributor {
    override fun isEnabled(options: AiContextOptions): Boolean {
        val locOptions = options as? LocalisationAiContextOptions ?: return false
        return isEnabled(locOptions)
    }

    override fun contribute(request: AiContextRequest): List<AiContextItem> {
        val locRequest = request as? LocalisationAiContextRequest ?: return emptyList()
        return contribute(locRequest)
    }

    protected abstract fun isEnabled(options: LocalisationAiContextOptions): Boolean

    protected abstract fun contribute(request: LocalisationAiContextRequest): List<AiContextItem>
}
