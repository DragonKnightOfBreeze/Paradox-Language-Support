package icu.windea.pls.ai.localisation

import icu.windea.pls.config.config.delegated.CwtLocaleConfig

/**
 * 本地化 AI 上下文与提示词共用的语言环境显示格式化辅助。
 */
internal object LocalisationAiLocaleSupport {
    /** 将 [locale] 格式化为全仓统一的 `id (text)` 形式（当展示文本为空时回退为 `id`）。 */
    fun formatLocale(locale: CwtLocaleConfig): String {
        return locale.idWithText.ifBlank { locale.name }
    }
}
