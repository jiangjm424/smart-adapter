# SmartAdapter 源码与架构导读

> 面向内部技术分享与新接入者的中文导读。本文基于 `master` 分支、提交 `96f858f` 梳理，重点解释设计思路、运行链路和使用边界；基础 API 示例请结合仓库根目录的 [README_CN.md](../README_CN.md) 阅读。

## 1. 一句话认识 SmartAdapter

SmartAdapter 是一个面向 Android View 体系的多类型 `RecyclerView.Adapter`：业务只需要把“数据模型类型”注册到对应的 `ItemViewDelegate`，库负责完成 ViewType 路由、ViewHolder 生命周期转发、Header/Body/Footer 合并、Diff 刷新，以及一组可选的列表扩展能力。

它解决的核心问题不是“少写一个 Adapter”，而是把复杂列表拆成可独立维护、可独立注册的卡片单元，并让这些卡片在动态模板、跨模块注册和复杂交互场景下仍使用同一套数据入口。

当前明确边界：

- 只支持 Android View + RecyclerView，不支持 Jetpack Compose。
- 最低 Android API 21，项目当前使用 Kotlin 1.9.24、AGP 8.7.0。
- Paging 3 已作为独立的 `smartadapter-paging` 扩展实现；占位符、稳定 ID 和核心空数据兜底等能力仍有限制，详见 [README_CN.md](../README_CN.md)。
- `gradle.properties` 中版本是 `1.0.0`，但 [CHANGELOG.md](../CHANGELOG.md) 仍标记为 `Unreleased`，分享时不应表述为已正式发布。

## 2. 设计思想

SmartAdapter 的设计可以概括为四点：

1. **类型就是路由键**：每一种运行时模型类型对应一个 Delegate，不在 Adapter 内写大型 `when(viewType)`。
2. **列表只有一个提交入口**：Header、Body、Empty fallback、Footer 最终合并成一个不可变快照，统一交给 `AsyncListDiffer`。
3. **状态尽量外置**：选择状态、树展开状态、动画播放记录等不塞回业务数据模型，而由独立 Controller 管理。
4. **运行时保持简单，编译期解决聚合**：KSP 生成模块内注册器，Gradle 插件聚合依赖模块元数据并检查冲突，运行时直接调用生成代码，不依赖反射扫描。

## 3. 仓库模块地图

### 3.1 可发布模块

| 模块 | 职责 | 是否依赖核心模块 |
| --- | --- | --- |
| `smartadapter` | Delegate、Diff、Header/Body/Footer、空数据兜底、稳定 ID、Grid 跨列、吸顶 LayoutManager | 核心本体 |
| `smartadapter-animation` | RecyclerView Item 入场动画与播放记录 | 否，只依赖 RecyclerView |
| `smartadapter-decoration` | Linear/Grid/StaggeredGrid 的间距与分割线 | 否，只依赖 RecyclerView |
| `smartadapter-interaction` | Body 数据的拖拽、侧滑删除、常驻侧滑菜单 | 是 |
| `smartadapter-selection` | 独立于数据模型的选择状态、全选和反选 | 是 |
| `smartadapter-tree` | 树结构展平、展开状态维护、根分组背景 | 是 |
| `smartadapter-data-parser` | 将服务端 `type + data` 路由为具体模型 | 否，可独立使用 |
| `smartadapter-ksp` | 生成 Delegate/Parser 的模块级注册器与元数据 | 编译期模块 |
| `smartadapter-gradle-plugin` | 聚合跨模块注册器、生成应用入口、校验重复注册 | 编译期插件 |
| `tools/smartadapter-codegen-plugin` | Android Studio 向导，一次生成 Card、Model、Parser 和布局 | IDE 工具 |

### 3.2 示例与辅助模块

| 模块 | 职责 |
| --- | --- |
| `app` | 可运行的能力目录，覆盖核心能力和各扩展的组合场景 |
| `data-model` | Demo 共用模型及跨模块 Parser，专门验证聚合注册链路 |
| `server-mock` | Debug 环境的动态模板数据源 |
| `buildSrc` | Android/Kotlin/发布配置的项目约定 |

整体关系如下：

```mermaid
flowchart LR
    Server[服务端 type + data] --> Parser[smartadapter-data-parser]
    Parser --> Models[具体业务模型]
    Models --> Core[smartadapter 核心]
    Core --> RV[RecyclerView]

    Interaction[interaction] --> Core
    Selection[selection] --> Core
    Tree[tree] --> Core
    Animation[animation] --> RV
    Decoration[decoration] --> RV

    KSP[smartadapter-ksp] --> Metadata[模块注册器 + 元数据]
    Metadata --> GradlePlugin[smartadapter-gradle-plugin]
    GradlePlugin --> Generated[应用级直接注册代码]
    Generated --> Parser
    Generated --> Core

    Codegen[Android Studio Codegen] -.生成样板代码.-> Models
    Codegen -.生成样板代码.-> Core
```

## 4. 核心运行链路

### 4.1 从模型类型到 Delegate

核心抽象是 [ItemViewDelegate.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/ItemViewDelegate.kt)。一个 Delegate 同时负责：

- 创建和初始化 ViewHolder；
- 完整绑定与 Payload 局部绑定；
- 定义 Diff 的 Item/Content 比较；
- 提供稳定 ID 和 Grid Span；
- 接收 ViewHolder 回收、挂载、卸载生命周期；
- 向宿主发送卡片事件。

[ViewBindingDelegate.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/ViewBindingDelegate.kt) 在此基础上封装 ViewBinding，并把当前绑定的数据暂存在 Holder 中，点击监听通常只需要在 `onConfigViewHolder` 中创建一次，再通过 `holder.data` 读取当前模型。

注册信息由 [DelegateManager.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/DelegateManager.kt) 维护。查找规则是：

1. 优先匹配运行时完全相同的 `Class`；
2. 没有精确匹配时，再寻找第一个满足 `registeredClass.isAssignableFrom(runtimeClass)` 的父类型；
3. 同一个精确类型重复注册时，后注册的 Delegate 覆盖前者；
4. 最终仍找不到时，返回 `-1`，由 `delegateAt(-1)` 路由到内部 `MissingItemDelegate`，创建布局参数为 `0×0` 的卡片，原始数据及位置保持不变。

普通列表与 Paging 共用该兜底逻辑，包括 Header、Footer 和未注册的 `PagingPlaceholder`。业务可在 Builder 上设置 `onMissingDelegate { position, item -> ... }`，在主线程绑定兜底卡片时接收包含 Header 的 Adapter 位置及原始对象；Payload 绑定同样报告，重复绑定可能重复回调，尚未绑定的数据不会报告。未设置回调时，输出包含缺失类型、位置和已注册类型的错误日志。回调不要同步修改列表，业务回调异常仍向外传播。

兜底 Delegate 不注册为 `Any`，因此不会干扰精确类型、父类或接口匹配，也不会参与已注册类型的 Diff 比较。`0×0` 不保证 Grid 不分配 Span 或外部装饰器不添加间距，且与空数据状态卡片独立。

这带来一个重要约束：如果同时注册多个宽泛父类型，父类型的注册顺序会影响兜底匹配结果。业务模型优先使用精确类型注册，父类/接口兜底只应在边界明确时使用。

### 4.2 一个快照承载四个区域

[SmartAdapterImpl.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/SmartAdapterImpl.kt) 内部维护三份源数据：

- `headers`：头部数据；
- `items`：真正对外暴露的 Body 数据；
- `footers`：尾部数据。

每次修改都会重新构建展示快照：

```text
headers + (items 非空 ? items : EmptyDataModel?) + footers
```

其中 Empty 只是 Body 的自动兜底，因此：

- 空数据时 Header 和 Footer 仍然保留；
- Loading 和 Error 不属于 Adapter 内置状态，它们只是业务注册的普通卡片；
- `ISmartAdapter.data` 只返回 Body，不包含 Header、Footer 和 Empty fallback；
- 拖拽、侧滑、选择和树控制器可以天然只处理 Body。

完整数据流如下：

```mermaid
sequenceDiagram
    participant Biz as 业务层
    participant SA as SmartAdapterImpl
    participant Diff as AsyncListDiffer
    participant DM as DelegateManager
    participant RV as RecyclerView

    Biz->>SA: submitData / setHeaders / setFooters
    SA->>SA: 构建 Header + Body/Empty + Footer 快照
    SA->>Diff: submitList(snapshot)
    Diff->>DM: 按模型类型选择 Delegate
    DM-->>Diff: areItemsTheSame / areContentsTheSame / payload
    Diff-->>RV: 派发最小更新
    RV->>DM: create / bind / recycle ViewHolder
    DM-->>RV: 转发到具体 Delegate
```

### 4.3 为什么要记录 presentedHeadSize

`AsyncListDiffer.submitList()` 是异步的。业务提交新快照时，RecyclerView 屏幕上可能仍在展示旧快照。

实现中没有直接使用当前 `headers.size` 换算位置，而是在 Diff 提交完成回调中更新 `presentedHeadSize` 和 `presentedDataSize`。`dataPositionOf(adapterPosition)` 因而基于“已经展示的快照”计算 Body 位置，避免 Header 数量变化时立即把旧 ViewHolder 映射到错误区域。

这也是扩展模块只通过 `dataPositionOf()` 做 Adapter Position → Body Position 转换，而不自己减 Header 数量的原因。

### 4.4 Diff 与不可变数据约束

所有数据修改 API 最终都会创建新列表快照并提交给 `AsyncListDiffer`。默认 Diff 判断是结构相等：

```kotlin
areItemsTheSame(old, new) = old == new
areContentsTheSame(old, new) = old == new
```

因此业务应遵守两条规则：

- 已提交模型按不可变对象使用，更新时创建新对象；
- 有稳定业务 ID 时覆写 `areItemsTheSame`，需要局部更新时同时实现 `getChangePayload` 和 Payload 版绑定。

如果原地修改已提交对象，旧、新快照可能引用同一对象，Diff 将无法可靠识别变化。

### 4.5 稳定 ID、Grid Span 与事件

- Stable ID 是可选的 RecyclerView 身份能力，不是 Diff 和 SmartAdapter 扩展能力的共同前置条件。
- 启用 `stableIds()` 后，每个可展示 Item 必须通过对应 Delegate 的 `getItemId(item)` 返回唯一且稳定的 ID。唯一性范围是当前 Adapter 的完整展示列表及其新旧快照过渡期，包括 Header、Body、Footer 和 Empty/状态卡片。
- 未注册类型的兜底卡片使用 `Long.MIN_VALUE + Adapter 位置`，避免多个兜底项共用 `NO_ID`；业务 ID 应避开 `Long.MIN_VALUE` 到 `Long.MIN_VALUE + Int.MAX_VALUE` 的保留范围。这类位置 ID 只服务于隐藏卡片，不提供稳定业务身份。
- Stable ID 的身份语义、取值方式、多类型命名空间和常见错误见 [Stable ID 使用指南](Stable_ID_使用指南.md)。
- Adapter 挂载到 `GridLayoutManager` 时会自动安装 `SpanSizeLookup`，实际 Span 来自对应 Delegate 的 `spanCount(oldCount)`。
- 卡片事件底层使用 `Any`，推荐业务自行定义 `sealed interface`，统一从 Builder 的 `addCardEventListener` 接收。

## 5. 吸顶能力的实现

Builder 只能配置一种吸顶模型类型，但列表中可以有该类型的多个实例。`isStickItem(position)` 通过运行时 Class 判断当前位置是否属于吸顶类型。

三个自定义 LayoutManager：

- `StickLinearLayoutManager`
- `StickGridLayoutManager`
- `StickStaggeredGridLayoutManager`

它们的共同策略不是给原 Item 改 translation，而是由 LayoutManager 获取、绑定并管理一个独立的 Hover View：

1. 监听 Adapter 数据变化，维护吸顶位置集合；
2. 滚动或重新布局前临时 detach Hover View；
3. 完成父类布局后重新 attach；
4. 根据当前首个可见 Item 和下一个吸顶 Item 计算 Hover 位移；
5. 使用 `ignoreView()` 让 RecyclerView 的常规布局流程忽略 Hover View；
6. Header 失效时停止忽略并回收到 RecyclerView Pool；
7. 动态提高 `translationZ`，保证吸顶项不会被带 elevation 的普通 Item 遮挡。

优点是与 RecyclerView 的复用、滚动和状态恢复结合较深；代价是三个 LayoutManager 都维护了较多相似逻辑，后续修复吸顶问题时需要同步核对三份实现。

## 6. 扩展模块为什么保持独立

### 6.1 Interaction：只允许操作 Body

[SmartItemTouchCallback.kt](../smartadapter-interaction/src/main/java/jm/droid/lib/smartadapter/interaction/SmartItemTouchCallback.kt) 用 `dataPositionOf()` 拦住 Header、Footer 和 Empty 卡片：

- Drag 最终调用 `moveData(from, to)`；
- Swipe 最终调用 `removeDataAt(position)`；
- `Policy` 决定每一项能否移动/侧滑并接收结果；
- `Drawing` 只负责自定义手势绘制，不改变数据安全边界。

[SmartSwipeMenuCallback.kt](../smartadapter-interaction/src/main/java/jm/droid/lib/smartadapter/interaction/SmartSwipeMenuCallback.kt) 是另一种语义：它动态挂载独立菜单，并支持移动前景内容的 `FixedMenu` 和覆盖 Item 滑入的 `SlidingMenu`，不会删除数据；滚动、View 脱离窗口或 `detach()` 时都会关闭并清理状态。

### 6.2 Selection：用 Key 保存状态

[SmartSelectionController.kt](../smartadapter-selection/src/main/java/jm/droid/lib/smartadapter/selection/SmartSelectionController.kt) 保存的是 `selectedKeys`，不是 Item Position，也不要求给模型添加 `selected` 字段。

因此列表排序或提交新对象后，只要业务 Key 稳定，选择状态仍能成立。每次选择变化会向当前 Adapter 全量派发 `SelectionChangedPayload`，Delegate 可以只更新选中样式。

接入约束：可选 Item 的 Key 必须稳定且唯一；数据源替换后，Controller 不会自动删除已经不存在的 Key，但 `selectedItems` 和 `selectedCount` 只会统计当前 Body 中仍存在的项。

### 6.3 Tree：Controller 拥有 Body 提交权

[SmartTreeController.kt](../smartadapter-tree/src/main/java/jm/droid/lib/smartadapter/tree/SmartTreeController.kt) 接收嵌套 `TreeNode`，维护全树唯一 Key 与 `expandedKeys`，然后以深度优先顺序展平可见节点并调用 `smartAdapter.submitData()`。

重新提交树时：

- 仍存在的 Key 保留原展开状态；
- 新节点可通过 `initialExpandedKeys` 初始化展开状态；
- 消失节点的展开状态被清理；
- 重复 Key 立即抛出异常。

因此使用 Tree Controller 后，应把它视为 Body 的唯一写入口，不要再混用 `smartAdapter.appendData()` 等 API 修改同一份树形列表。

`TreeGroupBackgroundDecoration` 根据根节点分组信息绘制共享背景，还会配合 ItemAnimator 对折叠过程中的边界做动画和裁剪。

### 6.4 Decoration：统一三种布局的间距语义

[SmartItemDecoration.kt](../smartadapter-decoration/src/main/java/jm/droid/lib/smartadapter/decoration/SmartItemDecoration.kt) 把主轴、交叉轴、Span 和边缘是否留白统一成一套计算模型：

- 显式 spacing 优先于 Drawable 固有尺寸；
- Grid 通过 `SpanSizeLookup` 处理跨列 Item；
- Linear 视为单列 Grid；
- StaggeredGrid 因 Item 高度不一，只能按 Adapter 顺序近似推导分组行边界。

### 6.5 Animation：监听 View attach，而非侵入 Adapter

[SmartItemAnimationController.kt](../smartadapter-animation/src/main/java/jm/droid/lib/smartadapter/animation/SmartItemAnimationController.kt) 监听 Child View attach，在 View 出现时创建 Animator。`animateOnce` 开启时：

- 有稳定 ID：按 Item ID 记录是否播放过；
- 无稳定 ID：退化为按 Adapter Position 记录，列表重排后可能不符合业务预期。

Controller 持有的运行中动画使用 `WeakHashMap<View, AnimatorSet>`，View detach 或 Controller `detach()` 时结束动画，避免继续操作已经离屏的 View。

## 7. 动态模板与编译期自动注册

### 7.1 `type + data` 解析

服务端动态列表通常返回统一外壳：

```json
{
  "type": 1001,
  "data": { "id": 1, "title": "..." }
}
```

[DataParserManager.kt](../smartadapter-data-parser/src/main/java/jm/droid/lib/smartadapter/parser/DataParserManager.kt) 只做两件事：

1. 用正整数 `type` 找到 Parser；
2. 把无类型的 `data` 交给 Parser 转成业务模型。

具体用 Moshi、Gson、Wire 还是手写映射，由业务 Parser 决定。未知类型或解析失败统一包装成 `DataParseException`，批量解析时还会记录 Payload 索引，便于定位服务端脏数据。

### 7.2 KSP + Gradle 插件链路

手工注册在单模块中很清楚，但大型工程会遇到两个问题：应用不知道所有 Feature 中有哪些 Delegate/Parser，且跨模块重复绑定很难提前发现。

本库将问题拆成两阶段：

```mermaid
flowchart TD
    Annotation[@SmartAdapterDelegate / @SmartAdapterParser] --> KSP[KSP 处理器]
    KSP --> Registrar[模块级 Registrar]
    KSP --> Props[META-INF/smartadapter/*.properties]
    Props --> Scan[Gradle 插件读取本模块及依赖 JAR/AAR]
    Scan --> Verify{模型或 type 是否重复}
    Verify -- 是 --> Fail[构建失败并报告来源]
    Verify -- 否 --> Loader[生成应用级 Loader]
    Loader --> Runtime[运行时直接调用所有 Registrar]
```

Delegate 注解处理器会检查：

- 必须是具体、非 private、非 inner、非泛型类；
- 必须继承 `ItemViewDelegate` 且能解析出具体模型类型；
- 必须有可调用的无参构造方式；
- 同一模块不能为同一模型生成多个 Delegate。

Parser 处理器会检查正整数类型、实现关系、构造方式和模块内类型冲突。Gradle 插件再读取各依赖产物中的元数据，做应用级冲突检查，并生成直接注册代码。

这种方案的价值是：开发体验接近自动发现，但运行时没有反射扫描成本，错误也尽量前移到编译阶段。

### 7.3 Android Studio Codegen

独立的 [SmartAdapter Codegen](../tools/smartadapter-codegen-plugin/README.md) 插件负责生成：

- `@SmartAdapterDelegate` Card；
- 数据模型；
- `@SmartAdapterParser` Parser；
- ViewBinding 布局；
- 缺失的 Gradle 插件和依赖配置。

它刻意不生成具体 JSON 框架代码，避免把 SmartAdapter 与业务序列化方案绑定。完整链路因此是：IDE 模板减少样板代码，KSP 生成模块注册器，Gradle 插件完成跨模块聚合，运行时核心只消费最终模型。

## 8. 一条完整业务链路

以 Demo 的“服务端动态首页”为例：

1. `server-mock` 返回包含多个 `type + data` 的响应；
2. `DataParserManager` 调用由应用级 Loader 聚合的 Parser；
3. 每个 Parser 将 Payload 转成 `HomeHero`、`HomeNotice`、`HomeArticle` 等模型；
4. Fragment 把模型列表提交给 SmartAdapter；
5. Adapter 根据运行时模型类型找到对应 Delegate；
6. Delegate 创建或复用 ViewHolder 并绑定数据；
7. 更新接口返回新模型快照后，Delegate 的 Diff 规则决定最小刷新范围；
8. 未知模板在解析阶段转成可诊断异常，Demo 捕获后展示错误卡片，而不是让 RecyclerView 在绑定阶段崩溃。

这个例子体现了库的职责分界：

- Parser 负责“协议数据 → 业务模型”；
- Delegate 负责“业务模型 → UI”；
- SmartAdapter 负责“列表快照 → RecyclerView 更新”；
- Fragment/ViewModel 仍负责请求、状态决策和业务事件。

## 9. 推荐接入方式

### 9.1 简单页面

只引入 `smartadapter`，手工注册少量 Delegate。页面自己维护请求和状态，使用 Loading/Error 普通卡片以及可选 Empty Delegate。

### 9.2 多 Feature 工程

每个 Android 模块应用 KSP 和 SmartAdapter Gradle 插件，用 `@SmartAdapterDelegate` 声明普通卡片；应用模块调用 `registerAllGeneratedDelegates()`。

吸顶、空数据以及具有页面语义的状态 Delegate 建议继续显式配置，让页面行为保持可读。

### 9.3 服务端动态化页面

增加 `smartadapter-data-parser`、`smartadapter-ksp` 和 Gradle 插件。业务域自己维护 `type` 常量和 Parser，应用通过 `registerGeneratedParsers()` 构建 Manager。

不要让 Parser 直接创建 View 或 Delegate；协议解析和 UI 映射应保持两个独立步骤。

### 9.4 复杂列表交互

按需引入扩展，不要把所有模块作为默认依赖：

- 选择：`smartadapter-selection`
- 拖拽/侧滑：`smartadapter-interaction`
- 树形展开：`smartadapter-tree`
- 入场动画：`smartadapter-animation`
- 分割线/间距：`smartadapter-decoration`

## 10. 使用边界与高频坑

| 场景 | 必须遵守的约束 | 违反后的结果 |
| --- | --- | --- |
| 模型注册 | 正常展示的运行时类型应有 Delegate | 未匹配类型降级为 `0×0` 卡片，绑定时回调或记录错误日志 |
| 父类型兜底 | 避免多个含义重叠的父类/接口注册 | 首个 assignable 注册可能抢占路由 |
| Diff | 已提交模型按不可变对象使用 | 原地修改可能无法触发刷新 |
| Stable ID | 所有可展示项的 ID 全局唯一 | RecyclerView 动画、复用和状态可能错乱 |
| Empty | Empty 只替换 Body | Header/Footer 在空数据时仍显示 |
| 吸顶 | Builder 只支持一种吸顶模型 Class | 不能同时配置多种吸顶类型 |
| Interaction | 手势策略只操作 Body | Header/Footer/Empty 不参与拖拽侧滑 |
| Selection | Key 稳定且唯一 | 排序/刷新后选择状态可能串项 |
| Tree | 全树 Key 唯一，Controller 独占 Body 提交 | 重复 Key 抛异常，混用修改 API 会破坏树状态 |
| Animation | `animateOnce` 最好配合 Stable ID | 无 Stable ID 时按位置记忆，重排语义不稳定 |
| Dynamic Parser | `type` 必须为正整数且全应用唯一 | 构建冲突或运行时未知类型异常 |
| Swipe Menu | 生命周期结束时调用 `detach()` | 监听器和手势关联不能及时释放 |

另外有一个需要关注的异步边界：`AsyncListDiffer` 展示的是已提交快照，而 `ISmartAdapter.data` 返回最新目标 Body。在连续快速提交数据的过程中，不应继续使用旧 ViewHolder 触发数据修改；更稳妥的做法是以业务 ID 定位最新数据，并在必要时等 `commitCallback` 后再开放交互。

## 11. 当前工程成熟度判断

从代码结构看，库已经具备完整的能力分层：核心运行时较小，功能通过扩展组合，动态模板与跨模块注册也形成了闭环。Demo 侧边栏直接按普通 Adapter、Paging Adapter 和组合案例组织；单样式、多样式、Sticky Header、Header/Footer、选择等能力有独立页面，Paging 侧展示对应的分页列表、分页状态和交互能力，组合案例覆盖动态首页、吸顶网格和评论树。

但在正式推广前仍有三个现实风险：

1. **自动化测试几乎为空**：当前测试文件主要是 Android 模板生成的 `2 + 2 = 4` 与包名断言，核心 Diff、位置换算、KSP 生成、Gradle 聚合、手势和树状态都缺少有效回归保护。
2. **版本尚未正式发布**：README 和 Changelog 明确说明 `1.0.0` 仍是本地完成状态，需要在分享中区分“能力已实现”和“制品已发布”。
3. **吸顶维护成本较高**：三种 LayoutManager 包含大量相似状态管理代码，修复 RecyclerView 兼容性问题时需要重点做三类布局回归。

建议正式对外推广前，优先补齐核心纯逻辑测试与构建插件 TestKit 测试，而不是继续扩展更多功能。最值得先覆盖的用例是：

- Header 数量变化期间的 Adapter Position → Body Position 换算；
- Empty fallback 与 Header/Footer 的组合快照；
- 精确类型、父类型兜底和重复注册；
- 快速连续 `submitData()` 的提交回调与交互一致性；
- Tree 重复 Key、展开状态保留和删除节点；
- 跨模块 Delegate/Parser 冲突的构建失败信息；
- 三种 LayoutManager 下的吸顶切换与 elevation 覆盖。

## 12. 建议的分享结构（35 分钟）

1. **5 分钟：为什么需要 SmartAdapter**：从复杂列表中巨型 Adapter、跨模块卡片注册和服务端动态模板三个问题切入。
2. **10 分钟：核心架构**：讲 Delegate 类型路由、统一快照、AsyncListDiffer 和位置换算。
3. **8 分钟：外置状态扩展**：用批量管理 Demo 串起 Selection、Drag 和 Swipe Menu；用评论树说明 Tree 展平。
4. **7 分钟：编译期工具链**：展示注解 → KSP Registrar → Gradle 聚合 → 应用级注册函数。
5. **3 分钟：动态首页完整链路**：从服务端 `type + data` 一直走到 Delegate 绑定。
6. **2 分钟：边界与下一步**：强调 View-only、未发布、测试薄弱和吸顶回归成本。

现场 Demo 推荐顺序：

1. `CoreBasicsFragment`：多类型、Grid Span、吸顶、事件、稳定 ID；
2. `DynamicHomeFragment`：动态模板、Loading/Error/Empty；
3. `BatchManagementFragment`：选择、拖拽、常驻侧滑菜单组合；
4. `CommentTreeFragment`：树展开状态和分组背景。

## 13. 源码阅读顺序

建议按下面的顺序阅读，能最快建立完整心智模型：

1. [ISmartAdapter.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/ISmartAdapter.kt)：公开能力与 Builder。
2. [ItemViewDelegate.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/ItemViewDelegate.kt)：卡片能力边界。
3. [DelegateManager.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/DelegateManager.kt)：模型类型路由。
4. [SmartAdapterImpl.kt](../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/SmartAdapterImpl.kt)：快照、Diff 和位置换算。
5. [SmartTreeController.kt](../smartadapter-tree/src/main/java/jm/droid/lib/smartadapter/tree/SmartTreeController.kt) 与 [SmartSelectionController.kt](../smartadapter-selection/src/main/java/jm/droid/lib/smartadapter/selection/SmartSelectionController.kt)：外置状态范式。
6. [DataParserManager.kt](../smartadapter-data-parser/src/main/java/jm/droid/lib/smartadapter/parser/DataParserManager.kt)：动态协议路由。
7. [smartadapter-ksp](../smartadapter-ksp/src/main/kotlin/jm/droid/lib/smartadapter/ksp) 与 [SmartAdapterRegistryPlugin.kt](../smartadapter-gradle-plugin/src/main/kotlin/jm/droid/lib/smartadapter/gradle/SmartAdapterRegistryPlugin.kt)：跨模块编译期聚合。
8. [app](../app/src/main/java/jm/droid/sample/smartcard)：从单能力 Demo 到组合业务 Demo。

## 14. 总结

SmartAdapter 的核心价值可以归结为：用“模型类型 → Delegate”的稳定映射组织复杂列表，用统一 Diff 快照保持数据更新一致，再把选择、树、手势、装饰、动画和动态协议解析拆成可选模块。

它最值得分享的并不是 API 数量，而是两条工程思路：

- 运行时只保留必要机制，复杂注册与冲突检查前移到编译期；
- UI 状态尽量由 Controller 以稳定 Key 外置管理，不污染服务端模型和 Diff 模型。

当前最重要的下一步不是增加更多能力，而是用真实测试固定已经形成的架构契约，为正式发布和团队规模化接入补上回归保障。
