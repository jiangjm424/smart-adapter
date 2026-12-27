---
name: smartadapter-card-developer
description: Create or update production SmartAdapter cards in Android View projects, including the model, ViewBinding delegate, layout, optional server-driven DataParser, registration, Gradle wiring, and compile verification. Use when adding a SmartAdapter card or dynamic type+data template; do not use for ordinary RecyclerView adapters that do not use SmartAdapter.
---

# SmartAdapter Card Developer

Build the card as a repository-native feature, not as a fixed template. Infer conventions from the target project and make only the changes required for the requested card.

## Establish the local contract

Before editing:

1. Read the repository instructions and the target module's build file.
2. Find representative SmartAdapter delegates, models, layouts, parser implementations, and Adapter construction sites in the same feature or nearest comparable module.
3. Determine whether the project uses generated registration (`@SmartAdapterDelegate`, `@SmartAdapterParser`, KSP, and the SmartAdapter Gradle plugin) or explicit `Builder.register(...)` calls.
4. Identify the owning module, model fields and identity, UI states and events, and whether the input is a server `type + data` payload.

Ask for clarification only when a missing choice would materially change the model, protocol, owning module, or UI behavior. Do not invent a server type ID, protocol field, navigation action, or visual specification.

## Select the smallest delivery mode

- For a local/static card, create or update only the model, XML layout, and `ViewBindingDelegate` plus its registration.
- For a server-driven card, also create or update a `DataParser` and require a positive, project-unique type ID.
- For an existing card, preserve its registration strategy and change only the affected files.
- Do not add dynamic parsing, KSP, a Gradle plugin, or a new abstraction when the requested card does not need it.

## Implement the card

Follow nearby project style for file placement, naming, resources, and package structure.

- Use `ViewBindingDelegate<Model, Binding>` unless the surrounding code intentionally uses another `ItemViewDelegate` implementation.
- Inflate the binding with the parent and `attachToParent = false`.
- Put one-time listener setup in `onConfigViewHolder`; read `holder.data` or the current binding position when handling recycled holders.
- Keep rendering in `onBindItem`. Add payload binding only for a demonstrated partial-update need.
- Define `areItemsTheSame` from stable business identity and `areContentsTheSame` from visible content when the defaults are insufficient.
- If the containing Adapter enables stable IDs, implement `getItemId` consistently with the project's global ID namespace. Do not enable stable IDs as an unrelated change.
- Route actions through the project's existing typed event or callback pattern. Do not capture an Activity or Fragment in a reusable delegate unless that is already the local design.
- Reuse existing resources. Add strings, colors, dimensions, and drawables only when the requested UI needs them and follow repository-specific resource-location rules.

Keep the data model immutable after submission. Do not add UI-only selection or expansion fields when the project already uses SmartAdapter selection or tree controllers.

## Implement dynamic parsing only when needed

For `type + data` inputs:

- Search the repository for the requested type ID and fail early on a duplicate.
- Implement the repository's existing serialization strategy; do not introduce a new JSON library for one parser.
- Use `@SmartAdapterParser(type)` only when generated parser registration is configured. Otherwise register the parser explicitly with `DataParserManager.Builder`.
- Keep protocol conversion in the parser and UI binding in the delegate.
- Preserve parse failures as diagnosable errors. Do not silently substitute an unrelated model or discard an unknown payload.
- Treat local persistence compatibility as a separate concern; do not add persistence annotations or keep rules to a network-only model without evidence it is persisted.

## Preserve the registration strategy

When generated registration is already active:

- Annotate an eligible no-argument delegate with `@SmartAdapterDelegate`.
- Annotate the parser with `@SmartAdapterParser` when applicable.
- Confirm the owning module applies KSP and the SmartAdapter Gradle plugin and has the processor on the `ksp` configuration.
- Do not also register the same model or type manually.

When the project uses explicit registration:

- Add the delegate or parser at the narrowest existing composition root.
- Do not introduce KSP and plugin configuration solely to add one card unless the user asks to adopt generated registration.

When build configuration is missing but generated registration is explicitly required, reuse the project's version catalog, plugin aliases, repositories, and dependency conventions. Never hardcode a library version when the project already centralizes versions.

## Verify observable behavior

At minimum:

1. Search for duplicate Delegate model registrations and duplicate parser type IDs.
2. Check the generated ViewBinding name against the layout filename and namespace.
3. Compile the smallest affected Android variant. If KSP or cross-module aggregation changed, also compile the consuming application variant so generated registries are exercised.
4. Run existing relevant checks when available; do not create unrelated test scaffolding.
5. Review the final diff for accidental formatting, unrelated dependency changes, placeholder TODOs, and missing resources.

Do not report completion while generated code still contains placeholder binding or parsing logic unless the user explicitly requested scaffolding only.

## Report the result

Summarize:

- created or changed Card, model, parser, layout, and build files;
- whether registration is generated or explicit;
- the identity/Diff and server type decisions;
- commands run and their results;
- any UI, protocol, or runtime behavior that still requires product confirmation.
