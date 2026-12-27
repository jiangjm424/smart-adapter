# SmartAdapter Compose

[English](README.md) | [简体中文](README_CN.md)

SmartAdapter Compose is a modular Android Compose library for rendering heterogeneous model lists. It maps each runtime model type to a `ComposeItemRenderer`, then emits the resolved content into standard Compose lazy layouts while keeping business data and screen state in the caller.

> Project status: MVP. The public APIs are covered by committed binary API dumps, and version `0.0.6` is configured for Maven Central publication.

## Highlights

- Exact-type renderer routing with assignable parent-type fallback
- `LazyColumn`, `LazyVerticalGrid`, and `LazyVerticalStaggeredGrid`
- Independent header, body, empty-content, and footer sections
- Stable keys, content types, sticky items, and grid spans
- Item events carrying display, section, and source-data positions
- Paging 3 lists and grids, placeholders, sticky items, and load-state integration
- Stable-key selection, select all, and selection inversion
- Item expansion, expandable trees, and grouped-tree backgrounds
- List and grid drag reorder, swipe removal, and persistent swipe menus
- Stable-key entry animations with replay and staggered timing
- Type-based parsing for server-driven payloads
- KSP renderer and data-parser registration with application-level cross-module aggregation

The [capability matrix](docs/capability-matrix.md) explains how View-based SmartAdapter concepts map to Compose modules and native Compose APIs.

## Documentation and learning path

- [Complete usage tutorial (Simplified Chinese)](docs/usage-guide.md): dependency setup, a complete starter screen, optional modules, state lifetime, and troubleshooting.
- [Core APIs and layouts](docs/usage-guide.md#core): renderers, stable keys, event positions, sections, grids, and staggered grids.
- [Optional modules](docs/usage-guide.md#extensions): Paging, selection, expansion, trees, gestures, menus, animation, and parsing.
- [Multi-module registration](docs/usage-guide.md#registration): KSP setup, generated imports, and duplicate-registration diagnostics.
- [Sample source map and verification paths](docs/usage-guide.md#samples): find a runnable example for each scenario.

Start with manual registration in the tutorial, then add the modules your screen needs. `UserCard`, `EmptyUsers`, and `viewModel` below represent application code; the tutorial's starter includes all models, events, UI, and imports.

## Modules

| Module | Responsibility |
| --- | --- |
| `smartadapter-compose` | Core renderer registry, content sections, events, lists, grids, and extension SPI |
| `smartadapter-compose-paging` | Paging 3 integration for lazy lists and grids |
| `smartadapter-compose-selection` | Stable-key selection state and item extension |
| `smartadapter-compose-tree` | Item expansion, tree flattening, and grouped-tree backgrounds |
| `smartadapter-compose-interaction` | Drag reorder, swipe removal, and persistent swipe menus |
| `smartadapter-compose-animation` | Fade, slide, and scale item-entry animations |
| `smartadapter-compose-data-parser` | UI-independent `type + data` payload parsing |
| `smartadapter-compose-ksp` | KSP processor for generated renderer and data-parser registrars |
| `smartadapter-compose-gradle-plugin` | Aggregates generated registrars across application dependencies |
| `sample` | Runnable showcase containing 20 focused and combined demos |
| `server-mock` | Debug-only local responses used by the sample through mockserver 2.0 |

All optional UI modules depend on the core module. Add only the modules required by the screen.

## Requirements

- Android API 23 or later
- JDK 17
- Android SDK 35 to build this repository
- Kotlin 2.2.10 and Jetpack Compose (the repository uses Compose BOM `2025.05.00`)

The exact tool and dependency versions are defined in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Run the sample

Open the repository in Android Studio with JDK 17, or build the debug APK from the repository root:

```shell
./gradlew :sample:assembleDebug
```

The APK is generated under `sample/build/outputs/apk/debug/`. The sample uses local project dependencies; no external service is required for its network demos because debug builds load responses from `server-mock`.

## Quick start

After version `0.0.6` is released to Maven Central, add the core artifact and any optional artifacts required by the application:

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-compose:0.0.6")
    // Optional:
    implementation("io.github.jiangjm424:smartadapter-compose-paging:0.0.6")
    implementation("io.github.jiangjm424:smartadapter-compose-selection:0.0.6")
}
```

### 1. Define a renderer

Each model type has one renderer. Stable keys are strongly recommended and are required by Paging and interactive features.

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

### 2. Register renderers

Manual registration is the smallest setup:

```kotlin
val registry = smartComposeRegistry {
    register(UserRenderer())
}
```

For automatic cross-module registration, apply KSP and the bundled Gradle plugin, then add the processor:

```kotlin
plugins {
    alias(libs.plugins.ksp)
    id("io.github.jiangjm424.smartadapter.compose") version "0.0.7"
}

dependencies {
    ksp("io.github.jiangjm424:smartadapter-compose-ksp:0.0.6")
}
```

Annotate renderers and load the generated application registry:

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

Import the generated entry point from the application's `android.namespace`, for example `com.example.app.smartadapter.generated.registerAllGeneratedComposeRenderers`. Each module declaring annotations needs its own KSP processor setup; the application plugin aggregates dependencies. See the [multi-module registration tutorial](docs/usage-guide.md#registration) for the complete setup.

An annotated renderer must be concrete and non-private, have a callable no-argument constructor, and declare one concrete `ComposeItemRenderer<T>` model type. A primary or secondary constructor with no parameters or defaults for every parameter qualifies; annotating a renderer without such a constructor fails the build. Duplicate annotated model declarations fail the build, including declarations contributed by separate modules. Manual registration replaces an existing renderer for the same model class; register application overrides after generated registration. Replacement removes the old entry and appends the new one, which also changes its parent-type fallback order.

### 3. Render immutable content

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

The same `smartItems` API is available in `LazyVerticalGrid` and `LazyVerticalStaggeredGrid`; staggered grids additionally require `laneCount`.

SmartAdapter Compose does not own the list or expose adapter-style mutation methods. Replace the immutable source snapshot in the screen or ViewModel and let Compose recompose the layout.

## Core behavior and constraints

- Renderer lookup first matches the exact runtime class, then the first registered assignable parent type. Registration order therefore matters for parent-type fallbacks.
- 都未匹配时，普通列表、网格、瀑布流和 Paging 使用 `0×0` 兜底内容。Builder 的 `onMissingDelegate { position, item -> ... }` 在成功组合后报告含 Header 的展示位置与原始对象；未设置时输出诊断日志。兜底内容跳过 Item 扩展，Key 由内部前缀、原始对象的 `toString()` 与展示位置组成；业务 Key 应避开 `@smartadapter/missing:` 前缀。网格槽位或布局间距仍可能保留。详细语义见[中文说明](README_CN.md#2-注册-renderer)。
- Non-null keys must be unique across headers, body items, and footers. On Android, key types should also be saveable in a `Bundle`.
- Lists, grids, and staggered grids use Compose's built-in positional keys for unkeyed items and empty content. Provide stable model keys to preserve item state across insertions, removals, and reordering.
- `span()` may return a custom grid span. In a staggered grid it must resolve to either one lane or the full line.
- Sticky items are supported by lists and regular grids, but intentionally rejected by staggered grids.
- `SmartComposeEvent` contains the event value, source item, display index, section, section index, and body data index when applicable.
- Empty content and Paging placeholders belong to the screen and are not passed through item extensions.

## Paging

Add `smartadapter-compose-paging`, import `jm.droid.lib.smartadapter.compose.paging.smartItems`, and collect a `PagingData` flow with the standard Paging Compose API. The Paging overload accepts `LazyPagingItems<T>`:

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

Every Paging body renderer must return a non-null, globally unique key; non-null header and footer keys must also be distinct from these keys. When placeholders are enabled, keep `placeholderContent` close to the loaded item's size so Paging can make correct load and scroll decisions. Loading and error UI remain screen-owned through `LazyPagingItems.loadState`. The example above suits initial loading. When refreshing existing data, keep the list visible and show progress or errors separately; see the [Paging tutorial](docs/usage-guide.md#paging).

## Selection

Add `smartadapter-compose-selection`. The controller reads the caller's current body snapshot and owns only selection state:

```kotlin
// Keep a remembered controller reading the latest Composable parameter.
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

A renderer reads `scope.selectionState` inside `Content` and calls `toggle()` when appropriate. Headers and footers are never selectable. Use the same `keyProvider` mapping as the renderer's `key()`. `selectAll()` and `invertSelection()` operate on the current `itemsProvider` snapshot. With Paging, provide the currently loaded snapshot instead of treating the controller as a data source. Controllers do not automatically restore state after process recreation; see the [selection tutorial](docs/usage-guide.md#selection).

## Trees and expansion

Add `smartadapter-compose-tree`, submit immutable nodes, and render the observable flattened snapshot:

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

Renderers read `scope.treeState` for node depth, group position, expansion state, and `toggle()`. Keys must be unique across the complete tree. `SmartExpansionController` follows the same external-state pattern for expanding content inside an item without flattening child nodes.

For grouped trees, apply `Modifier.smartTreeGroupBackground` to the `LazyColumn`. It draws one background and border around each visible root group. Keep renderer row backgrounds transparent and use the same item-key mapping as the renderer so headers and footers can be ignored safely.

Extensions compose from left to right. For example, `selection then tree` applies selection as the outer wrapper while both controllers remain independent.

## Drag, swipe, and action menus

Add `smartadapter-compose-interaction`. Interaction state binds to the lazy layout while callbacks update the caller-owned source data:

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

Interactive body items need non-null stable keys. Long-press starts reordering; renderers can expose an immediate drag target with `Modifier.smartDragHandle(scope.interactionState)`. Swipe removal completes only after the configured threshold and only when the mutation handler returns `true`. Headers, footers, empty content, and Paging placeholders do not participate. Use `rememberSmartGridInteractionState` for `LazyVerticalGrid`.

For persistent actions, use `rememberSmartSwipeMenuState` and wrap row content in `SmartSwipeMenu`. At most one stable key remains open. `FixedMenu` keeps the menu behind moving content; `SlidingMenu` keeps content fixed and moves the menu as an overlay.

## Item entry animation

Add `smartadapter-compose-animation`. Stable keys animate once until `replay()` is called:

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

Defaults match the sample: 350 ms per item, 35 ms between display indices, and a maximum stagger position of 10. Delay uses `scope.position.index`, including headers, rather than the item's relative position in the current viewport.

To animate only later insertions, seed the state with the keys of the initial content; `registry.keyOf(item)` returns the key a registered renderer assigns:

```kotlin
val animationState = rememberSmartItemAnimationState()
remember(animationState) { animationState.markAnimated(items.mapNotNull(registry::keyOf)) }
```

Entry animation does not move or fade existing items. For insert, remove, and reorder placement, pass `itemModifier` to `smartItems`; it runs inside the lazy item scope and wraps every item, including sticky headers and empty content:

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

## Server-driven models

Follow the [Parser walkthrough](docs/usage-guide.md#data-parser) (Chinese) for dependency setup, annotations and generated imports, a complete parsing screen, manual registration, and failure checks. For features in separate modules, follow the [multi-module Parser setup](docs/usage-guide.md#data-parser-multi-module) to configure each module and load their contributions in the app.

Add `smartadapter-compose-data-parser` when a response contains a type discriminator and an untyped payload:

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

Parser registration reuses the same KSP and Gradle plugin setup as renderer registration. Every module emits a parser registrar and metadata, and the application plugin aggregates them across dependencies. Duplicate type values in one module or across modules fail the build. An annotated parser must be a concrete, non-private class or object; a class must also have a callable no-argument constructor.

Parsers requiring runtime dependencies can still call `register(type, parser)` in the DSL and can be combined with generated registration.

Parsed values are regular UI models rendered by the core registry. Unknown types and parser failures throw `SmartComposeDataParseException` with the type and payload index, allowing the screen to choose retry, fallback, or error UI.

## Sample catalog

The sample mirrors the View-based SmartAdapter showcase with 20 destinations in three groups:

- **Standard Adapter:** core routing, mutations, sections, sticky headers, screen states, interactions, trees, selection, layout decoration, animation, swipe menus, and server templates.
- **Paging Adapter:** single-style Paging, mixed sections and load states, plus combined Paging interactions.
- **Combined examples:** a server-driven home feed, sticky grid catalog, and expandable comment tree.

Open **Paging Adapter > Multi-style, sections & load states** to inspect network-backed Paging, the intentionally failed first append, and retry behavior. Debug Retrofit requests are resolved by mockserver 2.0 without custom headers or hand-written OkHttp interceptors.

## Verification

Run formatting, binary API, documentation, and debug build checks from the repository root. `server-mock` is a debug fixture rather than a published API module, so exclude its untracked API check:

```shell
./gradlew assembleDebug spotlessCheck apiCheck :dokkaGenerate -x :server-mock:apiCheck
```

When a reviewed public API change is intentional, regenerate and inspect the committed API dumps:

```shell
./gradlew apiDump -x :server-mock:apiDump
```

## Publishing

Publish all library artifacts and the Gradle plugin to Maven Local without signing:

```shell
./publish_local.sh
```

After configuring Maven Central credentials and signing, publish both builds from a clean worktree:

```shell
./publish_remote.sh
```

The root build publishes the eight library modules at `0.0.6`. The included build publishes the plugin JAR directly at `io.github.jiangjm424.smartadapter.compose:io.github.jiangjm424.smartadapter.compose.gradle.plugin:0.0.7`. Its version is set in [the plugin properties](smartadapter-compose-gradle-plugin/gradle.properties). `sample` and `server-mock` are not published.

## Project structure

```text
SmartAdapterCompose/
├── smartadapter-compose/                 # Core APIs and lazy-layout rendering
├── smartadapter-compose-animation/       # Entry animation extension
├── smartadapter-compose-data-parser/     # Server payload parser registry
├── smartadapter-compose-interaction/     # Drag, swipe, and menus
├── smartadapter-compose-ksp/             # Renderer and data-parser symbol processors
├── smartadapter-compose-paging/          # Paging Compose integration
├── smartadapter-compose-selection/       # Selection controller
├── smartadapter-compose-tree/            # Expansion and tree controller
├── smartadapter-compose-gradle-plugin/   # Cross-module registry aggregation
├── sample/                               # Demo application
├── server-mock/                          # Debug mock responses
└── docs/                                # Usage tutorial and capability matrix
```
