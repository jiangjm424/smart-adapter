# SmartAdapter

SmartAdapter 是一个面向 Android View 体系的多类型 `RecyclerView.Adapter`。它将每种数据类型映射到对应的 `ItemViewDelegate`，把头部、主体和尾部数据维护在同一个支持 Diff 的列表中，并提供可选的内容状态、吸顶布局管理器及一组独立扩展能力。

## 环境要求

- Android API 21+
- AndroidX RecyclerView
- Android ViewBinding
- Kotlin 1.9+

本库仅面向 Android View 体系，暂不支持 Jetpack Compose。

## 基础用法

为每一种需要展示的数据类型创建一个 Delegate：

```kotlin
class UserCard : ViewBindingDelegate<User, UserCardBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup) =
        UserCardBinding.inflate(LayoutInflater.from(context), parent, false)

    override fun onConfigViewHolder(holder: Holder<UserCardBinding>) = Unit

    override fun onBindItem(view: UserCardBinding, pos: Int, item: User) {
        view.name.text = item.name
    }

    override fun areItemsTheSame(oldItem: User, newItem: User) = oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: User, newItem: User) = oldItem == newItem
}
```

注册 Delegate，并将 Adapter 绑定到 RecyclerView：

```kotlin
private val smartAdapter by lazy {
    ISmartAdapter.Builder.with(requireContext())
        .register(UserCard())
        .build()
}

recyclerView.adapter = smartAdapter.adapter
smartAdapter.submitData(users)
```

类型查找优先精确匹配，其次匹配第一个已注册的父类或接口。都未匹配时，普通列表和 Paging 列表会使用内部 `0×0` 卡片，保留原始数据及位置，不因缺少 Delegate 抛异常。Header、Body、Footer 共用这一机制。

通过 Builder 接收缺失类型的报告：

```kotlin
ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .onMissingDelegate { position, item ->
        Log.e("Cards", "未注册类型：${item.javaClass.name}，位置：$position，数据：$item")
    }
    .build()
```

回调在主线程绑定兜底卡片时触发，`position` 是包含 Header 的 Adapter 位置，`item` 是原始对象。重复绑定可能重复报告，尚未绑定的数据不会报告；回调也适用于 Payload 绑定。未设置回调时，库会记录缺失类型、位置及已注册类型的错误日志。回调应只做记录或上报，不要同步修改列表；业务回调自身抛出的异常仍向外传播。

`0×0` 指卡片本身的尺寸，Grid 仍会分配一个 Span，外部 `ItemDecoration` 仍可能添加间距。此机制不替代 `emptyDelegate()`，也不处理数据解析错误。启用 Stable ID 时，库为兜底卡片保留 `Long.MIN_VALUE` 到 `Long.MIN_VALUE + Int.MAX_VALUE` 的位置 ID 范围，业务 Delegate 不应使用该范围；兜底卡片的位置 ID 不代表稳定业务身份。

## 头部与尾部

头部和尾部数据与主体数据共用同一套“数据类型到 Delegate”的注册机制：

```kotlin
smartAdapter.setHeaders(listOf(PageHeader("Users")))
smartAdapter.setFooters(listOf(PageFooter("End")))

smartAdapter.appendHeader(PageHeader("Pinned"))
smartAdapter.removeFooterAt(0)
```

向 `setHeaders` 或 `setFooters` 传入空列表即可清空对应区域。

## 空数据兜底与状态卡片

加载中和错误状态都是普通卡片，可像其他主体卡片一样注册；空数据状态则通过单独的可选 Delegate 配置：

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .register(LoadingCard())
    .register(ErrorCard())
    .emptyDelegate(EmptyCard())
    .build()
```

根据当前结果提交对应的卡片或数据：

```kotlin
smartAdapter.submitData(listOf(LoadingModel))
smartAdapter.submitData(listOf(ErrorModel(error)))
smartAdapter.submitData(users)
smartAdapter.submitData(emptyList())
```

调用 `submitData(emptyList())` 时会展示已配置的空数据卡片；未配置空数据 Delegate 时，主体区域保持空白。空数据兜底只会替换主体区域，头部和尾部仍会保留。

## DiffUtil 与局部刷新

`submitData` 内部使用 `AsyncListDiffer`。当数据身份不能直接通过结构相等判断时，需要在 Delegate 中覆写 Diff 相关方法：

```kotlin
override fun areItemsTheSame(oldItem: User, newItem: User) = oldItem.id == newItem.id

override fun areContentsTheSame(oldItem: User, newItem: User) = oldItem == newItem

override fun getChangePayload(oldItem: User, newItem: User): Any? =
    if (oldItem.name != newItem.name) NameChanged else null

override fun onBindItem(
    view: UserCardBinding,
    pos: Int,
    item: User,
    payloads: List<Any>,
) {
    if (NameChanged in payloads) view.name.text = item.name
    else super.onBindItem(view, pos, item, payloads)
}
```

`appendData`、`removeDataAt`、`updateDataAt` 等主体数据操作同样会创建新的 Diff 快照。已提交的数据模型应按不可变对象使用。

## 卡片事件

库内部以 `Any` 传递事件，业务层可以自行定义类型安全的密封层级：

```kotlin
sealed interface UserEvent {
    data class Click(val user: User) : UserEvent
}

// Delegate 内部
sendEvent(UserEvent.Click(item), holder.bindingAdapterPosition, item)

// Builder 配置
.addCardEventListener { event, position, item ->
    when (event) {
        is UserEvent.Click -> openUser(event.user)
    }
}
```

## 稳定 ID

只有当所有可能展示的 Item，都能通过对应 Delegate 的 `getItemId(item)` 返回唯一且稳定的 ID 时，才能启用 Stable ID。唯一性范围是当前 Adapter 的完整展示列表及其新旧快照过渡期，包括头部、主体、尾部和状态卡片：

Stable ID 是可选能力，不是 Diff 的前置条件。SmartAdapter 已通过 `AsyncListDiffer` 和 `areItemsTheSame()` 处理常规的插入、删除、移动和内容更新；只有在按 Item 记录 `animateOnce` 状态，或业务明确使用 `ViewHolder.itemId` / `findViewHolderForItemId()` 等 RecyclerView Item ID 能力时，才有必要考虑开启。

```kotlin
override fun getItemId(item: User): Long = item.id

ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .stableIds()
    .build()
```

如果不确定 ID 应从哪里来、多类型列表如何避免冲突，或者 Stable ID 与 Diff / Selection Key 有什么区别，请阅读 [Stable ID 使用指南](docs/Stable_ID_使用指南.md)。

## Grid 跨列

覆写 `spanCount` 可控制卡片占用的列数：

```kotlin
override fun spanCount(oldCount: Int): Int = oldCount
```

SmartAdapter 绑定到 `GridLayoutManager` 后，会自动安装对应的 `SpanSizeLookup`。

## 吸顶卡片

可以指定一种数据类型作为吸顶卡片：

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .stickyDelegate(SectionHeaderCard())
    .register(UserCard())
    .build()

recyclerView.layoutManager = StickLinearLayoutManager(context)
```

可用的布局管理器：

- `StickLinearLayoutManager`
- `StickGridLayoutManager`
- `StickStaggeredGridLayoutManager`

当前设计仅支持一种吸顶数据类型。

## Paging 3

Paging 能力位于独立的 `smartadapter-paging` 扩展中，只依赖核心 `smartadapter` 的应用不会被传递引入 Paging：

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-paging:1.0.0")
}
```

导入 `pagingEnable` 后，继续使用同一套 Delegate 注册链：

```kotlin
import jm.droid.lib.smartadapter.paging.pagingEnable

val pagingAdapter = ISmartAdapter.Builder.with(context)
    .pagingEnable()
    .placeholder(UserPlaceholderCard())
    .register(UserCard())
    .stickyDelegate(SectionHeaderCard())
    .build()

recyclerView.adapter = pagingAdapter.adapter

lifecycleScope.launch {
    pager.flow.collectLatest(pagingAdapter::submitData)
}
```

加载中、错误、重试和空数据界面统一通过 `loadStateFlow` 处理。Paging 模式支持 Delegate 注册、Placeholder、卡片事件、头部、尾部、Grid 跨列及一种吸顶类型。启用 Paging Placeholder 时，占位卡片需要实现 `ItemViewDelegate<PagingPlaceholder, *>` 并通过 `placeholder()` 注册，同时 `PagingSource` 必须返回准确的 `itemsBefore` 和 `itemsAfter`。未注册 Placeholder 时，同样降级为 `0×0` 卡片，回调的 `item` 为内部使用的 `PagingPlaceholder` 对象。`onMissingDelegate()` 可在 `pagingEnable()` 前后配置。稳定 ID、核心空数据兜底，以及直接 set/append/update 主体数据仍不受支持。

拖拽移动和删除继续使用普通 Adapter 的交互回调。由于 Paging 快照只读，需要配置数据修改处理器，由它更新可写的数据源并使 `PagingSource` 失效：

```kotlin
val pagingAdapter = ISmartAdapter.Builder.with(context)
    .pagingEnable()
    .mutationHandler(object : SmartPagingMutationHandler {
        override fun move(
            item: Any,
            target: Any,
            fromPosition: Int,
            toPosition: Int,
        ): Boolean = repository.move(item, target)

        override fun remove(item: Any, dataPosition: Int): Boolean = repository.remove(item)
    })
    .register(UserCard())
    .build()
```

只有数据修改已经被接受时才返回 `true`。建议立即更新本地数据库或缓存，由其失效通知驱动 Paging 提交权威快照和 Diff 更新。

## 拖拽与侧滑

引入 `smartadapter-interaction` 扩展后，可为 RecyclerView 绑定 `ItemTouchHelper` 回调：

```kotlin
recyclerView.attachSmartItemTouchHelper(
    SmartItemTouchCallback(
        smartAdapter = smartAdapter,
        policy = object : SmartItemTouchCallback.Policy {
            override fun canSwipe(item: Any, dataPosition: Int) = item is User

            override fun onSwiped(item: Any, dataPosition: Int, direction: Int) {
                saveRemovedItem(item)
            }
        },
    ),
)
```

头部、尾部和状态卡片不会参与拖拽或侧滑，策略只作用于主体数据。同一个回调可以接收普通或 Paging Adapter；Paging 仅在数据修改处理器接受对应操作时启用手势。

通过 `SmartItemTouchCallback.setDrawing` 可以绘制自定义侧滑背景或覆盖层，同时保留主体数据的安全检查：

```kotlin
val callback = SmartItemTouchCallback(smartAdapter)
    .setDrawing(object : SmartItemTouchCallback.Drawing {
        override fun onChildDraw(
            canvas: Canvas,
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            dX: Float,
            dY: Float,
            actionState: Int,
            isCurrentlyActive: Boolean,
        ) {
            drawSwipeAction(canvas, viewHolder.itemView, dX)
        }
    })
recyclerView.attachSmartItemTouchHelper(callback)
```

如需常驻的侧滑菜单，可将菜单布局与 Item XML 分离，由 `SmartSwipeMenuCallback` 按需创建并挂载到当前 Item。调用方可以选择固定菜单或覆盖式滑入菜单：

```kotlin
val menuCallback = SmartSwipeMenuCallback(
    smartAdapter = smartAdapter,
    menuMode = SmartSwipeMenuCallback.SlidingMenu, // 或 FixedMenu
    contentViewProvider = { holder -> holder.itemView.findViewById(R.id.content) },
    menuContainerProvider = { holder -> holder.itemView as ViewGroup },
    menuProvider = object : SmartSwipeMenuCallback.MenuProvider {
        override fun create(
            parent: ViewGroup,
            dispatcher: SmartSwipeMenuCallback.MenuActionDispatcher,
        ): View {
            return layoutInflater.inflate(R.layout.swipe_menu, parent, false).apply {
                findViewById<View>(R.id.delete).setOnClickListener {
                    dispatcher.dispatch(R.id.delete)
                }
            }
        }

        override fun menuWidth(menuView: View, holder: RecyclerView.ViewHolder, direction: Int) =
            resources.getDimension(R.dimen.swipe_menu_width)
    },
    menuActionListener = { item, _, _, actionId ->
        if (actionId == R.id.delete) delete(item)
    },
)
recyclerView.attachSmartSwipeMenu(menuCallback)
```

`FixedMenu` 固定底层菜单并移动 Item 内容；`SlidingMenu` 保持 Item 不动，让菜单从尾部滑入并覆盖 Item。`contentViewProvider` 返回的 View 必须是菜单容器的直接子 View。Callback 只复用一个菜单 View，点击时重新解析当前 Item，默认先关闭菜单再派发 Action，避免 ViewHolder 复用导致操作错数据；如需连续操作，可使用 `dispatcher.dispatch(actionId, keepMenuOpen = true)`。不再使用回调时调用 `detach()`。

## 选择模式

引入 `smartadapter-selection` 扩展后，可以将选择状态保存在不可变数据模型之外：

```kotlin
val selection = SmartSelectionController(
    smartAdapter = smartAdapter,
    keyProvider = { item -> (item as User).id },
)

selection.setListener { state ->
    selectedCount.text = "${state.selectedCount}/${state.selectableCount}"
}

selection.enterSelectionMode()
selection.toggleSelection(user)
selection.selectAll()
selection.invertSelection()
selection.exitSelectionMode()
```

每个可选主体数据都必须提供稳定且唯一的 Key。Delegate 绑定数据时可以调用 `isSelected(item)`，也可以处理 `SelectionChangedPayload` 实现局部刷新。控制器通过 `SmartAdapterHost.data` 读取主体数据，因此头部、尾部和状态卡片不会参与选择。Paging 模式下的选择数量、全选和反选只覆盖当前已加载快照；分页数据变化后会自动刷新状态统计。

## Item 内容展开

`smartadapter-tree` 中的 `SmartExpansionController` 通过稳定 Key 保存展开状态，不修改主体数据，因此普通 Adapter 和 Paging Adapter 可以复用同一个控制器：

```kotlin
val expansion = SmartExpansionController(
    smartAdapter = smartAdapter,
    keyProvider = { item -> (item as User).id },
)

expansion.toggle(user)
detail.isVisible = expansion.isExpanded(user)
```

Delegate 可以处理 `ExpansionChangedPayload` 完成局部绑定。该能力只控制单个 Item 内部内容，与把子节点展平为独立主体 Item 的 `SmartTreeController` 不同；后者仍要求使用普通可变 Adapter。

## 分割线与间距

`smartadapter-decoration` 扩展为线性、网格和瀑布流布局提供统一的间距与分割线 API：

```kotlin
recyclerView.addSmartItemDecoration(
    horizontalSpacing = resources.getDimensionPixelSize(R.dimen.grid_horizontal_spacing),
    verticalSpacing = resources.getDimensionPixelSize(R.dimen.grid_vertical_spacing),
    verticalDivider = AppCompatResources.getDrawable(context, R.drawable.divider_vertical),
    horizontalDivider = AppCompatResources.getDrawable(context, R.drawable.divider_horizontal),
    includeEdge = true,
)
```

显式配置的间距优先于分割线的固有尺寸。网格间距会考虑卡片的 Span 大小，包括占满整行的卡片。由于高度不一的瀑布流卡片无法形成固定的视觉行边界，瀑布流的行边界将按 Adapter 顺序推导。

## 卡片入场动画

引入 `smartadapter-animation` 扩展后，在提交数据前安装入场动画：

```kotlin
val animationController = recyclerView.installItemAnimation(
    animation = SmartItemAnimations.slideFromBottom(),
    duration = 300L,
    delayBetweenItems = 30L,
)
```

内置策略包括淡入、底部滑入、起始方向滑入和缩放。也可以传入自定义 `SmartItemAnimation` 创建 Android Animator。启用 `animateOnce` 时建议同时启用稳定 ID，否则控制器会使用 Adapter 位置识别已播放动画的卡片。调用 `reset()` 可让新快照重新播放动画，不再使用时调用 `detach()`。

## 可展开树形数据

`smartadapter-tree` 扩展将展开状态保存在 Adapter 之外，并把树形结构展平后提交到主体列表：

```kotlin
val tree = SmartTreeController(smartAdapter)
tree.submit(
    listOf(
        TreeNode(
            key = "settings",
            item = Section("Settings"),
            children = listOf(TreeNode("account", Row("Account"))),
        ),
    ),
)

tree.toggle("settings")
```

整棵树中的 Key 必须保持唯一。重新提交树形数据后，仍然存在的 Key 会保留原有展开状态。
如果指定的新节点需要默认展开，通过 `submit()` 的 `initialExpandedKeys` 传入；节点和主体模型都不保存展开状态。

如需为每个顶层树分组的所有可见卡片绘制统一背景，请保持各 Item 背景透明，并添加 `TreeGroupBackgroundDecoration`：

```kotlin
val density = recyclerView.resources.displayMetrics.density
val background = GradientDrawable().apply {
    setColor(groupBackgroundColor)
    cornerRadius = 16 * density
}
recyclerView.addItemDecoration(
    TreeGroupBackgroundDecoration(
        treeController = tree,
        background = background,
        horizontalInset = (16 * density).toInt(),
        clipChildrenToGroupBounds = true,
    ),
)
```

该 Decoration 面向垂直滚动列表。每个根节点及其当前可见的后代节点会组成一个背景分组，嵌套节点仍归属于其根分组。启用 `clipChildrenToGroupBounds` 后，已附着的行会裁剪到动画中的分组边界。若希望折叠动画期间持续显示相关行，RecyclerView 的 ItemAnimator 必须在位移动画结束前保留正在消失的 ViewHolder。

## 服务端动态模板

`smartadapter-data-parser` 扩展可以将服务端返回的 `type + data` 数据转换为已注册的模型类型：

```kotlin
@SmartAdapterParser(type = 1001)
object UserTemplateParser : DataParser<User> {
    private val adapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(User::class.java)

    override fun parse(data: Any): User = requireNotNull(adapter.fromJsonValue(data))
}

val parser = DataParserManager.builder()
    .registerGeneratedParsers()
    .build()
val models = parser.parse(serverPayloads)
smartAdapter.submitData(models)
```

在应用模块启用 Gradle 插件，并为每个声明了注解 Parser 的模块添加 `smartadapter-ksp`：

```kotlin
plugins {
    id("com.google.devtools.ksp") version "1.9.24-1.0.20"
    id("io.github.jiangjm424.smartadapter") version "1.0.1"
}

dependencies {
    ksp("io.github.jiangjm424:smartadapter-ksp:1.0.0")
}
```

每个模块都会生成注册器和元数据，应用级插件会聚合各依赖 JAR/AAR 中的元数据，并生成直接的注册调用。若多个模块使用了重复的类型编号，构建会直接失败。Parser 可以自行使用 Moshi、Wire 或其他方式解析数据，因为 `DataParserManager` 只负责按数据类型路由未经类型化的 Payload。需要运行时依赖的 Parser 仍可通过 `Builder.register(type, parser)` 手动注册。

构建完成的 Manager 持有不可变的 Parser 快照。遇到未知类型或解析失败时，会抛出 `DataParseException`，其中包含数据类型和 Payload 在列表中的索引。

## KSP 自动注册

每个声明了 Delegate 注解的 Android 模块都需要同时启用 KSP 和 SmartAdapter Gradle 插件，并且只把 `smartadapter-ksp` 添加到 KSP Processor 配置：

```kotlin
plugins {
    id("com.google.devtools.ksp") version "1.9.24-1.0.20"
    id("io.github.jiangjm424.smartadapter") version "1.0.1"
}

dependencies {
    implementation("io.github.jiangjm424:smartadapter:1.0.0")
    ksp("io.github.jiangjm424:smartadapter-ksp:1.0.0")
}
```

使用 `@SmartAdapterDelegate` 标记普通 Delegate：

```kotlin
@SmartAdapterDelegate
class UserCard : ViewBindingDelegate<User, UserCardBinding>()
```

每个 Library 会得到名称唯一的模块级注册函数。例如项目名为 `feature-profile`、namespace 为 `com.example.feature.profile` 时会生成：

```kotlin
import com.example.feature.profile.smartadapter.generated.registerFeatureProfileDelegates

val smartAdapter = ISmartAdapter.Builder.with(context)
    .registerFeatureProfileDelegates()
    .build()
```

Application 会在自身 namespace 下生成 `registerAllGeneratedDelegates()`，一次注册 App 自身及所有传递依赖模块中的 Delegate。如果多个模块为同一数据模型声明了 Delegate，应用构建会直接失败并显示冲突模块和 Delegate 名称。带注解的 Delegate 必须是具体、非泛型的类，并提供可调用的无参构造方法。吸顶、加载中、空数据和错误状态的 Delegate 仍需通过 Builder 显式配置。

Activity Result 应由宿主 Activity 或 Fragment 管理，SmartAdapter 不提供 Activity Launcher 抽象。

## 模块说明

- `smartadapter`：Android View Adapter 核心库。
- `smartadapter-animation`：卡片入场动画策略。
- `smartadapter-decoration`：统一的分割线与间距能力。
- `smartadapter-interaction`：主体卡片的拖拽排序与侧滑删除。
- `smartadapter-paging`：Paging 3 数据提交与加载状态。
- `smartadapter-selection`：选择模式与选择状态管理。
- `smartadapter-tree`：Item 内容展开，以及可展开树的状态管理与数据展平。
- `smartadapter-data-parser`：动态 `type + data` 模型解析。
- `smartadapter-ksp`：生成 Delegate 和模板 Parser 注册表的注解处理器。
- `smartadapter-gradle-plugin`：模块级 Delegate 注册，以及应用级 Delegate/Parser 聚合与重复校验插件。
- `tools/smartadapter-codegen-plugin`：独立构建的 Android Studio 代码生成插件，用于创建卡片、模型、Parser 和布局。
- `app`：可运行的示例应用，演示多类型卡片、状态、Diff、事件、稳定 ID、头部、尾部和吸顶卡片等能力。
- `data-model`：Demo 共用的数据模型。
- `server-mock`：仅 Debug 使用的 Demo 数据源。

Compose 不在当前支持范围内。执行 `publish_local.sh` 会将 Android 库和 KSP 处理器以 `1.0.0` 版本发布到 Maven Local，并将 Gradle 插件实现 JAR 直接发布到 `io.github.jiangjm424.smartadapter:io.github.jiangjm424.smartadapter.gradle.plugin:1.0.1`。插件版本由[插件配置](smartadapter-gradle-plugin/gradle.properties)中的 `POM_VERSION` 单独指定。

## Demo 应用

Android View Demo 打开后直接进入单样式列表，侧边栏按普通 Adapter、Paging Adapter 和组合案例分组。单样式列表同时提供普通版和 Paging 版；Paging 多类型页面还演示 Header、Footer、吸顶、加载状态、刷新和重试。其他单项能力页面包括：

- 单样式 Item：最小普通 Adapter 用法，并提供对应的 Paging 3 页面。
- 多样式 Item：多种模型类型、KSP 注册、稳定 ID 和类型化事件。
- Sticky Header：在线性列表中单独演示吸顶分组。
- Header/Footer：独立管理列表头部与尾部；Sticky Header 使用单独页面演示。
- Diff 与数据操作：Payload 局部刷新，以及追加、删除、移动和打乱不可变快照。
- Paging：由 server-mock 提供的多样式分页数据、加载状态、刷新、重试、头尾与吸顶分组。
- 状态卡片与空数据兜底：普通加载和错误卡片、自动空数据展示及重试状态切换。
- 拖拽与侧滑：通过逐项手势策略控制只作用于主体数据的交互。
- 直接展开树：将嵌套节点展示为独立卡片，并支持批量展开和重置展开状态。
- 分组展开树：节点独立复用，同时为每个可见根分组共享统一背景。
- 服务端模板：将 Retrofit 返回的动态 `type + data` 数据解析为模型。
- 选择模式：进入选择、全选、反选、退出及实时已选数量。
- 统一间距：在线性、网格和瀑布流布局中复用同一套分割线与间距策略。
- 入场动画：淡入、滑入、缩放和重新播放策略。
- 侧滑绘制与菜单：可切换的自定义侧滑画布和常驻操作菜单。
- 服务端动态首页：通过不同 Mock 接口演示混合信息流的加载、更新、空数据和未知模板异常。
- Paging 交互：在可变 Paging 数据源上复用选择、Item 内容展开、拖拽排序和常驻侧滑菜单。
- 吸顶网格分类：在两列商品网格中组合全宽头尾、吸顶分类和统一间距。
- 评论树：服务端递归评论转换为根评论与回复卡片，刷新数据时保留有效节点的展开状态。

Debug 构建中的所有 Demo 数据请求都会经过 `server-mock` 模块。每条响应数据都包含模板 `type` ID 和未经类型化的 `data` Payload；数据进入 SmartAdapter 前，`DataParserManager` 会从多模块生成的 `DataParser` 注册表中选择匹配的 Parser。未知模板操作会使用独立的 Mock 接口展示诊断错误，不会导致应用崩溃。
