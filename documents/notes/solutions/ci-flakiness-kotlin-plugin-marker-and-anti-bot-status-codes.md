# CI 偶发抖动治理：Kotlin 插件 marker 工件 404 与 Paradox Wikis 反爬状态码

> - 模块：构建、测试
> - 版本：`v3.1.1`
> - 日期：2026.12.02

- **[背景]** `v3.1.1` 开发期间，CI 出现两类与代码改动无关的偶发失败：依赖解析阶段的 Kotlin 插件 marker 工件 404，以及远程 URL 可达性测试遇到 Paradox Wikis 的反爬状态码。
- **[失败一：Kotlin Gradle 插件 marker 工件偶发 404]**
  - **[现象]** GitHub Actions 运行 `46263785526`（job `141349167233`）在配置阶段解析 `org.jetbrains.kotlin.jvm` 等插件时失败，报找不到插件 marker 工件。
  - **[根因]** Gradle 默认先解析插件 marker 工件（如 `org.jetbrains.kotlin.jvm:org.jetbrains.kotlin.jvm.gradle.plugin`），再由其依赖到实现模块；CI 仓库偶发返回 404 时构建直接中断。
  - **[治理]** 在 `settings.gradle.kts` 的 `pluginManagement.resolutionStrategy.eachPlugin` 中，将 Kotlin 相关插件 id 直接映射到实现模块（`kotlin-gradle-plugin`、`kotlin-allopen`、`kotlin-serialization`），绕过对 marker 工件的依赖。
  - **[兜底]** 在 `gradle.properties` 中开启 Gradle 内部仓库重试（`max.tentatives=3`、`initial.backoff=1000`），缓解一般的瞬时仓库故障。
- **[失败二：Paradox Wikis 对 CI 返回反爬状态码 427]**
  - **[现象]** GitHub Actions 运行 `46475946003`（job `142055049642`）中 `SpecialUrlServiceTest` 对 Paradox Wikis 的 URL 断言失败，响应码为 `427`。
  - **[根因]** Paradox Wikis 对自动化请求返回非标准 `427`（以及可能的 `403`、`429`、`503`），表示站点可达但请求被拦截或限流；测试把非 2xx 一律视为不可访问，导致环境相关误报。
  - **[治理]** 在测试中将 `403`、`427`、`429`、`503` 加入 `toleratedStatusCodes`，视为“站点可达但被拦截或限流”，只打印状态而不判定失败。
  - **[附带]** `checkUrl` 在 `finally` 中调用 `disconnect()`，确保并发请求后及时释放连接。
- **[注意事项]**
  - 仓库重试仅缓解瞬时失败，不能替代对真实仓库故障的排查。
  - 远程 URL 测试仍应通过 `-Dchronicle.test.include.remote=true` 显式启用，避免默认测试依赖外部网络。
  - 容忍反爬状态码只适用于可达性烟雾测试，不应放宽对 URL 拼接正确性的断言。
