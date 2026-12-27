# AI 时代还需要 Codegen 吗？从固定模板到 SmartAdapter Skill

AI 已经能创建文件、读懂附近代码，还能自己改 Gradle。那么问题来了：Android Studio 里那个固定 Codegen，是不是可以直接删了？

我的结论是：别急着删，但也别再让它承担不擅长的“智能决策”。这一篇会把 AI、Skill、Codegen 和编译期校验的边界摆清楚，并给出一套已经落地的 SmartAdapter Card Skill 工作流。

系列导航：[核心架构与 Diff 机制](01_模型即ViewType_SmartAdapter核心架构与Diff机制.md) · [复杂列表状态如何外置](02_复杂列表状态如何外置_选择树手势与吸顶设计.md) · [KSP 与跨模块动态模板](03_告别手工注册_SmartAdapter的KSP与跨模块动态模板实践.md) · [Android Studio Codegen](04_把Card开发流程装进AndroidStudio_SmartAdapterCodegen插件实践.md) · 本文 · [SmartAdapter × Paging 3](06_让Paging成为可选能力_SmartAdapter扩展模块与Builder演进.md)

## 一、先给结论：Codegen 没有消失，但不应再承担智能决策

有了 AI 之后，固定模板最直接的价值——减少样板代码输入——确实大幅下降。

AI 不只能生成 `ViewBindingDelegate`、Model 和 XML，还可以：

- 阅读当前 Feature 中已有 Card；
- 判断项目使用手工注册还是 KSP 注册；
- 复用现有 Moshi、Gson 或 Wire 配置；
- 根据业务字段完成真实绑定；
- 修改已有页面和导航；
- 运行编译并继续修复错误。

这些都不是固定 Codegen 擅长的事情。

但 AI 也不应该替代所有确定性机制。模型可能误解需求、漏掉依赖、使用错误 Type，或者生成“看起来合理”但不符合仓库约定的实现。

因此更准确的分工是：

```text
AI 负责理解和适配
Skill 负责约束工作流
KSP/Gradle 负责确定性校验
编译与测试负责验收结果
```

Codegen 如果继续保留，应该聚焦离线、固定、可重复的标准脚手架，而不是继续增加越来越多的业务选项。

## 二、AI 和 Codegen 的能力边界

| 能力 | 固定 Codegen | AI Agent |
| --- | --- | --- |
| 相同输入得到相同文件 | 强 | 不保证完全一致 |
| 离线使用 | 强 | 取决于运行环境 |
| 首次接入标准模板 | 强 | 强 |
| 理解现有项目结构 | 弱 | 强 |
| 复用附近代码风格 | 弱 | 强 |
| 完成真实数据绑定 | 只能留 TODO | 强 |
| 选择现有序列化方案 | 无法判断 | 可以检查后决定 |
| 修改已有 Card | 不适合 | 强 |
| 处理例外和跨文件需求 | 弱 | 强 |
| 结果稳定性 | 高 | 需要验证 |
| IDE/AGP 版本维护成本 | 高 | 无专用 IDE 插件成本 |

两者不是简单的替代关系。

如果需求永远是“用固定字段创建固定目录”，Codegen 更直接；如果需求是“按照当前项目已有模式实现一张真实业务 Card”，AI 更合适。

SmartAdapter 的实际开发明显更接近后一种情况。

## 三、为什么不能只给 AI 一段临时提示词

直接告诉 AI“帮我创建一个 SmartAdapter Card”也能得到结果，但团队长期使用时会遇到几个问题：

- 每个人的提示词不同；
- 很容易忘记强调 Type 唯一、Diff 身份或注册方式；
- 项目规范变化后，旧提示词继续流传；
- AI 可能为了完成一个 Card，顺手引入新的 JSON 库或 KSP 配置；
- 没有统一的完成标准和结果汇报格式。

这正是 Skill 适合解决的问题。

OpenAI 官方文档将 Skill 描述为包含 `SKILL.md` 的目录，它通过名称和描述参与发现，并在匹配到用户目标时加载完整工作流；Skill 也可以包含引用资料、脚本和模板，并且在不需要实时外部数据时可以独立工作。[Skills 概念](https://developers.openai.com/plugins/concepts/skills)、[Build skills](https://developers.openai.com/plugins/build/skills)

换句话说，Skill 不是另一套代码生成模板，而是给 AI 一份可版本化的工程决策说明。

## 四、SmartAdapter Card Skill 的目标

这次在仓库中新增了：

```text
skills/smartadapter-card-developer/
├── SKILL.md
└── agents/
    └── openai.yaml
```

Skill 名称是：

```text
smartadapter-card-developer
```

它面向三类请求：

1. 新增本地静态 Card；
2. 新增服务端 `type + data` 动态 Card；
3. 修改已经存在的 SmartAdapter Card。

它不会对普通 RecyclerView Adapter 请求自动套用 SmartAdapter 规则，也不会默认把所有 Card 都改成 KSP 注册。

## 五、Skill 与旧 Codegen 最大的区别

旧 Codegen 的逻辑可以概括为：

```text
固定输入 -> 固定文件 -> 固定 Gradle 配置 -> 留下 TODO
```

Skill 的逻辑则是：

```text
读取仓库约束和附近实现
  -> 判断目标模块与注册方式
  -> 选择最小交付模式
  -> 实现真实 Model、Card、布局和可选 Parser
  -> 接入现有注册体系
  -> 编译消费模块
  -> 汇报验证结果和剩余风险
```

它不预设所有项目都需要 Parser，也不预设所有模块都应该引入 KSP。

### 静态 Card

如果页面只展示本地数据，Skill 应只创建：

```text
Model + XML + ViewBindingDelegate + 注册
```

不会为了“模板完整”额外生成无用 Parser。

### 动态 Card

只有明确存在服务端 `type + data` 时，Skill 才会增加 DataParser，并要求：

- Type 是正整数；
- 先搜索仓库确认没有重复；
- 复用项目已有序列化方案；
- 解析失败保持可诊断；
- Parser 与 UI 绑定职责分离。

### 修改已有 Card

Skill 会保留项目当前的目录、注册和序列化方式，而不是重新生成一套平行结构。

## 六、Skill 如何判断注册方式

SmartAdapter 同时支持手工注册和生成注册。AI 最容易犯的错误之一，是在一个手工注册项目中突然引入 KSP，或者给自动注册的 Card 再加一条手工注册。

Skill 明确要求先检查：

- 模块是否应用 KSP；
- 是否应用 SmartAdapter Gradle 插件；
- 是否存在 `@SmartAdapterDelegate` 和 `@SmartAdapterParser`；
- 页面是否调用 `registerAllGeneratedDelegates()`；
- 是否存在集中式 `Builder.register(...)`。

如果项目已经使用生成注册：

```text
添加注解
确认 ksp Processor 配置
编译消费应用验证聚合结果
不再重复手工注册
```

如果项目使用手工注册：

```text
在最小组合入口注册 Delegate/Parser
不为了单张 Card 引入整套 KSP
```

只有用户明确要求采用自动注册，并且当前配置缺失时，Skill 才会补齐相应 Gradle 配置。

## 七、Skill 如何处理 AI 最容易猜错的内容

Skill 不要求 AI “尽量完成一切”，而是明确了不能擅自推断的内容：

- 服务端 Type ID；
- 协议字段与必填规则；
- 业务模块归属；
- 页面导航动作；
- 视觉规格；
- 稳定 ID 的全局命名空间。

只有这些信息会实质改变实现时，AI 才应该向用户提问。

对于其他可以从仓库事实判断的内容，例如布局命名、序列化库、资源目录和注册方式，Skill 要求优先检查现有代码，而不是把问题重新抛给用户。

这能避免两个极端：

- 什么都不问，生成大量错误假设；
- 什么都要问，AI 退化成不会行动的表单。

## 八、实现 Card 时固定哪些质量约束

Skill 没有保存一份完整代码模板，而是保存了真正影响质量的规则。

### ViewHolder 生命周期

- 一次性的监听器放在 `onConfigViewHolder`；
- 点击时读取当前 `holder.data` 或有效 Binding Position；
- 不让复用 Delegate 随意持有 Activity 或 Fragment。

### Diff 与模型

- 已提交模型按不可变对象使用；
- `areItemsTheSame` 基于稳定业务身份；
- `areContentsTheSame` 反映可见内容；
- 没有明确局部更新需求时，不提前设计复杂 Payload。

### Stable ID

- 只有所在 Adapter 已启用 Stable ID 时才补充 `getItemId`；
- 遵循项目已有全局 ID 规则；
- 不为了单张 Card 顺手开启整个列表的 Stable ID。

### 资源与事件

- 复用现有字符串、颜色和尺寸；
- 新资源遵循仓库自己的目录和多语言约定；
- 动作通过现有类型化事件或回调向页面传递。

这些规则比一份固定 `MainCard.kt` 更耐用，因为它们可以适配不同业务模型和页面结构。

## 九、为什么 Skill 最终仍然要依赖编译器

Skill 能改善 AI 的决策，但不能把概率性系统变成确定性系统。

因此它的完成标准包含真实验证：

1. 搜索重复模型注册和重复 Parser Type；
2. 检查布局名与 ViewBinding 类名；
3. 编译最小受影响 Android Variant；
4. 修改 KSP 或跨模块聚合时，同时编译消费应用；
5. 检查最终 Diff 中的无关格式化、错误依赖和残留 TODO。

特别重要的一条是：

> 除非用户明确只要脚手架，否则生成结果仍包含绑定或解析 TODO 时，不能报告任务完成。

AI 可以写代码，Skill 可以约束流程，但最终仍要由 KSP、Gradle 和 Kotlin 编译器确认结构真的成立。

## 十、如何使用这个 Skill

Skill 的便携源码位于：

```text
skills/smartadapter-card-developer
```

它可以作为仓库能力随项目版本管理，也可以被包含在插件的 `skills/` 目录中分发。官方文档要求每个 Skill 至少包含一个带名称、描述和工作流的 `SKILL.md`；可选资源只在确有需要时添加。[Build skills](https://developers.openai.com/plugins/build/skills)

在支持 Skill 的环境中加载后，可以显式调用：

```text
$smartadapter-card-developer
```

### 示例一：静态 Card

```text
使用 $smartadapter-card-developer，在 profile 模块新增用户摘要 Card。
复用现有 User 模型，展示头像、姓名和会员等级，点击后发送现有 ProfileEvent。
不需要服务端动态模板。
```

预期行为：Skill 检查附近 Card 与注册方式，只创建布局、Delegate 和必要注册，不添加 Parser 或新的序列化依赖。

### 示例二：动态模板 Card

```text
使用 $smartadapter-card-developer，新增服务端推荐文章 Card。
模板 type 是 1207，字段为 id、title、coverUrl、authorName。
接入 dynamic-home 页面，并复用项目现有 Moshi 配置。
```

预期行为：Skill 搜索 Type 冲突，确定模型和 Parser 所属模块，实现 Card 与解析，接入当前注册体系，并编译消费应用。

### 示例三：修改已有 Card

```text
使用 $smartadapter-card-developer，给现有 ProductCard 增加库存状态展示。
保持当前手工注册方式，不引入 KSP，只更新必要资源和 Diff 行为。
```

预期行为：Skill 不创建重复文件，不重构无关代码，不改变注册策略。

## 十一、Skill 为什么没有携带代码模板和脚本

官方 Skill 结构允许增加 `references/`、`scripts/` 和 `assets/`，但不代表每个 Skill 都应该拥有这些目录。[Build skills](https://developers.openai.com/plugins/build/skills)

当前 Skill 只有 `SKILL.md` 和界面元数据，原因是：

- Card 结构可以可靠地从目标项目现有代码推导；
- 固定模板会重复旧 Codegen 的局限；
- 没有需要反复执行的确定性计算；
- 没有必须原样复制的图片或工程资产；
- 保持入口精简可以减少对无关任务的约束。

未来只有出现真实重复需求时，才考虑增加资源。例如：

- 多个项目共享同一份协议字段规范，可以增加 Reference；
- 需要稳定检查 Type 冲突，可以增加扫描 Script；
- 团队有不可变的设计系统 Card 骨架，可以增加 Asset。

资源应该由实际失败推动，而不是为了让 Skill 目录看起来更完整。

## 十二、它能完全替代 Android Studio Codegen 吗

短期不需要做非此即彼的决定。

| 场景 | 推荐方式 |
| --- | --- |
| 离线培训、固定模板、同构项目 | Android Studio Codegen |
| 真实业务 Card、已有代码较多 | SmartAdapter Skill |
| 修改和扩展旧 Card | SmartAdapter Skill |
| 批量生成完全相同的骨架 | Codegen 或确定性脚本 |
| 跨模块注册与冲突校验 | KSP + Gradle Plugin |
| 最终正确性确认 | 编译、测试与人工验收 |

对 SmartAdapter 当前阶段，我更推荐：

1. 保留现有 Codegen，但停止继续堆叠业务参数；
2. 把 Skill 作为新增和修改真实 Card 的主要入口；
3. 把 KSP/Gradle 校验视为不可替代的底层保障；
4. 收集 Skill 的真实使用失败，再决定是否增加脚本或模板；
5. 等 Skill 覆盖主要场景后，再评估 IDE 插件的维护投入。

这比立即删除 Codegen 更稳妥，也比继续投入大量 IDE 兼容成本更克制。

## 十三、Skill 的验证状态

本次 Skill 已完成结构验证：

```text
Skill is valid!
```

校验覆盖名称、Frontmatter 和未完成占位符等结构问题。它不能证明每一种 Android 工程都能正确交付，因此后续仍应使用代表性任务持续验证：

- 应该触发的静态 Card 请求；
- 应该触发的动态模板请求；
- 信息不足时只询问关键问题；
- 普通 RecyclerView 请求不应触发；
- 重复 Type 和构造参数 Delegate 等边界场景。

Skill 不是一次写完的文档，而应该像代码一样通过真实使用持续修正。

## 十四、总结

AI 时代，Codegen 的价值正在从“帮我写代码”转向“给我一个确定起点”。

而 Skill 负责的是更上层的事情：让 AI 先理解当前仓库，再按照团队已经确认的边界做决策、实现和验证。

SmartAdapter 最终形成的新工作流是：

```mermaid
flowchart LR
    Requirement[业务需求] --> AI[AI 理解上下文]
    Skill[SmartAdapter Skill] --> AI
    AI --> Change[Model / Card / Layout / Parser]
    Change --> KSP[KSP 注册器]
    KSP --> Gradle[Gradle 聚合与冲突校验]
    Gradle --> Compile[编译与测试]
    Compile --> Result[可验证交付]
```

这套分工并不要求相信 AI 永远正确：

- AI 提供适应性；
- Skill 提供团队工作流；
- Codegen 提供可选的确定性脚手架；
- 编译期工具和测试提供最后保障。

真正应该被替代的不是所有 Codegen，而是那些只会复制旧模板、却没有校验和维护价值的重复劳动。

---

本文已按 SmartAdapter 当前代码更新（校对日期：2026-09-27）。相关内容：

- [SmartAdapter Card Developer Skill](../../skills/smartadapter-card-developer/SKILL.md)
- [OpenAI Skills 概念](https://developers.openai.com/plugins/concepts/skills)
- [OpenAI Build skills](https://developers.openai.com/plugins/build/skills)
