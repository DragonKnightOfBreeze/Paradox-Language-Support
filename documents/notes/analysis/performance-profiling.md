# 性能分析

## A1 性能分析 构建索引时 Stellaris 游戏目录 {#a1}

> - 版本：v3.0.1
> - 日期：2026-07-28
> - 状态：告一段落（存在搁置的事项）
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_28_040207.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

index & config

```
(total time)

icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 150.445s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 136.368s // 长期存在的、最主要的性能瓶颈，仍然需要考虑继续优化……
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 6.827s // 目前来说，相比合并索引,完全不是问题
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 5.458s // 同上
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 1.456s // 目前来说，还是同上

icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 136.368s // 仍然是主要的性能瓶颈，构建索引时的规则匹配仍然有一定耗时
-icu.windea.pls.lang.index.ParadoxMergedIndex.buildData(PsiFile, Map) - 136.340s
--icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForScriptFile(ParadoxScriptFile, Map) - 124.174s
---icu.windea.pls.script.psi.impl.ParadoxScriptPropertyKeyImpl.accept(PsiElementVisitor) - 75.726s
----icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.buildDataForExpressionFromSupports(ParadoxScriptStringExpressionElement, ParadoxDefinitionCandidateInfo) - 70.353s
-----icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 63.895s
------icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 52.690s
------icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 3.010s // 取消检查带来了 1.3s 的耗时
----icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 3.889s // 匹配的规则在这之前可能已经被缓存了
---icu.windea.pls.script.psi.impl.ParadoxScriptStringImpl.accept(PsiElementVisitor) - 34.941s
----icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.buildDataForExpressionFromSupports(ParadoxScriptStringExpressionElement, ParadoxDefinitionCandidateInfo) - 30.547s
-----icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 27.021s 
------icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 22.094s
------icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 1.008s // 取消检查带来了 0.3s 的耗时
----icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 3.555s // 匹配的规则在这之前可能已经被缓存了
---icu.windea.pls.script.psi.impl.ParadoxScriptPropertyImpl.accept(PsiElementVisitor) - 9.514s
----icu.windea.pls.lang._extensionsKt.getDefinitionCandidateInfo() - 9.374s
-----icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 8.898s
--icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForLocalisationFile(ParadoxLocalisationFile, Map) - 12.138s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 84.244s
-kotlin.collections.MapsKt__MapsJVMKt.getOrPut() - 77.274s
--icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 77.134s
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 76.938s
----icu.windea.pls.lang.resolve.CwtConfigContext.getConfigs(ParadoxMatchOptions) - 38.504s
----icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 21.634s
----icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 9.787s
----icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 1.120s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigsCacheFromCache(ParadoxScriptMember) - 5.262s

icu.windea.pls.lang.resolve.CwtConfigContext.getConfigs(ParadoxMatchOptions) - 38.504s (collapsed)
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 38.504s
--icu.windea.pls.core.RecursionExtensionsKt.withRecursionGuard() - 30.647s
---icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 23.423s
----icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 22.527s
--icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 4.363s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 22.922s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 16.851s
--icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 12.878s
---icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, PsiFile, CwtConfigGroup, ParadoxMemberPath, ParadoxMemberRole) - 8.596s
----icu.windea.pls.model.paths.ParadoxMemberPathBase.normalize() - 3.901s // 需要移到所有快速返回之后
---icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider.getContext(ParadoxScriptMember, PsiFile, CwtConfigGroup, ParadoxMemberPath, ParadoxMemberRole) - 1.792s
--icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 2.713s

icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 16.291s
-icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 8.25s+5.722s

icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 24.8849s
-icu.windea.pls.lang.resolve.ParadoxConfigService.lambda 'buildList' in flattenConfigsForConfigContext() - 15.989s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 6.940s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineAlias(CwtPropertyConfig, String) - 3.638s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineSingleAlias(CwtPropertyConfig) - 2.882s
--icu.windea.pls.lang.resolve.ParadoxConfigService.matchConfigsForConfigContext(PsiElement, ParadoxExpression, List, CwtConfigGroup, ParadoxMatchOptions) - 6.509s
---icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates()
-icu.windea.pls.lang.resolve.CwtConfigContext.getConfigs(ParadoxMatchOptions) - 2.21s
-icu.windea.pls.lang.resolve.ParadoxConfigService.matchConfigsForConfigContext(PsiElement, ParadoxExpression, List, CwtConfigGroup, ParadoxMatchOptions) - 2.176s
--icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates()

icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 6.940s
icu.windea.pls.config.manipulation.CwtConfigManipulationService.mergeOptionMetadata(CwtOptionMetadata, CwtOptionMetadata[]) - 1.845s // 有一定的耗时，可以考虑使用更激进的数据结构（仅在构建时可变的“用户数据映射”）
icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 1.372s // 有一定的耗时，但是继续优化可能比较困难……

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 11.077s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 5.793s // 目前来说，没太大的必要继续优化……
--icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 2.043s // 可以考虑懒加载
--icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfoFromInjection(ParadoxDefinitionElement, PsiFile, ParadoxFileInfo) - 0.953s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedTypeConfig(CwtTypeConfigMatchContext, ParadoxDefinitionElement) - 0.616s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 14.167s
-com.intellij.openapi.progress.ProgressManager.checkCanceled() - 5.327s // 需要改为在循环之外进行取消检查
-icu.windea.pls.ep.match.expression.ParadoxConstantScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 2.825s
--icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 1.790s
---icu.windea.pls.lang._extensionsKt.isParameterized(String, boolean, boolean) - 0.812s // 需要考虑缓存状态（直接使用 `lazy {...}` 即可）
-icu.windea.pls.ep.match.expression.ParadoxCoreScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 2.324s
--icu.windea.pls.ep.match.expression.ParadoxCoreScriptExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 1.148s
--icu.windea.pls.ep.match.expression.ParadoxCoreScriptExpressionMatcher.matchLocalisation(ParadoxScriptExpressionMatchContext) - 0.336s
---icu.windea.pls.lang._extensionsKt.isParameterAwareIdentifier(String, String) - 0.280s 
-icu.windea.pls.ep.match.expression.ParadoxPredicateBasedScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 1.761s
--icu.windea.pls.lang.match.ParadoxMatchProvider.matchesByPredicate(PsiElement, CwtMemberConfig) - 0.782s
---icu.windea.pls.config.option.CwtOptionMetadataBase.getPredicate() - 0.558s // 如果采用更激进的优化方案，这里想必可以更快
icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterized() - 1.624s // 可以考虑更激进的优化
icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterAwareIdentifier - 0.392s // 没什么问题

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 96.120s
-icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 87.279ss
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 76.324s
---icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 5.343s
----icu.windea.pls.lang.resolve.ParadoxComplexEnumValueService.resolveInfo(ParadoxScriptExpressionElement, PsiFile) - 1.623s
-----icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext, ParadoxScriptExpressionElement) - 0.868s
--icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 4.158s
---icu.windea.pls.lang.resolve.ParadoxExpressionService.getScriptExpressionReferences(ParadoxExpressionElement, TextRange, String, CwtConfig, ParadoxExpressionRole) - 3.738s
----com.intellij.openapi.progress.ProgressManager.checkCanceled() - 1.639s // 可以变得更短
----icu.windea.pls.ep.resolve.expression.ParadoxScriptExpressionSupportBase.supports(CwtConfig, CwtDataExpression) - 0.951s
```

config group initialization

```
(total time)

icu.windea.pls.ep.config.configGroup.CwtFileBasedConfigGroupProcessor.process(CwtConfigGroup, Continuation) - 22.617s // 规则分组的初始化是并发进行的
-icu.windea.pls.config.config.CwtFileConfigResolver.resolve(VirtualFile, CwtConfigGroup, String) - 22.144s
--icu.windea.pls.config.util.CwtConfigResolverManager.getConfigs(PsiElement, CwtFile, CwtConfigGroup) - 15.862s
--icu.windea.pls.cwt.psi.CwtFile.getBlock() - 6.056 // 这里并没有任何额外的开销，看起来 Kotlin 编译器会对序列进行额外的优化？
-icu.windea.pls.ep.config.configGroup.CwtConfigGroupFileProviderBase.processFiles(CwtConfigGroup, VirtualFile, Function2) - 3.674s

icu.windea.pls.config.config.CwtPropertyConfigResolver.resolve(CwtProperty, CwtFile, CwtConfigGroup) - 15.473s (collapsed) // 由于目前会直接遍历 PSI（并且绑定指针），这些开销是无法避免的
-icu.windea.pls.cwt.psi.CwtPropertyPointer.<init>(PsiFile, CwtProperty, CwtValue, SmartPsiElementPointer, int, DefaultConstructorMarker) - 8.749s
-icu.windea.pls.config.util.CwtConfigResolverManager.getConfigs(PsiElement, CwtFile, CwtConfigGroup) - 3.096s
-icu.windea.pls.config.util.CwtConfigResolverManager.getOptionConfigs(CwtMember, CwtConfigGroup) - 1.728s
```

analysis (file level)

```
(total time)

icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 7.954s
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedFileInfo(VirtualFile) - 6.834s
--icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doResolveFileInfo(VirtualFile) - 5.966s
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo(VirtualFile) - 5.155s
----icu.windea.pls.lang.analysis.ParadoxAnalysisService.getRootMetadata(Path) - 5.099s
-----icu.windea.pls.ep.analysis.ParadoxExecutableFileBasedGameMetadataProvider.getRootMetadata(Path) - 4.099s // 目前来说，为了兼容性的考虑，这是必要的……
-----icu.windea.pls.ep.analysis.ParadoxLauncherSettingsJsonBasedGameMetadataProvider.getRootMetadata(Path) - 0.749s
---icu.windea.pls.lang.analysis.ParadoxAnalysisService.resolveFileInfo(VirtualFile, ParadoxRootInfo) - 0.671s
```

config data / option metadata / data expression metadata

```
(total time)

icu.windea.pls.config.option.CwtOptionMetadataBase.copyTo(CwtOptionMetadata) - 1.985s
-java.util.concurrent.ConcurrentHashMap$ValueIterator.next() - 0.728s // 需要考虑优化 `KeyRegistry` 的实现方式
-icu.windea.pls.core.util.KeysKt.copy(Key, UserDataHolder, UserDataHolder, boolean) - 0.391s

icu.windea.pls.config.option.CwtOptionMetadataBase.getPredicate() - 0.586s
-com.intellij.openapi.util.UserDataHolderBase.getUserData(Key) - 0.502s // NOTE 这有点慢，更激进的方式是绕过 `AtomicReference` 和 `externalStorage()`
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：120s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 150.445s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 136.368s (total time) - 136.368/150.445=90.64%
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 84.244s (total time) 84.244/150.445=56%
```

### 分析

- [x] `icu.windea.pls.lang.resolve.CwtConfigContext` - 为了优化内存，其中的路径属性在创建上下文对象之前会进行规范化处理（`path.normalize()`）。这可能会消耗数秒钟。 (~3.9s)
  - [x] 考虑改为通过 `CwtConfigContext.create(...)` 创建上下文对象，而非直接实例化。 (<3.9s)
  - [x] `ParadoxMemberPath.path` 目前从未在生产代码中使用，考虑将路径模型（`ParadoxMemberPath` 和 `CwtConfigPath`）的 `path` 属性统一改为懒加载的属性。 (~3.6s)
- [x] `icu.windea.pls.config.option.CwtOptionMetadata` - 为了优化性能和内存，可以考虑使用更激进的数据结构。 (<1.9s)
  - 可以考虑使用相比 `UserDataHolderBase` 底层使用的 `KeyFMap` 更加激进的策略，仅在构建时可变的“用户数据映射”。
  - 通过在底层仅使用 `bitmasks: Long` 和 `elements: Array<Any>` 这两个字段，当元素个数（大于2且）不大于64时，这种策略可以获得更好的性能和内存占用。
  - [x] 作为准备，让 `CwtOptionMetadata` 实现 `MetadataMap`，让 `CwtOptionMetadataBase` 继承自 `MetadataMapBase`。这同样适用于 `CwtConfigGroupDataModel` 和 `CwtDataExpressionMetadata`。
- [x] `icu.windea.pls.core.util.KeyRegistry` - 属性 `keys` 不需要直接使用 `ConcurrentHashMap`。考虑改为不可变的集合（`List`，底层可以直接使用 `ArrayList`），仅在 `KeyProvider.register` 中注册 key 时转为可变并加锁。
- [x] `icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression()` - 需要改为在循环之外进行取消检查 - (~5s)
- [x] `icu.windea.pls.model.expressions.ParadoxExpression` - 需要优化，缓存内部状态，尤其是 `isParameterized`。 (~1s)
- [x] `icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterized()` - 可以考虑更激进的优化（单次遍历）。 (~0.6s)
- [x] `icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo` - 其中的 `lazyRootKeys` 可以考虑改为懒加载。 (<<1.6s)
- [x] 对于大部分 expressionMatcher 和 expressionSupport，可以考虑直接按数据类型分发，而不是每次都从头开始遍历并检查是否 `supports`。 (<1.5s)

## A2 性能分析 构建索引时 Stellaris 游戏目录 {#a2}

> - 版本：v3.0.1
> - 日期：2026-07-29
> - 状态：告一段落
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_29_041753.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

index & config

```
(total time)

icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 170.979s
-icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForScriptFile(ParadoxScriptFile, Map) - 157.3s
-icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForLocalisationFile(ParadoxLocalisationFile, Map) - 13.611s

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 121.132s
-icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 109.567s
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 96.008s
--icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 7.888s
--icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 3.843s
---icu.windea.pls.lang.resolve.ParadoxExpressionService.getScriptExpressionReferences(ParadoxExpressionElement, TextRange, String, CwtConfig, ParadoxExpressionRole) - 2.585s
----icu.windea.pls.lang.resolve.ParadoxExpressionService.lambda 'firstNotNullOfOrNull' in getScriptExpressionReferences() - 1.870s
-----icu.windea.pls.ep.resolve.expression.ParadoxScriptExpressionSupportBase.supports(CwtConfig, CwtDataExpression) - 1.258s // NOTE 值得注意
-----icu.windea.pls.ep.resolve.expression.ParadoxScriptComplexExpressionSupportBase.getReferences(ParadoxExpressionElement, TextRange, String, CwtConfig, ParadoxExpressionRole) - 0.408s

icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 7.888s
-icu.windea.pls.lang.resolve.ParadoxComplexEnumValueService.resolveInfo(ParadoxScriptExpressionElement, PsiFile) - 3.468s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext, ParadoxScriptExpressionElement) - 1.836s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 104.057s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 96.166s
--icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 95.768s
---icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 51.556s
---icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 26.232s
---icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 9.870s
----icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 7.897s
---icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 2.792s

icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 51.536s (collapsed)
-icu.windea.pls.core.RecursionExtensionsKt.withRecursionGuard() - 38.149s
--icu.windea.pls.ep.resolve.config.CwtConfigContextProvider.getConfigs - 30.217s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getFlattenedConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 30.183s
--icu.windea.pls.core.cache.CancelableCache.invalidate(Object) - 2.25s
-icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 7.589s
--icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 3.542s // 值得注意，但目前没什么思路
---icu.windea.pls.model.paths.ParadoxMemberPathBase.toString() - 1.292s // 级联
----icu.windea.pls.model.paths.ParadoxMemberPathKt.computeNormalizedPath(List) - 1.292s

icu.windea.pls.lang.resolve.ParadoxConfigService.getFlattenedConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 30.183s (collapsed)
-icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 28.959s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 8.978s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineAlias(CwtPropertyConfig, String) - 4.523s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineSingleAlias(CwtPropertyConfig) - 3.877s

icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 2.21s // NOTE 必须要接受这2s的耗时吗？
-icu.windea.pls.ep.config.config.CwtExpressionStringBasedInjectedConfigProvider.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 1.87s
--icu.windea.pls.ep.config.config.CwtExpressionStringBasedInjectedConfigProvider.doInjectKey(CwtMemberConfig, CwtMemberConfig, String) - 0.816s
---kotlin.jvm.internal.Intrinsics.checkNotNullParameter(Object, String) - 0.306s
---icu.windea.pls.ep.config.config.CwtTechnologyWithLevelInjectedConfigProvider.doInject(CwtMemberConfig, CwtMemberConfig, String) - 0.272s
---icu.windea.pls.ep.config.config.CwtInOnActionInjectedConfigProvider.doInject(CwtMemberConfig, CwtMemberConfig, String) - 0.238s
--icu.windea.pls.ep.config.config.CwtExpressionStringBasedInjectedConfigProvider.doInjectValue(CwtMemberConfig, CwtMemberConfig, String) - 0.17s
-com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.17s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.deepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 2.788s
-icu.windea.pls.config.manipulation.CwtConfigManipulationService.doDeepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 2.788s (collapsed)
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.injectConfigsForDeepCopy(CwtMemberConfig, CwtMemberConfig, List) - 1.938s // 这里的耗时有点长……
--icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 0.612s
icu.windea.pls.config.manipulation.CwtConfigManipulationService.mergeOptionMetadata(CwtOptionMetadata, CwtOptionMetadata[]) - 1.532s
-icu.windea.pls.core.util.KeysKt.copy(Key, UserDataHolder, UserDataHolder, boolean) - 0.544s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 27.388s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 19.118s
--icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 13.678s
---icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 9.016s
----icu.windea.pls.lang.select._extensionsKt.selectScope() - 3.132s // 值得注意，但目前没什么思路（由于存在递归解析，无法简单地从线程状态得到当前的定义）
----icu.windea.pls.lang.resolve.CwtConfigContext$Companion.createFromMember(ParadoxScriptMember, CwtConfigGroup, ParadoxMemberRole, boolean, CwtConfigContextProvider, ParadoxMemberPath, ParadoxMemberPath) - 2.143s
-----icu.windea.pls.model.paths.ParadoxMemberPathBase.normalize() - 1.973s // 为了优化内存，这是必要的
----icu.windea.pls.model.paths.ParadoxMemberPathBase.relativize(ParadoxMemberPath, String) - 1.905s
-----icu.windea.pls.model.paths.ParadoxMemberPathBase.equals(Object) - 1.327s // 级联
---icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 1.734s
----icu.windea.pls.lang.util.ParadoxInlineScriptManager.getInlineScriptExpression(VirtualFile) - 1.394s
-----icu.windea.pls.lang.util.ParadoxInlineScriptManager.isSupported(Object) - 0.612s
------icu.windea.pls.config.configGroup.CwtConfigGroupDataHolderBase.getMacrosModel() - 0.272s
-----icu.windea.pls.ep.resolve.expression.ParadoxFilePathReferenceExpressionSupport.extract(CwtDataExpression, PsiElement, String, boolean) - 0.374s
--icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 3.366s

icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 5.684s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 4.149s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.836s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 1.496s
----icu.windea.pls.base.annotations.ChronicleAnnotationService.check(Object, ParadoxGameType) - 0.442s // 目前来说可以接受
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionBlockMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.803s // NOTE 值得注意
---kotlin.collections.CollectionsKt___CollectionsKt.groupBy() - 0.715s
---icu.windea.pls.core.collections.CollectionFastExtensionsKt.filterFast() - 0.544s
-icu.windea.pls.lang.resolve.CwtConfigContextKt.setDynamic(CwtConfigContext, boolean) - 1.263s // 无法避免

icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 16.065s
icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 5.684s
icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 1.157s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 12.968s
icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 8.64s
-icu.windea.pls.ep.match.expression.ParadoxCoreScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 3.468s
--icu.windea.pls.ep.match.expression.ParadoxCoreScriptExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 1.36s // 这预计是 3.1.x 版本的优化计划
---icu.windea.pls.lang.resolve.complexExpression.ParadoxScopeFieldExpressionResolver.resolve(String, TextRange, CwtConfigGroup) - 0.952s
---icu.windea.pls.lang.resolve.complexExpression.ParadoxComplexExpressionBase.getAllErrors(ParadoxExpressionElement) - 0.238s
-icu.windea.pls.ep.match.expression.ParadoxConstantScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 1.905s
--icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 0.918s
-icu.windea.pls.ep.match.expression.ParadoxPredicateBasedScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 1.769s
--icu.windea.pls.config.option.CwtOptionMetadataBase.getPredicate() - 0.714s // NOTE 值得注意
--icu.windea.pls.config.config.CwtPropertyConfigDelegate.getOptionMetadata() - 0.204s
-icu.windea.pls.ep.match.expression.ParadoxBasicScriptExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 0.715s 
com.intellij.openapi.progress.ProgressManager.checkCanceled() - 3.034s // ~~在服务层方法的开始进行取消检查（目前来说，这是必要的）~~ 去除，改为保证在 `ParadoxMatchResultProvider.getCached` 中检查即可

--icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 3.366s
---icu.windea.pls.script.psi.ParadoxScriptPsiExtensionsKt.isDirectValue(ParadoxScriptValue) - 0.748s // 也许值得注意
icu.windea.pls.model.paths.ParadoxMemberPathBase.normalize() - 2.075s

icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getDataService() - 1.292s

icu.windea.pls.model.paths.NormalizedParadoxMemberPath.<init>(ParadoxMemberPath) - 1.973s
icu.windea.pls.model.paths.ParadoxMemberPathBase.equals(Object) - 1.327s
↖icu.windea.pls.model.paths.ParadoxMemberPathBase.relativize(ParadoxMemberPath, String) // NOTE 需要优化
icu.windea.pls.model.paths.ParadoxMemberPathBase.toString() - 1.292s
-icu.windea.pls.model.paths.NormalizedParadoxMemberPath.getPath() - 1.292s
-↖icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) // 有点微妙

icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterized(String, boolean, boolean) - 1.19s
icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterAwareIdentifier(String, String) - 0.136s
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：90s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 189.310s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 170.979s (total time) - 170.979/189.310=90.32% - before: 90.64%
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 104.057s (total time) 104.057/189.310=54.97% - before: 56%
```

### 分析

- [x] `icu.windea.pls.model.paths.ParadoxMemberPathBase.relativize` - 需要优化，不要预先检查是否值相等，这可能带来额外的耗时 (<1.3s)
- [x] `icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions)` - 可以考虑优化以避免对 `path` 的加载 (<1.3s)
- [x] `icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List)` - 存在一定的耗时，需要考虑优化 (<2.2s)
- [x] 对于 `expressionMatcher`，考虑提供全局缓存（`Map<CwtDataType, List<T>>`），并在EP发生变化时清空。 (~2.4s)
- [x] 对于 `expressionSupport`，考虑提供全局缓存（`Map<CwtDataType, List<T>>`），并在EP发生变化时清空。

## A3 性能分析 构建索引时 Stellaris 游戏目录 {#a3}

> - 版本：v3.0.1
> - 日期：2026-07-29
> - 状态：告一段落
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_29_152859.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

index & config

```
(total time)

icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 166.686s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 149.064s
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 8.526s
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 5.614s
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 3.293s

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 102.678s
-icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 92.35s
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 81.078s // 级联
--icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 7.421s // 级联
--icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 1.834s // 忽略

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 92.46s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 83.88s
--icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 83.799s
---icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 42.571s
----icu.windea.pls.core.RecursionExtensionsKt.withRecursionGuard() - 34.484s
-----icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 7.204s
----icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 4.153s
-----icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 3.345s
------icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.132s
----icu.windea.pls.lang._extensionsKt.selectRootFile() - 1.616s
---icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 22.44s
----icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 17.18s // 没有什么优化空间
-----icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 7.926s
------icu.windea.pls.lang.select._extensionsKt.selectScope() - 3.018s
------icu.windea.pls.lang.resolve.CwtConfigContext$Companion.createFromMember(ParadoxScriptMember, CwtConfigGroup, ParadoxMemberRole, boolean, CwtConfigContextProvider, ParadoxMemberPath, ParadoxMemberPath) - 2.211s
------icu.windea.pls.model.paths.ParadoxMemberPathBase.relativize(ParadoxMemberPath, String) - 0.916s
---icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 7.548s
---icu.windea.pls.lang.resolve.ParadoxConfigService.lambda 'let' in resolveConfigs() - 3.91s
---icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 2.829s

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 13.29s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 7.25s
--icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 1.915s // NOTE 如果匹配 typeKey 时能够快速返回，这里的开销会降低
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedTypeConfig(CwtTypeConfigMatchContext, ParadoxDefinitionElement) - 1.241s
--icu.windea.pls.lang.settings.ChronicleInternalSettings.getMaxDefinitionDepth() - 0.966s // NOTE 这可以积累1s的耗时
--icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfoFromInjection(ParadoxDefinitionElement, PsiFile, ParadoxFileInfo) - 0.945s
--icu.windea.pls.lang._extensionsKt.getFileInfo() - 0.808s

icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 7.421s
-icu.windea.pls.lang.resolve.ParadoxComplexEnumValueService.resolveInfo(ParadoxScriptExpressionElement, PsiFile) - 2.914s // 难以继续优化
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext, ParadoxScriptExpressionElement) - 1.161s
--icu.windea.pls.lang._extensionsKt.getFileInfo() - 1.024s

icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 5.098s
-icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 3.777s
icu.windea.pls.lang.resolve.CwtConfigContextBase.getMemberRole() - 1.744s // NOTE 需要考虑如何优化，避免额外的开销……
-icu.windea.pls.core.OptimizerExtensionsKt.deoptimized() - 0.162s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 8.796s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 7.691s
--icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 1.916s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 1.847s
--icu.windea.pls.ep.match.expression.ParadoxScriptPredicateBasedExpressionMatcher.match(ParadoxScriptExpressionMatchContext) - 1.431s // NOTE 为了适用快速返回，考虑为规则分组新增综合属性……
-icu.windea.pls.lang.match.ParadoxScriptExpressionMatchContext.getDataType() - 0.592s // 对应时间复杂度

icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 5.015s
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.646s
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionBlockMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.188s // 可以优化实现代码
-icu.windea.pls.lang.resolve.CwtConfigContextKt.setDynamic(CwtConfigContext, boolean) - 0.967s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.mergeOptionMetadata(CwtOptionMetadata, CwtOptionMetadata[]) - 1.698s

icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 1.026s - before: 2.21s - 1.026/92.460=1.110% - before: 2.21/104.057=2.123% // 性能有所优化
icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 8.796s - before: 12.968s - 8.796/92.460=9.513% - before: 12.968/104.057=12.462% // 性能有所优化
icu.windea.pls.lang.resolve.ParadoxExpressionService.getScriptExpressionReferences(ParadoxExpressionElement, TextRange, String, CwtConfig, ParadoxExpressionRole) - 1.026s - before: 2.585s - 1.026/92.46=1.11% - before:2.585/104.057=2.484% // 性能有所优化
```

deoptimize

```
icu.windea.pls.core.OptimizerExtensionsKt.deoptimized() - 0.567s
↖icu.windea.pls.lang.resolve.CwtConfigContextBase.getMemberRole() - 1.744s -> 0.162s
↖icu.windea.pls.config.config.CwtPropertyConfigImplBase.getSeparatorType() - 0.135s -> 0.135s
↖icu.windea.pls.config.config.CwtPropertyConfigImpl.getValueType() - 0.754s -> 0.135s
↖icu.windea.pls.config.config.CwtValueConfigImpl.getValueType() - 0.054s -> 0.054s
// 总计 (1.744+0.135+0.754+0.054)-(0.162+0.135+0.135+0.054)=2.201s
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：120s


```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 166.686s (total time) - before: 189.310s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 149.064s (total time) - before: 170.979s - 149.064/166.686=89.43% - before: 90.32%
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) 92.460s (total time) - before: 104.057s - 92.460/166.686=55.47% - before: 54.97%
```

### 分析

- [x] 将 `icu.windea.pls.lang.settings.ChronicleInternalSettings.maxDefinitionDepth` 移到 `ChronicleCapabilities.maxDefinitionDepth`（积少成多） (<1s)
- [x] `icu.windea.pls.core.OptimizerExtensionsKt.deoptimized()` - 需要考虑如何重构API，以避免装箱乃至其他开销（尽管完全可以直接进行索引访问，但是为了保持模式和风格上的一致性，考虑改为提供 `ByteOptimizer`） (<2.2s)

## A4 性能分析 构建索引时 Stellaris 游戏目录 {#a4}

> - 版本：v3.0.1
> - 日期：2026-07-29
> - 状态：告一段落
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_29_182214.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

```
(total time)

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 15.573s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 7.83s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 104.545s
icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 95.265s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 26.245s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 18.183s
--icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 7.598s
---icu.windea.pls.lang.select._extensionsKt.selectScope() - 3.277s
---icu.windea.pls.lang.resolve.CwtConfigContext$Companion.createFromMember(ParadoxScriptMember, CwtConfigGroup, ParadoxMemberRole, boolean, CwtConfigContextProvider, ParadoxMemberPath, ParadoxMemberPath) - 2.407s
--icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 2.059s
---icu.windea.pls.lang.util.ParadoxInlineScriptManager.getInlineScriptExpression(VirtualFile) - 1.595s
----icu.windea.pls.lang.util.ParadoxInlineScriptManager.isSupported(Object) - 0.638s
----icu.windea.pls.ep.resolve.expression.ParadoxPathReferenceExpressionSupport$INSTANCE.get(CwtDataType) - 0.261s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 9.744s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 8.352s
--icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.matchConstant(ParadoxScriptExpressionMatchContext) - 2.291s
---icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 1.363s
----icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized() - 0.638s
----kotlin.text.StringsKt__StringsJVMKt.equals(String, String, boolean) - 0.609s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 1.566s
--icu.windea.pls.ep.match.expression.ParadoxScriptBasicExpressionMatcher.matchBlock(ParadoxScriptExpressionMatchContext) - 0.406s
--icu.windea.pls.lang.match.ParadoxMatchProvider.matchesByPredicate(PsiElement, CwtMemberConfig) - 0.928s
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcher$INSTANCE.get(CwtDataType) - 0.725s
-icu.windea.pls.lang.match.ParadoxScriptExpressionMatchContext.getDataType() - 0.609s

icu.windea.pls.config.configGroup.CwtConfigGroupDataHolderBase.<accessors> - 290+261+116+116+87+58*7+29*6=1450ms=1.45s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.mergeOptionMetadata(CwtOptionMetadata, CwtOptionMetadata[]) - 2.03s
icu.windea.pls.config.option.CwtOptionMetadataBase.copyTo(CwtOptionMetadata) - 2.117s
icu.windea.pls.config.option.CwtOptionMetadataBase.<accessors> - ~0.551s

```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：100s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 195.576s (total time) - before: 166.686s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 180.757s (total time) - before: 149.064s - 180.757/195.576=92.42% - before: 89.43% - A1: 90.64%
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 104.545s (total time) - before: 92.460s - 104.545/195.576=53.45% - before: 55.47%
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 95.265s (total time) - before: 93.799s - 95.265/180.757=52.7% (from merged) - 93.799/149.064=62.925% (before from merged)
```

- `ParadoxConfigManager.getConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 104.545/195.576=53.455% (current) - 84.244/150.445=55.997% (A1)
- `ParadoxConfigService.resolveConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 95.265/195.576=48.710% (current) - 76.938/150.445=51.140% (A1)
- `ParadoxConfigManager.getConfigs` / `ParadoxMergedIndex.indexData` (total time) - 104.545/180.757=57.837% (current) - 84.244/136.368=61.77% (A1)
- `ParadoxConfigService.resolveConfigs` / `ParadoxMergedIndex.indexData` (total time) - 95.265/180.757=52.703% (current) - 76.938/136.368=56.419% (A1)

### 分析

- [x] 考虑将 `CwtConfigGroup` 中的规则分组数据改为直接存储到嵌套对象中，而非存储到 `UserDataHolderBase` 或 `MetadataMap` 中。
  - 这是应用级别/项目级别的缓存，并且数据数量可以认为是固定的，因此直接存储到对象中不会带来什么内存开销，同时避免了访问用户数据带来的额外耗时。
  - 这个嵌套对象也可以用来存储额外的综合属性，从而在一些地方可以适用快速返回。
- [x] 让 `MetadataMapBase` 基于 `@Volatile private var map: KeyFMap` 实现，而非直接继承自 `UserDataHolderBase`。
  - 约定是仅在构建时可变（构建逻辑是发生在同一线程中的）。构建后即是不可变的（仍然可以通过强制类型转换更改底层数据），因此不用保证线程安全。 
  - 目前直接使用 `KeyFMap`，暂时不考虑更加激进的数据结构。
- [x] 匹配类型规则时，改为在 `CwtTypeConfigMatchContext` 中使用懒加载的 `lazyRootKeys`（有时可以通过先检查 typeKey 来达成快速返回）。

## A5 性能分析 构建索引时 Stellaris 游戏目录 {#a5}

> - 版本：v3.0.1
> - 日期：2026-07-30
> - 状态：告一段落
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_30_170410.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 234.046s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 210.397s
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 11.841s
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 7.585s
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 3.728s

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 147.39s
-icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 130.646s
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 114.093s
--icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 10.883s // 似乎绕不过去， complexInfo 的缓存生命周期比 expressionReferences 的长，因此不适合直接调用 resolveInfo
--icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 2.837s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 130.313s
-kotlin.collections.MapsKt__MapsJVMKt.getOrPut() - 117.914s
--icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 117.518s
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 117.255s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigsCacheFromCache(ParadoxScriptMember) - 9.467s

icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 117.255s
-icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 62.191s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 31.579s
--icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 23.434s
-icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 8.764s

icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 35.057s
->icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 8.942s

icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 8.49s
->icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 2.771s
--icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 2.441s
---icu.windea.pls.base.annotations.ChronicleAnnotationService.check(Object, ParadoxGameType) - 0.791s
---icu.windea.pls.ep.resolve.config.CwtSwitchOverriddenConfigProvider.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.495s
---icu.windea.pls.ep.resolve.config.CwtTriggerWithParametersAwareOverriddenConfigProvider.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.330s
->icu.windea.pls.lang.resolve.CwtConfigContextKt.setDynamic(CwtConfigContext, boolean) - 2.85s // NOTE 改为直接的字段

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 8.21s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 7.188s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 1.749s
--icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.matchConstant(ParadoxScriptExpressionMatchContext) - 1.616s
---icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 1.121s
----kotlin.text.StringsKt__StringsJVMKt.equals(String, String, boolean) - 0.462s // 忽略大小写的相等性检查，可以改为使用专门的优化后的方法
----kotlin.jvm.internal.Intrinsics.checkNotNullParameter(Object, String) - 0.263s
----icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized() - 0.231s // 会访问缓存
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcher$INSTANCE.get(CwtDataType) - 0.791s

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 17.436s
icu.windea.pls.lang.util.ParadoxDefinitionManager.getDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 5.93s
icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 10.883s

icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 7.255s // 看上去已没有可进一步优化的空间
-icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedTypeConfig(CwtTypeConfigMatchContext, ParadoxDefinitionElement) - 2.871s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext, ParadoxDefinitionElement, CwtTypeConfig) - 2.013s
---icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 0.891s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getTypeConfigCandidates(CwtTypeConfigMatchContext) - 0.594s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfoFromInjection(ParadoxDefinitionElement, PsiFile, ParadoxFileInfo) - 1.22s
-icu.windea.pls.lang._extensionsKt.getFileInfo() - 1.118s
-icu.windea.pls.lang.resolve.ParadoxMemberService.getTypeKey(ParadoxDefinitionElement, String) - 0.594s
icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.706s
-icu.windea.pls.lang.util.ParadoxDefinitionManager.getSubtypeConfigs(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.31s
icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveSubtypeConfigs(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.046s
-icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, CwtSubtypeConfig) - 1.98s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesDefinitionForSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, CwtPropertyConfig) - 1.98s
---icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesPropertiesForSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, ParadoxScriptMemberContainer, List) - 1.815s
----kotlin.sequences.SequencesKt___SequencesKt.all() - 1.65s
-----kotlin.sequences.FilteringSequence$iterator$1.hasNext() - 1.221s
---icu.windea.pls.script.psi.impl.ParadoxScriptPropertyImpl.getBlock() - 0.132s
icu.windea.pls.lang.resolve.ParadoxComplexEnumValueService.resolveInfo(ParadoxScriptExpressionElement, PsiFile) - 3.663s
-icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext, ParadoxScriptExpressionElement) - 1.419s
-icu.windea.pls.lang._extensionsKt.getFileInfo() - 1.386s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.mergeOptionMetadata(CwtOptionMetadata, CwtOptionMetadata[]) - 0.330s // 性能有所优化

icu.windea.pls.ChronicleFacade.getConfigGroup(Project, ParadoxGameType) - 1.023s
-icu.windea.pls.config.configGroup.CwtConfigGroupService.getConfigGroup(ParadoxGameType) - 0.495s
-icu.windea.pls.config.configGroup.CwtConfigGroupService$Companion.getInstance(Project) - 0.396s
icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(PsiElement) - 3.461s
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getDataService() - ~1s
icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getDataService() - 2.276s // NOTE 非常明显的开销，考虑仅将清理方法和数据保存到 `@Service`

icu.windea.pls.lang.references.script.ParadoxScriptExpressionPsiReference.canResolveFor - 10.061s // NOTE 考虑改为 processor 模式？

kotlin.jvm.internal.Intrinsics.checkNotNullParameter(Object, String) - ~10s

icu.windea.pls.base.annotations.ChronicleAnnotationService.check(Object, ParadoxGameType) - 1.712s // NOTE 对于热点路径来说，这种方式并不合适……
↖icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.791s
↖icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 0.723s

icu.windea.pls.core.OptimizerExtensionsKt.deoptimized() - 1.12s
-icu.windea.pls.core.optimizer.OptimizerFactory$create$3.deoptimizeByte(byte) - 1.12s (index access: 0.2s) // NOTE 不是很理想

(string equal)
↖icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 0.462s
↖icu.windea.pls.lang.util.ParadoxInlineScriptManager.isMatched(String, Object) - 0.198s
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：90s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 234.046s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 210.397s (total time)
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 130.313s (total time)
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 117.255s (total time)
```

- `ParadoxConfigManager.getConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 130.313/234.046=55.678% (current) - 84.244/150.445=55.997% (A1)
- `ParadoxConfigService.resolveConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 117.255/234.046=50.099% (current) - 76.938/150.445=51.140% (A1)
- `ParadoxConfigManager.getConfigs` / `ParadoxMergedIndex.indexData` (total time) - 130.313/210.397=57.837% (current) - 84.244/136.368=61.77% (A1)
- `ParadoxConfigService.resolveConfigs` / `ParadoxMergedIndex.indexData` (total time) - 117.255/1210.397=52.703% (current) - 76.938/136.368=56.419% (A1)

### 分析

- [x] P1 通过添加 Kotlin 编译器参数（`-Xno-param-assertions` `-Xno-call-assertions` `-Xno-receiver-assertions`）以禁用非空检查（`checkNotNullParameter(arg, "argName")`）。 (10s+)
- [x] P1 新增扩展函数 `String?.equalsFast`，以便快速比较纯 ASCII 字符串（主要应用于 `ParadoxExpressionBase.matchesConstant`）。 (~0.6s)
- [x] P1 将 `CwtConfigManipulationService.expandConfigExpression` 改为 processor 模式，以优化性能 (10s+)
  - `ProcessorScope.anyFrom({ constraint.test(it.type) }) { configs.expandConfigExpression { process(it) } }` - 这是什么鬼写法？
  - `ProcessorScope.anyFrom({ config.expandConfigExpression { process(it) } }) { constraint.test(it.type) }` - 这样会更直观一点。
- [x] P1 对于频繁调用的服务类，考虑不直接声明为 `@Service`，而是另外提供 `@Service class LifecycleService`。这种场合下，调用 `getInstance()` 可能积累数秒的耗时。 (3s+)
  - 目前仅针对 `ParadoxAnalysisDataService`
- [x] `CwtConfigContext.dynamic` - 从用户数据改为直接的字段。 (<2.8s)
- [x] 至少对于热点路径上的各类 EP，移除对 `@WithGameTypeEp` 的使用。这种场合下，调用 `ChronicleAnnotationService.check` 可能会积累数秒的耗时。(~1.7s)
  - 包括：`CwtRelatedConfigProvider` `CwtOverriddenConfigProvider` `CwtConfigContextProvider` `CwtDeclarationConfigContextProvider`
- [x] 不再为（需要优化内存开销的）枚举提供 `ByteOptimizer`，而是直接提供对应的内联方法。这是一个更加激进的优化方案，但完全可行。 (~1s)
- [x] 对于 `ParadoxModifierInfo` 和 `ParadoxParameterInfo`，因为会加入缓存，改为使用基于 `@Volatile` 的懒加载
- [x] 对于以下模块中的代码，考虑进行更加激进的优化（主要是尽可能地使用 `forEachFast` 等方法）。
  - [x] `icu.windea.pls.core.match`
  - [x] `icu.windea.pls.config.manipulation`
  - [x] `icu.windea.pls.config.util`
  - [x] `icu.windea.pls.lang.match`
  - [x] `icu.windea.pls.lang.resolve`
  - [x] `icu.windea.pls.lang.manipulation`
  - [x] `icu.windea.pls.lang.references`
  - [x] `icu.windea.pls.lang.util`

### 修订

> 日期：2026-10-23

根据基准测试（`StdlibFastExtensionsBenchmark`），`String?.equalsFast` 相比惯用写法反而通常拥有更差的性能。需要进行回退。

参见：[adr/add-benchmarks.md](../adr/add-benchmarks.md)

## A5b 性能分析 构建索引时 Stellaris 游戏目录 {#a5b}

> - 版本：v3.0.1
> - 日期：2026-07-31
> - 状态：告一段落（存在搁置的事项）
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_07_31_171545.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 131.47s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 112.708s
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 9.2s // 目前来说，这完全不算什么
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 5.201s
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 4.001s // 对于目前的方案（基于 PSI 而非 LighterAST），没有更多优化空间了
--<parse PSI> - >3.6s
--<process definition> - 0.064s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getTypeConfigCandidates(CwtTypeConfigMatchContext) - 0.24s

icu.windea.pls.lang.index.ParadoxIncludedDirectoryIndex.indexData(FileContent) - 6.934s
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 6.934s // 级联
icu.windea.pls.lang.index.ParadoxFileLocaleIndex.indexData(FileContent) - 2.681s
-com.intellij.util.indexing.FileContentImpl.getLighterAST() - 2.641s // 没有更多优化空间了

icu.windea.pls.lang.index.stubs.ParadoxLocalisationStubDefinition.parseContentsLight(ASTNode) - 2.601s (max of loc stub related)
icu.windea.pls.lang.index.stubs.ParadoxScriptStubRegistry$PropertyFactory.createStub(LighterAST, LighterASTNode, StubElement) - 1.520s (max of script stub related)

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 81.26s
-icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 73.335s
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 63.254s
-icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 6.161s
-icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 1.88s // 应该没什么优化空间了

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 73.146s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 66.344s
--icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 66.224s
---TODO

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 10.884s - before: 17.436s // 性能有所优化
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 4.241s
TODO

icu.windea.pls.lang.util.ParadoxComplexEnumValueManager.getInfo(ParadoxScriptExpressionElement) - 6.161s - before: 10.883s // 性能有所优化
-icu.windea.pls.lang.resolve.ParadoxComplexEnumValueService.resolveInfo(ParadoxScriptExpressionElement, PsiFile) - 2.72s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedComplexEnumConfig(CwtComplexEnumConfigMatchContext, ParadoxScriptExpressionElement) - 1.2s // 应该没什么优化空间了
--icu.windea.pls.lang._extensionsKt.getFileInfo() - 0.6s

icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterized(String, boolean, boolean) - 1.32s
↖icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 0.28s
↖icu.windea.pls.model.expressions.ParadoxExpressionBase._isParameterized_delegate$lambda$0(ParadoxExpressionBase) - 0.2s
↖icu.windea.pls.ep.index.ParadoxShaderEffectMergedIndexSupport.buildDataForExpression(ParadoxScriptStringExpressionElement, Map, ParadoxDefinitionCandidateInfo, List) - 0.2s
icu.windea.pls.base.annotations.ChronicleAnnotationService.check(Object, ParadoxGameType) - 0.24s

icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 11.098s // NOTE 存在并发访问
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedFileInfo(VirtualFile) - 9.378s
-->icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo(VirtualFile) - 7.778s
--->icu.windea.pls.lang.analysis.ParadoxAnalysisService.getRootMetadata(Path) - 7.577s
---->icu.windea.pls.ep.analysis.ParadoxExecutableFileBasedGameMetadataProvider.getRootMetadata(Path) - 6.894s
-----icu.windea.pls.lang.analysis.ParadoxGameManager.getExecutablePath(ParadoxGameType, Path) - 6.732s
--icu.windea.pls.lang.analysis.ParadoxAnalysisLifecycleService$Companion.ensureLoaded() - 0.84s // NOTE 存在并发访问
--icu.windea.pls.core.util.OnceMarker.mark() - 0.12s

icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 32.239s - before: 62.191s // 性能有所优化
icu.windea.pls.lang.resolve.ParadoxConfigService.getFlattenedConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 17.527s
icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 17.447s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 20.688s - before: 31.579s // 性能有所优化
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 14.927s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 4.162s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 3.722s
--icu.windea.pls.lang.match.ParadoxExpressionMatchService.lambda 'forEachFast' in matchScriptExpression() - 3.241s
---icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.matchConstant(ParadoxScriptExpressionMatchContext) - 1.2s
----icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 0.84s - before: 1.121s
-----icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized() - 0.36s
-----icu.windea.pls.core.StdlibFastExtensionsKt.equalsFast(String, String, boolean) - 0.32s - before: 0.462s  // 性能有所优化
---icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 0.68s
---icu.windea.pls.lang.match.ParadoxMatchResultProvider.forDefinition(PsiElement, Project, String, CwtDataExpression) - 0.2s
----icu.windea.pls.lang.match.ParadoxMatchService.processingMergedIndex() - 0.12s // 访问线程上下文
--com.google.common.collect.RegularImmutableList.get(int) - 0.016s
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcher$INSTANCE.get(CwtDataType) - 0.44s

icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 3.041s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 1.92s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.32s
---icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.lambda 'forEachFast' in optimize() - 1.08s
----icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.8s
-----com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.16s
----java.util.ArrayList.add(Object) - 0.2s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionBlockMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 0.32s
-com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.521s // 考虑缓存

icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 8.567s
icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 3.050s // 应该没什么优化空间了
-icu.windea.pls.lang.match.ParadoxMatchProcessor.process(List, ParadoxMatchOptions) - 2.890s
--icu.windea.pls.lang.search.util.ParadoxTransformingQuery.findFirst() - 2.050s // NOTE 脏数据
icu.windea.pls.lang.util.ParadoxDefinitionManager.getDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.801s
icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 2.322s

icu.windea.pls.config.config.CwtFileConfigResolver.resolve(CwtFile, CwtConfigGroup, String) - 61.64s
icu.windea.pls.config.util.CwtConfigResolverManager.getConfigs(PsiElement, CwtFile, CwtConfigGroup) - 43.577s
icu.windea.pls.core.PlatformExtensionsKt.createPointer(PsiElement, PsiFile, Project) - 14.384s

icu.windea.pls.lang.util.ParadoxExpressionManager.isParameterized(String, boolean, boolean) - 1.32s
icu.windea.pls.lang.match.ParadoxMatchService.processingMergedIndex() - 1.162s // 访问线程上下文
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：~80s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 131.47s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 112.708s (total time)
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 73.146s (total time)
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 66.224s (total time)
```

- `ParadoxMergedIndex.indexData` / `CwtConfigSymbolIndex.indexData` (total time) - 112.708/9.2=12.25087 (current) - 136.368/5.458=24.98498 (A1)
- `ParadoxConfigManager.getConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 73.146/131.47=55.637% (current) - 84.244/150.445=55.997% (A1)
- `ParadoxConfigService.resolveConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 66.224/131.47=50.372% (current) - 76.938/150.445=51.140% (A1)
- `ParadoxConfigManager.getConfigs` / `ParadoxMergedIndex.indexData` (total time) - 73.146/131.47=55.637% (current) - 84.244/136.368=61.77% (A1)
- `ParadoxConfigService.resolveConfigs` / `ParadoxMergedIndex.indexData` (total time) - 73.146/112.708=64.899% (current) - 76.938/136.368=56.419% (A1)

### 分析

- [x] 对于 `icu.windea.pls.model.expressions.ParadoxExpressionBase`，使用内存友好的懒加载属性
- [x] 对于 EP `icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatchOptimizer`，添加全局缓存
- [x] 移除所有 `@WithGameTypeEP`，注解改为仅作标记，不再使用基于注解的游戏类型检测（除留到以后重构的 `ParadoxDefinitionDataProvider` 和 `ParadoxDefinitionPresentationProvider`）
- [x] 进一步优化 `CollectionsFastExtensions.kt` 和 `StdlibFastExtensions.kt`，以尽可能避免不必要的内存开销
- [x] 对于 `icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo` 和 `icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo`，需要考虑重构和优化（保证写入用户数据时的原子性）

## A6 性能分析 构建索引时 Stellaris 游戏目录 {#a6}

> - 版本：v3.0.1
> - 日期：2026-08-01
> - 状态：TODO
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_08_01_170945.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 197.369s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 169.346s
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 12.739s
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 10.59s
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 4.35s

icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 9.322s - before: 11.098s // 性能有所优化，但不太明显
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedFileInfo(VirtualFile) - 8.548s
--icu.windea.pls.core.util.values.LazyValue.initialize() - 6.999s
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doResolveFileInfo(VirtualFile) - 6.956s
----icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo(VirtualFile) - 5.319s
-----icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedRootInfo(VirtualFile) - 5.319s
------icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doResolveRootInfo(VirtualFile) - 5.190s
-------icu.windea.pls.lang.analysis.ParadoxAnalysisService.getRootMetadata(Path) - 5.147s
----icu.windea.pls.lang.analysis.ParadoxAnalysisService.resolveFileInfo(VirtualFile, ParadoxRootInfo) - 1.206s // 完全可以接受
-----icu.windea.pls.lang.analysis.ParadoxAnalysisService.isIgnoredFile(ParadoxPath, String) - 0.473s // 完全可以接受
-----icu.windea.pls.lang.analysis.ParadoxAnalysisService.resolvePathAndEntry(String, boolean, ParadoxRootInfo) - 0.384s
--icu.windea.pls.core.util.values.LazyValue.check() - 0.86s
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doCheckFileInfo(ParadoxFileInfo) - 0.774s

icu.windea.pls.lang.analysis.ParadoxAnalysisService.getRootMetadata(Path) - 5.147s // 这样应该已经可以了
-icu.windea.pls.ep.analysis.ParadoxExecutableFileBasedGameMetadataProvider.getRootMetadata(Path) - 4.109s - before: 6.894s
--icu.windea.pls.lang.analysis.ParadoxGameManager.getExecutablePath(ParadoxGameType, Path) - 3.979s
-icu.windea.pls.ep.analysis.ParadoxLauncherSettingsJsonBasedGameMetadataProvider.getRootMetadata(Path) - 0.519s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 102.215s
-icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 91.029s - before: 66.224s
--icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 44.632s - before: 32.239
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 29.21s - before: 20.688s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 21.164s
--icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 6.842s - before: 8.567s
-->icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 4.776s
--icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 2.193s - before: 3.041s
---icu.windea.pls.lang.match.ParadoxMatchService.lambda 'forEachFast' in optimize() - 1.634s
----icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 1.29s
-----icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 1.204s
----icu.windea.pls.ep.match.expression.ParadoxScriptExpressionBlockMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 0.258s
com.intellij.openapi.progress.ProgressManager.checkCanceled() - 2.33s // 这是必要的，目前就这样
-icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 0.947s
--icu.windea.pls.lang.match.ParadoxMatchProcessor.process(List, ParadoxMatchOptions) - 0.473S

icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 44.632s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 44.632s
--icu.windea.pls.core.RecursionExtensionsKt.withRecursionGuard() - 33.106s
-->icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 21.728s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getFlattenedConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 21.685s
----icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 19.865s
-----icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 5.977s
----icu.windea.pls.config._extensionsKt.sortedByPriority() - 1.634s
--icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 6.236s
---icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 4.86s // 值得注意（但这应当是无法避免的）
--icu.windea.pls.lang._extensionsKt.selectRootFile() - 1.462s

icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 22.373s
-icu.windea.pls.lang.resolve.ParadoxConfigService.lambda 'buildList' in flattenConfigsForConfigContext() - 13.724s
-icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 2.322s
-icu.windea.pls.lang.resolve.ParadoxConfigService.matchConfigsForConfigContext(PsiElement, ParadoxExpression, List, CwtConfigGroup, ParadoxMatchOptions) - 1.72s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 1.334s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 5.977s
-icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineAlias(CwtPropertyConfig, String) - 3.096s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineAlias(CwtPropertyConfig, CwtAliasConfig) - 1.548s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.deepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 0.473s
-icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineSingleAlias(CwtPropertyConfig) - 2.709s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineSingleAlias(CwtPropertyConfig, CwtSingleAliasConfig) - 2.364s
---icu.windea.pls.config.manipulation.CwtConfigManipulationService.deepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 1.677s
icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 0.86s
>com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.129s+0.086s
icu.windea.pls.core.util.metadata.MetadataMapBase.get(Key) - 0.172s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.deepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 2.15s // NOTE 可以考虑特别处理子规则仅有一个的情况，或者改为使用 SmartList
icu.windea.pls.config.manipulation.CwtConfigManipulationService.doDeepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 2.15s (collapsed)
-icu.windea.pls.config.manipulation.CwtConfigManipulationService.injectConfigsForDeepCopy(CwtMemberConfig, CwtMemberConfig, List) - 1.247s
--icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 0.688s // NOTE 也许可以延迟应用递归守卫
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 0.817s
--icu.windea.pls.config.config.CwtPropertyConfigBase.delegated(List) - 0.215s
--kotlin.collections.CollectionsKt__MutableCollectionsKt.addAll(Collection, Iterable) - 0.129s // 可以进行更激进的优化

icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 4.86s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.58s
--icu.windea.pls.lang.util.ParadoxDefinitionManager.getSubtypeConfigs(ParadoxDefinitionInfo, ParadoxMatchOptions) - 1.505s
---icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveSubtypeConfigs(ParadoxDefinitionInfo, ParadoxMatchOptions) - 1.462s
----icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, CwtSubtypeConfig) - 1.419s
-----icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesDefinitionForSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, CwtPropertyConfig) - 1.376s
------icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesPropertiesForSubtype(CwtSubtypeConfigMatchContext, ParadoxDefinitionElement, ParadoxScriptMemberContainer, List) - 1.204s // 没什么优化空间
-------kotlin.sequences.SequencesKt___SequencesKt.all() - 1.118s // 这是必要的，需要遍历所有脚本属性
--------kotlin.sequences.FilteringSequence$iterator$1.hasNext() - 0.645s
--------icu.windea.pls.lang.match.ParadoxConfigMatchService.lambda 'all' in matchesPropertiesForSubtype() - 0.43s
---------icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 0.215s // 没什么优化空间
--icu.windea.pls.lang.resolve.CwtDeclarationConfigContextBase.getConfig(CwtDeclarationConfig) - 0.817s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigForDeclarationConfigContext(CwtDeclarationConfigContext, CwtDeclarationConfig) - 0.817s
----icu.windea.pls.ep.resolve.config.CwtBaseDeclarationConfigContextProvider.getConfig(CwtDeclarationConfigContext, CwtDeclarationConfig) - 0.129s
--icu.windea.pls.lang.resolve.ParadoxConfigService.getDeclarationConfigContext(PsiElement, CwtConfigGroup, String, String, List) - 0.258s
---com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.172s // 考虑缓存？

icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 21.164s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 15.228s
--icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 9.825s
---icu.windea.pls.lang.select._extensionsKt.selectScope() - 3.786s // 值得注意
---icu.windea.pls.lang.resolve.CwtConfigContext$Companion.createFromMember(ParadoxScriptMember, CwtConfigGroup, ParadoxMemberRole, CwtConfigContextProvider, ParadoxMemberPath, ParadoxMemberPath) - 2.538s
----icu.windea.pls.model.paths.ParadoxMemberPathKt.internSubPath(String) - 1.979s // 这是必要的，但是路径模型的实现代码仍然可以进一步改进
---icu.windea.pls.lang._extensionsKt.getDefinitionInfo() - 1.247s
---icu.windea.pls.model.paths.ParadoxMemberPath.relativize$default(ParadoxMemberPath, ParadoxMemberPath, String, int, Object) - 0.905s // NOTE 可以考虑更激进的优化
----icu.windea.pls.core.collections.CollectionExtensionsKt.removePrefixOrNull(List, List, Object) - 0.603s
---icu.windea.pls.model.ParadoxDefinitionInfo.getMemberPath() - 0.645s // NOTE 可以考虑更激进的优化
--icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 2.452s
---icu.windea.pls.lang.util.ParadoxInlineScriptManager.getInlineScriptExpression(VirtualFile) - 1.976s
----icu.windea.pls.lang.util.ParadoxInlineScriptManager.isSupported(Object) - 0.775s
----icu.windea.pls.ep.resolve.expression.ParadoxFilePathReferenceExpressionSupport.extract(CwtDataExpression, PsiElement, String, boolean) - 0.516s // 值得注意（但这里的算法是已经优化过的）
----icu.windea.pls.ep.resolve.expression.ParadoxPathReferenceExpressionSupport$INSTANCE.get(CwtDataType) - 0.430s
-icu.windea.pls.lang._extensionsKt.selectGameType() - 0.516s
-com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.344s
-icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 4.173s // NOTE 目前是直接基于 PSI 遍历的

icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 2.193s
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 1.419s // 看起来确实没什么优化空间了
->icu.windea.pls.ep.resolve.config.CwtSwitchOverriddenConfigProvider.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.86s
->icu.windea.pls.ep.resolve.config.CwtTriggerWithParametersAwareOverriddenConfigProvider.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 0.43s
-com.intellij.openapi.extensions.ExtensionPointName.getExtensionList() - 0.602s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 7.443s - before: 4.162s - 看起来确实没什么优化空间了
-icu.windea.pls.lang.match.ParadoxExpressionMatchService.lambda 'forEachFast' in matchScriptExpression() - 4.774s
--icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.matchConstant(ParadoxScriptExpressionMatchContext) - 1.850s
---icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 1.549s - before: 0.84s
----icu.windea.pls.core.StdlibFastExtensionsKt.equalsFast(String, String, boolean) - 0.646s - before: 0.32s
----icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized() - 0.645s - before: 0.36s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 0.946s
icu.windea.pls.lang.match.ParadoxMatchService.processingMergedIndex() - 1.894s

icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 5.592s - 看起来确实没什么优化空间了
-icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedTypeConfig(CwtTypeConfigMatchContext, ParadoxDefinitionElement) - 2.882s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext, ParadoxDefinitionElement, CwtTypeConfig) - 2.280s
---icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 1.333s
icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 4.173s
icu.windea.pls.model.paths.ParadoxMemberPathBase.normalize() - 2.409s
-icu.windea.pls.model.paths.ParadoxMemberPathKt.internSubPath(String) - 2.068s // 这是必要的
icu.windea.pls.config.configExpression.CwtDataExpressionMetadataBase.getValue() - 0.172s

icu.windea.pls.lang._extensionsKt.selectRootFile() - 1.462s // 为了优化性能而大幅重构相关代码并无必要……

icu.windea.pls.script.psi.ParadoxScriptPsiExtensionsKt.isDataExpression(ParadoxScriptExpressionElement) - 1.463s
icu.windea.pls.script.psi.ParadoxScriptPsiExtensionsKt.isPropertyValue(ParadoxScriptValue) - 0.56s
icu.windea.pls.script.psi.ParadoxScriptPsiExtensionsKt.isDirectValue(ParadoxScriptValue) - 1.247s

icu.windea.pls.lang.util.ParadoxExpressionManager.getExpressionReferences(ParadoxScriptExpressionElement) - 121.8s 
>icu.windea.pls.lang.util.ParadoxExpressionManager.doGetExpressionReferences(ParadoxScriptExpressionElement) - 106.946s // NOTE 如果索引时绕过缓存，可以避免这15s的额外耗时 
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 91.936s
--icu.windea.pls.lang.util.ParadoxExpressionManager.lambda 'run' in doGetExpressionReferences() - 9.204s
--icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 3.012s
--icu.windea.pls.lang.psi.ParadoxPsiExtensionsKt.isDefinitionTypeKey(ParadoxScriptPropertyKey) - 1.077s
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：~90s

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 197.369s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 169.346s (total time)
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 102.215s (total time)
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 91.029s (total time)
```

- `ParadoxMergedIndex.indexData` / `CwtConfigSymbolIndex.indexData` (total time) - 168.346/12.739=13.21501 (current) - 136.368/5.458=24.98498 (A1)
- `ParadoxConfigManager.getConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 102.215/197.369=51.789% (current) - 84.244/150.445=55.997% (A1)
- `ParadoxConfigService.resolveConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 91.029/197.369=46.121% (current) - 76.938/150.445=51.140% (A1)
- `ParadoxConfigManager.getConfigs` / `ParadoxMergedIndex.indexData` (total time) - 102.215/169.346=60.359% (current) - 84.244/136.368=61.77% (A1)
- `ParadoxConfigService.resolveConfigs` / `ParadoxMergedIndex.indexData` (total time) - 91.029/169.346=53.754% (current) - 76.938/136.368=56.419% (A1)

### 分析

- [x] 检查特定的 `Language` 和 `FileType` 时，尽可能地直接检查引用相等性。
- [x] 对于 `ParadoxDefinitionInfo.getMemberPath`，可以考虑更激进的优化（直接构建不可变列表） (<0.43s)
- [x] 对于 `List<T>.removePrefixOrNull` 和 `List<T>.removeSuffixOrNull`，可以考虑更激进的优化，改进算法，并且移到 `CollectionFastExtraExtensions.kt`。 (<0.603s)
- [x] 对于 `isScriptedVariableValue` `isPropertyValue` `isDirectValue` 等扩展方法，如果预先缓存 `parent` 的话，可以带来微小但确定的耗时优化。 (<1.8s)
- [x] 考虑为 analysis/match/resolve.config/resolve.expression 中的所有EP实现提供全局缓存。
- [x] 考虑为合并索引提供专门的上下文对象，直接在其中缓存 expressionReferences，并且跳过不需要的逻辑，重构相关代码。 (~25s)
- [ ] （忽略或搁置）~~对于 `ParadoxInlineScriptManager.getInlineScriptExpression`，可以考虑不走 `ParadoxPathReferenceExpressionSupport.extract`。~~ (<1.032s)
- [ ] （忽略或搁置）~~对于 `CwtConfigManipulationService.injectConfigsForDeepCopy`，可以考虑延迟应用递归守卫。~~ (~0.5s)

## A7 性能分析 构建索引时 Stellaris 游戏目录 {#a7}

> - 版本：v3.0.1
> - 日期：2026-08-04
> - 状态：TODO
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_08_04_141908.jfr`

### 步骤

- 清空缓存，重新打开 IDE。
- 打开 Stellaris 游戏目录，等待索引构建完成。

### 详情

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 181.105s
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 165.652s
-icu.windea.pls.lang.index.ParadoxDefinitionIndex.indexData(PsiFile) - 9.861s
-icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.indexData(PsiFile) - 3.694s
-icu.windea.pls.lang.index.CwtConfigSymbolIndex.indexData(PsiFile) - 1.482s

icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 165.652s
-icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForScriptFile(ParadoxScriptFile, Map) - 156.286s
--icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.visitElement(PsiElement) - 156.130s (collapsed)
---icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.visitStringExpressionElement(ParadoxScriptStringExpressionElement) - 132.556s
----icu.windea.pls.ep.index.ParadoxMergedIndexSupportFromExpressionReferencesBase.buildDataForExpression(ParadoxScriptStringExpressionElement, ParadoxMergedIndexScriptContext) - 129.043s // 预期的性能瓶颈
---icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.handleContext(PsiElement) - 16.879s
----icu.windea.pls.lang.util.ParadoxDefinitionCandidateManager.getInfo(ParadoxDefinitionElement) - 16.099s
-----icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 15.421s
------icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 6.483s // NOTE 在构建合并索引时，这里可以考虑绕过常规缓存
---com.intellij.psi.PsiRecursiveElementWalkingVisitor.visitElement(PsiElement) - 5.811s 
-icu.windea.pls.lang.index.ParadoxMergedIndex.buildDataForLocalisationFile(ParadoxLocalisationFile, Map) - 9.366s

icu.windea.pls.ep.index.ParadoxMergedIndexSupportFromExpressionReferencesBase.buildDataForExpression(ParadoxScriptStringExpressionElement, ParadoxMergedIndexScriptContext) - 129.043s
-icu.windea.pls.lang.index.ParadoxMergedIndexScriptContextBase.getExpressionReferences() - 125.865s
--icu.windea.pls.lang.index.ParadoxMergedIndexScriptContextBase.computeExpressionReferences() - 125.839s
---icu.windea.pls.lang.index.ParadoxMergedIndexScriptContextBase.getConfigs() - 121.227s
----icu.windea.pls.lang.index.ParadoxMergedIndexScriptContextBase.computeConfigs() - 121.149s // 预期的性能瓶颈
-----icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 120.811s // NOTE 在构建合并索引时，这里可以考虑绕过常规缓存
------icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 108.127s
-------icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 107.763s
---icu.windea.pls.core.PlatformExtensionsKt.collectReferences(PsiReference) - 3.26s
----icu.windea.pls.core.PlatformExtensionsKt.doCollectReferences(PsiReference, List) - 2.71s
-icu.windea.pls.ep.index.ParadoxMergedIndexSupportFromExpressionReferencesBase.buildDataFromReference(PsiReference, ParadoxMergedIndexContext) - 2.005s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 123.048s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 110s
--icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 109.61s

icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 109.61s
-icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 55.196s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 34.604s
-icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 8.836s
--icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 4.995s
-icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 2.419s
-com.intellij.openapi.progress.ProgressManager.checkCanceled() - 1.646s
-icu.windea.pls.model.expressions.ParadoxExpressionResolver.resolve(ParadoxExpressionElement, ParadoxMatchOptions) - 1.404s
-icu.windea.pls.config._extensionsKt.filterProperties() - 1.515s
-icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 0.676s
-icu.windea.pls.config._extensionsKt.filterValues() - 0.182s

icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 55.222s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 55.092s
--icu.windea.pls.core.RecursionExtensionsKt.withRecursionGuard() - 41.35s
-->icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 32.641s
----icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 29.986s
----icu.windea.pls.config._extensionsKt.sortedByPriority() - 2.369s
-->icu.windea.pls.ep.resolve.config.CwtInlineScriptUsageConfigContextProvider.getConfigs(CwtConfigContext, ParadoxMatchOptions) - 0.158s
---icu.windea.pls.core.cache.CancelableCache.invalidate(Object) - 3.886s // NOTE 除非保证线程安全（这会增加代码复杂度），否则这仍然是必要的
--icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getCacheKey(CwtConfigContext, ParadoxMatchOptions) - 6.424s
---icu.windea.pls.model.ParadoxDefinitionInfo.getDeclaration(ParadoxMatchOptions) - 4.342s
----icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveDeclaration(ParadoxDefinitionInfo, ParadoxMatchOptions) - 2.292s
-----icu.windea.pls.lang.util.ParadoxDefinitionManager.getSubtypeConfigs(ParadoxDefinitionInfo, ParadoxMatchOptions) - 1.612s
-----icu.windea.pls.lang.resolve.CwtDeclarationConfigContextBase.getConfig(CwtDeclarationConfig) - 0.468s
---icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.lambda 'buildString' in getCacheKey() - 1.144s
--icu.windea.pls.lang._extensionsKt.selectRootFile() - 2.421s // NOTE 如果将 rootInfo/rootFile 直接保存为 configContext 的字段，这里的耗时可以消除

icu.windea.pls.lang.resolve.ParadoxConfigService.flattenConfigsForConfigContext(CwtConfigContext, ParadoxMatchOptions) - 30.168s (collapsed)
-icu.windea.pls.lang.resolve.ParadoxConfigService.lambda 'buildList' in flattenConfigsForConfigContext() - 17.467s
->icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineForConfigContext(CwtPropertyConfig, String) - 6.74s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineAlias(CwtPropertyConfig, String) - 2.783s
--icu.windea.pls.config.manipulation.CwtConfigManipulationService.inlineSingleAlias(CwtPropertyConfig) - 2.731s
-icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 4.397s
-icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 3.336s
-icu.windea.pls.lang.resolve.ParadoxConfigService.matchConfigsForConfigContext(PsiElement, ParadoxExpression, List, CwtConfigGroup, ParadoxMatchOptions) - 1.742s

icu.windea.pls.config.manipulation.CwtConfigManipulationService.deepCopyConfigs(CwtMemberConfig, CwtMemberConfig) - 2.393s
icu.windea.pls.config.config.CwtConfigService.injectConfigs(CwtMemberConfig, CwtMemberConfig, List) - 1.145s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 37.94s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 25.282s
--icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 19.972s
---icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 13.181s
---icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 2.731s
---icu.windea.pls.ep.resolve.config.CwtInlineScriptUsageConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 1.224s
---icu.windea.pls.ep.resolve.config.CwtDefineVariableConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 1.067s
--icu.windea.pls.lang.resolve.ParadoxMemberService.getPath$default(ParadoxMemberService, PsiElement, int, int, boolean, int, Object) - 3.152s // NOTE 也许可以将相关信息存储到存根索引中
--icu.windea.pls.lang._extensionsKt.selectGameType() - 1.092s
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 0.572s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 8.221s // 考虑到算法复杂度，目前应该没什么优化空间了
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 7.077s
--icu.windea.pls.ep.match.expression.ParadoxScriptConstantExpressionMatcher.matchConstant(ParadoxScriptExpressionMatchContext) - 2.418s
---icu.windea.pls.model.expressions.ParadoxExpressionBase.matchesConstant(String) - 1.742s
----icu.windea.pls.core.StdlibFastExtensionsKt.equalsFast(String, String, boolean) - 0.936s
----icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized() - 0.468s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchScopeFieldExpression(ParadoxScriptExpressionMatchContext) - 0.884s
---icu.windea.pls.lang.match.ParadoxMatchResultProvider.forScopeFieldExpression(CwtConfigGroup, String, CwtDataExpression, PsiElement) - 0.858s
--icu.windea.pls.ep.match.expression.ParadoxScriptBasicExpressionMatcher.matchBlock(ParadoxScriptExpressionMatchContext) - 0.624s
--icu.windea.pls.ep.match.expression.ParadoxScriptCoreExpressionMatcher.matchDefinition(ParadoxScriptExpressionMatchContext) - 0.312s
-icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcher$INSTANCE.getAll(CwtDataType) - 0.728s

icu.windea.pls.lang.match.ParadoxMatchService.optimize(List, PsiElement, ParadoxExpression, ParadoxMatchOptions) - 4.578s // 存在的优化空间过于微不足道
-icu.windea.pls.core.collections.CollectionFastExtensionsKt.forEachFast() - 3.797s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionOverriddenMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 2.861s
---icu.windea.pls.lang.resolve.ParadoxConfigService.getOverriddenConfigs(PsiElement, CwtMemberConfig) - 2.523s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionBlockMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 0.39s
--icu.windea.pls.ep.match.expression.ParadoxScriptExpressionConstantMatchOptimizer.optimize(List, ParadoxScriptExpressionMatchOptimizerContext) - 0.338s

icu.windea.pls.core.util.ProcessorScope.anyFrom() - 1.537s
-icu.windea.pls.config.config.CwtConfigExtensionsKt.expandConfigExpression(Collection, Function1) - 0.91s
-java.lang.invoke.Invokers$Holder.linkToTargetMethod(Object, Object) - 0.497s

icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 6.717s
-icu.windea.pls.lang.match.ParadoxConfigMatchService.getMatchedTypeConfig(CwtTypeConfigMatchContext, ParadoxDefinitionElement) - 2.915s
--icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesType(CwtTypeConfigMatchContext, ParadoxDefinitionElement, CwtTypeConfig) - 2.213s
---icu.windea.pls.lang.match.ParadoxConfigMatchService.matchesTypeFast(CwtTypeConfigMatchContext, CwtTypeConfig) - 2.083s
----icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 1.593s // NOTE 也许可以将相关信息存储到存根索引中
--icu.windea.pls.lang.match.ParadoxConfigMatchService.getTypeConfigCandidates(CwtTypeConfigMatchContext) - 0.494s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfoFromInjection(ParadoxDefinitionElement, PsiFile, ParadoxFileInfo) - 1.274s
--icu.windea.pls.script.psi.impl.ParadoxScriptPropertyImpl.getName() - 0.702s
--icu.windea.pls.lang.util.ParadoxDefinitionInjectionManager.isMatched(String, Object) - 0.364s // NOTE 这个耗时可以被降低，因为允许的模式是已知的，可以用来限定长度
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(PsiElement) - 0.834s
-icu.windea.pls.lang.resolve.ParadoxMemberService.getTypeKey(ParadoxDefinitionElement, String) - 0.391s

icu.windea.pls.model.expressions.ParadoxExpressionResolver.resolve(ParadoxExpressionElement, ParadoxMatchOptions) - 1.534s // NOTE 考虑优化
-icu.windea.pls.model.expressions.ParadoxPsiBasedExpression.<init>(ParadoxExpressionElement) - 1.274s
--icu.windea.pls.core.match.TextMatcher.matchesInt$default(TextMatcher, String, int, int, boolean, int, Object) - 0.234s // `text.lengh` 在这里被访问了两次……
---icu.windea.pls.core.match.TextMatcher.matchesInt(String, int, int, boolean) - 0.156s
--icu.windea.pls.core.match.TextMatcher.matchesFloat$default(TextMatcher, String, int, int, boolean, boolean, int, Object) - 0.104s
---icu.windea.pls.core.match.TextMatcher.matchesFloat(String, int, int, boolean, boolean) - 0.078s

icu.windea.pls.core.match.TextMatcher.matchesInt$default(TextMatcher, String, int, int, boolean, int, Object) - 0.416s
-icu.windea.pls.core.match.TextMatcher.matchesInt(String, int, int, boolean) - 0.338s
--icu.windea.pls.core.match.TextMatcher.matchesIntInternal(String, int, int, boolean) - 0.260s

icu.windea.pls.model.expressions.ParadoxExpressionBase.isParameterized - 0.78s
icu.windea.pls.ChronicleFacade.getConfigGroup(Project, ParadoxGameType) - 0.625s
icu.windea.pls.config.configExpression.CwtDataExpressionMetadataBase.getValue - 0.152s
icu.windea.pls.core.StdlibExtensionsKt.unquote(String, char) - 0.286s

icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getFileInfo(VirtualFile) - 8.767s
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedFileInfo(VirtualFile) - 7.388s
--icu.windea.pls.core.util.values.LazyValue.initialize() - 5.798s
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.getRootInfo(VirtualFile) - 4.442s
----icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedRootInfo(VirtualFile) - 4.416s
-----icu.windea.pls.lang.analysis.ParadoxAnalysisService.resolveRootInfo(VirtualFile) - 4.207s
------icu.windea.pls.lang.analysis.ParadoxAnalysisService.lambda 'forEachFast' in getRootMetadata() - 3.943s
-------icu.windea.pls.ep.analysis.ParadoxExecutableFileBasedGameMetadataProvider.getRootMetadata(Path) - 2.999s // 暂时没有什么思路
--------icu.windea.pls.lang.analysis.ParadoxGameManager.getExecutablePath(ParadoxGameType, Path) - 2.973s
-------icu.windea.pls.ep.analysis.ParadoxLauncherSettingsJsonBasedGameMetadataProvider.getRootMetadata(Path) - 0.421s
-------icu.windea.pls.ep.analysis.ParadoxMetadataJsonBasedModMetadataProvider.getRootMetadata(Path) - 0.314s
---icu.windea.pls.lang.analysis.ParadoxAnalysisService.resolveFileInfo(VirtualFile, ParadoxRootInfo) - 1.042s
--icu.windea.pls.core.util.values.LazyValue.check() - 1.121s // NOTE 可以考虑优化
---icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetCachedRootInfo(VirtualFile) - 1.069s // NOTE 如果可以直接将 rootInfo 标记为已失效，这里的耗时可以消除大部分
-icu.windea.pls.lang.analysis.ParadoxAnalysisManager.doGetForcedFileInfo(VirtualFile) - 0.859s

icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 37.94s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember) - 25.282s
icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 123.048s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 110.026s
icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 22.141s
-icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile) - 6.717s

icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole) - 13.181s
-icu.windea.pls.lang.select._extensionsKt.selectScope() - 5.731s // NOTE 如果引入合并索引的线程上下文，这里的耗时可以消除大部分
-icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 2.842s // NOTE 如果引入合并索引的线程上下文，这里的耗时可以消除大部分
-icu.windea.pls.model.ParadoxDefinitionInfo.getMemberPath() - 0.936s

icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement) - 22.141s
↖icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.handleContext(PsiElement)
↖icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider.getContext(ParadoxScriptMember, CwtConfigGroup, PsiFile, ParadoxMemberPath, ParadoxMemberRole)
icu.windea.pls.lang.resolve.ParadoxMemberService.getPath(PsiElement, int, int, boolean) - 3.152s
↖icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigContext(ParadoxScriptMember)
icu.windea.pls.lang.resolve.ParadoxMemberService.getRootKeys(PsiElement, int, int, boolean) - 1.563s
↖icu.windea.pls.lang.resolve.ParadoxDefinitionService.resolveInfo(ParadoxDefinitionElement, PsiFile)
↖↖icu.windea.pls.lang.util.ParadoxDefinitionManager.getInfo(ParadoxDefinitionElement)
↖↖icu.windea.pls.lang.index.ParadoxMergedIndex$buildDataForScriptFile$1.handleContext(PsiElement)
```

### 总结

估计的整体耗时（从打开 IDE 到完成项目分析）：~120s（更新索引用时：~60s）

```
icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.indexData(FileContent) - 181.105s (total time)
-icu.windea.pls.lang.index.ParadoxMergedIndex.indexData(PsiFile) - 165.652s (total time)
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 123.048s (total time)
---icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 109.61s (total time)
```

- `ParadoxMergedIndex.indexData` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 165.652/181.105=91.467% (current) - 136.368/150.445=90.643% (A1)
- `ParadoxMergedIndex.indexData` / `CwtConfigSymbolIndex.indexData` (total time) - 165.652/1.482=111.77598 (current) - 136.368/5.458=24.98498 (A1)
- `ParadoxMergedIndex.indexData` / `ParadoxComplexEnumValueIndex.indexData` (total time) - 165.652/9.861=16.79870 (current) - 136.368/6.827=19.9748 (A1)
- `ParadoxConfigManager.getConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 123.048/181.105=67.943% (current) - 84.244/150.445=55.997% (A1)
- `ParadoxConfigService.resolveConfigs` / `IndexInfoAwareFileBasedIndex.indexData` (total time) - 109.61/181.105=60.523% (current) - 76.938/150.445=51.140% (A1)
- `ParadoxConfigManager.getConfigs` / `ParadoxMergedIndex.indexData` (total time) - 123.048/165.652=74.281% (current) - 84.244/136.368=61.77% (A1)
- `ParadoxConfigService.resolveConfigs` / `ParadoxMergedIndex.indexData` (total time) - 109.61/165.652=66.169% (current) - 76.938/136.368=56.419% (A1)

虽然可以确信性能有所改善，但是比较难以量化。

### 分析

- [x] 移除 `CwtBaseConfigContextProvider.getContext` 中的 `ProgressManager.checkCanceled()`。 (~0.6s)
- [x] 对于 `CwtInlineScriptUsageConfigContextProvider.getContext`，将 `memberPathFromFile.none` 改为 `memberPathFromFile.subPaths.noneFast`。 (~0.8s)
- [x] 将 rootFile 直接保存为 configContext 的字段，避免查询规则分组上的缓存时，调用 `selectRootFile(context.element)` 带来的额外耗时。 (~2.4s)
- [x] 为 `ParadoxRootInfo` 添加属性 `isValid` 和方法 `invalidate`，以减少 `ParadoxAnalysisManager.doCheckFileInfo` 的耗时。 (~1s)
- [x] 考虑在构建合并索引时，绕过匹配的规则的常规缓存，存储到上下文对象中。 (~13s)
  - 应当是安全的，分析得出构建索引时， `ParadoxConfigManager.getConfigs` 仅来自 `ParadoxMergedIndexScriptContextBase.computeConfigs`。
- [ ] 考虑在构建合并索引时，绕过部分常规缓存（configContext/configs/definitionInfo/等等），直接在遍历时提前计算，并缓存到线程本地的堆栈中。
  - 这会增加代码复杂度，并且另外也要维护一个 element 的堆栈。
  - 这些线程本地的信息可以统一放入新引入的线程上下文对象中。
  - 预期耗时减少：(37.94-25.282)+(123.048-110.026)+(22.141-6.717)+5.731+2.842=49.677s, <49.677s
- [ ] 考虑在构建合并索引时，直接在遍历时提前计算部分数据（rootKeys/memberPath），并缓存到线程本地化的堆栈中。
  - 这会增加代码复杂度，并且另外也要维护一个 element 的堆栈。
  - 这些线程本地的信息可以统一放入新引入的线程上下文对象中。
  - 预期耗时减少：3.152+1.563=4.715s, <4.715s
- [ ] （忽略）~~对于 `ParadoxMemberService.getPath` 和 `ParadoxMemberService.getRootKeys`，改为首先尝试从 stub 获取，其次再从 PSI 获取。 (<4.5s)~~ - 调用时 stub 大概率已经不可用，仍然会回退到 PSI。
- [ ] （忽略或搁置）~~对于 `ParadoxDefinitionInjectionManager.isMatched`，因为允许的模式是已知的，可以用来限定长度。~~ (<0.364s) - 收益很低。
- [ ] （忽略或搁置）~~对于 `ParadoxExpressionBase.matchesConstant`，时间复杂度是可以从 O(2n) 减少到 O(n) 的。~~ (<0.936s) - 收益不高，并且会增加代码复杂度。

采用了所有未被忽略的优化项后，预期耗时减少：<33% of `ParadoxMergedIndex.indexData`。

## B1 性能分析 完成项目分析后 Stellaris 游戏目录 {#b1}

> - 版本：v3.0.1
> - 日期：2026-08-02
> - 状态：告一段落
> - 工具：IntelliJ Profiler
> - 文件：`Main_2026_08_02_064735.jfr`

### 步骤

- 打开 Stellaris 游戏目录。
- 完成项目分析（加载规则分组、构建索引等）后，再附加 profiler。
- 依次打开游戏目录中的以下文件，等到完成文件分析后，再打开下一个。
  - `localisation/simp_chinese/wilderness_l_simp_chinese.yml`
  - `common/armies/00_defense_armies.txt`
  - `common/buildings/00_capital_buildings.txt`
  - `events/first_contact_events.txt` - ~9000 lines
  - `events/machine_age_crisis_events.txt` ~ 16000 lines
  - `events/shroud_events.txt` - ~20000 lines
  - `events/gray_goo_events.txt` - ~3000 lines
  - 其他随机的脚本文件和本地化文件。

### 详情

```
(total time)

icu.windea.pls.lang.search.util.ParadoxQueryImpl.find() - 66.632s
icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.processQuery(Object, Processor) - 58.295s
icu.windea.pls.lang.index.ChronicleIndexService.processAllFileData(Class, Collection, Project, GlobalSearchScope, ParadoxGameType, Function2) - 58.025s
icu.windea.pls.lang.codeInsight.hints.localisation.ParadoxLocalisationIconHintsProvider.collectFromElement(ParadoxHintsContext, PsiElement, InlayHintsSink) - 46.768s
icu.windea.pls.lang.references.localisation.ParadoxLocalisationIconPsiReference.resolve() - 37.589s // 需要分析
icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 31.206s // 已经很快了
icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 22.919s
icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 22.829s
icu.windea.pls.lang.search.searchers.ParadoxLocalisationSearcher.processQuery(Object, Processor) - 21.91s
icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionReferenceHintTextHintsProvider.collectFromElement(ParadoxHintsContext, PsiElement, InlayHintsSink) - 20.303s
icu.windea.pls.lang.util.ParadoxExpressionManager.getReferences(ParadoxExpressionElement) - 19.235s // 已经很快了
icu.windea.pls.lang.search.util.ParadoxQueryImpl.findAll() - 14.787s
icu.windea.pls.lang.search.util.ParadoxQueryImpl.findFirst() - 10.784s
icu.windea.pls.lang.match.ParadoxMatchResult$LazyMatch.get(ParadoxMatchOptions) - 10.437s
icu.windea.pls.lang.match.ParadoxMatchProcessor.process(List, List, ParadoxMatchOptions) - 10.224s
icu.windea.pls.model.index.ParadoxDefinitionIndexInfo.getElement() - 9.572s // 也许存在优化空间
icu.windea.pls.lang.references.localisation.ParadoxLocalisationParameterPsiReference.resolve() - 9.534s
icu.windea.pls.lang.search.util.ParadoxTransformingQuery.findAll() - 9.136s
icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotate(PsiElement, AnnotationHolder) - 8.642s // 需要分析
icu.windea.pls.lang.util.ParadoxExpressionManager.resolveScriptExpression(ParadoxExpressionElement, TextRange, CwtConfig, ParadoxExpressionRole) - 7.166s
icu.windea.pls.lang.search.searchers.ParadoxScriptedVariableSearcher.processQuery(ParadoxScriptedVariableSearch$Parameters, Processor) - 6.327s
icu.windea.pls.lang.resolve.ParadoxLocalisationService.resolveRelatedScriptedVariables(ParadoxLocalisationProperty) - 6.191s // 应该无法避免
icu.windea.pls.lang.util.ParadoxRecursionManager.checkLocalisation(ParadoxLocalisationProperty, Collection) - 6.043s // 应该无法避免
icu.windea.pls.lang.util.ParadoxTextColorManager.getInfo(PsiElement) - 4.908s // NOTE 可以改为使用单独的受限定义索引 
icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextRenderer.render(ParadoxLocalisationProperty, ParadoxLocalisationTextRenderContext) - 4.821s
icu.windea.pls.lang.util.ParadoxDefinitionManager.getPrimaryLocalisation(ParadoxDefinitionElement) - 4.81s
icu.windea.pls.lang.codeInsight.hints.ParadoxHintsService.getHintLocalisation(PsiElement) - 4.599s
icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotate(PsiElement, AnnotationHolder) - 4.248s
icu.windea.pls.lang.search.searchers.ParadoxParameterSearcher.processQuery(ParadoxParameterSearcher$Context, Processor) - 4.192s
icu.windea.pls.lang.util.ParadoxLocalisationManager.getRelatedDefinitions(ParadoxLocalisationProperty) - 3.707s

javax.imageio.ImageIO.read(URL) - 12.374s // 图片 IO 带来的耗时

icu.windea.pls.lang.search.util.ParadoxQueryImpl.find() - 66.632s
>com.intellij.openapi.application.QueryExecutorBase.execute(Object, Processor) - 66.452s
-icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.processQuery(Object, Processor) - 46.598s
-icu.windea.pls.lang.search.searchers.ParadoxLocalisationSearcher.processQuery(Object, Processor) - 16.071s
-icu.windea.pls.lang.search.searchers.ParadoxFilePathSearcher.processQuery(Object, Processor) - 3.693s

icu.windea.pls.lang.search.util.ParadoxQueryImpl.findAll() - 14.787s
>com.intellij.openapi.application.QueryExecutorBase.execute(Object, Processor) - 13.79s
-icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.processQuery(Object, Processor) - 6.743s
-icu.windea.pls.lang.search.searchers.ParadoxScriptedVariableSearcher.processQuery(Object, Processor) - 6.252s
-icu.windea.pls.lang.search.searchers.ParadoxLocalisationSearcher.processQuery(Object, Processor) - 0.78s

icu.windea.pls.lang.index.ChronicleIndexService.processAllFileData(Class, Collection, Project, GlobalSearchScope, ParadoxGameType, Function2) - 58.025s
>com.intellij.util.indexing.FileBasedIndexEx.collectFileIdsContainingAnyKey(ID, Collection, GlobalSearchScope, Condition, IdFilter) - 44.799s
->jdk.internal.misc.Unsafe.park(boolean, long) - 41.814s
>com.intellij.util.indexing.FileBasedIndexEx.processVirtualFiles(IntCollection, GlobalSearchScope, Processor) - 12.941s
->icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.getFileData(VirtualFile, Project) - 8.28s
->icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.processQuery$lambda$1(ParadoxDefinitionSearcher, ParadoxDefinitionSearcher$Context, Processor, VirtualFile, Map) - 4.316s
-->icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.processInfo(ParadoxDefinitionSearcher$Context, VirtualFile, ParadoxDefinitionIndexInfo, Processor) - 4.286s
---icu.windea.pls.lang.search.searchers.ParadoxDefinitionSearcher.matchesSubtypes(ParadoxDefinitionSearcher$Context, ParadoxDefinitionIndexInfo) - 2.718s
----icu.windea.pls.model.index.ParadoxDefinitionIndexInfo.getElement() - 2.598s // 目前来说，这是必要的，这里的子类型无法在构建索引时就确定

icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex.getFileData(VirtualFile, Project) - 8.28s
-com.intellij.util.indexing.FileBasedIndexEx.getFileData(ID, VirtualFile, Project) - 8.025s
->com.intellij.util.indexing.InputMapExternalizer.read(DataInput) - 5.95s
--icu.windea.pls.lang.index.IndexInfoAwareFileBasedIndex$valueExternalizer$1.read(DataInput) - 3.57s
---icu.windea.pls.lang.index.ParadoxDefinitionIndex.readValue(DataInput) - 3.555s
---icu.windea.pls.lang.index.ParadoxComplexEnumValueIndex.readValue(DataInput) - 0.015s

icu.windea.pls.lang.codeInsight.hints.localisation.ParadoxLocalisationIconHintsProvider.collectFromElement(ParadoxHintsContext, PsiElement, InlayHintsSink) - 46.768s
-icu.windea.pls.lang.references.localisation.ParadoxLocalisationIconPsiReference.resolve() - 36.628s // 级联
-javax.imageio.ImageIO.read(URL) - 9.104s

icu.windea.pls.lang.codeInsight.hints.script.ParadoxDefinitionReferenceHintTextHintsProvider.collectFromElement(ParadoxHintsContext, PsiElement, InlayHintsSink) - 20.303s // 目前没有优化思路
-icu.windea.pls.script.psi.impl.ParadoxScriptPropertyKeyImpl.getReference() - 6.22s
-icu.windea.pls.script.psi.impl.ParadoxScriptStringImpl.getReference() - 5.942s
-icu.windea.pls.lang.codeInsight.hints.ParadoxHintsService.getHintLocalisation(PsiElement) - 4.073s
-icu.windea.pls.lang.references.script.ParadoxScriptExpressionPsiReference.resolve() - 2.432s

icu.windea.pls.lang.references.localisation.ParadoxLocalisationIconPsiReference.resolve() - 37.589s
>icu.windea.pls.lang.references.localisation.ParadoxLocalisationIconPsiReference.doResolve() - 37.574s
--icu.windea.pls.lang.util.ParadoxLocalisationIconManager.resolve(String, ParadoxLocalisationIcon, Project) -37.559s
-->icu.windea.pls.ep.resolve.localisation.ParadoxCompositeLocalisationIconSupport.lambda 'forEachFast' in resolve() - 37.529s
----icu.windea.pls.ep.resolve.localisation.ParadoxDefinitionBasedLocalisationIconSupport.resolve(String, ParadoxLocalisationIcon, Project) - 36.056s
----icu.windea.pls.ep.resolve.localisation.ParadoxImageFileBasedLocalisationIconSupport.resolve(String, ParadoxLocalisationIcon, Project) - 1.473s

icu.windea.pls.model.index.ParadoxDefinitionIndexInfo.getElement() - 9.572s
-icu.windea.pls.lang.psi.ParadoxPsiFileService.findPropertyFromStartOffset(PsiFile, int) - 8.061s
-icu.windea.pls.model.index.IndexInfo.getFile() - 1.511s

icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotate(PsiElement, AnnotationHolder) - 8.642s
-icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotateParameter(ParadoxLocalisationParameter, AnnotationHolder) - 4.288s
--icu.windea.pls.lang.references.localisation.ParadoxLocalisationParameterPsiReference.resolveLocalisation() - 3.987s // 既然目前会高亮（解析为本地化的）本地化参数，那么这里的开销就无法避免……
-icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotateColorfulText(ParadoxLocalisationColorfulText, AnnotationHolder) - 3.844s
--icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotateTextColor(ParadoxLocalisationTextColorAwareElement, AnnotationHolder) - 3.844s
-->icu.windea.pls.lang.util.ParadoxTextColorManager.getInfo(PsiElement) - 3.633s // NOTE 这是最主要的开销来源
-icu.windea.pls.lang.annotator.ParadoxLocalisationSemanticAnnotator.annotateExpression(ParadoxLocalisationExpressionElement, AnnotationHolder) - 0.048s
--icu.windea.pls.lang.resolve.ParadoxExpressionService.annotateLocalisationExpression(ParadoxExpressionElement, TextRange, String, AnnotationHolder) - 0.048s

icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotate(PsiElement, AnnotationHolder) - 4.248s
-icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotateExpressionElement(ParadoxScriptExpressionElement, AnnotationHolder) - 3.099s
--icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotateExpression(ParadoxScriptExpressionElement, AnnotationHolder, CwtMemberConfig) - 1.987s
---icu.windea.pls.lang.resolve.ParadoxExpressionService.annotateScriptExpression(ParadoxExpressionElement, TextRange, String, CwtConfig, AnnotationHolder) - 1.972s
----icu.windea.pls.lang.util.ParadoxExpressionManager.getParameterRangesInExpression(ParadoxExpressionElement) - 1.143s /// NOTE 这是最主要的开销来源
-----icu.windea.pls.lang.util.ParadoxExpressionManager.doGetParameterRangesInExpression(ParadoxExpressionElement) - 0.015s // NOTE 看起来并不适合缓存
--icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 0.767s
-icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotateProperty(ParadoxScriptProperty, AnnotationHolder) - 0.999s
--icu.windea.pls.lang.annotator.ParadoxScriptSemanticAnnotator.annotateDefine(ParadoxScriptProperty, AnnotationHolder) - 0.44s

icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextRenderer.render(ParadoxLocalisationProperty, ParadoxLocalisationTextRenderContext) - 4.821s
-icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextInlayRenderContext.renderRootProperty(ParadoxLocalisationProperty) - 4.401s
--icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextRenderContext.withGuard() - 2.884s
-->icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextRenderContext.renderRichText(ParadoxLocalisationRichText) - 2.809s
---icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextInlayRenderContext.renderIcon(ParadoxLocalisationIcon) - 1.654s
---icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextInlayRenderContext.renderParameter(ParadoxLocalisationParameter) - 0.69s
---icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextInlayRenderContext.renderColorfulText(ParadoxLocalisationColorfulText) - 0.345s
--icu.windea.pls.localisation.psi.impl.ParadoxLocalisationPropertyImpl.getPropertyValue() - 1.322s
-icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextHtmlRenderContext.renderRootProperty(ParadoxLocalisationProperty) - 0.39s

icu.windea.pls.lang.util.ParadoxTextColorManager.getInfo(PsiElement) - 4.908s
-icu.windea.pls.lang.util.ParadoxTextColorManager.getInfo(String, Project, PsiElement) - 4.848s
--icu.windea.pls.lang.search.util.ParadoxTransformingQuery.find() - 4.788s // NOTE 这是最主要的开销来源
---icu.windea.pls.model.index.ParadoxDefinitionIndexInfo.getPropertyElement() - 0.165s

icu.windea.pls.lang.search.searchers.ParadoxFilePathSearcher.processQuery(Object, Processor) - 4.314s
↖icu.windea.pls.lang.search.util.ParadoxQueryImpl.find() - 3.693s 
↖↖icu.windea.pls.lang.codeInsight.hints.script.ParadoxModifierIconHintsProvider.lambda 'firstNotNullOfOrNull' in collectFromElement() - 1.965s // 图片的文件路径
↖↖icu.windea.pls.ep.resolve.localisation.ParadoxImageFileBasedLocalisationIconSupport.resolve(String, ParadoxLocalisationIcon, Project) - 1.43s // 图片的文件路径
↖icu.windea.pls.lang.search.util.ParadoxQueryImpl.findFirst() - 0.606s
↖↖icu.windea.pls.lang.match.ParadoxMatchProvider.matchesPathReference(PsiElement, Project, String, CwtDataExpression) - 0.348s
↖↖icu.windea.pls.lang.codeInsight.ParadoxImageCodeInsightContextService.isMissing(String, Project, PsiElement) - 0.258s // 图片的文件路径
```

```
icu.windea.pls.lang.util.ParadoxConfigManager.getConfigs(PsiElement, ParadoxMatchOptions) - 31.206s
-icu.windea.pls.lang.resolve.ParadoxConfigService.getConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 22.919s
--icu.windea.pls.lang.resolve.ParadoxConfigService.resolveConfigs(ParadoxScriptMember, ParadoxMatchOptions) - 22.829s
---icu.windea.pls.lang.match.ParadoxMatchService.process(List, ParadoxMatchOptions) - 10.134s
--->icu.windea.pls.lang.match.ParadoxMatchProcessor.processChecked() - 10.044s
---->icu.windea.pls.lang.match.ParadoxMatchResult$LazyMatch.get(ParadoxMatchOptions) - 10s
---icu.windea.pls.lang.resolve.CwtConfigContextBase.getConfigs(ParadoxMatchOptions) - 5.236s
---icu.windea.pls.lang.util.ParadoxConfigManager.getConfigContext(PsiElement) - 3.72s
---icu.windea.pls.lang.match.ParadoxMatchService.collectCandidates() - 1.53s

icu.windea.pls.lang.match.ParadoxMatchResult$LazyMatch.get(ParadoxMatchOptions) - 10.437s
-icu.windea.pls.lang.match.ParadoxMatchProvider.matchesDefinition(PsiElement, Project, String, String) - 8.537s
--icu.windea.pls.lang.search.util.ParadoxTransformingQuery.findFirst() - 8.522s
---icu.windea.pls.lang.search.util.ParadoxQueryImpl.findFirst() - 4.774s
---icu.windea.pls.model.index.ParadoxDefinitionIndexInfo.getElement() - 3.748s // NOTE 这并不是非常必要的，可以移除
-icu.windea.pls.lang.match.ParadoxMatchProvider.matchesLocalisation(PsiElement, Project, String) - 0.844s
-icu.windea.pls.lang.match.ParadoxMatchProvider.matchesPathReference(PsiElement, Project, String, CwtDataExpression) - 0.348s
-icu.windea.pls.lang.match.ParadoxMatchProvider.matchesComplexEnumValue(PsiElement, Project, String, String, String) - 0.330s

icu.windea.pls.lang.match.ParadoxExpressionMatchService.matchScriptExpression(ParadoxScriptExpressionMatchContext) - 2.298s
-icu.windea.pls.lang.match.ParadoxMatchResultProvider.forDefinition(PsiElement, Project, String, CwtDataExpression) - 0.675s // lazy match
-icu.windea.pls.ep.match.expression.ParadoxScriptBasicExpressionMatcher.matchBlock(ParadoxScriptExpressionMatchContext) - 0.255s // lazy match 
```

### 分析

- [x] 对于以下模块中的代码，考虑进行更加激进的优化（主要是尽可能地使用 `forEachFast` 等方法）。
  - [x] `icu.windea.pls.lang.inspections` 
- [x] 对于 `ParadoxExpressionManager.getParameterRangesInExpression`，应当取消缓存，因为自身的计算逻辑已经足够快。 (~1.1s)
- [x] ~~考虑为图片文件提供单独的文件路径索引。~~ - 改为在 `ParadoxFilePathSearch` 中额外提供限定了文件扩展名的查询方法，以优化查询性能。 (<3.6s)
- [x] 考虑为 textColor/textIcon/textFormat 提供单独的受限定义索引，以优化查询性能。 (<4.8s for textColor)
- [x] 考虑为 `ParadoxCompositeLocalisationIconSupport.fromDefinition` 中注册过的定义类型的定义提供单独的受限定义索引。 (<36.056s)
- [x] 优化 `ParadoxMatchProvider.matchesDefinition`，改为使用 `search` 而非 `searchElement`。 (3.7s)
- [x] （移除）~~考虑为 textColor 提供保存作为规则分组的用户数据的全局缓存（然而查询时是上下文敏感的……）。~~ (<4.8s for textColor)