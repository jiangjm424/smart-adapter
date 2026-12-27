# 多类型列表也能按需加载：SmartAdapter × Paging 3 实践

首页信息流最难缠的时候，往往不是“卡片多”，也不是“数据要分页”，而是两件事同时出现：Banner、标题、图文和商品混在一起，还得处理刷新、追加、重试、占位和滑动操作。

如果让页面同时管“下一页怎么加载”和“每种模型怎么展示”，代码很快就会变成两套状态机在拔河。这一篇会从实际接入出发，看 SmartAdapter 如何让 Paging 管加载、Delegate 管渲染，同时把 Placeholder、交互和外置状态的边界讲清楚。

系列导航：[核心架构与 Diff 机制](01_模型即ViewType_SmartAdapter核心架构与Diff机制.md) · [复杂列表状态如何外置](02_复杂列表状态如何外置_选择树手势与吸顶设计.md) · [KSP 与跨模块动态模板](03_告别手工注册_SmartAdapter的KSP与跨模块动态模板实践.md) · [Android Studio Codegen](04_把Card开发流程装进AndroidStudio_SmartAdapterCodegen插件实践.md) · [AI 时代的 Codegen 与 Skill](05_AI时代还需要Codegen吗_从固定模板到SmartAdapterSkill.md) · 本文

## 一、先搞懂：当多类型列表遇到分页

SmartAdapter 解决的是“一个列表里如何稳定承载多种 Card”：

- 数据模型决定 ViewType；
- 每种模型由独立 Delegate 负责创建和绑定；
- KSP 自动完成跨模块 Card 注册；
- Header、Footer、吸顶、Grid Span 和卡片事件使用统一接口。

这套模式很适合首页、社区、搜索和推荐流。以推荐页为例，一页数据可能同时包含：

```text
活动 Banner
  -> 分类标题
  -> 图文卡片
  -> 商品卡片
  -> 运营推荐
  -> 下一页更多内容
```

当数据规模较小时，一次请求完整 List 就足够了；当内容需要持续加载时，业务通常还要处理页码、并发请求、加载状态、失败重试、刷新失效和滚动位置恢复。每个页面各写一套分页控制器，不仅代码重复，也容易让分页状态和 Adapter 数据状态失去同步。

Paging 3 已经提供了成熟的数据加载状态机。SmartAdapter 支持 Paging 的意义，就是把两类能力组合起来：

```text
Paging 3：负责何时加载、加载哪一页、失败后如何恢复
SmartAdapter：负责一页数据中每种模型应该使用哪张 Card
```

业务不再同时维护“分页列表”和“展示列表”，而是让 Paging 管数据，让 Delegate 管渲染。

## 二、为什么要由 SmartAdapter 提供 Paging 支持

业务当然可以在每个项目里自行连接 Paging 与 SmartAdapter，但通用列表库提供统一支持会带来更直接的收益。

### 复用现有 Card 体系

分页不应该要求业务重写 Delegate。普通列表已经使用的 Card、Diff 规则、事件监听和生成注册，在 Paging 模式下仍然可以直接复用。

### 把分页状态交给成熟的数据引擎

`Pager`、`PagingSource` 和 `AsyncPagingDataDiffer` 共同管理刷新、追加、失效、Diff 和加载状态。页面只消费 `PagingData` 与 `LoadState`，不再手工维护 `isLoading`、`pageIndex` 和重复请求拦截。

### 保持统一的列表能力

分页列表仍然可以使用 Header、Footer、吸顶和 Grid Span。业务不需要因为数据来源改变，就切换到另一套 Card 组件或页面结构。

### 按需引入依赖

并非每个列表都需要分页，因此 Paging 能力位于独立的 `smartadapter-paging` 模块中：

```mermaid
flowchart LR
    Normal[普通列表业务] --> Core[smartadapter]
    PagingPage[分页列表业务] --> Extension[smartadapter-paging]
    Extension --> Core
    Extension --> Paging[androidx.paging]
```

普通业务只依赖核心模块，不会额外引入 Paging；只有分页页面显式依赖扩展模块后，才能获得 `pagingEnable()` 和 Paging 相关接口。

## 三、接入后能获得什么

| 能力 | 业务收益 |
| --- | --- |
| `PagingData` 提交 | 数据按需加载，不必一次持有完整结果集 |
| `loadStateFlow` | 统一处理首次加载、刷新、追加和错误状态 |
| `refresh()` / `retry()` | 页面无需自行记录失败页和重试参数 |
| Delegate 复用 | 普通列表与分页列表共享同一套 Card |
| KSP 自动注册 | 不增加手工维护 ViewType 映射的成本 |
| Placeholder | 数据尚未加载时仍能保留滚动位置和展示骨架卡片 |
| 拖拽与删除 | 复用交互扩展，通过 Mutation Handler 回写真实数据源 |
| 选择与内容展开 | 基于当前展示快照复用外置 Controller |
| Header / Footer / 吸顶 | 分页不会削弱现有列表表达能力 |
| 独立扩展模块 | 未使用 Paging 的业务保持轻量依赖 |

对业务来说，普通模式与 Paging 模式的差异被收敛在数据提交和加载状态上；Card 的开发方式保持不变。

## 四、用 `pagingEnable()` 创建分页 Adapter

先引入 Paging 扩展：

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-paging:1.0.0")
}
```

再导入扩展函数：

```kotlin
import jm.droid.lib.smartadapter.paging.pagingEnable
```

分页 Adapter 仍然从熟悉的 Builder 入口创建：

```kotlin
val adapter = ISmartAdapter.Builder.with(context)
    .pagingEnable()
    .placeholder(LoadingPlaceholderCard())
    .registerAllGeneratedDelegates()
    .register(DemoHeaderCard())
    .register(DemoFooterCard())
    .stickyDelegate(DemoSectionCard())
    .build()

recyclerView.adapter = adapter.adapter
```

`pagingEnable()` 表达了一个清晰的模式选择：从这一刻起，Body 数据由 Paging 管理。它不会改变普通 Delegate 的注册方式，因此手工注册、KSP 生成注册、吸顶 Delegate 和卡片事件监听仍然可以沿用原有 Builder 链。`placeholder()` 则专门注册 `ItemViewDelegate<PagingPlaceholder, *>`，用于渲染 Paging 尚未加载的 `null` 槽位。

如果项目没有引入 `smartadapter-paging`，这个扩展函数不会出现在业务代码中，核心模块也不需要认识任何 Paging 类型。

## 五、用 PagingSource 对接真实数据源

创建 Adapter 只是展示层的第一步。分页数据仍然由标准的 `Pager` 和 `PagingSource` 提供：

```kotlin
private val pagingFlow by lazy {
    Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            enablePlaceholders = true,
        ),
        pagingSourceFactory = {
            DemoPagingSource(api)
        },
    ).flow
}
```

Demo 没有直接对本地常量做切片，而是通过 Retrofit 请求 `server-mock`。这样可以完整模拟业务中的网络分页：

```kotlin
private class DemoPagingSource(
    private val api: IServerApi,
) : PagingSource<Int, Any>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Any> {
        val start = params.key ?: 0
        return try {
            val data = api.demoPaging(
                PagingRequest(start, params.loadSize),
            ).parseDemoData()
            LoadResult.Page(
                data = data,
                prevKey = (start - PAGE_SIZE).takeIf { it >= 0 },
                nextKey = (start + data.size)
                    .takeIf { data.size == params.loadSize },
                itemsBefore = start,
                itemsAfter = (TOTAL_ITEM_COUNT - start - data.size).coerceAtLeast(0),
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            LoadResult.Error(error)
        }
    }
}
```

请求携带 `offset` 和 `limit`，mock 服务按范围返回一页 `type + data` 模板。响应再通过 `DataParserManager` 转换为 `DemoSection`、`SimpleItem` 等实际模型，最终由对应 Delegate 渲染。

```mermaid
sequenceDiagram
    participant UI as 页面
    participant Pager
    participant Source as PagingSource
    participant Server as server-mock
    participant Parser as DataParserManager
    participant Adapter as SmartPagingAdapter

    UI->>Pager: collect PagingData
    Pager->>Source: load(offset, limit)
    Source->>Server: 请求一页模板数据
    Server-->>Source: type + data
    Source->>Parser: parseDemoData()
    Parser-->>Source: 多类型模型列表
    Source-->>Pager: LoadResult.Page
    Pager->>Adapter: submitData
    Adapter->>Adapter: Diff 与 Delegate 路由
```

这条链路说明 Paging 只改变数据到达列表的方式，不改变动态模板的解析和 Card 分发规则。无论一页返回一种还是多种模型，SmartAdapter 都会按运行时类型找到对应 Delegate。

## 六、提交数据并观察加载状态

页面在生命周期内收集 `PagingData`：

```kotlin
viewLifecycleOwner.lifecycleScope.launch {
    viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        pagingFlow.collectLatest { pagingData ->
            adapter.submitData(pagingData)
        }
    }
}
```

Adapter 对外暴露 `loadStateFlow`，页面可以统一处理加载、错误和结束状态：

```kotlin
adapter.loadStateFlow.collectLatest { states ->
    when {
        states.refresh is LoadState.Loading -> showRefreshing()
        states.refresh is LoadState.Error -> showRefreshError()
        states.append is LoadState.Loading -> showLoadingMore()
        states.append is LoadState.Error -> showAppendRetry()
        states.append.endOfPaginationReached -> showNoMoreData()
        else -> showContent()
    }
}
```

刷新和重试不需要重新拼装请求参数：

```kotlin
refreshButton.setOnClickListener { adapter.refresh() }
retryButton.setOnClickListener { adapter.retry() }
```

当网络、协议解析或服务端返回异常时，`PagingSource` 通过 `LoadResult.Error` 把错误交给 Paging，页面只需观察 `LoadState.Error` 并提供 `retry()` 入口。

分页空态也应该从加载状态得出，而不是仅判断列表长度：

```kotlin
val isEmpty = states.refresh is LoadState.NotLoading &&
    states.append.endOfPaginationReached &&
    adapter.data.none { it !== PagingPlaceholder }
```

这样可以区分“正在首次加载”和“加载完成但没有数据”。

还有一个容易忽略的时序：`loadStateFlow` 表示 Paging 的加载状态，而 `adapter.data` 要等展示快照提交后才会更新。如果状态文案还要统计当前卡片数量，应同时观察 `onPagesUpdatedFlow`，在页面快照真正就绪后重新计算。

## 七、分页模式仍然保留的列表能力

### Header 与 Footer

Header、Paging Body 和 Footer 由同一个 RecyclerView Adapter 管理：

```kotlin
adapter.setHeaders(listOf(DemoHeader("Paging header")))
adapter.setFooters(listOf(DemoFooter("Paging footer")))
```

Paging 的更新位置会自动加上 Header 偏移，业务不需要手动换算 Adapter Position。

### 吸顶

分页模式继续支持吸顶 Delegate：

```kotlin
recyclerView.layoutManager = StickLinearLayoutManager(context)

val adapter = ISmartAdapter.Builder.with(context)
    .pagingEnable()
    .stickyDelegate(DemoSectionCard())
    .build()
```

### Grid Span

Delegate 的 Span 配置保持有效。分页只负责 Body 数据快照，不改变 SmartAdapter 原有的 Grid 布局策略。

### 卡片事件

Card 继续通过统一事件监听向页面上报交互，不需要因为分页再建立一套点击回调。

### 当前快照与安全读取

`adapter.data` 提供当前已展示的 Body 快照；如果启用 Placeholder，未加载位置也会以 `PagingPlaceholder` 保留在这份快照中。如果需要按 Paging Data Position 读取真实数据，可以使用：

```kotlin
val item = adapter.peek(dataPosition)
```

`peek()` 不会因为读取某一项而触发新的分页加载，适合类型判断或状态查询。

### 拖拽、侧滑与数据所有权

Paging 快照本身只读，所以 Adapter 不能像普通列表一样直接把某项从源 List 中删掉。要复用 `SmartItemTouchCallback` 的拖拽和侧滑能力，需要在 Builder 中提供一个 `SmartPagingMutationHandler`：

```kotlin
val adapter = ISmartAdapter.Builder.with(context)
    .pagingEnable()
    .mutationHandler(object : SmartPagingMutationHandler {
        override fun move(
            item: Any,
            target: Any,
            fromPosition: Int,
            toPosition: Int,
        ): Boolean = repository.move(item, target)

        override fun remove(item: Any, dataPosition: Int): Boolean {
            return repository.remove(item)
        }
    })
    .registerAllGeneratedDelegates()
    .build()
```

Handler 返回 `true` 后，Adapter 会立即更新当前展示快照，让手势有及时反馈；但真实数据所有权仍在 Repository 或数据库。业务应在 Handler 中完成写入并使 `PagingSource` 失效，最终用新的权威快照校正界面。如果没有配置 Handler，或 Handler 拒绝操作，对应手势不会生效。

Placeholder 位置不是真实数据，因此无法拖拽、删除或吸顶。

### 选择与单项内容展开

`SmartSelectionController` 和 `SmartExpansionController` 都面向 `SmartAdapterHost`，因此可以直接复用在 Paging Adapter 上：

```kotlin
val selection = SmartSelectionController(
    smartAdapter = adapter,
    keyProvider = { item -> (item as SimpleItem).id },
    selectable = { item -> item is SimpleItem },
)

val expansion = SmartExpansionController(
    smartAdapter = adapter,
    keyProvider = { item -> (item as SimpleItem).id },
    expandable = { item -> item is SimpleItem },
)
```

`SmartAdapterHost.data` 本身已经排除 Header 和 Footer，上面的类型过滤则确保 Controller 只处理当前展示快照中的 `SimpleItem`，不会把其他 Card 或 `PagingPlaceholder` 当成业务数据。“全选”的语义也是当前快照，不是服务端还没有加载的全部数据。

## 八、需要了解的使用边界

Paging 模式的数据所有权属于 `PagingSource` 和 `Pager`，因此部分普通 Adapter 能力不适用。

| 能力 | Paging 模式约定 | 推荐做法 |
| --- | --- | --- |
| Placeholder | 支持 | 通过 `placeholder()` 注册占位 Delegate，并提供准确的总数信息 |
| Stable ID | 当前不支持 | 使用 Delegate Diff 判断数据变化 |
| `emptyDelegate` | 当前不支持 | 根据 `loadStateFlow` 展示空态 |
| `appendData()` 等 Body 修改 | 不提供 | 修改数据源并调用 `refresh()` |
| 拖拽移动与删除 | 需要 Mutation Handler | 先更新可写数据源，再由 Paging 提交权威快照 |
| 选择与内容展开 | 支持当前展示快照 | 用类型过滤排除 Placeholder 和不相关 Card |
| 递归树展平 | 不支持 | `SmartTreeController` 需要独占普通 Adapter 的 Body 提交 |

Placeholder 对应的数据项是 `null`，SmartAdapter 会将它映射为 `PagingPlaceholder` 并交给 `placeholder()` 注册的 Delegate。`peek()` 在该位置仍返回 `null`，占位项也不会参与拖拽、侧滑或吸顶。`adapter.data` 为了保持 Data Position 对齐，会在这些位置包含 `PagingPlaceholder`。

同样，业务不应在 Paging 提交快照后直接调用普通 Adapter 的 `setData()`、`appendData()` 或 `updateDataAt()`。需要移动或删除时，通过 Mutation Handler 更新 Repository 或本地数据库，让 `PagingSource` 失效并重新生成页面。这样加载状态、数据快照和 RecyclerView 展示始终由同一套状态机驱动。

Header 与 Footer 不属于 Paging Body，仍然可以通过 `setHeaders()` 和 `setFooters()` 独立更新。

## 九、技术上如何同时复用两套能力

对使用者而言只增加了一个 `pagingEnable()`，其背后由三个稳定边界支撑。

### Builder 共享通用配置

普通 Builder 和 Paging Builder 都继承 `SmartAdapterBuilder<SELF>`，共同复用 Delegate 注册、吸顶配置和卡片事件。自引用泛型让链式调用始终返回当前具体 Builder，不会丢失分页模式的 `build()`。

### 生成注册面向最小接口

KSP 与 Gradle 生成的批量注册依赖 `SmartAdapterDelegateRegistry`，而不是某个具体 Builder：

```kotlin
fun <T : SmartAdapterDelegateRegistry> T.registerAllGeneratedDelegates(): T {
    // 注册当前模块与依赖模块中的 Delegate
    return this
}
```

因此同一份生成结果可以同时服务普通列表和分页列表，业务不会维护两套 Card 注册清单。

### Paging 只替换 Body 数据引擎

分页实现使用 `AsyncPagingDataDiffer` 管理 Paging 的权威快照，再把它转换成一份可展示快照：真实模型原样保留，`null` 槽位映射为 `PagingPlaceholder`。第二层 `AsyncListDiffer` 负责将这份快照的 Diff 更新派发给 RecyclerView，也为被 Handler 接受的移动和删除提供即时界面反馈。

```text
PagingData
  -> AsyncPagingDataDiffer
  -> 权威 Paging 快照
  -> 可展示模型 / PagingPlaceholder
  -> AsyncListDiffer
  -> SmartAdapter Delegate 路由
  -> RecyclerView ViewHolder
```

这种双快照结构保留了 Paging 的加载语义，也保留了 SmartAdapter 的多类型渲染与列表交互能力。

## 十、它给业务带来的长期收益

### 页面代码更聚焦

页面只负责收集 `PagingData`、展示 `LoadState` 和响应刷新/重试，分页游标与并发控制留在 PagingSource 中，Card 渲染留在 Delegate 中。

### 普通列表可以平滑升级

已有页面在数据量增长后，可以保留原来的模型、Delegate 和生成注册，只替换数据源并在 Builder 中启用 Paging，迁移范围更可控。

### 多模块 Card 仍然能够自由组合

分页页可以继续消费业务模块提供的 Card。新增一种服务端模板类型时，只需要增加对应模型、Parser 和 Delegate，不需要修改分页 Adapter。

### 依赖成本与业务需求匹配

Paging 是可选能力。短列表继续使用核心 `smartadapter`，长列表再引入 `smartadapter-paging`，两类页面不必为了统一 API 承担相同依赖。

### 状态处理方式更加一致

刷新、追加、错误、重试、结束和空态都建立在 Paging 的标准状态上，选择与内容展开则继续交给独立 Controller，减少不同页面各自定义状态字段造成的行为差异。

### 交互不必为分页重写

拖拽、侧滑和常驻菜单继续使用 `smartadapter-interaction`。Paging 只通过 Mutation Handler 把“修改哪里”这个问题交还给业务数据源，不再另造一套手势 API。

## 十一、适合哪些场景

这套组合尤其适合：

- 首页或推荐流：多种运营 Card 按页下发；
- 搜索结果：结果量较大，同时存在分组标题或推荐模块；
- 社区 Feed：帖子、广告、话题和活动卡片混排；
- 商品列表：商品、筛选提示和营销卡片动态组合；
- 服务端动态模板：每页返回不同的 `type + data`。

如果页面数据固定、数量很少，普通 SmartAdapter 更简单；如果列表需要持续加载、刷新恢复或标准化错误处理，再启用 Paging 扩展更合适。

## 十二、总结

SmartAdapter 对 Paging 3 的支持，不是让业务换一套列表框架，而是把分页能力接入原有的 Card 体系：

```text
服务端分页数据
  -> PagingSource / Pager
  -> SmartPagingAdapter
  -> 原有 Delegate、布局与交互能力
```

业务得到的是一条更清晰的数据链：Paging 管加载，SmartAdapter 管渲染，页面管状态展示与用户操作。

通过独立的 `smartadapter-paging` 模块，这项能力只在需要时出现；通过通用 Builder 和稳定接口，已有 Delegate、KSP 注册、Placeholder、Header、Footer、吸顶、手势与外置状态 Controller 都可以继续复用。最终收益不是少写一个分页监听器，而是让多类型列表在数据规模增长后，仍然保持统一、清晰且可维护的开发方式。

---

本文已按 SmartAdapter 当前代码更新（校对日期：2026-09-27）。相关源码：

- [SmartAdapterBuilder.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/SmartAdapterBuilder.kt)
- [SmartAdapterDelegateRegistry.kt](../../smartadapter/src/main/java/jm/droid/lib/smartadapter/SmartAdapterDelegateRegistry.kt)
- [SmartPagingAdapterBuilder.kt](../../smartadapter-paging/src/main/java/jm/droid/lib/smartadapter/paging/SmartPagingAdapterBuilder.kt)
- [ISmartPagingAdapter.kt](../../smartadapter-paging/src/main/java/jm/droid/lib/smartadapter/paging/ISmartPagingAdapter.kt)
- [SmartPagingMutationHandler.kt](../../smartadapter-paging/src/main/java/jm/droid/lib/smartadapter/paging/SmartPagingMutationHandler.kt)
- [PagingPlaceholder.kt](../../smartadapter-paging/src/main/java/jm/droid/lib/smartadapter/paging/PagingPlaceholder.kt)
- [SmartPagingAdapterImpl.kt](../../smartadapter-paging/src/main/java/jm/droid/lib/smartadapter/paging/internal/SmartPagingAdapterImpl.kt)
- [PagingFragment.kt](../../app/src/main/java/jm/droid/sample/smartcard/ui/paging/PagingFragment.kt)
