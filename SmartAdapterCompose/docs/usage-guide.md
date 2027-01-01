# SmartAdapter Compose 使用教程

[返回中文首页](../README_CN.md) · [English overview](../README.md) · [能力矩阵](capability-matrix.md)

本教程以当前仓库的公开 API 和 sample 为准，适合已经可以运行 Android Compose 页面的工程。先完成手动注册的入门页面，再按需增加模块；自动注册不是使用核心库的前提。

## 阅读顺序

1. [依赖与完整入门页面](#quickstart)
2. [Renderer、数据更新、事件和布局](#core)
3. [Paging 与可选扩展](#extensions)
4. [KSP 与多模块自动注册](#registration)
5. [常见问题](#troubleshooting)
6. [sample 对照与验证](#samples)

只接入服务端 `type + data` 解析时，可直接看 [Parser 接入步骤](#data-parser)：配置依赖 → 声明 Parser → 加载自动注册表 → 解析并展示。功能拆在多个模块时，继续看 [Parser 多模块接入](#data-parser-multi-module)。

<a id="quickstart"></a>

## 1. 依赖与完整入门页面

### 1.1 选择依赖

最小接入只需要 `smartadapter-compose`。以下制品的 group 均为 `io.github.jiangjm424`，仓库配置版本为 `1.0.0`：

| 需要的功能 | 额外制品 | 页面入口 |
| --- | --- | --- |
| 列表、网格、瀑布流、分区、事件 | 无 | `smartItems` |
| Paging 3 | `smartadapter-compose-paging` | `smartItems(pagingItems = ...)` |
| 选择模式 | `smartadapter-compose-selection` | `SmartSelectionController` |
| Item 内展开、树、树分组背景 | `smartadapter-compose-tree` | `SmartExpansionController` / `SmartTreeController` |
| 拖拽、滑动删除、滑动菜单 | `smartadapter-compose-interaction` | interaction state / `SmartSwipeMenu` |
| 入场动画 | `smartadapter-compose-animation` | animation extension |
| 服务端 `type + data` 解析 | `smartadapter-compose-data-parser` | parser registry |
| 注解生成注册器 | `smartadapter-compose-ksp`（`ksp` 依赖） | 配合 Gradle 插件，见第 4 节 |

在 `settings.gradle.kts` 中配置依赖仓库：

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

在已启用 Compose 的 Android 模块中添加：

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    // 本教程的页面使用 Material 3；使用自己的 UI 组件时可省略这一项。
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.compose.material3:material3")
}
```

这些坐标来自仓库发布配置，不代表已经核实 Maven Central 上架状态。若远程制品尚不可用，可直接运行仓库内使用 `project(...)` 依赖的 sample，或在仓库根目录执行 `./publish_local.sh`，再为消费工程的依赖仓库添加 `mavenLocal()`。使用本地 Gradle 插件时，`pluginManagement.repositories` 也要添加 `mavenLocal()`，见第 4 节。

仓库构建基线为 JDK 17、Android minSdk 23、compileSdk 35、targetSdk 35、Kotlin 2.2.10；AGP、Compose 和 KSP 的精确版本见 [版本目录](../gradle/libs.versions.toml)。这不是对所有其他版本组合的兼容性承诺。

### 1.2 完整入门页面

下面的 Kotlin 文件包含所有 import、模型、Renderer、事件和页面。放入应用源码目录，在已有 Activity 的 `setContent` 中调用 `MaterialTheme { UsersScreen() }` 即可。字符串仅供教程演示，接入业务时使用应用的多语言资源。

```kotlin
package example.smartadapter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.ComposeItemRenderer
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartListContent
import jm.droid.lib.smartadapter.compose.smartComposeRegistry
import jm.droid.lib.smartadapter.compose.smartItems

data class User(val id: Long, val name: String)
data class SectionTitle(val id: String, val title: String)
data class UserClicked(val id: Long)

class UserRenderer : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = "user:${item.id}"

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        Text(
            text = item.name,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { scope.sendEvent(UserClicked(item.id)) }
                .padding(16.dp),
        )
    }
}

class SectionTitleRenderer : ComposeItemRenderer<SectionTitle>() {
    override fun key(item: SectionTitle): Any = "section:${item.id}"
    override fun span(item: SectionTitle, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: SectionTitle, scope: SmartComposeItemScope) {
        Text(item.title, modifier = Modifier.fillMaxWidth().padding(16.dp))
    }
}

@Composable
fun UsersScreen() {
    var users by remember {
        mutableStateOf(listOf(User(1L, "Ada"), User(2L, "Lin")))
    }
    var lastEvent by remember { mutableStateOf("点击任意用户") }
    val registry = remember {
        smartComposeRegistry {
            register(UserRenderer())
            register(SectionTitleRenderer())
        }
    }
    Column {
        Row {
            TextButton(onClick = {
                users = users.map { it.copy(name = "${it.name}!") }
            }) { Text("更新名称") }
            TextButton(onClick = { users = emptyList() }) { Text("清空") }
        }
        Text(lastEvent, modifier = Modifier.padding(16.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            smartItems(
                content = SmartListContent(
                    headers = listOf(SectionTitle("users-header", "用户列表")),
                    items = users,
                    footers = listOf(SectionTitle("users-footer", "列表结束")),
                ),
                registry = registry,
                emptyContent = { Text("暂无用户", modifier = Modifier.padding(16.dp)) },
                onEvent = { event ->
                    val clicked = event.value as? UserClicked
                    if (clicked != null) {
                        lastEvent = "用户 ${clicked.id}，Body 下标 ${event.position.dataIndex}"
                    }
                },
            )
        }
    }
}
```

点击用户可收到事件；更新名称时 Key 保持不变；清空后仍显示 Header、空内容和 Footer。先验证这三条路径，再添加下一节的功能。

后续 Kotlin 示例复用此处的 `User`、`UserRenderer`、`SectionTitle` 和 `SectionTitleRenderer`。除单独列出的模块 import 外，还需要用到相应的标准 Compose import；Gradle 配置块和明确标注的局部片段需放入对应上下文。

<a id="core"></a>

## 2. 核心 API、数据流和布局

### 2.1 Renderer 与注册规则

数据流为：调用方数据快照 → `SmartListContent` → Registry 按运行时类型选择 Renderer → 懒加载布局 → `Content`。点击等事件反向传回调用方，库不修改模型或持有业务列表。

| Renderer 方法 | 默认值 | 使用规则 |
| --- | --- | --- |
| `key(item)` | `null` | 身份标识，应随内容更新和排序保持稳定 |
| `contentType(item)` | `item.javaClass` | 表示可复用的 UI 结构，不要返回每项唯一的 ID |
| `isSticky(item)` | `false` | 列表和普通网格可吸顶，瀑布流不支持 |
| `span(item, maxLineSpan)` | `1` | 网格范围为 `1..maxLineSpan`，整行返回 `maxLineSpan` |
| `Content(item, scope)` | 无，必须实现 | 渲染 UI、读取扩展状态、发送事件 |

Registry 优先匹配精确运行时类型，再使用**注册顺序中的第一个**可赋值父类型；不会自动寻找最接近的父类。同一模型类型后注册的 Renderer 会覆盖前注册的 Renderer，覆盖时移除旧项并追加新项，因此也会改变父类型兜底匹配的顺序。需要构造参数、依赖注入的 Renderer 可以手动注册；覆盖自动注册的默认实现时，把手动注册放在自动注册之后。注册表通常在页面中用 `remember` 创建。

都未匹配时，`resolve()` 保留原始对象与 `SmartItemPosition`，返回零尺寸兜底的解析结果；不吸顶、默认 Span 为 1，Key 为 `"@smartadapter/missing:$item:${position.index}"`，包含对象 `toString()` 和含 Header 的展示位置。它仅用于隐藏条目的身份，不提供跨插入、删除和排序的稳定业务身份，业务 Key 应避开此前缀。调用该结果的 `Content()` 时使用 `requiredSize(0.dp)` 的兜底内容，并跳过所有 Item 扩展。Builder 支持：

```kotlin
val registry = remember {
    smartComposeRegistry {
        register(UserRenderer())
        onMissingDelegate { position, item ->
            android.util.Log.e("Cards", "未注册类型：${item.javaClass.name}，展示位置：$position，数据：$item")
        }
    }
}
```

诊断通过成功组合后的 `SideEffect` 上报，位置包含 Header，item 为原始对象，重新组合可能重复报告；尚未组合的条目和仅调用 `resolve()` 不报告。未设置回调时记录缺失类型、展示位置与已注册类型。业务回调仅用于记录或上报，不要同步修改列表；回调自身异常仍向外传播。零尺寸不移除原始数据，也不保证消除网格槽位或 `Arrangement` 间距；与空内容和 Paging 占位项独立。

模型和 Renderer 不需要实现特定基类以外的 Adapter 接口。此处普通 `data class` 是内存 UI 模型；若应用将其写入 JSON 缓存，应另外设计稳定字段名、混淆保护和升级兼容策略，库不提供 JSON 持久化保护。

### 2.2 稳定 Key 与不可变数据

建议使用带模型前缀的业务 ID，例如 `"user:42"`、`"section:42"`。同一懒加载容器内，Header、Body、Footer 和自行添加的原生 `item` 不能重复 Key。库只检查当前一次 `smartItems` 调用中的已知非空 Key，不会检查其他原生条目或另一段调用。

普通列表、网格和瀑布流允许 `key()` 返回 `null`，无 Key 的条目和空内容使用 Compose 内置的位置 Key；这意味着依赖位置身份，不适合需要跨插入、删除和排序保留状态的列表。Paging 已注册 Body Renderer 和挂载 interaction extension 的所有已渲染 Body Item 必须有非空 Key，即使某个 Item 的手势被 policy 禁用。未注册类型跳过扩展，Paging 为其使用 Registry 生成的对象 `toString()` 与展示位置 String Key，不因无法提供业务 Key 再次失败；未加载占位项仍使用 Paging 默认 Key。Android 业务 Key 应使用可保存进 `Bundle` 的类型，例如 `String`、`Long`；避免随机数、展示下标或每次新建的对象。

业务变更必须产生 Compose 可观察的状态更新，例如入门页的 `users = users.map { ... }`。直接修改普通 `MutableList` 或模型内部的普通字段，不保证触发重组。库没有 `notifyItemChanged`、DiffUtil 或增删改 Adapter API；ViewModel 可通过 StateFlow 输出新快照。

### 2.3 分区、空内容与页面状态

顺序固定为 **Header → Body（或一个空内容项）→ Footer**。是否显示空内容只取决于 Body 是否为空、是否提供 `emptyContent`；Header 和 Footer 不会因此消失。普通网格和瀑布流中的空内容占满一行。

`emptyContent` 不是全屏加载/错误状态，也不会收到扩展包装。页面应自己决定首次加载、失败重试、刷新已有数据等 UI；需要行级状态卡片时，可定义模型并注册 Renderer。

### 2.4 事件中的位置

`scope.sendEvent(value)` 产生 `SmartComposeEvent(value, item, position)`。事件值是 `Any`，业务可用 `data class` 或密封类型组织事件，并在页面集中处理。

| `SmartItemPosition` 字段 | 含义 |
| --- | --- |
| `index` | 当前 `smartItems` 内容内的展示下标，含 Header |
| `section` | `HEADER`、`BODY`、`FOOTER` |
| `sectionIndex` | 分区内下标，从 0 开始 |
| `dataIndex` | Body 数据下标；Header、Footer 为 `null` |

一个 Header 加两个 User 时，第二个 User 的 `index = 2`、`sectionIndex = 1`、`dataIndex = 1`。如果在 `smartItems` 之前插入原生 `item { ... }`，这里的 `index` 不会自动加一。树的 `dataIndex` 指扁平化的可见列表位置；Paging 中包含未加载占位位置，不等于 `itemSnapshotList.items` 的紧凑下标。

下标会随数据更新变化，异步请求、导航或删除应优先携带业务 ID，不能把事件发生时的下标长期当作身份。

### 2.5 网格、吸顶与瀑布流

添加标准 import：`androidx.compose.foundation.lazy.grid.GridCells`、`LazyVerticalGrid`，以及 `androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells`、`LazyVerticalStaggeredGrid`；核心 API 来自 `jm.droid.lib.smartadapter.compose`。

```kotlin
@Composable
fun UsersGrid(content: SmartListContent, registry: SmartComposeRegistry) {
    LazyVerticalGrid(columns = GridCells.Fixed(2)) {
        smartItems(content = content, registry = registry)
    }
}

@Composable
fun UsersStaggeredGrid(content: SmartListContent, registry: SmartComposeRegistry) {
    val lanes = 2
    LazyVerticalStaggeredGrid(columns = StaggeredGridCells.Fixed(lanes)) {
        smartItems(content = content, registry = registry, laneCount = lanes)
    }
}
```

入门页的 `SectionTitleRenderer.span()` 返回 `maxLineSpan`，因此标题会占满一行。需要吸顶时，在对应 Renderer 中覆盖 `isSticky(item) = true`，并为吸顶项提供不透明背景。普通网格的吸顶项由原生 `stickyHeader` 占满一行。

瀑布流的 `laneCount` 必须大于 0，并与布局实际列数一致；当前只能返回跨度 `1` 或 `laneCount`，任何吸顶项都会被拒绝。入门阶段建议用固定列数；自适应列数需要调用方先计算实际 lane 数再传入。

间距、分割线、外边距使用 Compose 自身的 `contentPadding`、`verticalArrangement`、`horizontalArrangement` 和 Modifier，参见 sample 的 `DecorationDemo`。

<a id="extensions"></a>

## 3. Paging 与可选扩展

`extension` 只接收已注册的模型项。Header、Footer 会经过扩展，但 selection、expansion、tree 和 interaction 各自限制为 Body；animation 可以处理所有模型分区。空内容和 Paging 占位项不经过扩展。

状态属性如 `scope.selectionState`、`scope.treeState` 是 Composable getter，应在 `Content` 中读取，再把读取结果捕获进点击回调。没有挂载对应扩展时返回 `null`。以下控制器用 `remember` 保留当前组合期间的状态，不自动持久化或在进程重建后恢复；如业务需要恢复，由页面保存并重建业务状态。

<a id="paging"></a>

### 3.1 Paging：区分首次加载、刷新与追加

添加 `smartadapter-compose-paging`。使用 `androidx.paging.compose.collectAsLazyPagingItems` 收集调用方的 `Flow<PagingData<User>>`，使用 `androidx.paging.LoadState` 读取加载状态；Paging 入口为 `jm.droid.lib.smartadapter.compose.paging.smartItems`，接收 `LazyPagingItems<T>`，普通数据入口接收 `SmartListContent`。

同一个页面可以同时使用普通数据和 Paging 入口。两个 import 可以共存，无需别名；Kotlin 按参数类型选择重载，调用时分别使用 `content = ...` 和 `pagingItems = ...`：

```kotlin
import jm.droid.lib.smartadapter.compose.smartItems
import jm.droid.lib.smartadapter.compose.paging.smartItems
```

下面是完整页面函数。`users` 应由 ViewModel 的 Pager 提供，通常在 ViewModel 中用 `cachedIn(viewModelScope)` 保持流的生命周期，避免在每次重组时新建 Pager。

```kotlin
@Composable
fun PagedUsers(users: Flow<PagingData<User>>, registry: SmartComposeRegistry) {
    val pagingItems = users.collectAsLazyPagingItems()
    val refresh = pagingItems.loadState.refresh
    val hasLoadedItems = pagingItems.itemSnapshotList.items.isNotEmpty()

    Column {
        if (refresh is LoadState.Loading) {
            Text(if (hasLoadedItems) "正在刷新…" else "正在加载…")
        }
        if (refresh is LoadState.Error) {
            Text("加载失败：${refresh.error.message}")
            TextButton(onClick = pagingItems::retry) { Text("重试") }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            smartItems(
                pagingItems = pagingItems,
                registry = registry,
                emptyContent = if (refresh is LoadState.NotLoading) {
                    { Text("暂无用户") }
                } else {
                    null
                },
                placeholderContent = {
                    Text("占位", modifier = Modifier.fillMaxWidth().padding(16.dp))
                },
            )
            item(key = "paging:append") {
                when (pagingItems.loadState.append) {
                    is LoadState.Loading -> Text("加载更多…")
                    is LoadState.Error -> TextButton(onClick = pagingItems::retry) {
                        Text("加载更多失败，重试")
                    }
                    is LoadState.NotLoading -> Unit
                }
            }
        }
    }
}
```

已有内容在 refresh 时继续显示。双向分页同样需要处理 `loadState.prepend`；`retry()` 重试失败加载，`refresh()` 发起刷新。库没有自动插入加载状态行。

注意：

- `smartItems` 的 Paging 重载只支持列表与普通网格，没有瀑布流重载。
- 已注册 Body Renderer 的 Key 必须非空；跨页也应保持唯一。未注册项使用对象 `toString()` 与展示位置构成的兜底 Key。当前校验只能覆盖已加载数据及 Header、Footer，不能提前发现未来页中的重复 ID。
- `emptyContent` 的内部条件只有 `itemCount == 0`，没有加载状态判断；因此示例在 refresh 完成前不传空 UI。
- 占位项数量由 PagingConfig 和 PagingSource 提供。尺寸应接近真实行；不传 `placeholderContent` 时，未加载项不会绘制业务 UI，也不会经过 Renderer。
- 对已加载快照执行全选只会选中已加载数据，不代表服务端全量数据。
- 带占位符时，`dataIndex = placeholdersBefore + 已加载列表内下标`。交互修改应按业务 ID 更新仓库或数据源，随后 invalidate 并输出新快照；不能直接修改 `LazyPagingItems`，也不能用该下标访问 `itemSnapshotList.items`。

sample 的 `PagingDemo` 展示网络 Paging、占位、首次追加故意失败和重试；`BatchManagementDemo` 展示修改数据源后使 PagingSource 失效的完整流程。

<a id="selection"></a>

### 3.2 选择模式：保持最新快照

添加 `smartadapter-compose-selection`，import `SmartSelectionController` 和 `selectionState`（包 `jm.droid.lib.smartadapter.compose.selection`），以及 `androidx.compose.runtime.rememberUpdatedState`。

```kotlin
class SelectableUserRenderer : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = "user:${item.id}"

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        val selection = scope.selectionState
        Text(
            text = "${if (selection?.selected == true) "✓ " else ""}${item.name}",
            modifier = Modifier.fillMaxWidth()
                .clickable(enabled = selection?.selectable == true) { selection?.toggle() }
                .padding(16.dp),
        )
    }
}

@Composable
fun SelectableUsers(users: List<User>) {
    val currentUsers = rememberUpdatedState(users)
    val selection = remember {
        SmartSelectionController(
            itemsProvider = { currentUsers.value },
            keyProvider = { "user:${(it as User).id}" },
            selectable = { it is User },
        )
    }
    val registry = remember { smartComposeRegistry { register(SelectableUserRenderer()) } }
    Column {
        Text("已选 ${selection.selectedCount} / ${selection.selectableCount}")
        Row {
            TextButton(onClick = { selection.selectAll() }) { Text("全选") }
            TextButton(onClick = { selection.invertSelection() }) { Text("反选") }
            TextButton(onClick = { selection.exitSelectionMode() }) { Text("退出") }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            smartItems(SmartListContent(items = users), registry, extension = selection)
        }
    }
}
```

若 `users` 是 Composable 参数，`remember { itemsProvider = { users } }` 会捕获创建时的参数；`rememberUpdatedState` 让 Controller 保持实例，同时读取最新快照。若数据本身是 `var items by remember { mutableStateOf(...) }`，provider 也可以直接读取该状态。

`toggleSelection()` 会进入选择模式；`enterSelectionMode()` 仅进入模式；`clearSelection()` 清除选择但不退出模式；`exitSelectionMode()` 默认退出并清空，传 `false` 可保留选择。`selectedItems` 和计数只反映当前快照中的可选项。

删除某项后，其 Key 不会自动从内部选择集合移除；同一 ID 再出现仍可能选中。若需要彻底删除选择，可先 `setSelected(item, false)` 再修改数据；切换账号或数据集时可 `exitSelectionMode()` 或重建 Controller。Paging 的 provider 使用 `{ pagingItems.itemSnapshotList.items }`，并在必要时用 `remember(pagingItems)` 绑定实例。

### 3.3 Item 内展开

仅展开一行的详情时，使用 `SmartExpansionController`；它不添加子节点、不改变 Body 数据顺序。包为 `jm.droid.lib.smartadapter.compose.tree`，Renderer 用 `scope.expansionState` 读取 `expanded`、`expandable`，用 `toggle()` 切换。

下面是放在 Composable 页面中的局部片段；把 `expansion` 传给 `smartItems(..., extension = expansion)`：

```kotlin
val currentUsers = rememberUpdatedState(users)
val expansion = remember {
    SmartExpansionController(
        itemsProvider = { currentUsers.value },
        keyProvider = { "user:${(it as User).id}" },
        expandable = { it is User },
    )
}
```

在 Renderer 的 `Content` 中读取 `val expansion = scope.expansionState`，根据 `expansion?.expanded == true` 显示详情；可使用 Compose `AnimatedVisibility`。`expandAll()` 针对当前快照，`collapseAll()` 清除全部展开 Key。它与 selection 一样不会自动裁剪离开快照的 Key，切换数据集时按业务需要收起或重建。

### 3.4 树与分组背景

添加 `smartadapter-compose-tree`，import `TreeNode`、`SmartTreeController`、`treeState`。树由节点 Key、业务 Item 和 children 构成，Renderer 仍按 `TreeNode.item` 的类型注册，不能把 `TreeNode` 本身当作待渲染模型。

```kotlin
class TreeUserRenderer : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = "user:${item.id}"

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        val tree = scope.treeState
        Text(
            text = "${if (tree?.expanded == true) "− " else "+ "}${item.name}",
            modifier = Modifier.fillMaxWidth()
                .clickable(enabled = tree?.expandable == true) { tree?.toggle() }
                .padding(start = (16 + 16 * (tree?.info?.depth ?: 0)).dp, top = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
fun UserTree(roots: List<TreeNode>) {
    val tree = remember { SmartTreeController() }
    LaunchedEffect(roots) {
        tree.submit(roots = roots, initialExpandedKeys = setOf("team"))
    }
    val registry = remember { smartComposeRegistry { register(TreeUserRenderer()) } }
    LazyColumn {
        smartItems(SmartListContent(items = tree.visibleItems), registry, extension = tree)
    }
}
```

本例可传入 `listOf(TreeNode("team", User(1L, "团队"), listOf(TreeNode("member", User(2L, "成员")))))`。节点 Key 必须在整棵树中唯一，包含折叠后不可见的节点；Renderer Key 也必须唯一。两者可以采用不同映射：节点 Key 用于展开和分组，Renderer Key 用于布局身份。

`submit()` 默认 `preserveExpansion = true`：保留仍存在的展开 Key，并只对新出现的节点应用 `initialExpandedKeys`，不会在每次刷新时重新展开已经手动折叠的旧节点。传 `preserveExpansion = false` 时，仅根据本次 `initialExpandedKeys` 初始化。`expandAll()` / `collapseAll()` 操作整棵树。

必须直接渲染 `tree.visibleItems`，不要再次过滤、重排或复制其中的模型后仍挂载 `tree` 扩展；控制器依赖 Body 下标与原始 Item 引用匹配。树结构更新提交新快照，并在 `LaunchedEffect(roots)`、事件或数据加载回调中调用 `submit()`，避免每次重组直接写状态。

需要根节点与可见后代共享背景时，在同一 `LazyColumn` 使用的 `listState` 上挂载以下 Modifier 局部片段（需 import `smartTreeGroupBackground`）：

```kotlin
Modifier.smartTreeGroupBackground(
    state = listState,
    controller = tree,
    itemKey = { "user:${(it as User).id}" },
    backgroundColor = MaterialTheme.colorScheme.surface,
    borderColor = MaterialTheme.colorScheme.outlineVariant,
    borderWidth = 1.dp,
)
```

`itemKey` 必须与 Renderer Key 的映射一致；背景只用于列表。行背景保持透明。根分组边界来自 `treeState.info.groupPosition`，深度来自 `info.depth`。完整页面见 `TreeDemo(grouped = true)`。

### 3.5 拖拽与滑动删除

添加 `smartadapter-compose-interaction`。相关类型都在 `jm.droid.lib.smartadapter.compose.interaction`，列表状态使用 `androidx.compose.foundation.lazy.rememberLazyListState`。

下面页面在内存中演示排序和删除。`initialUsers` 只作为首次初始化数据；业务页面通常应把回调接到 ViewModel，由它输出权威数据快照。

```kotlin
@Composable
fun InteractiveUsers(initialUsers: List<User>, registry: SmartComposeRegistry) {
    var users by remember { mutableStateOf(initialUsers) }
    val listState = rememberLazyListState()
    val interaction = rememberSmartListInteractionState(
        listState = listState,
        mutationHandler = object : SmartItemMutationHandler {
            override fun move(request: SmartMoveRequest): Boolean {
                val fromId = (request.item as? User)?.id ?: return false
                val toId = (request.target as? User)?.id ?: return false
                val from = users.indexOfFirst { it.id == fromId }
                val to = users.indexOfFirst { it.id == toId }
                if (from < 0 || to < 0 || from == to) return false
                users = users.toMutableList().apply { add(to, removeAt(from)) }
                return true
            }

            override fun remove(request: SmartRemoveRequest): Boolean {
                val id = (request.item as? User)?.id ?: return false
                val next = users.filterNot { it.id == id }
                if (next.size == users.size) return false
                users = next
                return true
            }
        },
    )
    LazyColumn(state = listState) {
        smartItems(SmartListContent(items = users), registry, extension = interaction)
    }
}
```

mutation handler 返回 `true` 表示调用方已接受变更并负责输出新数据；库不会替你更改列表。未覆盖的 `move` / `remove` 默认返回 `false`。同步拒绝时返回 `false`；异步持久化场景由调用方处理乐观更新及失败恢复，不能仅返回 `true` 而永不更新数据。

列表与 interaction 必须共享同一个 `listState`。网格换用 `rememberSmartGridInteractionState(gridState, ...)`；瀑布流没有交互 state 入口。`SmartMoveRequest.fromDataIndex/toDataIndex` 和 `SmartRemoveRequest.dataIndex` 都是 Body 下标，不包含 Header，Paging 时仍包含占位位置。

默认长按拖拽、允许双向滑动删除，删除阈值为行宽的 `0.35`。`SmartInteractionConfig` 可关闭 drag、swipe、long-press，设置阈值（`0f..1f`）及允许方向。`SmartInteractionPolicy.canDrag/canSwipe` 用于禁止特定模型的手势；支持 `StartToEnd`、`EndToStart` 两种布局方向语义。

需要立即拖拽把手时，在 Renderer `Content` 中先读取 `val interaction = scope.interactionState`，再给把手挂 `Modifier.smartDragHandle(interaction)`。Header、Footer、空 UI 和占位项不参与拖拽或删除。

### 3.6 常驻滑动菜单

`SmartSwipeMenu` 是独立 UI 容器，无需把菜单 state 当作 `extension` 传入。使用同一页面级 `rememberSmartSwipeMenuState()` 管理所有行，最多一个 Key 保持打开；不要在每个 Renderer 行内各自创建 state。

相关 import：`SmartSwipeMenu`、`SmartSwipeMenuState`、`rememberSmartSwipeMenuState`（interaction 包）。

```kotlin
class MenuUserRenderer(
    private val menuState: SmartSwipeMenuState,
    private val onRemove: (User) -> Unit,
) : ComposeItemRenderer<User>() {
    override fun key(item: User): Any = "user:${item.id}"

    @Composable
    override fun Content(item: User, scope: SmartComposeItemScope) {
        SmartSwipeMenu(
            key = "user:${item.id}",
            state = menuState,
            menuContent = {
                TextButton(onClick = {
                    menuState.close()
                    onRemove(item)
                }) { Text("删除") }
            },
        ) {
            Surface(modifier = Modifier.fillMaxWidth()) {
                Text(item.name, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
fun SwipeMenuUsers(users: List<User>, onRemove: (User) -> Unit) {
    val menuState = rememberSmartSwipeMenuState()
    val currentRemove = rememberUpdatedState(onRemove)
    val registry = remember(menuState) {
        smartComposeRegistry {
            register(MenuUserRenderer(menuState) { currentRemove.value(it) })
        }
    }
    LazyColumn {
        smartItems(SmartListContent(items = users), registry)
    }
}
```

此例使用手动注册，因为 Renderer 需要运行时依赖。自动注册时可像 sample 一样用 CompositionLocal 把页面 actions 提供给 Renderer。

`FixedMenu` 移动行内容，菜单固定在背后，因此行内容应有不透明背景；`SlidingMenu` 保持行内容位置，让菜单作为浮层移动。默认菜单宽 144 dp、打开阈值 `0.35`，调用方负责菜单操作与业务数据修改。可用 `open(key)`、`close()`、`isOpen(key)` 主动控制，移除打开的条目或切换数据集时按需 `close()`。

同一行不要同时启用滑动删除与菜单横向手势。可以在菜单模式用 `SmartInteractionConfig(swipeEnabled = false)`，需要避免长按拖拽竞争时一并关闭 drag；sample 的 `SwipeMenuDemo` 展示模式切换。当前菜单位移实现使用向左打开的范围，RTL 页面请验证菜单方向；不要把 interaction 的方向策略视为菜单配置。

### 3.7 入场动画

添加 `smartadapter-compose-animation`，import 包 `jm.droid.lib.smartadapter.compose.animation` 中的 `SmartItemAnimation`、`rememberSmartItemAnimationState`、`rememberSmartItemAnimationExtension`。

```kotlin
@Composable
fun AnimatedUsers(users: List<User>, registry: SmartComposeRegistry) {
    val state = rememberSmartItemAnimationState()
    val animation = rememberSmartItemAnimationExtension(
        state = state,
        animation = SmartItemAnimation.ScaleIn,
        durationMillis = 350,
        delayBetweenItemsMillis = 35,
        maxStaggeredPosition = 10,
    )
    Column {
        TextButton(onClick = state::replay) { Text("重播") }
        LazyColumn(modifier = Modifier.weight(1f)) {
            smartItems(SmartListContent(items = users), registry, extension = animation)
        }
    }
}
```

支持 `FadeIn`、`SlideFromBottom`、`ScaleIn`。每个稳定 Key 在同一 animation state 生命周期内默认只播放一次；`replay()` 清除已播放集合并触发新一轮播放。无 Key 时用展示下标兜底，插入和排序后可能对应另一项，因此仍建议提供稳定 Key。

延迟为 `delayBetweenItemsMillis × min(scope.position.index, maxStaggeredPosition)`，包含 Header，而非当前视口内第几行；默认最多延迟 350 ms。三个时间/位置参数必须非负。

列表首次展示时通常不希望全部条目逐个入场，只希望之后插入的条目播放。此时在首次组合用初始内容的 Key 填充状态，`registry.keyOf(item)` 返回已注册 Renderer 分配的 Key，未注册或无 Key 的项返回 `null`：

```kotlin
val state = rememberSmartItemAnimationState()
remember(state) { state.markAnimated(users.mapNotNull(registry::keyOf)) }
```

入场动画不是插入、删除和排序的布局动画。位移与淡出通过 `smartItems` 的 `itemModifier` 接入原生 `Modifier.animateItem()`：该 lambda 在 `LazyItemScope`（网格为 `LazyGridItemScope`，瀑布流为 `LazyStaggeredGridItemScope`）内执行，收到 `SmartItemPosition`，返回的 Modifier 会包裹每个条目，包括吸顶项和空内容。与入场动画同时使用时把 `fadeInSpec` 设为 `null`，避免双重淡入；`itemModifier` 从 `null` 切换为非空会改变条目的组合结构，应在页面生命周期内保持稳定。sample 的 `AnimationDemo` 用 Shuffle 演示重排位移。

<a id="data-parser"></a>

### 3.8 服务端动态模型：Parser 接入步骤

**支持自动注册：给 Parser 添加 `@SmartComposeParser(type)`，构建时生成注册代码，再在创建 Registry 时调用一次 `registerAllGeneratedComposeDataParsers()`。** 每新增一种 type，无需手写注册清单；字段如何转成业务模型，仍需实现 `parse(data)`。

以下步骤基于第 1.2 节已能运行的页面，复用其中的 `User` 和 `UserRenderer`。先在应用模块内跑通单个 type，多模块配置见[第 4 节](#registration)。

**第 1 步：确定输入与输出。** 假设服务端返回：

```json
{
  "templates": [
    { "type": 1, "data": { "id": 1, "name": "Ada" } },
    { "type": 1, "data": { "id": 2, "name": "Lin" } }
  ]
}
```

这里约定 `type = 1` 表示 User。完整数据流为：

```text
HTTP JSON → 应用的 JSON 框架解码 → List<SmartComposeDataPayload>
          → Parser Registry 按 type 调用 parse(data) → List<Any>（实际为 User 等业务模型）
          → SmartListContent → UI Registry 按模型类型选择 Renderer → 页面
```

Parser 不负责 HTTP 或 JSON 文本解码。此例的 `data` 是已解码的 `Map`；如果你的解码框架提供 JSON 对象，应在 Parser 内按该对象的 API 读取字段。若 JSON 框架把大整数解码为浮点数，应在解码层保护 ID 精度，不能依赖 `Number.toLong()` 修复精度丢失。

**第 2 步：配置生成代码所需的插件和依赖。** 将以下声明合并到根工程 `build.gradle.kts` 已有的 `plugins` 块；已配置的插件无需重复添加：

```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.3.6" apply false
    id("io.github.jiangjm424.smartadapter.compose") version "1.0.0" apply false
}
```

在应用模块 `app/build.gradle.kts` 添加以下内容，保留原有 Android、Kotlin 与 Compose 配置：

```kotlin
plugins {
    id("com.google.devtools.ksp")
    id("io.github.jiangjm424.smartadapter.compose")
}

dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    implementation("io.github.jiangjm424:smartadapter-compose-data-parser:1.0.0")
    ksp("io.github.jiangjm424:smartadapter-compose-ksp:1.0.0")
}
```

版本与当前仓库配置一致。插件仓库配置和本地发布方式见[第 4.1 节](#registration)；如果已完成 Renderer 自动注册配置，只需补上 data-parser 依赖。

**第 3 步：声明 Parser 并加载注册表。** 新建 `ParsedUsersScreen.kt`，与第 1.2 节的 `User`、`UserRenderer` 放在同一个 package。以下是完整文件，包含第 4 步的展示页面：

```kotlin
package example.smartadapter

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.app.smartadapter.generated.registerAllGeneratedComposeDataParsers
import jm.droid.lib.smartadapter.compose.SmartListContent
import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParser
import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataPayload
import jm.droid.lib.smartadapter.compose.parser.SmartComposeParser
import jm.droid.lib.smartadapter.compose.parser.smartComposeDataParserRegistry
import jm.droid.lib.smartadapter.compose.smartComposeRegistry
import jm.droid.lib.smartadapter.compose.smartItems

@SmartComposeParser(1)
object UserDataParser : SmartComposeDataParser<User> {
    override fun parse(data: Any): User {
        val fields = data as? Map<*, *> ?: error("Expected an object payload")
        val id = (fields["id"] as? Number)?.toLong() ?: error("Missing user id")
        val name = fields["name"] as? String ?: error("Missing user name")
        return User(id = id, name = name)
    }
}

private val userParserRegistry = smartComposeDataParserRegistry {
    registerAllGeneratedComposeDataParsers()
}

// 模拟第 1 步 JSON 已被解码后的结果，先不依赖网络即可验证页面。
private val demoUserPayloads = listOf(
    SmartComposeDataPayload(type = 1, data = mapOf("id" to 1L, "name" to "Ada")),
    SmartComposeDataPayload(type = 1, data = mapOf("id" to 2L, "name" to "Lin")),
)

@Composable
fun ParsedUsersScreen(payloads: List<SmartComposeDataPayload> = demoUserPayloads) {
    val uiRegistry = remember {
        smartComposeRegistry { register(UserRenderer()) }
    }
    val result = remember(payloads) {
        runCatching { userParserRegistry.parse(payloads) }
    }
    if (result.isFailure) {
        Text("数据解析失败：${result.exceptionOrNull()?.message}")
    } else {
        LazyColumn {
            smartItems(
                content = SmartListContent(items = result.getOrThrow()),
                registry = uiRegistry,
                emptyContent = { Text("暂无用户") },
            )
        }
    }
}
```

**必须替换生成入口的 import：** 示例假设应用 `android.namespace = "com.example.app"`，请把 `com.example.app` 改为应用实际 namespace。前缀不取 applicationId，也不取 Parser 的 package；本例源码 package 与 namespace 可以不同。首次添加注解后执行 `./gradlew :app:compileDebugKotlin` 生成代码，模块名和 variant 按实际工程替换。

**第 4 步：运行页面，再接真实响应。** 在 Activity 的 `setContent` 中调用 `MaterialTheme { ParsedUsersScreen() }`，应看到 Ada 和 Lin 两行。网络接入时，把 JSON 解码后的 `response.templates` 传给 `ParsedUsersScreen(payloads = response.templates)`，由应用的状态管理触发页面更新。响应模型可声明为 `data class TemplateResponse(val templates: List<SmartComposeDataPayload>)`，其中 `data` 的解码结果必须与 Parser 约定一致；仓库的 Moshi 接入见 [DemoNetwork.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/DemoNetwork.kt)。

这里保留手动注册 `UserRenderer()`，因此 Parser 自动注册不要求 Renderer 也使用注解。**Parser 按服务端 type 查找，Renderer 按解析后的模型类型查找，两份注册表都要准备好。** `parse(payloads)` 是同步调用，此例只解析少量内存数据；大量数据的线程调度由应用处理。

**第 5 步：添加其他类型。** 例如新增 Banner 时，约定一个未占用的正整数 type，实现 `SmartComposeDataParser<Banner>` 并添加 `@SmartComposeParser(2)`，再为 UI 注册 `BannerRenderer`。重新构建后，原有 `registerAllGeneratedComposeDataParsers()` 会加载新增 Parser，不需要增加 `when(type)` 或逐个 `register`。多模块时，每个声明注解的模块都需要处理器配置，应用需要依赖这些模块并应用聚合插件，见[第 4 节](#registration)。

**不使用自动注册时：** 无需 KSP 和聚合插件，移除 `UserDataParser` 上的注解以及生成入口的 import，并将上述 Registry 初始化替换为：

```kotlin
private val userParserRegistry = smartComposeDataParserRegistry {
    register(type = 1, parser = UserDataParser)
}
```

需要构造参数或依赖注入的 Parser 同样采用手动构造并注册；它可以与自动注册共用 builder，但同一 type 不允许重复注册。自动注册支持非私有、非抽象、非 inner、非泛型的具体 class 或 object，class 需要可调用的无参构造函数。type 必须大于 0；注解声明重复 type 时构建失败，手动重复注册时初始化失败，不能用后注册覆盖前注册。

**验证与失败行为：**

| 输入 | 预期结果 |
| --- | --- |
| 上述两个 `type = 1` 的 Payload | 按输入顺序显示 Ada、Lin |
| `emptyList()` | 显示“暂无用户” |
| 把一个 type 改为未注册的 `999` | 显示解析错误，信息包含 type 和从 0 开始的下标 |
| 删除一个 Payload 中的 `name` | 显示解析错误，原始 cause 为 `Missing user name` |

`parse(payloads)` 遇到未知类型或解析失败立即抛出异常，不会自动跳过失败项或返回部分列表。`SmartComposeDataParseException` 提供 `type`、`payloadIndex` 和原始 cause；单项 `parse(type, data)` 的下标为 `null`。此例只展示错误文本，真实页面可据此决定报错、重试或逐项降级，不能把未知模型直接传入 UI Registry。

<a id="data-parser-multi-module"></a>

#### Parser 多模块接入：功能模块声明，应用统一加载

假设工程已有两个 Android library 模块，用户和 Banner 各自负责模型、Parser 与 Renderer，应用统一请求和展示：

```text
:app                         namespace = com.example.app
  ├── implementation(:feature-users)   User + UserDataParser(type = 1) + UserRenderer
  └── implementation(:feature-banner)  Banner + BannerDataParser(type = 2) + BannerRenderer
```

每个功能模块只依赖自己需要的库，不需要相互依赖。若多个功能共用同一模型，把模型放进公共模块，并明确由一个模块提供该模型的 Renderer 和对应 type 的 Parser。

| 模块 | KSP 插件与处理器 | SmartAdapter Gradle 插件 | data-parser 依赖 | 职责 |
| --- | --- | --- | --- | --- |
| `feature-users`、`feature-banner` | 需要，各自生成注册器 | 需要，设置模块标识 | 需要 | 声明 Parser；有 UI 时声明 Renderer |
| `app` 只聚合功能模块 | 无需额外添加 | 需要，聚合依赖模块 | 需要，创建解析 Registry | 加载注册器，解析并展示 |
| `app` 自身也声明 Parser / Renderer 注解 | 需要 | 需要 | 使用 Parser 时需要 | 聚合依赖模块及自身声明 |

**第 1 步：引入模块。** 在 `settings.gradle.kts` 已有的模块清单中加入：

```kotlin
include(":app", ":feature-users", ":feature-banner")
```

根工程的插件版本与仓库配置沿用前面的第 2 步和[第 4.1 节](#registration)，无需为每个模块重复声明版本。

**第 2 步：每个功能模块配置 KSP。** 以下内容合并到 `feature-users/build.gradle.kts`；保留已有 Android library、Kotlin 与 Compose 配置。`feature-banner` 使用相同插件和依赖，只把 namespace 改为自己的，例如 `com.example.feature.banner`：

```kotlin
plugins {
    id("com.google.devtools.ksp")
    id("io.github.jiangjm424.smartadapter.compose")
}

android {
    namespace = "com.example.feature.users"
}

dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    implementation("io.github.jiangjm424:smartadapter-compose-data-parser:1.0.0")
    ksp("io.github.jiangjm424:smartadapter-compose-ksp:1.0.0")
    // 本节功能模块的 Renderer 使用 Material 3：
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.compose.material3:material3")
}
```

只在 app 配置 KSP，不能替功能模块处理其源码里的注解。本插件也会生成 Renderer 入口，因此使用上述插件的 Android 模块即使只声明 Parser，也需保留核心库依赖；没有 UI 时可省略 Material 3 依赖。

**第 3 步：把声明放到所属功能模块。** 从单模块示例迁移时，将 `User`、`UserClicked`、`UserRenderer`、`UserDataParser` 一起移动到 `feature-users`，把源码 package 改为 `com.example.feature.users`。`UserClicked` 是第 1.2 节 Renderer 使用的事件模型，也必须随调用方迁移。删除 app 中原来的这些声明，避免新旧注解同时参与注册。

app 中仍使用这些模型或 Renderer 的文件也要更新 import，例如入门页的 `UsersScreen` 改为导入 `com.example.feature.users.User`、`UserClicked` 和 `UserRenderer`。feature 模块不反向依赖 app。

`feature-users` 中的 Parser 文件如下（复用移入的 `User`）：

```kotlin
package com.example.feature.users

import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParser
import jm.droid.lib.smartadapter.compose.parser.SmartComposeParser

@SmartComposeParser(1)
object UserDataParser : SmartComposeDataParser<User> {
    override fun parse(data: Any): User {
        val fields = data as? Map<*, *> ?: error("Expected an object payload")
        val id = (fields["id"] as? Number)?.toLong() ?: error("Missing user id")
        val name = fields["name"] as? String ?: error("Missing user name")
        return User(id = id, name = name)
    }
}
```

为移入的 `UserRenderer` 添加 `import jm.droid.lib.smartadapter.compose.SmartComposeRenderer` 和类注解 `@SmartComposeRenderer`，保留第 1.2 节原有实现。模型、Parser、Renderer 使用默认的 `public` 可见性，不要改为 private；跨模块调用采用 public 声明。

`feature-banner` 同样声明自己的模型和 Parser，例如：

```kotlin
package com.example.feature.banner

import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParser
import jm.droid.lib.smartadapter.compose.parser.SmartComposeParser

data class Banner(val id: Long, val title: String)

@SmartComposeParser(2)
object BannerDataParser : SmartComposeDataParser<Banner> {
    override fun parse(data: Any): Banner {
        val fields = data as? Map<*, *> ?: error("Expected an object payload")
        val id = (fields["id"] as? Number)?.toLong() ?: error("Missing banner id")
        val title = fields["title"] as? String ?: error("Missing banner title")
        return Banner(id = id, title = title)
    }
}
```

在同一模块新建 `BannerRenderer.kt`：

```kotlin
package com.example.feature.banner

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import jm.droid.lib.smartadapter.compose.ComposeItemRenderer
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartComposeRenderer

@SmartComposeRenderer
class BannerRenderer : ComposeItemRenderer<Banner>() {
    override fun key(item: Banner): Any = "banner:${item.id}"

    @Composable
    override fun Content(item: Banner, scope: SmartComposeItemScope) {
        Text(item.title)
    }
}
```

**第 4 步：应用依赖模块并加载两个聚合入口。** 合并到 `app/build.gradle.kts`；本例 app 本身不声明注解，因此无需为了聚合再添加 KSP：

```kotlin
plugins {
    id("io.github.jiangjm424.smartadapter.compose")
}

android {
    namespace = "com.example.app"
}

dependencies {
    implementation(project(":feature-users"))
    implementation(project(":feature-banner"))
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    implementation("io.github.jiangjm424:smartadapter-compose-data-parser:1.0.0")
}
```

在 app 的 `ParsedUsersScreen.kt` 中保留 Parser Registry 的初始化，将手动创建的 UI Registry 替换为自动注册，并移除仅用于已迁移声明的 import。以下是需要使用的 import 和初始化片段（`remember` 放在 Composable 内）：

```kotlin
import com.example.app.smartadapter.generated.registerAllGeneratedComposeDataParsers
import com.example.app.smartadapter.generated.registerAllGeneratedComposeRenderers

private val userParserRegistry = smartComposeDataParserRegistry {
    registerAllGeneratedComposeDataParsers()
}

// ParsedUsersScreen 内，替换原来的 smartComposeRegistry { register(UserRenderer()) }：
val uiRegistry = remember {
    smartComposeRegistry { registerAllGeneratedComposeRenderers() }
}
```

两份聚合入口都取 **app 的 namespace**，不取 feature 的 namespace。应用不需要逐个 import Parser 或调用各功能模块注册器；它负责加载所有参与当前 variant 运行时依赖的贡献。把混合 Payload 传入前面的页面即可，例如：

```kotlin
ParsedUsersScreen(
    payloads = listOf(
        SmartComposeDataPayload(1, mapOf("id" to 1L, "name" to "Ada")),
        SmartComposeDataPayload(2, mapOf("id" to 10L, "title" to "Welcome")),
    ),
)
```

**第 5 步：编译和验证。** 执行 `./gradlew :app:compileDebugKotlin`，确认两个 feature 都生成 KSP 注册器，app 的 `build/generated/smartadapter/composeParserRegistry/debug/kotlin/` 中生成 `AllGeneratedComposeDataParserLoader.kt`，且包含两个模块的注册器调用。UI 聚合源码位于 `build/generated/smartadapter/composeRegistry/debug/kotlin/`。运行页面应按顺序显示 Ada、Welcome；空列表和非法数据沿用前面的失败验证。

多模块接入最常见的错误如下：

| 现象 | 处理方式 |
| --- | --- |
| app 找不到生成入口 | 确认 app 应用了聚合插件、引入功能模块及 data-parser，先编译，再检查 import 使用 app namespace |
| 某个功能模块的 Parser 未注册 | 检查该模块自身的 KSP 插件、处理器和注解，确认其在当前 variant 的运行时依赖范围内 |
| 不同模块声明相同 type，构建失败 | type 在整个应用聚合范围内必须唯一；与后端统一分配，不能靠模块隔离或注册顺序解决 |
| Parser 注册成功，但模型找不到 Renderer | 检查对应 Renderer 注解及 UI 聚合入口，或手动注册该模型的 Renderer |
| 自动注册后又手动注册同一 type，初始化失败 | 移除重复手动注册；需要运行时依赖的 Parser 不加注解，由 app 手动构造并注册 |

新增第三个功能模块时，按上述方式在该模块配置处理器、声明唯一 type，并让 app 依赖它；应用中的两个聚合调用保持不变。

### 3.9 扩展组合与自定义扩展

import `jm.droid.lib.smartadapter.compose.then` 后可在页面组合，下面是局部片段：

```kotlin
val extension = selection then expansion then interaction then animation
LazyColumn(state = listState) {
    smartItems(content = content, registry = registry, extension = extension)
}
```

左侧是外层包装：先 selection，再 expansion，再 interaction，最后 animation 包装 Renderer。`SmartComposeItemExtension` 不合并 Controller 状态，也不自动解决手势竞争；Renderer 仍需分别读取状态并定义点击、长按、菜单的业务优先级。

树组合 selection 时，selection 的 provider 应与当前 Body 一致，例如 `{ tree.visibleItems }`，或者明确选择只针对哪些节点。Paging 组合 expansion、selection 时，两者 provider 均读取已加载快照。完整组合见 `BatchManagementDemo`。

自定义扩展只实现 `SmartComposeItemExtension.Content`，不需要修改 Renderer 构造函数。以下是一个完整扩展声明（需 import 核心包的 `SmartComposeItemExtension`）：

```kotlin
val bodyInset = SmartComposeItemExtension { scope, content ->
    if (scope.position.section == SmartItemSection.BODY) {
        Box(modifier = Modifier.padding(horizontal = 8.dp)) { content() }
    } else {
        content()
    }
}
```

分支都应调用 `content()`，并避免在扩展里维护另一份业务列表。

<a id="registration"></a>

## 4. KSP 与多模块自动注册

需要照着文件逐步接入 Parser 时，先看 [Parser 多模块接入](#data-parser-multi-module)；本节补充通用生成规则、构造限制和排查入口。

### 4.1 配置生成链路

生成链路为：**各模块注解 → KSP 生成模块注册器与元数据 → 应用插件扫描当前 variant 的运行时依赖 → 生成聚合入口并验证冲突**。仅添加 `@SmartComposeRenderer` 不会在运行时自动发现 Renderer，也不使用反射扫描。

在消费工程的 `settings.gradle.kts` 配置插件仓库；该块应位于文件开头。模块制品仍使用第 1 节的依赖仓库：

```kotlin
pluginManagement {
    repositories {
        // 消费 ./publish_local.sh 的本地产物时启用：
        // mavenLocal()
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
```

在根工程集中声明版本。Gradle 插件 `1.0.0` 直接包含实现 JAR，运行库和 KSP 处理器使用 `1.0.0`。

```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.3.6" apply false
    id("io.github.jiangjm424.smartadapter.compose") version "1.0.0" apply false
}
```

每个声明 Renderer / Parser 注解的 Android library 或 app 模块添加下列配置。保留模块原有 Android、Kotlin 与 Compose 插件：

```kotlin
plugins {
    id("com.google.devtools.ksp")
    id("io.github.jiangjm424.smartadapter.compose")
}

dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:1.0.0")
    ksp("io.github.jiangjm424:smartadapter-compose-ksp:1.0.0")
    // 声明 Parser 的模块还需：
    // implementation("io.github.jiangjm424:smartadapter-compose-data-parser:1.0.0")
}
```

应用模块还需要依赖这些功能模块，例如 `implementation(project(":feature-users"))`，并应用 `io.github.jiangjm424.smartadapter.compose` 生成跨模块聚合入口。应用自身声明注解时也要启用 KSP 和处理器；仅聚合依赖模块时，应用无需为了聚合额外启用 KSP。

### 4.2 声明并加载

给入门页的 `UserRenderer` 类添加 `@SmartComposeRenderer`（来自核心包）；给 `UserDataParser` 添加 `@SmartComposeParser(1)`（来自 parser 包）。Renderer 必须是非私有、非抽象、非 inner、非泛型的具体 class，模型类型应具体，构造函数必须能无参调用；主构造函数或次构造函数无参数、或所有参数都有默认值时均可，添加注解却没有可调用无参构造函数时编译报错。未添加注解的 Renderer 不参与 KSP 校验或插件自动注册，由调用方自行构造并手动注册。Renderer object 不在支持范围内。跨模块使用的声明请采用 `public` 可见性。Parser 遵循同样的可见性与具体类型限制，可使用具体 class 或 object，class 同样需要可调用的无参构造函数。

假设应用 `android.namespace = "com.example.app"`，生成扩展函数的 import 为：

```kotlin
import com.example.app.smartadapter.generated.registerAllGeneratedComposeRenderers
import com.example.app.smartadapter.generated.registerAllGeneratedComposeDataParsers
```

import 前缀取 **namespace**，不是 applicationId，也不是固定的库包名。使用自己的 namespace 替换 `com.example.app`。未引入 Parser 模块或没有 Parser 贡献时，Parser 聚合入口可能不存在，无需添加相应 import。

在 Composable 中初始化注册表的局部片段：

```kotlin
val registry = remember {
    smartComposeRegistry { registerAllGeneratedComposeRenderers() }
}
val parserRegistry = remember {
    smartComposeDataParserRegistry { registerAllGeneratedComposeDataParsers() }
}
```

生成与手动注册可以共用同一 builder。Renderer 对同一模型类型采用后注册覆盖前注册的规则；需要覆盖默认实现时，先调用 `registerAllGeneratedComposeRenderers()`，再手动注册自定义 Renderer。Parser 的同一 type 仍不允许重复注册。只有带必填参数构造函数、没有可调用无参入口的 Renderer / Parser 不添加自动注册注解，由调用方手动构造并注册；误加注解会编译报错。

Android library 的 Renderer 入口为 `register<模块名转 PascalCase>ComposeRenderers()`，仅加载本模块。例如模块 `feature-users` 对应 `registerFeatureUsersComposeRenderers()`，包同样来自该模块 namespace；应用入口负责跨依赖聚合。正常页面一般使用应用级 `registerAllGeneratedComposeRenderers()`。

### 4.3 定位生成与冲突问题

首次添加注解后先执行实际 variant 的编译，例如 `./gradlew :app:compileDebugKotlin`，而不是只依赖 IDE 的补全。以 Debug 为例：

| 输出或任务 | 用途 |
| --- | --- |
| `build/generated/ksp/debug/kotlin/` | 各模块 KSP 注册器源码 |
| `build/generated/ksp/debug/resources/META-INF/smartadapter-compose/` | Renderer / Parser 元数据 |
| `build/generated/smartadapter/composeRegistry/debug/kotlin/` | namespace 下的 Renderer 加载入口 |
| `build/generated/smartadapter/composeParserRegistry/debug/kotlin/` | Parser 加载入口 |
| `generateDebugSmartAdapterComposeRegistry` | 生成 Renderer 聚合入口 |
| `verifyDebugSmartAdapterComposeRegistry` | 应用级重复模型验证 |
| `generateDebugSmartAdapterComposeParserRegistry` | 生成 Parser 聚合入口 |
| `verifyDebugSmartAdapterComposeParserRegistry` | 重复 Parser type 验证 |

有 flavor 时，目录和任务名按实际 variant 替换。检查每个注解所在模块是否配置了处理器、插件和相关 API 依赖，再检查应用是否依赖该模块以及生成入口的 namespace。

自动注册中重复的模型注解声明或 Parser type 会导致构建失败，诊断会列出相关模块与声明；不要靠注册顺序解决自动注册冲突。Renderer 自动注册后的手动覆盖不属于重复注解声明，按 Registry 的覆盖规则处理。应用运行时依赖范围才会参与聚合，未依赖的模块不会被扫描。仓库 sample 使用 included build 和本地 project 依赖演示插件配置，消费发布制品的工程不需要照搬 `includeBuild("smartadapter-compose-gradle-plugin")`。

<a id="troubleshooting"></a>

## 5. 常见问题与边界

| 现象 | 优先检查 |
| --- | --- |
| 缺失 Renderer 的回调或错误日志 | 所有分区的运行时模型类型是否注册；Parser 输出模型是否有 Renderer；是否调用生成入口。当前会降级为零尺寸，旧的缺失类型异常类已删除 |
| `DuplicateItemKeyException` | Header / Body / Footer 的 Key 是否冲突；不同模型是否复用了无前缀 ID |
| `PagingItemKeyException` | Paging Body Renderer 是否返回 `null` Key |
| 交互提示 non-null stable key | 挂载 interaction 后所有 Body 项都需要 Key，policy 禁用手势不会豁免 |
| `registerAllGeneratedComposeRenderers` 无法导入 | 插件是否应用到 app、是否编译对应 variant、import 是否来自 namespace |
| 自动注册要求无参构造 | 使用无参具体类，或移除注解改为手动注册；不要把业务依赖伪装成无参实例 |
| 全选只选中旧数据 | provider 是否捕获旧 Composable 参数；使用 `rememberUpdatedState` 或直接读取 State |
| Paging 全选没有覆盖下一页 | 只针对已加载快照，服务端全选需要业务协议支持 |
| 删除后数据又出现 | handler 是否更新权威数据源并输出新快照；PagingSource 是否失效并重新加载 |
| 修改模型后 UI 没更新 | 是否只修改普通字段 / MutableList；替换不可变快照并更新可观察状态 |
| 刷新时页面闪空内容 | 在 refresh 未完成时没有限制 `emptyContent`；或整页按 loadState 切换导致列表离开组合 |
| 树行没有 `treeState` | 是否直接使用 `tree.visibleItems`、挂载 tree extension，且未再次过滤/复制 Item |
| 树刷新重新展开已折叠项 | 是否误用 `preserveExpansion = false`，或反复重建 Controller |
| 分组背景看不到或错误包围 | 行背景是否不透明；`itemKey` 是否与 Renderer key 一致；是否共用同一 listState |
| 瀑布流 span 报错 | 是否只返回 `1` 或 `laneCount`，laneCount 是否匹配列数，有无 sticky 项 |
| 滑动菜单与删除冲突 | 同一行是否有两个横向手势；菜单模式关闭 interaction swipe |
| 入场动画不重播 | 同 Key 已播放，调用 state 的 `replay()`；确认没有重建/混用 state |
| 未知 type 导致整批解析失败 | Parser 是否注册且 type 大于 0；业务是否需要逐项降级 |
| 重进页面或进程重建丢失选择/展开 | `remember` 不是持久化方案，由页面决定状态保存与恢复 |

库的异常用于定位配置与数据问题，不会默默忽略重复 Key、未知类型或非法 span。优先修正数据契约；不要在 Renderer 中吞掉异常后继续依赖错误身份。

<a id="samples"></a>

## 6. sample 对照与验证路径

sample 的菜单标题与下面保持一致；入口和导航见 [MainActivity.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/MainActivity.kt)，所有模型 Renderer 见 [DemoRenderers.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/DemoRenderers.kt)，模型见 [DemoModels.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/DemoModels.kt)，请求与 Parser 见 [DemoNetwork.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/DemoNetwork.kt)。

| sample 菜单 | 页面函数 | 源文件 |
| --- | --- | --- |
| Standard Adapter → Single-style item / Core basics | `SingleTypeDemo` / `CoreBasicsDemo` | [CoreDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/CoreDemoScreens.kt) |
| Diff & mutations / Header & footer / Sticky header / State cards & empty | `DiffDemo` / `HeaderFooterDemo` / `StickyHeaderDemo` / `StatesDemo` | [CoreDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/CoreDemoScreens.kt) |
| Drag & swipe | `InteractionDemo` | [CoreDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/CoreDemoScreens.kt) |
| Direct expandable tree / Grouped expandable tree | `TreeDemo` | [AdvancedDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/AdvancedDemoScreens.kt) |
| Selection / Unified spacing / Entry animation | `SelectionDemo` / `DecorationDemo` / `AnimationDemo` | [AdvancedDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/AdvancedDemoScreens.kt) |
| Swipe drawing & menu / Server templates | `SwipeMenuDemo` / `TemplatesDemo` | [AdvancedDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/AdvancedDemoScreens.kt) |
| Paging Adapter → Single-style item / Multi-style, sections & load states / Paging interactions | `SingleTypePagingDemo` / `PagingDemo` / `BatchManagementDemo` | [PagingDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/PagingDemoScreens.kt) |
| Combined examples → Server-driven home / Sticky grid catalog / Comment tree | `DynamicHomeDemo` / `StickyGridDemo` / `CommentTreeDemo` | [ScenarioDemoScreens.kt](../sample/src/main/java/jm/droid/sample/smartadapter/compose/ScenarioDemoScreens.kt) |

共 20 个页面。网络示例的 Debug 响应由 [server-mock](../server-mock/src/main/java/jm/droid/lib/servermock/DemoResponses.kt) 与 mockserver 插件提供；这是 sample 专用设施，库使用者无需依赖 `server-mock` 或配置该插件。

在仓库根目录先做不打包的编译与 API 文档验证：

```shell
./gradlew :sample:compileDebugKotlin :dokkaGenerate
```

Dokka HTML 输出在 `build/dokka/html/index.html`。完整格式与 API 检查命令见 [README 验证章节](../README_CN.md#验证)；公开 API 变更前后需检查仓库快照，单纯修改本教程不需要重新生成 API dump。

需要构建 sample 的 App Bundle 时运行：

```shell
./gradlew :sample:bundleDebug
```

AAB 位于 `sample/build/outputs/bundle/debug/sample-debug.aab`，再使用本机配置的 bundletool 转为 APK。

运行后建议按以下路径验收：

1. 入门页：点击事件、更新名称、清空 Body，确认 Header / Footer 仍在。
2. Selection：全选、反选、退出，再替换数据快照，确认计数来自最新数据。
3. Comment tree：展开父节点、刷新、折叠，确认仍存在节点的手动展开状态被保留。
4. Drag & swipe：允许项排序/删除，锁定项拒绝，未越过阈值或取消手势时数据不变。
5. Paging：首次加载、追加失败重试、刷新已有数据、空结果和占位项，确认没有误用下标。
6. Swipe drawing & menu：切换菜单/删除模式、打开另一行、关闭或删除打开行，确认状态与数据同步。
7. Server templates：有效、空和非法响应，确认错误由页面处理，未知类型没有进入 Renderer。

### 未注册类型同步验证（2026-10-23）

- 已实现核心列表、网格、瀑布流及 Paging 的零尺寸兜底；成功组合后通过 `onMissingDelegate` 报告原始对象和展示位置，未设置回调时记录日志。
- 兜底 Key 使用内部前缀、对象 `toString()` 和展示位置，Paging 按条目下标解析，避免同一对象出现在不同位置时共用兜底 Key。未加载占位项继续使用 Paging 默认 Key。
- 已删除旧的缺失 Renderer 抛错分支和异常类，没有保留兼容层；没有改动现有版本号配置。
- `:sample:compileDebugKotlin`、核心及 Paging 的 `apiCheck`、`lintDebug` 均通过；API dump 已同步更新。两个模块的 `testDebugUnitTest` 均为 `NO-SOURCE`，未新增单元或集成测试代码。
- 通过 JShell 直接调用构建产物：同一未知对象位于展示下标 2、3 时，兜底 Key 不同且包含 `unknown-value`；Span 为 1、不吸顶；父类型匹配仍返回业务 Key；含头尾的混合快照保留 5 个条目；仅解析不触发回调；重复业务 Key 仍拒绝。
- 两个模块的 Spotless 检查未通过，报告为既有声明末尾逗号、表达式函数和换行规则不一致，涉及核心 `SmartLazyItems.kt` 以及 Paging 的 `PreparedPagingContent.kt`、`SmartLazyItems.kt`。未扩大范围格式化这些既有代码；`git diff --check` 通过。
- 本次未安装或运行 UI，成功组合后的回调、实际零尺寸布局与 Paging 运行仍需人工验收；不将编译和 JVM 解析检查记为 UI 验收通过。

人工路径：在已注册模型间加入未注册模型并配置回调，增加 Header 后分别使用三种核心布局与两种 Paging 布局；确认正常卡片仍显示，未知项无可见业务内容、回调收到原始对象与含 Header 的位置。同一未知对象重复出现时 Key 应不同；重组允许重复报告，尚未组合的条目不应报告。继续验证全部未知项、分页刷新、未加载占位项，以及重复业务 Key 和已注册 Paging Renderer 的空 Key 校验。
