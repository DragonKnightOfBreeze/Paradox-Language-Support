# 插件设置体系重构与页面 UI 重设计

> - 模块：后端 > 基础设施与设置
> - 版本：v3.1.0+
> - 日期：2026-11-30
> - 状态：孵化中
> - 标签：`settings` / `ui` / `migration` / `refactor`

## 概述

系统性清理插件设置层在多年演进中积累的历史命名遗留（`PLS`、`paradox-language-support.xml`）、旧式持久化基座与过度堆叠的顶级设置页面布局，建立更清晰、可拆分且低维护摩擦的配置架构。

## 现存主要痛点

### 1. 历史命名与存储文件遗留

- `ChronicleConstants.pluginSettingsFileName` 仍使用 `"paradox-language-support.xml"`。
- 多数核心应用级设置组件仍沿用 `Pls*` 的 `@State` 名称（例如 `PlsSettings`、`PlsConfigSettings`、`PlsImageSettings`、`PlsIntegrationsSettings`、`PlsPresentationSettings`、`PlsExtensionsSettings`、`PlsProfilesSettings`、`PlsAiSettings`）。
- 相关历史状态类大多继承自 `SimplePersistentStateComponent` + `BaseState`，不仅手写模板代码冗长，部分状态还混用了存在隐患的属性委托方案（参见 [options-vs-settings.md](options-vs-settings.md)）。

### 2. 最顶级设置页 UI 布局膨胀与跨域混杂

当前顶级设置页 `ChronicleSettingsConfigurable`（注册于 `id="chronicle"`，约 850 行代码）承担了过多跨语言、跨功能的配置入口，结构上存在明显失衡：
- 页面内直接平铺了 `general` 分组以及多达 9 个跨领域的折叠配置分组：`documentation`、`completion`、`folding`、`generation`、`hierarchy`、`diff`、`navigation`、`inference`、`others`。
- 不同语言特性（脚本、本地化、CSV、规则）与编辑器交互（代码折叠、补全、生成、对比、导航、推断）全部挤在同一个顶级页面内，导致页面过长、折叠层级杂乱、且与已有子设置页（如 `chronicle.config`、`chronicle.presentation`、`chronicle.images`）的粒度边界不够一致。

### 3. 设置载体与页面模块的归属边界

- 目前绝大多数 `Configurable` 与 `Settings` 集中在 `icu.windea.pls.base.settings` 中，由 `chronicle-base.xml` 统一注册，造成垂直功能模块（如 AI、图片、集成）与 `base` 模块之间产生一定耦合。
- 部分模块（如 `extensions.diagram.settings`、`ParadoxDeclarativeHintsSettings`）已经采用按领域就近放置的方式，全仓在设置归属上尚不统一。

## 重构与重设计方向

### 1. 顶级 UI 布局拆分（Sub-Configurables）

- **瘦身顶级入口页**：顶级设置页（`Paradox Chronicle`）应收敛为真正全局且核心的基础设置（例如默认游戏类型、默认游戏目录、首选语言环境与全局通用行为），或充当清晰的子页面导航总览。
- **按领域与功能切分子设置页**：将原本挤在顶级页面折叠分组中的大型跨语言功能按合理维度拆分为二级子设置页（例如编辑器体验/代码洞察、代码补全与生成、层级/对比/导航等，具体分组维度待进一步评估定稿），降低单页信息密度并便于按需懒加载。
- **子设置页统一风格**：与 `chronicle.presentation`、`chronicle.ai` 等既有或重设计后的子页面形成统一视觉与分组惯例（参见 [lightweight-ai-module.md](lightweight-ai-module.md) 中的默认折叠分组实践）。

### 2. 存储架构与去 `PLS` 化

- **状态模型升级**：结合 [options-vs-settings.md](options-vs-settings.md)，分批将旧的 `SimplePersistentStateComponent<BaseState>` 迁移为 `SerializablePersistentStateComponent` + `@Serializable` 不可变状态模型，消除属性委托陷阱。
- **存储文件名与 `@State` 名称规范化**：在合适的大/中版本节点将 `paradox-language-support.xml` 与 `Pls*Settings` 统一规范化为 `Paradox Chronicle` 语义（例如 `paradox-chronicle.xml` 与 `Chronicle*Settings`）。
- **分级别迁移策略**：
  - 核心高频设置（如游戏目录、游戏类型、首选语言环境、个人模组配置清单 `Profiles`）：通过增强 `ChronicleSettingsMigrationListener` 或平台存储迁移机制实现向后平滑迁移，保护老用户配置不丢失。
  - 早期/低频/默认关闭的功能设置（如 AI 模块重构后的全新 `@State`）：可采取干净切换策略，不编写专门的旧字段迁移器，仅在更新日志与路线图中显式告知变更。

### 3. 设置类包归属评估

- 需要进一步权衡“全仓所有全局设置集中在 `base.settings` 便于统一审计”与“垂直独立功能模块（如 `ai`）自持 `settings` 实现低耦合”两种布局，明确各子设置页与跨模块跳转（如 `OptionsService.select(...)`）的统一路由约定。

## 边界与演进节奏

- 本提案涉及全仓老用户配置文件与顶级设置树变更，**不与 AI 模块轻量化探索（Spike 1）强行绑定**。
- 可先由 AI 设置在独立子模块试点 `SerializablePersistentStateComponent` 与新页面设计模式，验证无误后再按版本节奏分批推进全仓设置重构。
