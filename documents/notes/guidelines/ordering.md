# 排序规范

> 本文档拆自 [开发规范](../guidelines.md)，作为模块与语法元素排序的现行活规范。

## 模块相关

- `core` - `icu.windea.pls.core`
- `base` - `icu.windea.pls.base`
- `cwt` - `icu.windea.pls.cwt`
- `script` - `icu.windea.pls.script`
- `localisation` - `icu.windea.pls.localisation`
- `csv` - `icu.windea.pls.csv`
- `images` - `icu.windea.pls.images`
- `config` - `icu.windea.pls.config`
- `lang` - `icu.windea.pls.lang`
- `extensions` - `icu.windea.pls.extensions`
- `integrations` - `icu.windea.pls.integrations`
- `tools` - `icu.windea.pls.tools`
- `ai` - `icu.windea.pls.ai`
- `ep` - `icu.windea.pls.ep`
- `inject` - `icu.windea.pls.inject`

## 语法相关

> TODO：尚未严格实施

脚本语言：

- *属性/property*。
- *值/value*。
- *封装变量/scripted variable*。
- *颜色/color*。
- *内联数学/inline math* - 懒加载其中的内容。
- *参数/parameter* - 作为插值的其中一种形式，应放到末尾。
- *条件化块/conditional block* - 作为插值的其中一种形式，应放到末尾。

本地化语言：

- *本地化列表/property list*。
- *语言环境/locale*。
- *属性/property*。
- *属性键/property key*。
- *属性值/property value* - 懒加载其中的内容。

本地化语言，富文本：

- *普通文本/text*。
- *彩色文本/colorful text* - TODO：可能需要考虑重命名为 *文本颜色/text color*。可能不受所有主要游戏类型支持，因此需要降低优先级。
- *参数/parameter*。
- *命令/command*。
- *概念命令/concept command* - 仅限 Stellaris。
- *图标/icon* - TODO：可能不受所有主要游戏类型支持，因此需要降低优先级。
- *文本图标/text icon* - 仅限基于 Jomini 的游戏类型。
- *文本格式/text format* - 仅限基于 Jomini 的游戏类型。
