# Stable ID 使用指南：它是什么，为什么需要，值从哪里来

Stable ID 是 `RecyclerView` 用来识别“这一项还是不是原来那一项”的长整型身份标识。

它不是 Adapter Position，不是 ViewType，也不是页面每次刷新时临时生成的序号。对于同一个逻辑 Item，即使它被移动、内容发生变化或列表重新排序，Stable ID 也应保持不变。同一个 Adapter 中的不同 Item，Stable ID 必须不同；某个 ID 也不应在新旧快照过渡期间改指另一个逻辑 Item。

Android 官方对 Stable ID 的定义也是：Adapter 为每个 Item 发布一个可作为 Key 的唯一 `Long`，Item 移动后这个 ID 仍应相同。参见 [RecyclerView.Adapter API](https://developer.android.com/reference/kotlin/androidx/recyclerview/widget/RecyclerView.Adapter#hasStableIds())。

## 一、30 秒理解 Stable ID

假设列表先后提交了两份数据：

```text
提交前：[User(42, "Alice"), User(7, "Bob")]
提交后：[User(7, "Bobby"), User(42, "Alice")]
```

`User(7)` 从第 2 个位置移到了第 1 个位置，名字也变了，但它还是用户 7。因此它的 Stable ID 仍然应该是 `7`，而不能从 `1` 变成 `0`。

Stable ID 回答的是：

> 这个列表条目是谁？

它不回答：

- 它现在在哪个位置；
- 它使用哪种布局；
- 它的内容是否变化；
- 它在哪一次刷新中被创建。

## 二、为什么需要 Stable ID

RecyclerView 的界面一直在变：Item 会插入、删除、移动，ViewHolder 会被回收和复用。Position 只是当前快照里的坐标，数据一变就可能失效。

开启 Stable ID 后，SmartAdapter 会把每个 Delegate 返回的 `Long` 交给 RecyclerView。RecyclerView 可以在位置变化时继续识别同一个 Item，并为结构变化和动画提供更稳定的身份信息。

在 SmartAdapter 中，Stable ID 还会影响下列行为：

| 能力 | 是否直接使用 Stable ID | 说明 |
| --- | --- | --- |
| RecyclerView 的 Item 身份与动画 | 是 | 开启后由 RecyclerView 使用 `getItemId()` 的结果 |
| `smartadapter-animation` 的 `animateOnce` | 是 | 已开启 Stable ID 时按 Item ID 记录是否播放过；否则只能按 Position 记录 |
| DiffUtil | 否 | 由 `areItemsTheSame()` 单独判断 Item 身份 |
| Selection | 否 | 由 `keyProvider` 保存选中状态，不会自动读取 `getItemId()` |
| Item Expansion / Tree | 否 | 由各自的 `keyProvider` 或节点 Key 保存展开状态 |
| Drag / Swipe / Sticky / Decoration | 否 | 主要依赖位置映射、类型或布局信息 |
| Paging Adapter | 不支持 | 当前 `SmartPagingAdapterBuilder` 会拒绝开启 Stable ID |

这些能力经常都使用“稳定的业务身份”，所以容易被统称为依赖 Stable ID。但从 API 上看，`getItemId()`、`areItemsTheSame()` 和 `keyProvider` 是三份独立的契约。它们最好源自同一个业务身份，但配置了其中一个不代表另外两个会自动生效。

### 大多数列表并不需要开启 Stable ID

SmartAdapter 已使用 `AsyncListDiffer`。只要 Delegate 正确实现 `areItemsTheSame()` 和 `areContentsTheSame()`，常规的插入、删除、移动、内容刷新以及 Diff 动画都不要求开启 Stable ID。

按当前代码，除 RecyclerView 自身的 Item ID 机制外，直接读取 Stable ID 的 SmartAdapter 扩展只有 `smartadapter-animation` 的 `animateOnce`：开启后它按 Item ID 记录某项是否播放过，未开启时则退化为按 Position 记录。Selection、Expansion、Tree、Drag / Swipe、Sticky 和 Decoration 都不会直接读取 `getItemId()`。

因此，建议只在出现以下明确需求时开启：

- `animateOnce` 需要在列表重排后仍然按 Item 记住已播放状态；
- 业务或自定义 RecyclerView 能力会读取 `ViewHolder.itemId`；
- 业务需要通过 `findViewHolderForItemId()` 按 ID 定位当前 ViewHolder；
- 其他自定义 ItemAnimator 或 RecyclerView 逻辑明确以 Adapter Item ID 作为身份。

如果没有上述使用者，开启 Stable ID 通常不会带来明确的业务收益，却要求所有可展示 Item 额外维护全局唯一的 `Long`。此时保持关闭更简单。

这不代表“稳定的业务 Key”不重要。Diff 仍需要稳定的 Item 身份，Selection / Expansion 也需要稳定 Key；只是这些 Key 由各自 API 消费，不需要额外启用 RecyclerView Stable ID。

## 三、Stable ID 必须满足的契约

一个正确的 Stable ID 同时满足以下规则。

### 1. 同一 Item，ID 始终相同

排序、插入其他数据、文案更新和选中状态改变，都不应改变 ID。

### 2. 不同 Item，ID 不能相同

在 SmartAdapter 中，唯一性范围是整个展示快照，包括：

```text
Header + Body / Empty + Footer
```

Loading、Error 等状态卡片如果作为普通 Body 数据提交，也在这个唯一性范围内。

列表异步更新时，RecyclerView 可能同时持有旧、新两份快照的过渡信息。因此一个 Item 被删除后，不要立即把它的 ID 分配给另一个新 Item。

### 3. ID 表示“列表条目”，不一定只表示“业务实体”

同一商品可能同时出现在“猜你喜欢”和“最近浏览”两个区域。如果两个卡片都直接使用 `productId`，它们会产生相同的 Stable ID。

此时 Item 的真正身份应包含展示语境，例如由后端直接提供 `placementId`，或由业务将 `sectionId + productId` 编码为唯一值。

### 4. 不能返回 `RecyclerView.NO_ID`

`RecyclerView.NO_ID` 的值是 `-1L`。`ItemViewDelegate.getItemId()` 的默认实现就是返回这个值。

因此，一旦 Builder 调用了 `.stableIds()`，就必须检查所有可能展示的 Delegate，不能只为主体卡片实现 `getItemId()`。任何一个 Delegate 遗漏覆写，都可能让多个 Item 共用 `-1L`。

未注册类型的内部 `0×0` 兜底卡片是例外：库使用 `Long.MIN_VALUE + Adapter 位置` 为其分配不同的位置 ID，避免多个缺失类型共用 `NO_ID`。业务 Delegate 应避开 `Long.MIN_VALUE` 到 `Long.MIN_VALUE + Int.MAX_VALUE` 的保留范围。这些隐藏卡片的位置 ID 不代表稳定业务身份，仍应通过 `onMissingDelegate` 定位并补齐注册。

## 四、这个值到底从哪里来

Stable ID 不是 SmartAdapter 自动计算的值。它应该来自业务数据中本来就能稳定识别该 Item 的 Key。

可以按下面的顺序选择。

### 情况 A：后端或数据库已有全局唯一的数字 ID

这是最理想的情况，可以直接使用：

```kotlin
override fun getItemId(item: User): Long = item.id
```

前提是 `item.id` 在当前 Adapter 的完整展示列表及其新旧快照过渡期内唯一，而不是只在 `User` 类型内唯一，并且值不是 `-1L`。

### 情况 B：数字 ID 只在各自类型内唯一

这是多类型列表最常见的情况。`User(1)` 和 `Article(1)` 不是同一个 Item，所以不能都返回 `1L`。

应为每种列表条目分配一个稳定的类型命名空间，再与类型内 ID 组合。下面是一种可直接复用的位分区方案：

```kotlin
private object StableIdType {
    const val PAGE_HEADER = 1
    const val USER = 2
    const val ARTICLE = 3
    const val EMPTY = 4
    const val LOADING = 5
    const val ERROR = 6
    const val PAGE_FOOTER = 7
}

private const val LOCAL_ID_BITS = 48
private const val MAX_LOCAL_ID = 0x0000_FFFF_FFFF_FFFFL

private fun stableId(type: Int, localId: Long): Long {
    require(type in 1..0x7FFF)
    require(localId in 0..MAX_LOCAL_ID)
    return (type.toLong() shl LOCAL_ID_BITS) or localId
}
```

`StableIdType` 应作为项目级注册表统一管理。类型编号一旦分配就不要因为排序或删除某张卡片而重排，也不要将旧编号改分配给身份语义不同的卡片。

各 Delegate 只需使用自己的类型编号：

```kotlin
override fun getItemId(item: User): Long {
    return stableId(StableIdType.USER, item.id)
}

override fun getItemId(item: Article): Long {
    return stableId(StableIdType.ARTICLE, item.id)
}
```

这个示例将高 15 位用作类型命名空间，低 48 位保留给类型内 ID，产生的结果始终是非负数。它不适用于负数业务 ID 或超过 48 位的本地 ID；这些情况应换用其他编码方案，不能先截断再使用。

简单的“类型基数 + 业务 ID”也可以使用，但必须先明确每个区间的上限。例如给 User 分配 `100_000L + id`，就要能保证 User ID 不会越过下一个类型的起始区间。

### 情况 C：只有 String、UUID 或复合 Key

优先级从高到低是：

1. 请后端或本地数据库提供稳定的 `Long` 代理主键；
2. 如果各字段有明确取值上限，用无冲突的位分区或区间方案编码；
3. 维护一份可持久化的“业务 Key -> Long”映射，并对重复分配做唯一约束；
4. 只在明确接受碰撞风险时，才使用稳定的 64 位 Hash，并加入冲突检查。

不要直接使用 `String.hashCode().toLong()`。`hashCode()` 只有 32 位，不同字符串可以得到同一个值，无法满足“必须唯一”的契约。

也不要使用 `UUID.randomUUID()` 临时生成，因为每次构建模型都会改变。如果 UUID 是创建业务对象时生成并作为它的持久化主键，则属于稳定业务 Key，但仍需要一套明确的 UUID -> `Long` 转换和冲突策略。

### 情况 D：Empty、Loading、Error 等单例状态卡片

为每个语义分配一个固定 ID：

```kotlin
override fun getItemId(item: EmptyDataModel): Long {
    return stableId(StableIdType.EMPTY, 0L)
}
```

如果同一种 Error 卡片可能同时出现多个实例，就不能全部使用同一个常量；需要再加入可区分实例的本地 ID。

## 五、在 SmartAdapter 中如何接入

第一步，所有可展示 Delegate 都覆写 `getItemId()`：

```kotlin
class UserCard : ViewBindingDelegate<User, UserCardBinding>() {
    override fun getItemId(item: User): Long {
        return stableId(StableIdType.USER, item.id)
    }

    override fun areItemsTheSame(oldItem: User, newItem: User): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: User, newItem: User): Boolean {
        return oldItem == newItem
    }
}
```

第二步，只在所有 Delegate 都满足契约后启用：

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .register(PageHeaderCard())
    .register(UserCard())
    .register(LoadingCard())
    .register(ErrorCard())
    .emptyDelegate(EmptyCard())
    .register(PageFooterCard())
    .stableIds()
    .build()
```

第三步，Selection 或 Item Expansion 如果也需要 Key，应使用相同的身份来源：

```kotlin
val selection = SmartSelectionController(
    smartAdapter,
    keyProvider = { item ->
        val user = item as User
        stableId(StableIdType.USER, user.id)
    },
)
```

`keyProvider` 的返回类型是 `Any`，不强制使用 `Long`。但在没有额外业务需求时，复用同一份身份规则更容易保持 Diff、RecyclerView 和外置状态的语义一致。

## 六、Stable ID、Diff 身份和业务 Key 的区别

| 契约 | 定义位置 | 返回类型 | 唯一性范围 | 主要使用者 |
| --- | --- | --- | --- | --- |
| Stable ID | `getItemId(item)` | `Long` | 当前 Adapter 的完整展示列表及其新旧快照过渡期 | RecyclerView、SmartAdapter Animation |
| Diff 身份 | `areItemsTheSame(old, new)` | `Boolean` | SmartAdapter 先要求两者命中同一 Delegate | AsyncListDiffer |
| 外置状态 Key | `keyProvider(item)` / Tree Node Key | `Any` | 对应 Controller 的数据集 | Selection、Expansion、Tree |

对于大多数模型，三者都应源自同一个不可变的业务身份：

```kotlin
override fun getItemId(item: User) = stableId(StableIdType.USER, item.id)

override fun areItemsTheSame(oldItem: User, newItem: User) =
    oldItem.id == newItem.id

val userKey: (Any) -> Any = { (it as User).id }
```

但要注意一个差异：SmartAdapter 的 Diff 会先判断新旧模型是否命中同一个 Delegate，所以 `User(1)` 和 `Article(1)` 不会被 Diff 认为同一项。Stable ID 没有这层类型隔离，它们仍然必须返回不同的 `Long`。

## 七、常见错误

### 错误 1：使用 Position

```kotlin
override fun getItemId(item: User): Long = currentPosition.toLong()
```

插入或移动一条数据就会让后续 Item 全部换 ID，这与 Stable ID 的目标正好相反。

### 错误 2：使用可变内容

```kotlin
override fun getItemId(item: User): Long = item.name.hashCode().toLong()
```

名字一改，ID 就变；不同名字也可能产生相同 Hash。

### 错误 3：使用对象 `hashCode()`

```kotlin
override fun getItemId(item: User): Long = item.hashCode().toLong()
```

Data Class 的 `hashCode()` 通常包含所有属性，内容变化会让 ID 跟着变化；32 位 Hash 也不能保证唯一。

### 错误 4：不同类型直接使用各自的本地 ID

```text
Header(id = 1)  -> 1
User(id = 1)    -> 1
Footer(id = 1)  -> 1
```

类型不同不会自动为 Stable ID 划分命名空间。

### 错误 5：只覆写 `areItemsTheSame()`

Diff 身份和 Stable ID 是独立 API。实现前者不会让 `getItemId()` 自动返回相同业务 ID。

### 错误 6：生成一个“看起来唯一”的随机数

随机数只解决了某一刻的重复概率，没有解决同一 Item 在下一份快照中仍使用同一 ID 的问题。

## 八、什么时候不应开启

如果任何一种可展示数据没有可靠的稳定身份，就不要为了“动画可能更好”而强行开启 `.stableIds()`。

错误的 Stable ID 比不启用 Stable ID 更危险，因为它会向 RecyclerView 提供错误的身份信息。这类问题往往表现为错位动画、ViewHolder 表现异常或按 Item 记录的状态串到另一项，且不一定能稳定复现。

不开启时，SmartAdapter 的 Diff、Selection、Expansion、Drag / Swipe 等能力仍然可以按各自的契约工作。`animateOnce` 则会退化为按 Position 记录已播放项，列表重排后不再具有稳定的 Item 语义。

## 九、提交前检查清单

开启 `.stableIds()` 前，逐项确认：

- [ ] Header、Body、Footer、Empty 和所有状态卡片的 Delegate 都覆写了 `getItemId()`；
- [ ] 没有任何可展示 Item 返回 `RecyclerView.NO_ID (-1L)`；
- [ ] 同一份快照中没有重复 ID；
- [ ] 不会在新旧快照过渡期间把已删除 Item 的 ID 改分配给新 Item；
- [ ] Item 只是移动或内容更新时，ID 不会变；
- [ ] 不同模型类型之间已划分全局命名空间；
- [ ] 同一业务实体同时展示多次时，每个列表条目仍有独立 ID；
- [ ] `getItemId()` 和 `areItemsTheSame()` 表达的身份语义一致；
- [ ] Selection / Expansion 的 Key 与 Item 身份规则没有冲突；
- [ ] 已验证插入、删除、移动、打乱、内容更新和空状态切换。

Debug 环境中也可以在提交数据前做重复检查。检查的对象应是最终展示快照，而不只是 Body 数据。

## 十、一句话选择标准

> 如果列表重排、刷新或内容更新后，你仍能用同一个全局唯一的 `Long` 找到这个列表条目，它就适合作为 Stable ID；如果不能，先完善业务身份设计，不要强行开启。
