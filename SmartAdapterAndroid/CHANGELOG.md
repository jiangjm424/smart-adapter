# Changelog

## Next - Unreleased

- Added Paging 3 support as the independent `smartadapter-paging` extension.
- Removed the ActivityLauncher abstraction and its AppCompat dependency.
- Added a body-only drag and swipe interaction extension.
- Added expandable tree data with preserved expansion state.
- Extracted dynamic server template parsing into its own extension.
- Added KSP-generated registration for regular delegates.
- Added executable Android View demos for the P2 extensions.
- Reorganized the demo drawer into standard-adapter, Paging-adapter, and combined-example sections; removed the separate Examples catalog page.
- Added matching standard and Paging single-style list demos.
- Moved Paging interactions under the Paging-adapter section in the demo drawer.
- Added local server-mock endpoints for valid and unknown dynamic template responses.
- Simplified body states so loading and error are regular cards while empty remains an automatic fallback.
- Fixed sticky headers drawing behind elevated list items.
- Removed the unused hover attach listener API.
- Added an external selection controller with select-all, invert, and count state.
- Added unified divider and spacing support for linear, grid, and staggered-grid lists.
- Added reusable item entry animation strategies and custom animator support.
- Added custom swipe drawing hooks and persistent foreground-content swipe menus.
- Added server-mock-backed demos for selection, unified decoration, entry animation, and swipe menus.
- Routed demo response items through generated multi-module `type + data` parser registries.
- Renamed the parser extension to `smartadapter-data-parser` and aligned its public API around `DataParser` terminology.
- Added the independently built SmartAdapter Android Studio code-generation plugin under `tools/smartadapter-codegen-plugin`.
- Updated the code-generation plugin to configure missing SmartAdapter, parser, KSP, ConstraintLayout, and ViewBinding dependencies.

## 1.0.0 - Unreleased

- Renamed the library package to `jm.droid.lib.smartadapter`.
- Added multi-type header, body, and footer diffing with payload support.
- Added an optional empty-list fallback while loading and error remain regular cards.
- Added optional stable IDs and type-safe card events.
- Hardened data mutation, parser failure, activity result, and sticky header behavior.
- Added a complete Android View demo and usage documentation.

This version is complete locally but has not been published.
