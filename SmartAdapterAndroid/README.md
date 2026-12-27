# SmartAdapter

SmartAdapter is a multi-style `RecyclerView.Adapter` for Android Views. It maps each data class to an `ItemViewDelegate`, keeps header, body, and footer data in one diffable list, and provides optional content states and sticky layout managers.

## Requirements

- Android API 21+
- AndroidX RecyclerView
- Android ViewBinding
- Kotlin 1.9+

This library targets the Android View system. Jetpack Compose support is intentionally out of scope.

## Basic usage

Create one delegate for each supported data type:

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

Register the delegate and attach the adapter:

```kotlin
private val smartAdapter by lazy {
    ISmartAdapter.Builder.with(requireContext())
        .register(UserCard())
        .build()
}

recyclerView.adapter = smartAdapter.adapter
smartAdapter.submitData(users)
```

若运行时类型无法精确匹配或匹配已注册的父类、接口，普通列表与 Paging 会降级为 `0×0` 卡片并保留原始数据及位置。通过 Builder 的 `.onMissingDelegate { position, item -> ... }` 在主线程绑定时接收原始对象和 Adapter 位置；重复绑定可能重复报告，未设置回调时输出错误日志。卡片仍可能占用 Grid 槽位或装饰器间距，业务回调异常仍向外传播。完整约定见 [中文说明](README_CN.md#基础用法)。

## Header and footer

Header and footer items use the same type-to-delegate registration as body items:

```kotlin
smartAdapter.setHeaders(listOf(PageHeader("Users")))
smartAdapter.setFooters(listOf(PageFooter("End")))

smartAdapter.appendHeader(PageHeader("Pinned"))
smartAdapter.removeFooterAt(0)
```

Passing an empty list to `setHeaders` or `setFooters` clears that section.

## Empty fallback and state cards

Loading and error are regular cards. Register them like any other body card, and configure the optional empty fallback separately:

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .register(LoadingCard())
    .register(ErrorCard())
    .emptyDelegate(EmptyCard())
    .build()
```

Submit the card that represents the current result:

```kotlin
smartAdapter.submitData(listOf(LoadingModel))
smartAdapter.submitData(listOf(ErrorModel(error)))
smartAdapter.submitData(users)
smartAdapter.submitData(emptyList())
```

`submitData(emptyList())` displays the configured empty card. Without an empty delegate, the body remains blank. The empty fallback replaces only the body, so headers and footers stay visible.

## DiffUtil and payloads

`submitData` uses `AsyncListDiffer`. Override the diff methods on a delegate when identity differs from structural equality:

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

Body mutation methods such as `appendData`, `removeDataAt`, and `updateDataAt` also create a new differ snapshot. Treat submitted models as immutable.

## Card events

The library transports events as `Any`, allowing the application to define a type-safe sealed hierarchy:

```kotlin
sealed interface UserEvent {
    data class Click(val user: User) : UserEvent
}

// Inside a delegate
sendEvent(UserEvent.Click(item), holder.bindingAdapterPosition, item)

// Builder
.addCardEventListener { event, position, item ->
    when (event) {
        is UserEvent.Click -> openUser(event.user)
    }
}
```

## Stable IDs

Enable stable IDs only when every registered delegate returns an ID that is unique across headers, body items, footers, and state cards:

```kotlin
override fun getItemId(item: User): Long = item.id

ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .stableIds()
    .build()
```

## Grid spans

Override `spanCount` to control how many columns an item occupies:

```kotlin
override fun spanCount(oldCount: Int): Int = oldCount
```

SmartAdapter installs a `SpanSizeLookup` when attached to a `GridLayoutManager`.

## Sticky item

One data type can be registered as sticky:

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .stickyDelegate(SectionHeaderCard())
    .register(UserCard())
    .build()

recyclerView.layoutManager = StickLinearLayoutManager(context)
```

Available managers:

- `StickLinearLayoutManager`
- `StickGridLayoutManager`
- `StickStaggeredGridLayoutManager`

Only one sticky data type is supported by design.

## Paging 3

Paging support is isolated in the `smartadapter-paging` extension, so applications that only use `smartadapter` do not pull in Paging:

```kotlin
dependencies {
    implementation("io.github.jiangjm424:smartadapter-paging:1.0.0")
}
```

Import `pagingEnable`, then keep using the same delegate registration chain:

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

Observe `loadStateFlow` for loading, error, retry, and empty UI. Paging mode supports registered delegates, placeholders, card events, headers, footers, grid spans, and one sticky type. To enable Paging placeholders, make the placeholder card an `ItemViewDelegate<PagingPlaceholder, *>`, register it with `placeholder()`, and return accurate `itemsBefore` and `itemsAfter` values from the `PagingSource`. Stable IDs, the core empty fallback, and direct set/append/update operations remain unsupported.

Drag moves and removals use the same interaction callbacks as the regular adapter. Because a Paging snapshot is read-only, configure a mutation handler that updates the writable source of truth and invalidates its `PagingSource`:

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

Return `true` only after the mutation has been accepted. Prefer updating a local database or cache immediately; its invalidation lets Paging deliver the authoritative snapshot and Diff update.

## Drag and swipe

Add the `smartadapter-interaction` extension and attach an `ItemTouchHelper` callback:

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

Header, footer, and state cards are never draggable or swipeable. The policy controls body items only. The callback accepts both regular and Paging adapters; Paging enables each gesture only when its mutation handler accepts that operation.

Use `SmartItemTouchCallback.setDrawing` to draw a custom swipe background or overlay without replacing the body-data safety checks:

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

For a persistent swipe menu, keep the menu layout separate from the item XML. `SmartSwipeMenuCallback` creates one menu view and attaches it to the active item on demand:

```kotlin
val menuCallback = SmartSwipeMenuCallback(
    smartAdapter = smartAdapter,
    menuMode = SmartSwipeMenuCallback.SlidingMenu, // or FixedMenu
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

`FixedMenu` keeps the menu below the item and moves the content. `SlidingMenu` keeps the item fixed while the menu slides in from the trailing edge and covers it. The view returned by `contentViewProvider` must be a direct child of the menu container. The callback resolves the current item again when an action is clicked and closes the menu before dispatching the action by default, preventing recycled ViewHolders from targeting stale data. Pass `keepMenuOpen = true` for consecutive actions, and call `detach()` when the callback is no longer used.

## Selection mode

Add the `smartadapter-selection` extension to keep selection state outside immutable data models:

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

Use a stable, unique key for every selectable body item. Delegates can call `isSelected(item)` while binding and optionally handle `SelectionChangedPayload` for a partial update. Headers, footers, and state cards are not part of the controller because it reads body data from `SmartAdapterHost.data`. With Paging, selection counts, select-all, and inversion cover the currently loaded snapshot; data updates automatically refresh the reported state.

## Item content expansion

`SmartExpansionController` in `smartadapter-tree` stores expanded keys without changing body data, so the same controller works with regular and Paging adapters:

```kotlin
val expansion = SmartExpansionController(
    smartAdapter = smartAdapter,
    keyProvider = { item -> (item as User).id },
)

expansion.toggle(user)
detail.isVisible = expansion.isExpanded(user)
```

Handle `ExpansionChangedPayload` in the delegate for a partial bind. This controls content inside one item; it is separate from `SmartTreeController`, which flattens child nodes into independent body items and therefore requires a regular mutable adapter.

## Dividers and spacing

The `smartadapter-decoration` extension applies the same spacing and divider API to linear, grid, and staggered-grid layout managers:

```kotlin
recyclerView.addSmartItemDecoration(
    horizontalSpacing = resources.getDimensionPixelSize(R.dimen.grid_horizontal_spacing),
    verticalSpacing = resources.getDimensionPixelSize(R.dimen.grid_vertical_spacing),
    verticalDivider = AppCompatResources.getDrawable(context, R.drawable.divider_vertical),
    horizontalDivider = AppCompatResources.getDrawable(context, R.drawable.divider_horizontal),
    includeEdge = true,
)
```

Configured spacing takes precedence over a divider's intrinsic size. Grid spacing accounts for span size, including full-span rows. Staggered-grid row boundaries are derived from adapter order because uneven item heights do not form fixed visual rows.

## Item entry animations

Install an animation from the `smartadapter-animation` extension before submitting data:

```kotlin
val animationController = recyclerView.installItemAnimation(
    animation = SmartItemAnimations.slideFromBottom(),
    duration = 300L,
    delayBetweenItems = 30L,
)
```

Built-in strategies include fade, slide from bottom, slide from start, and scale. Pass a `SmartItemAnimation` to create custom Android animators. Stable IDs are recommended when `animateOnce` is enabled; otherwise adapter positions identify animated items. Call `reset()` to animate a new snapshot or `detach()` when the controller is no longer needed.

## Expandable tree data

The `smartadapter-tree` extension keeps expansion state outside the adapter and submits a flattened body list:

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

Keys must be unique across the complete tree. Expansion state is preserved for keys that still exist after a new tree is submitted.
Pass `initialExpandedKeys` to `submit()` when specific new nodes should start expanded; node and body models do not store expansion state.

To draw one background behind every visible item in a top-level tree group, keep the item backgrounds transparent and attach a `TreeGroupBackgroundDecoration`:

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

The decoration is intended for a vertically scrolling list. Each root node and its currently visible descendants form one background group; nested nodes stay in their root group. When `clipChildrenToGroupBounds` is enabled, attached rows are clipped to the animated group boundary. To preserve rows throughout a collapse reveal, the RecyclerView item animator must retain disappearing holders until its move animation finishes.

## Dynamic server templates

The `smartadapter-data-parser` extension converts a server `type + data` payload into registered model types:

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

Apply the Gradle plugin to the application and add `smartadapter-ksp` to every module that declares annotated parsers:

```kotlin
plugins {
    id("com.google.devtools.ksp") version "1.9.24-1.0.20"
    id("io.github.jiangjm424.smartadapter") version "1.0.1"
}

dependencies {
    ksp("io.github.jiangjm424:smartadapter-ksp:1.0.0")
}
```

Each module generates a registrar and metadata; the application plugin aggregates dependency JAR/AAR metadata into direct registrar calls. Duplicate types fail the build across modules. Parsers may own Moshi, Wire, or another payload decoder because `DataParserManager` only routes the data type and untyped payload. Manual `Builder.register(type, parser)` remains available for parsers that need runtime dependencies.

The built manager holds an immutable parser snapshot. Unknown types and parsing failures throw `DataParseException` with the data type and payload index.

## KSP registration

Apply both KSP and the SmartAdapter Gradle plugin to every Android module that declares annotated delegates, then add `smartadapter-ksp` only to the KSP processor configuration:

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

Mark regular delegates with `@SmartAdapterDelegate`:

```kotlin
@SmartAdapterDelegate
class UserCard : ViewBindingDelegate<User, UserCardBinding>()
```

Each library receives a module-specific registration function. For example, project `feature-profile` with namespace `com.example.feature.profile` generates:

```kotlin
import com.example.feature.profile.smartadapter.generated.registerFeatureProfileDelegates

val smartAdapter = ISmartAdapter.Builder.with(context)
    .registerFeatureProfileDelegates()
    .build()
```

The application receives `registerAllGeneratedDelegates()` in its own namespace and that function registers application delegates plus delegates from every transitive library dependency. Duplicate model registrations fail the application build with their module and delegate names. Annotated delegates must be concrete, non-generic classes with a callable no-argument constructor. Sticky and loading/empty/error delegates remain explicit Builder configuration.

Activity result handling is intentionally owned by the host Activity or Fragment; SmartAdapter does not provide an Activity launcher abstraction.

## Module scope

- `smartadapter`: the Android View adapter library.
- `smartadapter-animation`: item-entry animation strategies.
- `smartadapter-decoration`: unified divider and spacing behavior.
- `smartadapter-interaction`: drag ordering and swipe removal for body items.
- `smartadapter-paging`: Paging 3 data submission and load states.
- `smartadapter-selection`: selection mode and selection state.
- `smartadapter-tree`: item content expansion plus expandable-tree state and flattening.
- `smartadapter-data-parser`: dynamic `type + data` model parsing.
- `smartadapter-ksp`: annotation processing for delegate and template-parser registries.
- `smartadapter-gradle-plugin`: module-level delegate registration plus application-level delegate/parser aggregation and duplicate validation.
- `tools/smartadapter-codegen-plugin`: independently built Android Studio code generator for cards, models, parsers, and layouts.
- `app`: executable demonstration of multiple item types, states, diffs, events, stable IDs, headers, footers, and a sticky header.
- `data-model`: shared demo models.
- `server-mock`: debug-only demo response provider.

Compose support remains out of scope. `publish_local.sh` publishes the Android libraries and KSP processor at `1.0.0` to Maven Local. It publishes the Gradle plugin JAR directly at `io.github.jiangjm424.smartadapter:io.github.jiangjm424.smartadapter.gradle.plugin:1.0.1`. The plugin version is set independently by `POM_VERSION` in [the plugin properties](smartadapter-gradle-plugin/gradle.properties).

## Demo app

The Android View demo opens directly to a single-style list. Its navigation drawer groups standard-adapter examples, Paging-adapter examples, and combined scenarios. The single-style sample is available for both adapter types; the Paging multi-type sample also covers headers, footers, sticky sections, load states, refresh, and retry. Other feature pages focus on one behavior:

- Single-style item: the smallest standard-adapter setup, with a matching Paging 3 page.
- Core basics: multiple model types, KSP registration, stable IDs, and typed events.
- Sticky header: one sticky section type in a linear list.
- Header and footer: independently managed list sections; sticky headers have their own page.
- Diff and mutations: payload updates, append, remove, move, and shuffled immutable snapshots.
- Paging: server-mock-backed multi-style pages, load states, refresh, retry, headers, footers, and sticky sections.
- State cards and empty fallback: regular loading and error cards, automatic empty display, and retry transitions.
- Drag and swipe: body-only interaction with per-item gesture policies.
- Direct expandable tree: nested nodes displayed as independent cards, with bulk expansion and expansion-state reset.
- Grouped expandable tree: independently recycled nodes sharing one background for each visible root group.
- Server templates: Retrofit responses parsed from dynamic `type + data` payloads.
- Selection: selection mode, select all, invert, exit, and live selected count.
- Unified spacing: one divider and spacing policy across linear, grid, and staggered layouts.
- Entry animation: fade, slide, scale, and replay strategies for attached rows.
- Swipe drawing and menu: switchable custom swipe canvas and persistent action menus.
- Server-driven home: load, update, empty, and reject an unknown template in a mixed feed backed by mock endpoints.
- Paging interactions: reuse selection, item expansion, drag sorting, and a persistent swipe menu with a mutable Paging source.
- Sticky grid catalog: combine full-span headers, footers, sticky categories, and uniform spacing in a two-column grid.
- Comment tree: map recursive server comments to root and reply cards while preserving valid expansion state across refreshes.

Debug builds route every demo data request through the `server-mock` module. Each response item contains a template `type` ID and an untyped `data` payload; `DataParserManager` selects the matching generated `DataParser` registration before the model reaches SmartAdapter. The unknown-template action uses a separate mock endpoint to demonstrate diagnostic errors without crashing the app.
