# 扩展点（EP）与显式组件（Component）的边界收敛

> - 模块：后端 > 核心架构
> - 版本：v3.1.0+
> - 日期：2026-11-30
> - 状态：孵化中
> - 标签：`architecture` / `ep` / `component` / `refactor`

## 概述

厘清插件代码库中扩展点（EP）与显式组件（Component）的架构边界，并系统登记在 `v3.1.0` 设计探讨中浮现的级联重构候选。

插件中同时存在大量扩展点（`ExtensionPointName`）与被称为“组件”的策略/能力对象。当原本适合作为公开显式组件的能力被包装为 EP，或者组件自身耦合了可变配置与全局设置单例时，会导致调用路径隐晦、测试注入困难与扩展形态僵化。

## 核心区分准则

### 1. 扩展点（EP）

- **可见性**：隐藏具体实现，调用方通常不需要关心究竟有哪些具体实现类。
- **控制流**：由平台注册表驱动隐式路由、遍历、优先级排序或聚合编排，通常不需要在业务代码中显式调整具体实现的组合逻辑。
- **适用场景**：遵循开闭原则的开放扩展与插件内部解耦边界（例如各语言构造支持、引用提供者、代码检查、脚本注入、规则扩展、特殊路径与链接扩展）。

### 2. 组件（Component）

- **可见性**：公开、显式，调用方或上层管理器直接感知具体组件类型或已知策略集合。
- **控制流与组合**：类似策略模式，但不局限于单选；允许在代码中显式组合、按需选取、动态配置或复用一个及多个预定义默认实例。
- **状态边界**：组件本身**理想情况下应是无状态的**，并接收不可变的配置（参见 [options-vs-settings.md](options-vs-settings.md)）；即使在少数场景下允许组件持有只读配置，也应通过预绑定不可变配置的只读实例来对外提供默认选项，而避免直接修改共享实例上的可变字段。

## 级联重构候选清单

### 1. `ExternalToolProvider`（如 `ImageToolProvider`）

- **现状痛点**：
  - `icu.windea.pls.integrations.images.ImageToolProvider` 当前定义为 `ExtensionPointName`，`ImageToolService.findTool()` 通过 `EP_NAME.extensionList.findLast { it.isAvailable() }` 隐式挑选可用工具，但实际上只有 `MagickToolProvider` 与 `TexconvToolProvider` 两个已知工具实现，并不存在面向外部开放扩展的需要。
  - 具体实现（如 `MagickToolProvider`）内部直接读取 `ImageToolSettings.getInstance()`，使工具组件与平台持久化状态强耦合。
- **收敛方向**：
  - 将 `ImageToolProvider`（及同类的外部工具提供者体系，需同步核对 `LintToolProvider` 的适用边界）从 EP 迁移为显式组件。
  - 支持在代码或设置中按需选用并指定默认方案。
  - 将路径、开关等配置抽离为不可变 `Options` 传入组件（可来自插件设置，也可在单元测试中直接注入），使工具组件自身保持无状态。

### 2. 评估器（`icu.windea.pls.lang.util.evaluators`）

- **现状痛点**：
  - 以 `ParadoxInlineMathExpressionEvaluator` 为例，目前将配置直接作为实例上的可变 `var` 属性（`precision`、`isFloatingPoint`）暴露。
  - 调用方既可以直接修改可变属性，又缺少统一不可变的评估选项契约，不利于安全地复用默认单例。
- **收敛方向**：
  - 提取不可变的评估选项数据类（例如 `ParadoxInlineMathEvaluationOptions`）。
  - 评估器组件自身改为无状态（对外提供 `DEFAULT` 或若干预绑定常用选项的只读实例），评估方法显式接收不可变选项（提供默认参数）。

### 3. 渲染器（`icu.windea.pls.lang.util.renderers`）

- **现状痛点**：
  - 当前以 `ParadoxRenderer` / `ParadoxLocalisationTextRenderer` 为代表，形成“`Renderer` + `Context` + `Settings`”三件套结构。
  - `Renderer` 本身几乎退化为无状态空壳门面；`Context` 既承载递归遍历中的可变临时状态（`builder`、`guardStack`、`colorStack`），又承载可组合的渲染方法；而 `Settings` 则为可变对象，且基类内部（如 `shouldRenderColorfulText()`）还直接偷读全局 `ChronicleSettings.getInstance()`。
  - 这种拆分使简单调用与组合调用都需要同时应付三个对象，且配置可变性容易引发状态串扰。
- **收敛方向**：
  - 将可配置项收敛为不可变的 `Options`（如 `ParadoxLocalisationRenderOptions`，设置单例仅作为默认来源之一）。
  - `Renderer` 回归真正的能力组件主体，组合逻辑留在渲染器方法与内部私有单次遍历状态（或通过 Kotlin 上下文参数在递归调用间隐式传递单次遍历状态）中，不再向外部调用方暴露沉重且语义混杂的公开 `Context` 与可变 `Settings`。

### 4. 可视化与数据提供者（关联既有提案）

- `visualizationProvider`、`dataProvider` 的 EP 移除与组件化思路已先期记录在 [api-refactors.md](api-refactors.md) 与 [data-api.md](data-api.md) 中，与本提案原则完全一致，后续实施时统一遵循本文档界定的组件规范。

### 5. AI 模块先行示范（关联提案）

- 在 [lightweight-ai-module.md](lightweight-ai-module.md) 中，AI 协议/提供商模型（`Protocol` / `Provider` / `Model`）与上下文提供者组件（`AiContextContributor`）将率先践行“显式组件 + 无状态执行 + 不可变配置”的设计约束，为上述存量级联重构提供可对照的现代协程与组件样板。

## 演进与控制原则

- 不为了形式统一而一次性全面重写 `evaluators`、`renderers` 与 `integrations`，应在各自相关的后续迭代中逐块稳步推进。
- 涉及 PSI、索引或编辑器写回的组件与编排逻辑，应优先采用现代 Kotlin 协程方案（挂起式读锁、`Dispatchers.EDT + ModalityState` 与 `writeCommandAction` 等），严禁跨网络或命令行 IO 持有读锁。
