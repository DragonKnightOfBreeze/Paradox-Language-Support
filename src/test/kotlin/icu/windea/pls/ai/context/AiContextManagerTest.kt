package icu.windea.pls.ai.context

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.model.AiTokenEstimator
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 通用 [AiContextManager] 去重、开放分区排序、预算裁剪与贡献者统计集成测试（零本地化依赖）。
 *
 * @see AiContextManager
 * @see AiContextContributor
 */
@RunWith(JUnit4::class)
class AiContextManagerTest : BasePlatformTestCase() {
    @Test
    fun collect_dedupPrioritySectionOrderingBudgetStatsAndDisabledToggle() {
        val headerSection = AiContextSection("header", order = 5)
        val bodySection = AiContextSection("body", order = 20)
        val request = BasicAiContextRequest(
            project = project,
            options = AiContextOptions(
                maxContextChars = 45,
                maxEstimatedTokens = 30,
            ),
        )

        val contributors = listOf(
            object : AiContextContributor {
                override val id = "low-priority-dup"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("a1", bodySection, "LOW_DUP_CONTENT", priority = 50, dedupKey = "shared"),
                    AiContextItem("b", bodySection, "SECOND_ITEM_TOO_LONG_TO_FIT_BUDGET_LIMIT", priority = 20),
                )
            },
            object : AiContextContributor {
                override val id = "high-priority-dup"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("a2", headerSection, "HIGH_PRIORITY_KEEP", priority = 5, dedupKey = "shared"),
                )
            },
            object : AiContextContributor {
                override val id = "disabled-contributor"
                override fun isEnabled(options: AiContextOptions) = false
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("c", headerSection, "SHOULD_NOT_RUN", priority = 1),
                )
            },
        )

        val result = runBlocking {
            AiContextManager.collect(request, contributors, AiTokenEstimator())
        }
        Assert.assertTrue(result.truncated)
        Assert.assertEquals(1, result.items.size)
        Assert.assertEquals("HIGH_PRIORITY_KEEP", result.items.single().content)
        Assert.assertEquals("HIGH_PRIORITY_KEEP", result.formatSections(headerSection))
        Assert.assertEquals("", result.formatSections(bodySection))
        Assert.assertTrue(result.totalChars <= 45)
        Assert.assertTrue(result.estimatedTokens <= 30)
        Assert.assertEquals(listOf("low-priority-dup", "high-priority-dup"), result.activeContributorIds)

        val highStat = result.contributorStats.first { it.contributorId == "high-priority-dup" }
        Assert.assertEquals(1, highStat.itemCount)
        Assert.assertEquals(1, highStat.acceptedCount)
        val lowStat = result.contributorStats.first { it.contributorId == "low-priority-dup" }
        Assert.assertEquals(2, lowStat.itemCount)
        Assert.assertEquals(0, lowStat.acceptedCount)

        val disabled = runBlocking {
            AiContextManager.collect(request.copy(options = AiContextOptions.DISABLED), contributors)
        }
        Assert.assertEquals(AiContextCollectionResult.EMPTY, disabled)
    }

    @Test
    fun collect_sortsFinalItemsBySectionOrderThenPriority() {
        val alpha = AiContextSection("alpha", order = 10)
        val beta = AiContextSection("beta", order = 30)
        val request = BasicAiContextRequest(
            project = project,
            options = AiContextOptions(maxContextChars = 500, maxEstimatedTokens = 200),
        )
        val contributor = object : AiContextContributor {
            override val id = "sorter"
            override fun isEnabled(options: AiContextOptions) = true
            override fun contribute(request: AiContextRequest) = listOf(
                AiContextItem("b1", beta, "BETA", priority = 1),
                AiContextItem("a2", alpha, "ALPHA_2", priority = 20),
                AiContextItem("a1", alpha, "ALPHA_1", priority = 10),
            )
        }

        val result = runBlocking { AiContextManager.collect(request, listOf(contributor)) }
        Assert.assertFalse(result.truncated)
        Assert.assertEquals(listOf("a1", "a2", "b1"), result.items.map { it.id })
        Assert.assertEquals("ALPHA_1\n\nALPHA_2", result.formatSections(alpha))
        Assert.assertEquals("BETA", result.formatSections(beta))
    }
}
