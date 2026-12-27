package jm.droid.sample.smartadapter.compose

enum class DemoGroup(val title: String) {
    Standard("Standard Adapter"),
    Paging("Paging Adapter"),
    Combined("Combined examples"),
}

enum class DemoDestination(
    val title: String,
    val description: String,
    val group: DemoGroup,
) {
    SingleType(
        "Single-style item",
        "One item style registered with one renderer. Start here for the smallest SmartAdapter setup.",
        DemoGroup.Standard,
    ),
    CoreBasics(
        "Core basics",
        "A multi-style list where each model type selects its own renderer. Tap a SimpleItem to receive a typed event.",
        DemoGroup.Standard,
    ),
    Diff(
        "Diff & mutations",
        "Use immutable snapshots to demonstrate item updates and body mutations.",
        DemoGroup.Standard,
    ),
    HeaderFooter(
        "Header & footer",
        "Headers and footers are managed independently from body data. Use the controls to add or remove either section.",
        DemoGroup.Standard,
    ),
    StickyHeader(
        "Sticky header",
        "Scroll through multiple sections to see each section header stay attached to the top of the list.",
        DemoGroup.Standard,
    ),
    States(
        "State cards & empty",
        "The first request fails and shows a retry card. Loading, empty and content states can also be inspected.",
        DemoGroup.Standard,
    ),
    Interaction(
        "Drag & swipe",
        "Long-press to reorder. Swipe permitted rows to remove them. Locked rows reject both gestures.",
        DemoGroup.Standard,
    ),
    Tree(
        "Direct expandable tree",
        "Each node is an independent card. Tap parent rows or use the controls to expand and collapse nested data.",
        DemoGroup.Standard,
    ),
    GroupedTree(
        "Grouped expandable tree",
        "Each root and its visible descendants share one background while remaining independently composed.",
        DemoGroup.Standard,
    ),
    Selection(
        "Selection",
        "Tap rows to select them. Selection mode, select all, invert, exit and the live count are owned by SmartSelectionController.",
        DemoGroup.Standard,
    ),
    Decoration(
        "Unified spacing",
        "The same spacing policy is retained while switching between linear, grid and staggered layouts.",
        DemoGroup.Standard,
    ),
    Animation(
        "Entry animation",
        "Switch the strategy applied when rows enter the viewport. Replay resets the visible stable-key items.",
        DemoGroup.Standard,
    ),
    SwipeMenu(
        "Swipe drawing & menu",
        "Switch between swipe-to-dismiss and a persistent action menu that translates only row content.",
        DemoGroup.Standard,
    ),
    Templates(
        "Server templates",
        "Payloads are parsed by a type-based registry before the resulting models are rendered.",
        DemoGroup.Standard,
    ),
    SingleTypePaging(
        "Single-style item",
        "The same single item style backed by Paging 3. Scroll to load more rows.",
        DemoGroup.Paging,
    ),
    Paging(
        "Multi-style, sections & load states",
        "A multi-style PagingData list with headers, footers, sticky sections, placeholders, load states and retry.",
        DemoGroup.Paging,
    ),
    BatchManagement(
        "Paging interactions",
        "Paging reuses selection, move, swipe-menu and expansion APIs in one management flow.",
        DemoGroup.Paging,
    ),
    DynamicHome(
        "Server-driven home",
        "A mixed home feed whose initial, updated, empty and invalid responses all use template parsing.",
        DemoGroup.Combined,
    ),
    StickyGrid(
        "Sticky grid catalog",
        "A two-column catalog with full-span header, footer and section cards. Category sections remain sticky.",
        DemoGroup.Combined,
    ),
    CommentTree(
        "Comment tree",
        "Root comments and nested replies use different presentation. Refresh keeps expansion for nodes that still exist.",
        DemoGroup.Combined,
    ),
}
