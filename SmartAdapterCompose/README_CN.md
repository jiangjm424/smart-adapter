# SmartAdapter Compose

[English](README.md) | [简体中文](README_CN.md)

SmartAdapter Compose 是一个模块化的 Android Compose 异构列表库。它将运行时模型类型映射到对应的 `ComposeItemRenderer`，再把解析后的内容输出到 Compose 标准懒加载布局中；业务数据和页面状态仍由调用方持有。

> 项目状态：MVP。公开 API 已通过仓库内提交的二进制 API 快照进行约束，版本 `1.0.0` 已配置 Maven Central 发布能力。

## 核心能力

- 按精确类型匹配 Renderer，并支持父类型兜底
- 支持 `LazyColumn`、`LazyVerticalGrid` 和 `LazyVerticalStaggeredGrid`
- 独立管理 Header、Body、空内容和 Footer
- 支持稳定 Key、内容类型、吸顶项和网格 Span
- Item 事件携带展示位置、分区位置和原始数据位置
- 支持 Paging 3 列表与网格、占位项、吸顶项和加载状态
- 基于稳定 Key 的选择模式、全选和反选
- 支持 Item 展开、可展开树和树分组背景
- 支持列表与网格拖拽排序、滑动删除和常驻滑动菜单
- 基于稳定 Key 的入场动画、重播和阶梯延迟
- 按类型解析服务端动态模型
- 通过 KSP 注册 Renderer 和 Data Parser，并在应用层跨模块聚合

[能力矩阵](docs/capability-matrix.md)说明了 View 版 SmartAdapter 能力与 Compose 模块、Compose 原生 API 之间的对应关系。

## 文档与学习路径

- [完整中文使用教程](docs/usage-guide.md)：依赖接入、可直接运行的入门页面、各模块用法、状态生命周期和常见问题。
- [核心 API 与布局](docs/usage-guide.md#core)：Renderer、稳定 Key、事件位置、内容分区、网格与瀑布流。
- [可选模块教程](docs/usage-guide.md#extensions)：Paging、选择、展开、树、拖拽、滑动菜单、动画和数据解析。
- [多模块自动注册](docs/usage-guide.md#registration)：KSP 配置、生成代码 import 和重复注册排查。
- [示例对照与验收路径](docs/usage-guide.md#samples)：按场景定位 sample 源文件并验证边界行为。

首次接入建议先跑通教程的手动注册示例，再添加实际需要的可选模块。下文的 `UserCard`、`EmptyUsers`、`viewModel` 等是业务代码占位；完整入门示例包含所需模型、事件、UI 和 import。

## 模块说明

| 模块 | 职责 |
| --- | --- |
| `smartadapter-compose` | Renderer 注册表、内容分区、事件、列表、网格和扩展 SPI |
| `smartadapter-compose-paging` | Lazy 列表和网格的 Paging 3 集成 |
| `smartadapter-compose-selection` | 基于稳定 Key 的选择状态与 Item 扩展 |
| `smartadapter-compose-tree` | Item 展开、树扁平化和树分组背景 |
| `smartadapter-compose-interaction` | 拖拽排序、滑动删除和常驻滑动菜单 |
| `smartadapter-compose-animation` | 淡入、滑入和缩放入场动画 |
| `smartadapter-compose-data-parser` | 与 UI 无关的 `type + data` 数据解析 |
| `smartadapter-compose-ksp` | 生成 Renderer 和 Data Parser 注册器的 KSP 处理器 |
| `smartadapter-compose-gradle-plugin` | 在应用依赖范围内聚合各模块生成的注册器 |
| `sample` | 包含 20 个独立与组合场景的可运行示例 |
| `server-mock` | sample 通过 mockserver 2.0 使用的仅 Debug 本地响应 |

所有可选 UI 模块都依赖核心模块。页面只需引入实际使用的模块。

## 环境要求

- Android API 23 及以上
- JDK 17
- 构建本仓库需要 Android SDK 35
- Kotlin 2.2.10 和 Jetpack Compose（仓库使用 Compose BOM `2025.05.00`）

准确的工具与依赖版本见 [`gradle/libs.versions.toml`](gradle/libs.versions.toml)。

## 运行示例

使用 JDK 17 在 Android Studio 中打开仓库，或在仓库根目录构建 Debug APK：

```shell
./gradlew :sample:assembleDebug
```

APK 输出到 `sample/build/outputs/apk/debug/`。sample 使用本地工程依赖；网络示例不依赖外部服务，Debug 构建会从 `server-mock` 加载响应。

## 快速接入

版本 `1.0.0` 发布到 Maven Central 后，应用至少依赖核心制品，并按需添加可选制品：

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    // 可选：
    implementation("io.github.jiangjm424:smartadapter-compose-paging:1.0.0")
    implementation("io.github.jiangjm424:smartadapter-compose-selection:1.0.0")
}
```

### 1. 定义 Renderer

每种模型对应一个 Renderer。强烈建议提供稳定 Key；Paging 和交互能力强制要求稳定 Key。

```kotlin
data class User(val id: Long, val name: String)

class UserRenderer : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = item.id

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        UserCard(
            user = item,
            onClick = { scope.sendEvent(UserClicked(item.id)) },
        )
    }
}
```

### 2. 注册 Renderer

手动注册是最小接入方式：

```kotlin
val registry = smartComposeRegistry {
    register(UserRenderer())
}
```

若精确类型与已注册父类型均未匹配，普通列表、网格、瀑布流及 Paging 会使用 `0×0` 兜底内容，保留原始对象和位置。通过 Builder 接收缺失类型报告：

```kotlin
val registry = smartComposeRegistry {
    register(UserRenderer())
    onMissingDelegate { position, item ->
        android.util.Log.e("Cards", "未注册类型：${item.javaClass.name}，展示位置：$position，数据：$item")
    }
}
```

回调在兜底内容成功组合后的 `SideEffect` 中执行，`position` 包含 Header，`item` 是原始对象；重新组合可能重复报告，未组合的条目不会报告。直接调用 `resolve()` 只解析，不触发回调。未配置回调时，库输出包含类型、位置与已注册类型的错误日志。回调仅记录或上报，不要同步修改列表；回调自身的异常仍向外传播。

兜底项使用 `"@smartadapter/missing:$item:${position.index}"` 格式的 String Key，包含原始对象的 `toString()` 与含 Header 的展示位置，不代表稳定业务身份；业务 Key 应避开此前缀。兜底项不参与吸顶，也不经过 Item 扩展，避免动画、手势或装饰将其撑大。Paging 对未注册项使用同一规则，未加载的占位项继续使用 Paging Compose 默认 Key，已注册 Body Renderer 仍必须提供稳定业务 Key。`0×0` 指内容尺寸，网格槽位和布局的 `Arrangement` 间距仍可能保留；这不等于过滤原始列表。重复 Key、非法 Span 和 Parser 错误继续按原有规则处理。

如需跨模块自动注册，请应用 KSP 和仓库内的 Gradle 插件，并添加处理器：

```kotlin
plugins {
    alias(libs.plugins.ksp)
    id("io.github.jiangjm424.smartadapter.compose") version "1.0.0"
}

dependencies {
    ksp("io.github.jiangjm424:smartadapter-compose-ksp:1.0.0")
}
```

为 Renderer 添加注解，并加载应用级生成注册表：

```kotlin
@SmartComposeRenderer
class UserRenderer : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = item.id

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        UserCard(user = item)
    }
}

val registry = smartComposeRegistry {
    registerAllGeneratedComposeRenderers()
}
```

生成入口的 import 来自应用的 `android.namespace`，例如 `com.example.app.smartadapter.generated.registerAllGeneratedComposeRenderers`。每个声明注解的模块都需要 KSP 处理器配置，应用插件负责聚合依赖模块；完整配置见[多模块自动注册教程](docs/usage-guide.md#registration)。

被注解的 Renderer 必须是非私有具体类，具备可调用的无参构造函数，并且只声明一个具体的 `ComposeItemRenderer<T>` 模型类型。主构造函数或次构造函数无参数、或所有参数都有默认值时均可；添加注解却没有这种可调用构造函数会使构建失败。同一模型类型的重复注解声明会使构建失败，包括来自不同模块的声明。手动注册会覆盖同一模型类型已有的 Renderer；应用级覆盖应放在自动注册之后。覆盖时移除旧项并追加新项，因此也会改变父类型兜底匹配的顺序。

### 3. 渲染不可变内容

```kotlin
LazyColumn {
    smartItems(
        content = SmartListContent(
            headers = headers,
            items = users,
            footers = footers,
        ),
        registry = registry,
        emptyContent = { EmptyUsers() },
        onEvent = viewModel::onItemEvent,
    )
}
```

`LazyVerticalGrid` 和 `LazyVerticalStaggeredGrid` 也提供相同的 `smartItems` API；瀑布流还需要传入 `laneCount`。

SmartAdapter Compose 不持有列表数据，也不提供 Adapter 风格的增删改方法。请在页面或 ViewModel 中替换不可变数据快照，由 Compose 重新组合布局。

## 核心行为与约束

- Renderer 查找会先匹配运行时精确类型，再选择第一个可赋值的已注册父类型，因此使用父类型兜底时注册顺序有意义。
- 所有非空 Key 在 Header、Body 和 Footer 之间必须全局唯一；Android 上还应使用可保存到 `Bundle` 的 Key 类型。
- 列表、网格和瀑布流中的无 Key 条目及空内容使用 Compose 内置位置 Key。需要在插入、删除和排序后保持条目状态时，请提供稳定业务 Key。
- `span()` 可以返回自定义网格跨度；在瀑布流中只能是单列或整行。
- 列表和普通网格支持吸顶项，瀑布流会明确拒绝吸顶项。
- `SmartComposeEvent` 包含事件值、源 Item、展示下标、所属分区、分区内下标，以及适用时的 Body 数据下标。
- 空内容和 Paging 占位项由页面负责，不会经过 Item 扩展；未注册类型的零尺寸兜底内容也跳过扩展。

## Paging

引入 `smartadapter-compose-paging`，导入 `jm.droid.lib.smartadapter.compose.paging.smartItems`，并使用 Paging Compose 标准 API 收集 `PagingData`。Paging 重载接收 `LazyPagingItems<T>`：

```kotlin
val pagingItems = users.collectAsLazyPagingItems()

when (pagingItems.loadState.refresh) {
    is LoadState.Loading -> LoadingPage()
    is LoadState.Error -> ErrorPage(onRetry = pagingItems::retry)
    is LoadState.NotLoading -> LazyColumn {
        smartItems(
            pagingItems = pagingItems,
            registry = registry,
            headers = headers,
            footers = footers,
            emptyContent = { EmptyUsers() },
            placeholderContent = { UserPlaceholder() },
            onEvent = viewModel::onItemEvent,
        )
    }
}
```

Paging Body 使用的每个 Renderer 都必须返回非空且全局唯一的 Key；Header 和 Footer 的非空 Key 也不能与其重复。启用占位项时，`placeholderContent` 的尺寸应尽量接近真实 Item，保证 Paging 正确判断加载和滚动。加载与错误 UI 仍由页面通过 `LazyPagingItems.loadState` 管理。上例适合首次加载；刷新且已有数据时，建议保留列表，在独立区域显示加载或失败提示，见[完整 Paging 教程](docs/usage-guide.md#paging)。

## 选择模式

引入 `smartadapter-compose-selection`。Controller 读取调用方当前的 Body 快照，只持有选择状态：

```kotlin
// users 为 Composable 参数时，确保长期持有的 Controller 读取最新快照。
val currentUsers = rememberUpdatedState(users)
val selection = remember {
    SmartSelectionController(
        itemsProvider = { currentUsers.value },
        keyProvider = { (it as User).id },
        selectable = { it is User },
    )
}

LazyColumn {
    smartItems(
        content = content,
        registry = registry,
        extension = selection,
    )
}
```

Renderer 在 `Content` 中通过 `scope.selectionState` 读取状态，并在需要时调用 `toggle()`。Header 和 Footer 不参与选择。`keyProvider` 应与 Renderer 的 `key()` 一致。`selectAll()` 与 `invertSelection()` 针对 `itemsProvider` 的当前快照执行。结合 Paging 时，应传入当前已加载快照，不要让 Controller 充当数据源。Controller 不自动保存到进程重建后的状态，详见[状态与选择教程](docs/usage-guide.md#selection)。

## 树与展开

引入 `smartadapter-compose-tree`，提交不可变节点并渲染其可观察的扁平化快照：

```kotlin
val tree = remember { SmartTreeController() }
LaunchedEffect(roots) {
    tree.submit(
        roots = roots,
        initialExpandedKeys = setOf("settings"),
    )
}

LazyColumn {
    smartItems(
        content = SmartListContent(items = tree.visibleItems),
        registry = registry,
        extension = tree,
    )
}
```

Renderer 通过 `scope.treeState` 获取节点深度、分组位置、展开状态和 `toggle()`。Key 必须在整棵树中唯一。若只需展开 Item 内部内容、不需要扁平化子节点，可使用相同外部状态模式的 `SmartExpansionController`。

分组树可在 `LazyColumn` 上应用 `Modifier.smartTreeGroupBackground`，为每个可见根分组绘制统一背景和边框。Renderer 行背景应保持透明，并复用与 Renderer 相同的 Item-Key 映射，以安全忽略 Header 和 Footer。

多个扩展从左到右组合。例如 `selection then tree` 会让 selection 成为外层包装，同时两个 Controller 仍保持独立。

## 拖拽、滑动与操作菜单

引入 `smartadapter-compose-interaction`。交互状态绑定到懒加载布局，回调负责更新调用方持有的数据：

```kotlin
val interaction = rememberSmartListInteractionState(
    listState = listState,
    mutationHandler = object : SmartItemMutationHandler {
        override fun move(request: SmartMoveRequest): Boolean = viewModel.move(request)

        override fun remove(request: SmartRemoveRequest): Boolean = viewModel.remove(request)
    },
)

LazyColumn(state = listState) {
    smartItems(
        content = content,
        registry = registry,
        extension = interaction,
    )
}
```

可交互的 Body Item 必须提供非空稳定 Key。长按开始拖拽；Renderer 也可以通过 `Modifier.smartDragHandle(scope.interactionState)` 暴露立即拖拽区域。只有滑动超过阈值且 mutation handler 返回 `true` 时才会完成删除。Header、Footer、空内容和 Paging 占位项不参与交互。`LazyVerticalGrid` 请使用 `rememberSmartGridInteractionState`。

常驻操作菜单使用 `rememberSmartSwipeMenuState`，并通过 `SmartSwipeMenu` 包裹行内容。状态最多保留一个打开的稳定 Key。`FixedMenu` 会让菜单固定在移动内容背后，`SlidingMenu` 则固定内容并让菜单以浮层方式随手势移动。

## Item 入场动画

引入 `smartadapter-compose-animation`。稳定 Key 默认只播放一次，调用 `replay()` 后可重新播放：

```kotlin
val animationState = rememberSmartItemAnimationState()
val animation = rememberSmartItemAnimationExtension(
    state = animationState,
    animation = SmartItemAnimation.ScaleIn,
)

LazyColumn {
    smartItems(content, registry, extension = animation)
}
```

默认参数与示例一致：单个 Item 350 ms、展示下标之间间隔 35 ms、最大阶梯位置为 10。延迟按 `scope.position.index` 计算，包含 Header，并非按当前视口中的相对位置计算。

只想让后续插入的条目播放入场动画时，用初始内容的 Key 预先填充状态；`registry.keyOf(item)` 返回已注册 Renderer 分配的 Key：

```kotlin
val animationState = rememberSmartItemAnimationState()
remember(animationState) { animationState.markAnimated(items.mapNotNull(registry::keyOf)) }
```

入场动画不会移动或淡出已有条目。插入、删除和重排的位移动画通过 `smartItems` 的 `itemModifier` 传入；它在 lazy item scope 内执行，并包裹每个条目，包括吸顶项和空内容：

```kotlin
LazyColumn {
    smartItems(
        content,
        registry,
        extension = animation,
        itemModifier = { Modifier.animateItem(fadeInSpec = null) },
    )
}
```

## 服务端动态模型

首次接入请按[Parser 接入步骤](docs/usage-guide.md#data-parser)操作：依赖配置、注解与生成入口 import、完整解析页面、手动注册替代方式和失败验证均在同一节。功能分布在多个模块时，继续看[Parser 多模块接入](docs/usage-guide.md#data-parser-multi-module)，按模块配置并在应用统一加载。

当响应包含类型标识和无类型 Payload 时，引入 `smartadapter-compose-data-parser`：

```kotlin
@SmartComposeParser(TYPE_USER)
object UserDataParser : SmartComposeDataParser<User> {
    override fun parse(data: Any): User = parseUser(data)
}

@SmartComposeParser(TYPE_BANNER)
object BannerDataParser : SmartComposeDataParser<Banner> {
    override fun parse(data: Any): Banner = parseBanner(data)
}

val parserRegistry = smartComposeDataParserRegistry {
    registerAllGeneratedComposeDataParsers()
}

val models = parserRegistry.parse(payloads)
```

Parser 自动注册复用 Renderer 相同的 KSP 和 Gradle 插件配置。每个模块会生成 Parser 注册器与元数据，应用级插件负责跨依赖聚合；同一模块或不同模块声明重复 type 时构建会失败。被注解的 Parser 必须是非私有具体类或对象，普通类还需具备可调用的无参构造函数。

需要运行时依赖的 Parser 可以继续在 DSL 中调用 `register(type, parser)` 手动注册，并与生成注册共同使用。

解析结果是普通 UI 模型，继续交给核心 Registry 渲染。未知类型和解析失败会抛出 `SmartComposeDataParseException`，其中包含类型和 Payload 下标，页面可以据此选择重试、降级或错误 UI。

## 示例目录

sample 对齐 View 版 SmartAdapter 示例，共有三组 20 个页面：

- **Standard Adapter：** 核心路由、数据变更、内容分区、吸顶、页面状态、交互、树、选择、布局装饰、动画、滑动菜单和服务端模板。
- **Paging Adapter：** 单类型 Paging、混合分区与加载状态，以及 Paging 组合交互。
- **Combined examples：** 服务端驱动首页、吸顶网格商品列表和可展开评论树。

打开 **Paging Adapter > Multi-style, sections & load states**，可以查看网络数据驱动的 Paging、首次追加故意失败以及 Retry 行为。Debug Retrofit 请求由 mockserver 2.0 直接解析，不需要自定义请求头或手写 OkHttp Interceptor。

## 验证

在仓库根目录运行格式、二进制 API、文档和 Debug 构建检查。`server-mock` 只是 Debug 测试数据模块，不属于需要维护 API 快照的发布模块，因此排除其未配置的 API 检查：

```shell
./gradlew assembleDebug spotlessCheck apiCheck :dokkaGenerate -x :server-mock:apiCheck
```

如果已评审的公开 API 变更是预期行为，请重新生成并检查提交到仓库的 API 快照：

```shell
./gradlew apiDump -x :server-mock:apiDump
```

## 发布

不启用签名，将全部库制品和 Gradle 插件发布到 Maven Local：

```shell
./publish_local.sh
```

配置 Maven Central 凭据和签名后，从干净工作区发布两个构建：

```shell
./publish_remote.sh
```

根构建发布 8 个版本为 `1.0.0` 的库模块。插件构建将实现 JAR 直接发布到 `io.github.jiangjm424.smartadapter.compose:io.github.jiangjm424.smartadapter.compose.gradle.plugin:1.0.0`，版本由[插件配置](smartadapter-compose-gradle-plugin/gradle.properties)单独指定。`sample` 与 `server-mock` 不参与发布。

## 项目结构

```text
SmartAdapterCompose/
├── smartadapter-compose/                 # 核心 API 与懒加载布局渲染
├── smartadapter-compose-animation/       # 入场动画扩展
├── smartadapter-compose-data-parser/     # 服务端 Payload 解析注册表
├── smartadapter-compose-interaction/     # 拖拽、滑动与菜单
├── smartadapter-compose-ksp/             # Renderer 与 Data Parser 符号处理器
├── smartadapter-compose-paging/          # Paging Compose 集成
├── smartadapter-compose-selection/       # 选择状态 Controller
├── smartadapter-compose-tree/            # 展开与树 Controller
├── smartadapter-compose-gradle-plugin/   # 跨模块注册器聚合
├── sample/                               # 示例应用
├── server-mock/                          # Debug Mock 响应
└── docs/                                # 使用教程与能力矩阵
```
