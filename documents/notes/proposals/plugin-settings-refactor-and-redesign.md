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

### 3. 设置类包归属定案（路线 A：垂直模块自包含）

在对比多种包归属与命名方案后，正式确立 **路线 A（垂直模块自包含）** 作为全仓设置重构的统一方向：
- **垂直模块自包含**：对于 `ai`、`integrations`、`extensions`、`tools` 等高度内聚、可垂直自包含的功能模块，将主设置类（`*Settings`）、设置页（`*SettingsConfigurable`）、辅助对话框与嵌套配置模型一并收归各自 `<module>.settings` 包中，并在各自模块的插件配置文件（如 `chronicle-ai.xml`）注册 `<applicationConfigurable>`。
- **包内命名与前缀约定**：垂直模块 `<module>.settings` 包内的设置相关类统一使用模块前缀（例如 `AiSettings`、`AiSettingsConfigurable`、`AiProviderSettings`、`AiModelSettings`），仅保留位于模块根包下的资源束类（`Chronicle*Bundle`，如 `ChronicleAiBundle`）沿用插件前缀，兼顾外部资源索引一致性与包内高内聚。
- **跨语言与全局设置归属**：跨语言或全插件通用的设置（如默认游戏类型、游戏目录、首选语言环境、通用代码洞察与补全设置等）继续保留在 `base.settings`（或未来统一整理的集中设置包）中，沿用 `Chronicle*` 前缀。
- **跨模块路由解耦**：跨设置页跳转（如 `ChronicleIntegrationSettingsConfigurable` 跳转至 AI 设置页）统一通过 `OptionsService.select("<configurable-id>")` 解耦，避免 `base` 模块强依赖垂直子模块的 `*SettingsConfigurable` 类。

### 4. 包归属与命名前缀候选方案讨论及取舍

在确立路线 A 前，针对包归属与命名前缀评估了以下候选方案，现记录其核心取舍：

| 候选方案 | 核心优点 | 主要缺点与放弃原因 |
| :--- | :--- | :--- |
| **全放模块根包** | 省去一层包路径，导入更短 | 设置模型、凭据辅助、UI 面板与对话框会污染模块根包，与根包下的 `Chronicle*Bundle` 及核心门面混杂，随功能扩展迅速失序。 |
| **仅主门面带 `Chronicle` 前缀放 `*.settings`** | 外部检索主设置类名风格接近 `base.settings` | 同包下同时出现 `ChronicleAiSettings` 与 `AiProviderSettings`、`AiSettingsConfigurable` 混用或全体冗长化，包内命名割裂。 |
| **模型与 UI 跨包分离或使用 `settings.ui` 子包** | 模型层与 Swing/Kotlin UI DSL 物理隔离 | 垂直模块规模克制（通常仅数个类），过度拆包会增加无谓的包间可见性与文件跳转成本；待某模块配置极度复杂时再局部拆分即可。 |
| **全仓剥离 `Chronicle` 前缀** | 全局类名前缀更短 | 跨语言通用设置（如 `ChronicleSettings`）本身代表插件级概念，剥离后在全局搜索与平台服务命名中反而不够明确，且历史改名面过大。 |
| **路线 B（集中式设置入口 + 纯模型分离）** | 所有 `Configurable` 留在 `base.settings`，便于集中审计页面注册 | `base` 模块仍需反向依赖各个垂直子模块的配置模型、验证逻辑与辅助对话框，无法解除双向耦合，也不利于按模块独立演进或裁剪。 |
| **路线 A（垂直模块自包含，最终选定）** | 垂直模块实现高内聚与低耦合，配置模型、UI 与 XML 注册同步收归 `<module>.settings`，包内 `Ai*` 命名前缀干净统一；`base.settings` 专注全局跨语言设置 | 跨设置页跳转不能再直接引用目标 `Configurable` 类型，需统一收口到 `OptionsService.select("<configurable-id>")` 字符串 ID 路由。 |

## 边界与演进节奏

- 本提案涉及全仓老用户配置文件与顶级设置树变更，**不与 AI 模块轻量化探索（Spike 1）强行绑定**。
- 可先由 AI 设置在独立子模块试点 `SerializablePersistentStateComponent` 与新页面设计模式，验证无误后再按版本节奏分批推进全仓设置重构。
