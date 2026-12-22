# 问题解决与避坑手册

## 概述

本目录记录开发途中发现的、需要进一步研究与记录的各类问题排查技巧、构建配置方案与规避指南。通常涉及外部开发环境、第三方库冲突或特定 DSL 的技术陷阱与应对方案。

## 格式说明

笔记中应当包含必要的元数据，例如：模块、标签、版本、日期、状态，等等。

示例如下：

```markdown
# （一级标题）

> - 模块：后端
> - 版本：v3.0.0
> - 日期：2026.01.01
> - 状态：已归档

（笔记内容）
```

## 目录索引

### 构建

- [依赖处理](solutions/dependency-handling.md)
- [`verifyPluginSignature` 显示 `NO-SOURCE`（未找到可校验的签名包）](solutions/gradle-verify-plugin-signature-show-no-source.md)
- [`signPlugin` 抛出 NPE：`PrivateKeyUtils.loadKeyPair`（密钥/证书内容格式不正确）](solutions/gradle-sign-plugin-npe.md)
- [Gradle Download 插件下载失败：`SSLHandshakeException / PKIX path building failed`](solutions/gradle-download-ssl-handshake-failure.md)
- [CI 偶发抖动治理：Kotlin 插件 marker 工件 404 与 Paradox Wikis 反爬状态码（2026-12-02）](solutions/ci-flakiness-kotlin-plugin-marker-and-anti-bot-status-codes.md)
- [CI 偶发抖动治理：AWS Runner 访问 Maven Central 限流与 `:buildSrc:compileKotlin` 解析失败（2026-12-15）](solutions/ci-flakiness-maven-central-aws-runners.md)
- [CI 偶发抖动治理：内联脚本重解析与修改追踪器异步刷新竞态（2026-12-16）](solutions/ci-flakiness-file-change-collector-tracker-race.md)
- [平台不再提供 Jackson 导致 IDEA 2026.3 EAP 兼容性问题（迁移到 kotlinx-serialization）（2026-09-30）](solutions/jackson-removal-in-idea-2026-3-eap.md)
- [`StatefulPresentation` 被标记为内部 API 导致 IDEA 2026.3 兼容性问题（改用 `BasePresentation` 自定义实现）（2026-11-03）](solutions/stateful-presentation-internal-in-idea-2026-3.md)

### 前端（参考文档）

- [如何为 gradlew 配置代理](solutions/gradle-proxy-setup.md)
- [VuePress `docs:dev` 启动失败（Vite 7 与 Node 版本不兼容，crypto.hash is not a function）](solutions/vuepress-vite-crypto-hash-failure.md)
- [nvm use 后 node -v 仍输出旧版本（NVM_SYMLINK 非符号链接导致）](solutions/nvm-symlink-node-version-issue.md)
- [Prism 自定义语法（SSR 扩展，避免 window.Prism 依赖）](solutions/prism-custom-syntax-ssr.md)

### 后端（语法支持）

- [textMate JSON 文件中的正则匹配的问题](solutions/textmate-regex-matching.md)

### 后端

- [关于 JFLEX 优先级规则](solutions/jflex-priority-rules.md)
- [确保能读取到最新的内置规则文件](solutions/ensure-latest-bundled-configs.md)
- [规则数据可能会被不定期清空的问题](solutions/config-cache-eviction.md)
- [jackson 解析 json 失败的问题](solutions/jackson-json-parsing-failure.md)
- [对于 non-declarative 的内嵌提示，使用 `psiSingleReference` 不会自动更改配色](solutions/inlay-hint-psi-single-reference-colors.md)
- [`ProfilesSettings` 持久化迁移到 SQLite（`Ktorm` + `DbBackedStateMap`）（2025-08-31）](solutions/profiles-settings-sqlite-migration.md)
- [在读操作中使用 `withModalProgress` 导致可能的死锁（`IllegalStateException`）](solutions/read-action-with-modal-progress-deadlock.md)
- [插件 jar 内置规则文件更新后读取仍为旧内容](solutions/bundled-configs-in-jar-stale-content.md)
- [何时优先使用 fastutil 中的集合](solutions/fastutil-collections-usage-guide.md)
- [作用域链接被检查出“匹配多个存在冲突的规则”（子句规则的匹配逻辑未考虑子句内容）（2026-11-07）](solutions/conflicting-expression-false-positive-for-alias-clauses.md)
- [快速文档等 `BrowserUtil` 入口无法从 `steam://` 链接打开 Steam 客户端（IDEA 2026.1+ 代码注入修复）（2026-12-03）](solutions/steam-custom-protocol-browser-launcher-injection.md)

### 测试

- [对于对应多个 PSI 引用的脚本表达式（如 `religion:catholic`），光标位置的用法高亮可能不正确](solutions/multi-psi-reference-highlighting.md)
- [按条件忽略的测试被不正确地忽略了](solutions/conditional-tests-ignored.md)
- [需要在单元测试（集成测试）中加载并获取规则数据](solutions/load-configs-in-tests.md)
- [测试代码补全时的注意事项](solutions/testing-code-completion-notes.md)
- [Gradle + JUnit4 测试无法读取 -D 系统属性](solutions/gradle-junit4-system-properties.md)

### 网络与外部工具

- [本地下载测试受系统代理影响](solutions/download-service-system-proxy.md)
