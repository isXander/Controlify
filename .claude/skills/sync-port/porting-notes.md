# Porting notes for 1.21.1

What someone merging main into this branch needs to know and could not easily work out from the code.
SKILL.md says what belongs here and when to remove it. "Decisions" are the maintainer's.

## Decisions

- 1.21.1 only, on Fabric and NeoForge, with a jar for each. Fabric runs in intermediary, so there is no universal jar.
- This branch holds plain 1.21.1 code. It keeps neither a 26.x form of the source nor main's build script.

## Dropped

Later changes to these on main have nothing to merge into:

- Bundle item selection (added to Minecraft in 1.21.2), `ItemSlotMouseAction` and everything built on it.
- `SlotWidgetMixin` and `SlotWidgetAccess` (slot widgets are 26.4).
- The AFK framerate limiter notification, preedit/IME keyboard callbacks, and aiming with the spear item.
- The `bundle_selected` slot. `selected_bundle_slot` is always false.
- The double-tap part of sprintfix, which vanilla 1.21.1 already handles. The underwater part is still needed.
- The `publish-docs.yml` and `update-gamecontrollerdb.yml` workflows. Main runs both, and the database arrives by merging.

## Verifying

- `./gradlew build` builds both jars and runs the unit tests. `MixinApplyTest` only covers Fabric.
- Start these clients to the title screen, on Linux as `timeout 300 xvfb-run -a ./gradlew <task>`, and look for mixin and
  Controlify errors in the log. Nothing tests NeoForge's mixins otherwise.
  - `:1.21.1:runClient`
  - `:1.21.1:runProductionClient`, the released Fabric jar in intermediary names. It finds names that only work in development.
    Loom starts xvfb for it by itself when `CI` is set.
  - `:1.21.1:runNeoforgeClient --no-configuration-cache`. Without a monitor, NeoForge's early window waits on a dialog. Set
    `earlyWindowControl = false` in `versions/1.21.1/run/config/fml.toml`.
- A mixin only applies when its class loads, so the title screen doesn't cover those for the world and most screens. Say in
  the PR which changed mixins nothing has applied.
- `src/gametest` holds main's client gametests, which are neither compiled nor run, because Fabric's API for them doesn't exist
  for 1.21.1 yet. Merge main's changes to them unported. A backport of the API, also to NeoForge, is planned.
- Don't edit sources while a build runs.

## Differences from main

Behaviour that a merge must not undo. Classes that main doesn't have explain themselves in their doc comments.

- Custom radial icons of type `model` must be an item id, because there is no `item_model` component. Unknown ids show a book.
- One invalid contextual fact or rule is skipped with an error. Main skips the pack's whole file.
- `PlainTextWidget` ignores hover and click styles.
- Configs keep virtual mouse screens that can't be resolved. Main drops them.
- Return on the sign keyboard finishes the sign, and the sign moves up only as far as the keyboard covers it. This is main's
  own behaviour before 26.4.
- Vanilla's sprint threshold covers everything but swimming, so sprintfix only does that part.

## Translations

### Screens and input
- `KeyEvent`, `CharacterEvent` and `MouseButtonEvent` are primitives: `keyPressed(int, int, int)`, `charTyped(char, int)`,
  `mouseClicked(double, double, int)`. `Button.onPress()` has no arguments.
- `Window.handle()` is `getWindow()`, `getDeltaTracker()` is `getTimer()`, `ContainerInput` is `ClickType`,
  `Screen.init(II)` is `init(Minecraft, II)`, `MouseHandler.onButton` is `onPress(window, button, action, modifiers)`.
- `InputConstants.MOD_SHIFT` is `GLFW.GLFW_MOD_SHIFT`.
- `ManageServerScreen` is `EditServerScreen`. `SelectWorldScreen` builds its buttons in `init`, and `playWorldButton` is `selectButton`.
- No `AbstractRecipeBookScreen`: target `InventoryScreen`, `CraftingScreen` and `AbstractFurnaceScreen`. `RecipeBookComponent`
  is not generic, and its filter and page buttons are `StateSwitchingButton`.

### Drawing
- `extractRenderState`, `extractWidgetRenderState`, `extractContents` and `extractBackground` overrides are `render`,
  `renderWidget`, `renderWidget` and `renderBackground`. Controlify's own methods keep main's names, such as `extractRenderState`.
- `Matrix3x2f` is `PoseStack`: `translate(x, y, 0)`, `scale(x, y, 1)`. Around items use a uniform scale, as z changes their lighting.
- `graphics.nextStratum()` is `RenderUtils.nextStratum(graphics)`.
- `ScrollableLayout` is Controlify's own, in `impl/gui/components`. `SpriteWidget` stands in for an `ImageWidget` whose sprite changes.
- `Minecraft.schedule` is `minecraft.tell`.

### In game
- `Input` has separate mutable fields: `Input.keyPresses` is gone, `moveVector` is `forwardImpulse` and `leftImpulse`, `tick()` is
  `tick(boolean slowDown, float multiplier)`.
- `pick`, and pausing on lost focus (in `render`), are in `GameRenderer`. `LevelEventHandler` is in `LevelRenderer`.
- `Minecraft.renderFrame` is `runTick`, `pickBlockOrEntity` is `pickBlock`. `Gui` methods are `render…`, not `extract…`.
- GLFW callback setup takes a `long`. The character callback is `GLFWCharModsCallbackI`.
- Key mapping categories are strings. Wrap them in `Component.translatable`.
- No `PermissionCheck`: `hasPermission(s)(Commands.LEVEL_GAMEMASTERS)`.
- `codec.withAlternative(x)` is `Codec.withAlternative(codec, x)`.
- `addClientSystemMessage` is `addMessage`, `getToastManager()` is `getToasts()`.

### Contextual data
- `net.minecraft.advancements.predicates` and `criterion` are `net.minecraft.advancements.critereon` (Mojang's spelling).
- `CacheSlot`, `PlaceholderLookupProvider` and `RegistryContextSwapper` are Controlify's, in `impl.utils`.
- Reload listeners take `(barrier, manager, profiler, profiler, executor, executor)`. There is no `SharedState`.

### Drivers and codecs
- `java.lang.foreign` is preview in Java 21. Use `ByteBuffer` and Controlify's `impl/driver/MemoryLayout`, with `int` offsets.
- Native backends: SDL's is `"jna"`, not `"ffm"` (three places in `SDLNativesLoader`), and Steam's is `SteamApiJna`.
- `ExtraCodecs.idResolverCodec(Codec.STRING, …)` is `Codec.stringResolver(toId, fromId)`. `ExtraCodecs.VECTOR3F` needs a
  `Vector3f`, so copy a `Vector3fc` in the getter.
- `sendOverlayMessage(x)` is `displayClientMessage(x, true)`.
- `StringWidget` centres and clips its text. Use `.alignLeft()` and a wide enough width to match main.

## Traps

### Names
- Released Fabric jars run on intermediary names. Finding a Minecraft class, method or field by a name string works in
  development and fails there. Use class literals, parameter types, or an interface that a mixin adds.

### Mixins
- The mixin service on NeoForge is called `ModLauncher`, not `FML`.
- Common mixins can only use what NeoForge's Mixin 0.16.4 has. For example, `at` is not an array in every annotation.
- `@Shadow` of a vanilla member needs a mixin with a single target. Otherwise cast to an interface that vanilla shares.
- Minecraft 1.21.1 has no local names. Use `@Local` by type or ordinal, and `@ModifyVariable` by ordinal.
- Lambda names differ by loader: intermediary on Fabric, also in development, and javac's on NeoForge. List both with
  `require = 1, allow = 1`, as block breaking rumble does.

### In game
- `Input` has no sprint flag. Vanilla reads `options.keySprint` twice in `LocalPlayer.aiStep`, see `mixins/feature/input/LocalPlayerMixin`.
- No `canGlide()`. `tryToStartFallFlying()` starts gliding, so never use it as a check: use `PlatformClientUtil.canUseElytra`.
- `UseAnim.SPEAR` is the trident, main's `TRIDENT`. Main's `SPEAR` does not exist.

### Loaders and build
- NeoForge registers reload listeners without an id. Whether RRLS's `force_load` list still matches ours is untested.
- NeoForge's `TagsUpdatedEvent` fires on both sides. Filter on `CLIENT_PACKET_RECEIVED`.
- A new bundled library must also be added to `runs { configureEach { dependencies } }`, or NeoForge can't find it in development.
- NeoGradle overwrites a run's classpath set in `configureEach`. Set it in `doFirst`.
- Sodium's NeoForge POM lists Forgified Fabric API modules that don't resolve. They are excluded, as the jar contains them.

### Screens and input
- Screens poll the shift key, so modifiers on a simulated click do nothing. `VirtualMouseState` sets a flag that
  `InputConstantsMixin` reads.
- Chat works out mouse positions in both `screenToChatY` and `handleChatQueueClicked`. Shift both when chat moves.
- `EditBox.renderWidget` has three `isFocused()` calls: sprite, cursor, hint.
- NeoForge patches `AbstractWidget.mouseClicked` to call `onClick(DDI)`, so don't target `onClick`.
- Compat mixin configs use `defaultRequire: 0`, so a target that is gone fails silently. Check them against the mod jars.

### Drawing
- Blits don't enable blending, and flushing text or fills turns it off. Call `RenderSystem.enableBlend()` before anything translucent.
- Blits take no tint. Use `graphics.setColor(…)`, then reset it to 1, 1, 1, 1.
- Items draw at z 150, their decorations 200 above that, and tooltips at 400. Raise what goes over them, or start a stratum.
- Scissor applies when buffers flush, so flush custom vertices before the caller changes it.
- `Screen.render` draws the background. A screen layered over another must override `renderBackground`.
- Mob effect icons have their own atlas: `Minecraft.getMobEffectTextures()`.

### Contextual data
Main's JSON works unchanged. Unknown ids, tags and components never match, and one bad entry is skipped without the rest of its file.

- 1.21.1's codecs ignore unknown keys, so a predicate field it doesn't know always matches. Check every field that main adds.
- Don't use the vanilla `ItemPredicate`, `SlotsPredicate`, `EntityFlagsPredicate` or `MobEffectsPredicate.CODEC`. Use the
  `Client…` versions and `ClientPredicateUtils.MOB_EFFECTS_CODEC`.
- When shipped JSON checks for a component, tag or entity that 1.21.1 lacks but has in another form, add it to
  `LaterVersionContent`. Otherwise do nothing, and it is false. Renamed ids go in `PlaceholderLookupProvider.oldIds`.
- There is no saddle slot (`Saddleable.isSaddled()`), `Entity.getSlot` returns `SlotAccess.NULL` rather than null, and boats
  are one type with the wood in `Boat.getVariant()`.
- Text components in item components are JSON strings. `ItemComponentMatchers` reads main's form.
- `HolderSet.emptyNamed` throws when read.
- `DebugLog` needs `PlatformMainUtil.IMPL`, so using it while decoding breaks unit tests.

### Config
- `ConfigCompatibilityTest` and `DriverPacketsTest` compare with files written by main's own code. When main changes the schema,
  a setting, an action, a screen name or a packet, regenerate them from main with `src/test/main-fixtures-generator`, never by hand.
  The generator uses main's API, so fix it there when that changes.
- Screen names in configs are main's. When main renames a screen, `ScreenClassNamesTest` fails after regenerating: add it to
  `RENAMED_ON_MAIN`, or to `NOT_ON_MAIN` if main has no such screen.

### Drivers
- Buffers given to SDL must be direct. JNA reads from position to limit and does not move the position.
- Steam reports are little endian, haptic audio is in native order.
