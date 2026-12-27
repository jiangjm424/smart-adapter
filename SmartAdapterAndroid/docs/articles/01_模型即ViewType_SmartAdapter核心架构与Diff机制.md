# 模型即 ViewType：SmartAdapter 核心架构与 Diff 机制

作为 Android 开发者，你是不是也见过这种 Adapter：加一张卡片要改四个 `when`，换一个数据类型要重新对 ViewType，连点击事件都得回到一个上千行的类里找位置。

问题往往不是 RecyclerView 不好用，而是所有卡片都在共用一个不断膨胀的中心 Adapter。本文不从 API 列表开始，而是先把这个“巨型 Adapter”拆开，看看 SmartAdapter 如何用“模型即 ViewType”重新分配职责。

系列导航：本文 · [复杂列表状态如何外置](02_复杂列表状态如何外置_选择树手势与吸顶设计.md) · [KSP 与跨模块动态模板](03_告别手工注册_SmartAdapter的KSP与跨模块动态模板实践.md) · [Android Studio Codegen](04_把Card开发流程装进AndroidStudio_SmartAdapterCodegen插件实践.md) · [AI 时代的 Codegen 与 Skill](05_AI时代还需要Codegen吗_从固定模板到SmartAdapterSkill.md) · [SmartAdapter × Paging 3](06_让Paging成为可选能力_SmartAdapter扩展模块与Builder演进.md)

## 一、先搞懂：复杂列表真正难在哪里

一个只有一种 Item 的 RecyclerView，手写 Adapter 通常没有问题。

问题出现在页面不断演进之后：顶部运营位、分组标题、商品卡片、加载状态、错误状态、底部提示陆续进入同一个列表，不同 Item 又需要自己的点击事件、Diff 规则和 Grid Span。

这时传统 Adapter 很容易变成下面这样：

```kotlin
override fun getItemViewType(position: Int): Int = when (items[position]) {
    is Banner -> TYPE_BANNER
    is Section -> TYPE_SECTION
    is Product -> TYPE_PRODUCT
    is Loading -> TYPE_LOADING
    is Error -> TYPE_ERROR
    else -> error("Unknown item")
}
```

紧接着，`onCreateViewHolder()`、`onBindViewHolder()`、DiffUtil、点击事件和 Span 判断里还会出现几组相似的 `when`。

代码多并不是最严重的问题。更麻烦的是，新增一张卡片时需要同时修改多个分支；卡片所属 Feature 与 Adapter 所在模块也可能不同。Adapter 逐渐成为所有列表能力的集中依赖点。

SmartAdapter 的出发点，就是把这个集中式结构拆开。

## 二、核心思路：模型类型就是路由键

SmartAdapter 没有让业务维护一组整数 ViewType，而是建立一条直接映射：

```text
数据模型 Class -> ItemViewDelegate
```

每种数据模型拥有自己的 Delegate：

```kotlin
class UserCard : ViewBindingDelegate<User, UserCardBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): UserCardBinding {
        return UserCardBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<UserCardBinding>) = Unit

    override fun onBindItem(view: UserCardBinding, pos: Int, item: User) {
        view.name.text = item.name
    }
}
```

页面只需要注册模型与 Delegate 的关系：

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .register(ProductCard())
    .register(SectionCard())
    .build()

recyclerView.adapter = smartAdapter.adapter
smartAdapter.submitData(items)
```

这样一来，Adapter 不再知道具体业务卡片。每个 Delegate 独立负责：

- 创建和配置 ViewHolder；
- 完整绑定与 Payload 局部绑定；
- Item 身份和内容比较；
- 稳定 ID；
- Grid Span；
- ViewHolder 回收、挂载和卸载生命周期；
- 向页面发送卡片事件。

Adapter 的职责则收敛为三件事：维护注册关系、生成列表快照、把 RecyclerView 生命周期转发给正确的 Delegate。

## 三、运行时是怎样找到 Delegate 的

注册关系由 `DelegateManager` 保存。查找 Delegate 时分两步：

1. 优先查找与模型运行时 Class 完全相同的注册项；
2. 没有精确匹配时，再查找第一个可以接收该模型的父类或接口。

核心逻辑可以简化为：

```kotlin
fun firstIndexOf(clazz: Class<*>): Int {
    val exact = types.indexOfFirst { it.clazz == clazz }
    if (exact != -1) return exact
    return types.indexOfFirst { it.clazz.isAssignableFrom(clazz) }
}
```

父类型兜底让一组结构相近的模型可以共享 Delegate，但也引入了顺序语义：如果注册了多个范围重叠的父类型，第一个匹配项会胜出。

因此更稳妥的使用原则是：

- 业务卡片优先使用精确类型注册；
- 父类或接口只用于边界明确的统一兜底；
- 不要注册多个含义重叠的宽泛父类型。

同一精确类型被重复注册时，新 Delegate 会覆盖旧 Delegate 并输出警告。提交了完全未匹配的模型时，普通列表与 Paging 都会使用内部 `0×0` 兜底卡片，保留原始对象及位置。Builder 的 `onMissingDelegate { position, item -> ... }` 会在主线程绑定时报告原始对象和包含 Header 的 Adapter 位置；重复绑定可能重复报告，未绑定项不会报告。未设置回调时，库输出包含缺失类型、位置和已注册类型的错误日志。兜底 Delegate 不占用业务注册表，不影响原有匹配顺序；业务回调异常仍向外传播。

## 四、Header、Body、Empty、Footer 为什么要进入同一个快照

复杂列表经常把 Header 和 Footer 当成 Adapter 之外的特殊结构，最终不得不在所有位置计算里增加偏移量。

SmartAdapter 选择了另一种方式：Header、Body 和 Footer 使用相同的模型注册机制，最终合并为一个展示快照。

内部维护三份源数据：

```text
headers
items
footers
```

提交给 RecyclerView 的数据则是：

```text
headers + (items 非空 ? items : EmptyDataModel?) + footers
```

这里有几个容易被忽略的设计点。

### 1. Empty 只替换 Body

空数据卡片并不是覆盖整个页面，而是在 Body 为空时自动填入一个 `EmptyDataModel`。因此 Header 和 Footer 仍然保留。

这适合“顶部筛选条件仍显示，但结果区域为空”的页面。

### 2. Loading 和 Error 是普通卡片

SmartAdapter 没有内置一个复杂的页面状态机。页面可以直接提交：

```kotlin
smartAdapter.submitData(listOf(LoadingModel))
smartAdapter.submitData(listOf(ErrorModel(message)))
smartAdapter.submitData(users)
smartAdapter.submitData(emptyList())
```

Loading、Error 与普通业务卡片使用同一条渲染链路；只有 Empty 是可选的自动兜底。

这样减少了 Adapter 内部状态，也允许错误卡片和部分成功数据同时存在。

### 3. 对外的 `data` 只表示 Body

`ISmartAdapter.data` 不包含 Header、Footer 和 Empty fallback。后续的选择、拖拽、侧滑和树形展开扩展，都可以基于这条边界只处理真正的业务数据。

## 五、所有修改最终都走 AsyncListDiffer

无论是替换 Body，还是增加 Header、删除 Footer、移动一条数据，SmartAdapter 最终都会重新生成快照并提交给 `AsyncListDiffer`。

```mermaid
sequenceDiagram
    participant Page as 页面
    participant Adapter as SmartAdapter
    participant Differ as AsyncListDiffer
    participant Delegate as ItemViewDelegate
    participant Recycler as RecyclerView

    Page->>Adapter: submitData / setHeaders / setFooters
    Adapter->>Adapter: 生成统一展示快照
    Adapter->>Differ: submitList(snapshot)
    Differ->>Delegate: 比较 Item、Content 与 Payload
    Differ-->>Recycler: 派发最小更新
    Recycler->>Delegate: create / bind / recycle
```

Diff 规则也由模型对应的 Delegate 提供：

```kotlin
override fun areItemsTheSame(oldItem: User, newItem: User): Boolean {
    return oldItem.id == newItem.id
}

override fun areContentsTheSame(oldItem: User, newItem: User): Boolean {
    return oldItem == newItem
}
```

需要局部刷新时，Delegate 还可以返回 Payload：

```kotlin
override fun getChangePayload(oldItem: User, newItem: User): Any? {
    return if (oldItem.name != newItem.name) NameChanged else null
}

override fun onBindItem(
    view: UserCardBinding,
    pos: Int,
    item: User,
    payloads: List<Any>,
) {
    if (NameChanged in payloads) {
        view.name.text = item.name
    } else {
        super.onBindItem(view, pos, item, payloads)
    }
}
```

### 不可变数据不是建议，而是前提

默认情况下，Item 身份和内容都使用结构相等比较。如果业务原地修改已经提交的对象，旧快照和新快照可能仍引用同一个实例，Diff 就无法可靠识别变化。

正确方式是把已提交模型视为不可变对象：

```kotlin
val updated = old.copy(name = "new name")
smartAdapter.updateDataAt(position, updated)
```

## 六、异步 Diff 下的位置为什么容易出错

`AsyncListDiffer.submitList()` 不会同步完成更新。

假设当前页面有两个 Header，业务突然清空 Header 并提交新 Body。数据源已经变化，但 RecyclerView 可能仍短暂展示旧快照。如果这时直接使用最新的 `headers.size` 计算 Body Position，旧 ViewHolder 的位置就会被错误解释。

SmartAdapter 为此同时记录：

- `presentedHeadSize`：当前已经展示的 Header 数量；
- `presentedDataSize`：当前已经展示的 Body 数量。

它们只在 Diff 的提交完成回调中更新：

```kotlin
differ.submitList(snapshot()) {
    presentedHeadSize = submittedHeadSize
    presentedDataSize = submittedDataSize
    commitCallback?.invoke()
}
```

Adapter Position 转 Body Position 时，使用的是已经展示的尺寸：

```kotlin
val dataPosition = adapterPosition - presentedHeadSize
return dataPosition.takeIf { it in 0 until presentedDataSize }
```

这个细节是后续交互扩展能够安全排除 Header、Footer 和 Empty 卡片的基础。

不过还存在一个需要业务注意的边界：`ISmartAdapter.data` 返回最新目标 Body，而 RecyclerView 在 Diff 过渡期间可能仍展示旧快照。连续快速提交数据时，不要继续让旧 ViewHolder 按位置修改最新数据；更稳妥的是使用业务 ID 定位，或者在关键场景等待 `commitCallback`。

## 七、稳定 ID、Grid Span 与卡片事件

### 稳定 ID

启用稳定 ID 很简单：

```kotlin
ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .stableIds()
    .build()
```

但真正的约束是：所有可展示项的 ID 必须全局唯一。

这里的“全局”包括 Header、Body、Footer、Empty、Loading 和 Error，而不只是同一模型类型内部。否则 RecyclerView 的动画、复用和状态恢复都可能出现异常。

### Grid Span

SmartAdapter 挂载到 `GridLayoutManager` 时，会自动安装 `SpanSizeLookup`。每张卡片通过 Delegate 决定自己占多少列：

```kotlin
override fun spanCount(oldCount: Int): Int = oldCount
```

上面的卡片会占满整行，而普通卡片可以保留默认值 `1`。

### 卡片事件

Delegate 不直接持有 Fragment 或 Activity。它通过统一事件出口把动作交回页面：

```kotlin
sealed interface UserEvent {
    data class Click(val user: User) : UserEvent
}

sendEvent(UserEvent.Click(item), holder.bindingAdapterPosition, item)
```

页面在构建 Adapter 时接收：

```kotlin
.addCardEventListener { event, _, _ ->
    when (event) {
        is UserEvent.Click -> openUser(event.user)
    }
}
```

底层事件类型是 `Any`，但业务可以用密封接口恢复类型安全，同时避免 Delegate 直接依赖页面导航实现。

## 八、这套架构解决了什么，又付出了什么

SmartAdapter 的收益很明确：

- 新增卡片通常只增加模型和 Delegate，不修改集中式 Adapter；
- Diff、生命周期、Span 和事件都收敛在卡片自身；
- Header、Body、Footer 使用同一套类型系统和刷新链路；
- 后续扩展可以围绕稳定的 Body 边界工作；
- 卡片更容易分散在不同 Feature 模块中维护。

它也不是没有代价：

- 所有运行时模型都必须正确注册；
- 父类型兜底存在注册顺序语义；
- 使用 `Any` 承载异构列表，部分类型安全依赖注册阶段和业务约定；
- 开启稳定 ID 后，唯一性责任由业务承担；
- AsyncListDiffer 过渡期仍需要谨慎处理旧 ViewHolder 触发的交互。

这套设计适合卡片类型较多、页面需要持续演进、卡片可能分布在多个模块的 Android View 项目。对于只有一种 Item 的简单列表，原生 `ListAdapter` 往往已经足够。

## 九、总结

SmartAdapter 的核心并不复杂：

```text
模型类型 -> Delegate -> 统一列表快照 -> AsyncListDiffer -> RecyclerView
```

真正重要的是职责重新分配：业务卡片拥有自己的渲染与 Diff 规则，Adapter 只维护路由和快照，页面继续负责请求、状态决策和业务事件。

当核心边界稳定之后，选择、树展开、拖拽、动画等能力就不必继续堆进 Adapter。下一篇会重点讨论这些状态为什么要放到独立 Controller 中，以及它们如何在列表刷新和排序后保持一致。

---

本文已按 SmartAdapter 当前代码更新（校对日期：2026-09-27）。核心源码：

- [ISmartAdapter.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/ISmartAdapter.kt)
- [DelegateManager.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/DelegateManager.kt)
- [SmartAdapterImpl.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/SmartAdapterImpl.kt)
- [ItemViewDelegate.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/core/ItemViewDelegate.kt)
