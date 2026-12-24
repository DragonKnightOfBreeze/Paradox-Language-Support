# P10 表达式 PSI 引用的缓存不一致的问题

> - 状态：应当已解决

堆栈跟踪：[p10.txt](../.assets/stack-traces/p10.txt)

最终解决方案：
- 对于 `ParadoxExpressionElement.getReferences()` 的实现，不再直接调用 `ReferenceProvidersRegistry.getReferencesFromProviders(element)`，而是改为调用 `ParadoxExpressionManager.getReferences(element)`。
