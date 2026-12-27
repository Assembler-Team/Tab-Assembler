# Tab Assembler contributing guidelines

Refer to this when contributing; it can change at any time. These aren't hard rules. They describe how a maintainer thinks about a contribution during design, implementation and review.

Old code doesn't always follow these guidelines. Follow them when you touch old code, but don't reformat legacy code just to match.

> **Status: 0.x.** Nothing is stable yet: the files in `config/` may change format between releases. Don't write migration code for old formats. Just keep things working on the current version.

## Scope

Tab Assembler is a client-side mod that organizes the creative inventory: it puts creative tabs into groups, lets players build their own tabs, and provides an editor for both. It runs on Fabric, Forge and NeoForge across Minecraft 1.20.1, 1.21.1 and 26.1.2. To keep the mod maintainable and discoverable, it only takes features that fit that purpose. Whether an addition fits is a balance between its
- usefulness,
- complexity,
- inherent necessity for compatibility,
- performance impact,
- continued support by the authors or other interested parties.

Open an issue to discuss whether a feature is in scope before designing or implementing it. Some design choices warrant discussion too, to avoid wasted work.

General ImGui features (widgets, theming, pickers, input) belong in [Assembler Core](https://github.com/Assembler-Team), not here.

## Structure of the guidelines

- [**Building and project layout**](#building-and-project-layout): how to build and run the mod, and how the repository is organized.
- [**Loaders and versions**](#loaders-and-versions): how code is shared across loaders and versions, and the rules that come with it.
- [**General design considerations**](#general-design-considerations): broad guidelines to keep in mind when designing features.
- [**Coding rules**](#coding-rules): house rules for all Java code.
- [**Implementation guidelines**](#implementation-guidelines): guidelines for implementation code.
- [**Interface and rendering**](#interface-and-rendering): rules for the creative inventory and the editor screens.
- [**Mixins**](#mixins): when and how to use mixins.
- [**Documentation**](#documentation): guidelines for comments and javadoc.
- [**Code formatting**](#code-formatting): specific Java code formatting standards.
- [**Testing**](#testing): how to verify your changes.
- [**Adding a new Minecraft version or loader**](#adding-a-new-minecraft-version-or-loader): maintainer steps for expanding the version matrix.
- [**Checklist before submitting a pull request**](#checklist-before-submitting-a-pull-request): smaller things to keep in mind when submitting a PR.

## Building and project layout

- **Java 25+ to run Gradle itself** (Stonecutter 0.10 requires it). Compile toolchains (Java 17 for 1.20.1, Java 21 for 1.21.1, Java 25 for 26.1.2) are auto-provisioned by the foojay resolver.
- `./gradlew buildAll` builds every Minecraft version + loader and collects the jars into `build/libs/<mod version>/`.
- `./gradlew :1.21.1-fabric:runClient` / `:1.20.1-forge:runClient` etc. run the game for a given version + loader.
- CI (`.github/workflows/build.yml`) runs `buildAll` on every push to `main` and every PR.

```
settings.gradle.kts          plugins + the Minecraft version and loader matrix
stonecutter.gradle.kts       active version, constants/swaps/replacements, publishMods, buildAll task
stonecutter.properties.toml  structured properties: mod.*, deps.*, publish.*, plus per-version and per-loader sections
build.<loader>.gradle.kts    per-loader build scripts
src/main/java/net/to0pa/tab_assembler/   mod id and logger, Forge and NeoForge entrypoints
src/client/java/net/to0pa/tab_assembler/client/
    creative/                the tab bar of the creative inventory, and drawing helpers for it
    data/                    groups, custom tabs, the config file, and how tabs are sorted into groups
    ui/                      the ImGui editor screens, and groups in Assembler Core's item picker
    mixin/                   all mixins
    impl/fabric/             Fabric entrypoint
src/main/resources/          language files and textures
versions/<mc>-<loader>/      one Stonecutter subproject per version+loader, with its generated sources
```

`fabric.mod.json`, `neoforge.mods.toml` and `mods.toml` are generated from the `modAssembler` block in each `build.<loader>.gradle.kts`, using values from `stonecutter.properties.toml`. Don't repeat those values elsewhere: read the version at runtime with `ModFileLocator.modVersion`.

### Stonecutter

The project is maintained with [Stonecutter](https://stonecutter.kikugie.dev/wiki/): one `src/` tree, preprocessed into a subproject per Minecraft version + loader under `versions/`. `src/` is written in the **active version's** comment state (currently `1.21.1-fabric`). Change the active version only via the *Set active project to …* Gradle tasks (group "stonecutter"), never by hand, so the comment state in `src/` always matches. Never edit generated sources under `versions/`.

## Loaders and versions

- Keep differences between loaders and versions in as few places as possible. Callers shouldn't need a conditional block of their own:
    - `data/ModFileLocator` for anything about installed mods,
    - `data/RegistryCompat` for registries and item properties,
    - `creative/GuiCompat` for drawing.
- Write the **modern** vanilla name where `stonecutter.gradle.kts` has a replacement for it (`ResourceLocation.fromNamespaceAndPath`, for example); the build rewrites it for the other versions.
- Check the vanilla sources of each version you touch rather than assuming that similarly named methods behave the same.
- Fabric entrypoints are annotated `@Entrypoint("client")`; fletching-table injects them into `fabric.mod.json` at build time, so don't add `entrypoint(...)` calls to the `modAssembler` block, which generates that file. Forge/NeoForge entrypoints are `@Mod` classes.
- The mod is client-only, and must not require anything on the server. Classes in `src/main` may only touch client classes behind a client check, as `TabAssemblerForge` does.
- New features should work on every supported version and loader. If one can't support a feature, say so in the PR.

## General design considerations

When designing a feature, keep these goals in mind:
- Simplicity: features should be
    - easy to use,
    - hard to misuse, or protected against misuse,
    - reasonably self contained,
    - sufficiently capable, yet not loaded with niche features,
    - not overly abstract.
- Familiarity: reuse or extend existing designs/patterns in the mod, Assembler Core or vanilla.
- Compatibility: any mod can add creative tabs. Expect tabs that are empty, disappear between launches or have broken names, and never lose a player's groups because of one.
- Performance: additions should
    - be fast to initialize and execute,
    - have a low allocation rate, especially in code that runs every frame,
    - keep large modpacks in mind (hundreds of tabs, tens of thousands of items).
- Privacy: only go online for features the player turned on, off the render thread, and keep working when the request fails.

Tab Assembler provides no API for other mods. Classes are `public` only so that the mod's own packages can reach each other, and may change at any time.

## Coding rules

These house rules apply to all Java code in the mod:

- **No reflection.** Never use `java.lang.reflect.*` or introspect classes at runtime. The only allowed `.class` uses are the ones the frameworks require, such as `@Mixin(TargetClass.class)`.
- **Mojang codecs for all JSON (de)serialization.** Use `Codec`/`MapCodec`/`RecordCodecBuilder` with `JsonOps.INSTANCE`, for config files and web responses alike; never walk `JsonObject`/`JsonElement` trees manually, no other JSON libraries. `JsonParser` is allowed only to obtain the `JsonElement` you immediately hand to a codec, and `Gson` only to pretty-print one that a codec produced.
- **No `null` returns.** A missing value must be expressed in the type system: return `Optional<T>`. Only when `Optional` is genuinely impossible (e.g. an override of a fixed platform signature), annotate the method `@Nullable` (JSpecify). This is about return values: for fields and parameters prefer `@Nullable` over `Optional`. Never use `@NotNull`, it's implicit.
- **No boolean flag parameters.** Don't write methods whose `boolean` parameter changes what the method does; callers can't tell what `true` means. Use separate well-named methods or an enum (see `TabState` and `RenderPass`). Booleans as *data* (fields, record components, setters, constructor parameters that are just stored) are fine.
- **No inline fully-qualified names.** Always add an `import` and use the simple name. Exceptions: when two types share a simple name, qualify only the clashing one; and javadoc links may be fully qualified when the class isn't imported.
- **Readable variable names.** Names must be understandable regardless of context: `customTab`, not `ct`; `graphics`, not `g`. Well-known abbreviations are fine: `mc`, `ctx`, `id`, `pos`, `idx`, coordinates and colors in GUI and math code (`x`/`y`/`w`/`h`/`u`/`v`, `r`/`g`/`b`, animation progress `t`), catch parameter `e`, loop counters `i`/`j`/`k` in tiny obvious loops.
- **Prefer method references over forwarding lambdas.** Use a lambda only when it transforms, filters, captures or wraps the arguments.

## Implementation guidelines

- Prefer simple code that's easy to debug and reason about over the shortest possible implementation. Limited duplication can be better than indirection.
- Validate inputs in the first method that can reasonably detect misuse.
- Make utility classes `final` with a `private` constructor.
- Non-trivial reused inline constants should be moved to `static final` fields.
- Don't introduce new javac warnings.
- `TabGroupManager` and everything it holds belong to the render thread. Work done elsewhere, such as the Modrinth lookup, hands its result back through `Minecraft.getInstance().execute(...)`.
- `RecordCodecBuilder` groups of more than 4 fields write their keys out of order on older DataFixerUpper versions. For files people read, nest a `MapCodec` to stay at 4 or fewer, as `TabGroupConfig` does.

## Interface and rendering

- Text players see goes in `assets/tab_assembler/lang/en_us.json`, never in the code.
- Every animation must respect the *animations* setting (`TabGroupManager.animationsEnabled()`), and jump straight to its end state when it's off.
- Editor screens are drawn a second time as the background of the screen on top of them. In `RenderPass.BACKDROP` they must not react to input or change any state.
- Draw the tab bar in the pass its `TabState` belongs to: unselected tabs go behind the panel, the selected one in front.
- Balance every `pushPose`, `enableScissor`, `pushStyleVar`, `pushStyleColor` and `pushID`, including on early returns, and reset the shader color after tinting.
- Don't read files, go online or do expensive computations while drawing.

## Mixins

When a feature needs to touch vanilla code, decide in this order:

1. **Loader API first**: if Fabric API or the NeoForge/Forge equivalents can do it, use those instead of a mixin.
2. **Subclass**: if your code creates (or can create) the object itself, prefer a plain Java subclass; no mixin at all.
3. **MixinExtras**: if a mixin has to change what vanilla does, wrap or modify **one** call or value (`@WrapOperation`, `@WrapWithCondition`, `@ModifyExpressionValue`, `@ModifyReturnValue`, `@ModifyArg`, `@Local`, …) instead of `@Inject` + `cancel()`/`setReturnValue()`. When a whole method has to be skipped, use `@WrapMethod`. These chain with other mods that change the same method. See the [MixinExtras wiki](https://github.com/LlamaLad7/MixinExtras/wiki).

A plain `@Inject` is fine for code that only adds something and never cancels.

- Keep MixinExtras expressions free of constant literals, and never use `@ModifyConstant` to match a constant by value: a vanilla change silently disables it. Wrap the call site instead.
- `@ModifyReturnValue` still runs the original method. If that has side effects (`checkTabHovering` draws a tooltip), wrap it instead.
- Name mixins **Target**Mixin and make them package-private; name accessors **Target**Accessor and make them public.
- Keep mixins small and move logic into normal classes. Prefix injected members with the mod id: `tab_assembler$...`.
- Registration is automatic: fletching-table scans for `@Mixin` classes and registers them at build time. **Never edit the `*.mixins.json` files.** Annotate every mixin `@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)`.

## Documentation

- Comment on why something is done, not what the code already says: vanilla quirks, texture coordinates, the reason for an order of operations.
- Give a class or enum a short javadoc when its name doesn't explain its purpose or how it's meant to be used.
- Direct references to classes or members in javadoc should use `@link`/`@linkplain`.

## Code formatting

Formatting should be consistent with the rest of the codebase:

- 4 spaces per indentation level, 8 spaces for continued lines.
- No blank lines at the start or end of a block.
- Blank line after input (parameter) validation, if present.
- New line after `{` unless empty, never before.
- Line length usually below 120 columns, sometimes more if beneficial for readability.
- Single space after `if`, `for`, `do`, `break` unless followed by `;`. No space after `(` or before `)`.
- Always use the block form for statements.
- Don't nest ternary operators across several lines.
- No redundant static access qualifiers: inside `ClassHere`, call `staticThing()`, not `ClassHere.staticThing()`.
- The `this` qualifier is optional; stay consistent with the class you are editing.

## Testing

Verify your changes before submitting:

- `./gradlew buildAll` must pass; CI runs it on every PR.
- Run the game for each affected version + loader, e.g. `./gradlew :1.21.1-fabric:runClient`. A build doesn't check that mixins apply.
- For changes to the creative inventory: open and close a group, switch pages, scroll, search, hover and click the vanilla special tabs, and collapse a category of a custom tab.
- For changes to the editor: check it at different GUI scales, with animations on and off, and that your edits are still there after a restart.
- For changes to the config: check that `config/tab_assembler.json` is still readable and loads again.

## Adding a new Minecraft version or loader

1. `settings.gradle.kts`: add `match("1.x.y", "fabric", ...)`, which creates the `versions/1.x.y-<loader>` subprojects with `build.<loader>.gradle.kts`.
2. `stonecutter.properties.toml`: add a `["1.x.y"]` section (`mod.mc_releases`, `mod.pack_format`, `deps.assembler_core`) and a `[<loader>."1.x.y"]` section (`mod.mc_compat`, `deps.*`). Assembler Core has to support the version first.
3. Build with `./gradlew :1.x.y-<loader>:build`, then run the client and check that every mixin still applies.

## Checklist before submitting a pull request

- `./gradlew buildAll` passes.
- You tested in the dev environment for the affected version + loader combinations, and described how you tested in the PR body.
- New code follows the [coding rules](#coding-rules), [mixins](#mixins) and [formatting](#code-formatting) sections.
- The diff is focused: no bulk reformatting of legacy code, no unrelated changes.
- Changes players will notice are listed in `CHANGELOG-latest.md`.
