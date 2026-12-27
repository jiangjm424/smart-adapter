# SmartAdapter Compose capability matrix

SmartAdapter Compose aligns the reusable capabilities of SmartAdapter while keeping the implementation native to Compose. Reusable behavior belongs in library modules; `sample` only demonstrates and combines public APIs.

| SmartAdapter capability | Compose ownership | Status | Compose approach |
| --- | --- | --- | --- |
| Model-to-renderer routing | `smartadapter-compose` | Complete | `ComposeItemRenderer` and `SmartComposeRegistry` |
| 未注册模型兜底与诊断 | `smartadapter-compose`、`smartadapter-compose-paging` | 已实现 | 零尺寸内容保留对象与位置；成功组合后 `onMissingDelegate` 回调或日志；跳过扩展；兜底 Key 包含对象 toString 与展示位置 |
| Header, body, empty, footer | `smartadapter-compose` | Complete | One immutable `SmartListContent` snapshot |
| Stable IDs and DiffUtil | Compose runtime | Complete | Stable item keys and immutable list replacement |
| Typed item events and positions | `smartadapter-compose` | Complete | `SmartComposeEvent` and `SmartItemPosition` |
| Grid spans and sticky items | `smartadapter-compose` | Complete | Lazy layout span and sticky APIs |
| Staggered grid rendering | `smartadapter-compose` | Complete | Lane-aware `LazyVerticalStaggeredGrid` items; sticky items rejected explicitly |
| Paging and placeholders | `smartadapter-compose-paging` | Complete | `LazyPagingItems` integration |
| Generated renderer registration | KSP and Gradle plugin | Complete | Per-module registrars and application aggregation |
| Generated data-parser registration | KSP and Gradle plugin | Complete | Per-module parser metadata, application aggregation, and duplicate type validation |
| Selection mode | `smartadapter-compose-selection` | Complete | Stable-key controller exposed through the item extension SPI |
| Item expansion and trees | `smartadapter-compose-tree` | Complete | External expansion state, flattened visible nodes, and list-level group backgrounds |
| Drag and swipe removal | `smartadapter-compose-interaction` | Complete | Gesture extension with source-owned mutation callbacks |
| Persistent swipe menu | `smartadapter-compose-interaction` | Complete | One-open-item state with fixed-menu or sliding-menu reveal and continuous settling |
| Dynamic server templates | `smartadapter-compose-data-parser` | Complete | Registered `type + data` parsers independent of UI |
| Dividers and spacing | Compose runtime | Native | `Modifier`, padding, and lazy layout arrangements |
| Item entry animation | `smartadapter-compose-animation` | Complete | Stable-key fade, slide, and scale extensions with staggered timing, replay, and pre-marked keys; `itemModifier` on `smartItems` hosts `animateItem()` placement |

## Extension boundary

`SmartComposeItemExtension` wraps rendered items without changing their models or renderer constructors. Extensions receive the resolved item, stable key, section position, and event channel through `SmartComposeItemScope`. Multiple extensions compose with `then`; the left extension is the outer wrapper.

Empty content and Paging placeholders are screen-owned UI rather than registered models, so item extensions do not wrap them. Headers and footers are registered models and use the same extensions as body items; each extension decides which sections it supports.

未注册类型的兜底内容不经过扩展，不参与吸顶，默认占一列；核心列表与 Paging 共用 Registry 路由与兜底 Key 规则。重复 Key、非法 Span 与解析错误不属于本次降级范围；旧的缺失 Renderer 抛错分支和异常类已删除。

Controllers must not become the business-data source of truth. Selection and expansion controllers own only UI state. Reorder and removal callbacks update the caller's list, database, cache, or Paging source, which then emits the authoritative snapshot.

## Sample boundary

The sample may contain navigation, screen state, fixtures, and visual renderers. Selection rules, tree flattening, gesture coordination, parser registration, and other reusable behavior must remain in their corresponding library modules.
