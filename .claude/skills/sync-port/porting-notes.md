# Porting notes for 1.21.1

What someone merging main into this branch needs to know and could not easily work out from the code.
Keep only what will matter again. Correct or remove what is no longer true. "Decisions" are the maintainer's.

## Decisions

- 1.21.1 only, on Fabric and NeoForge, with a jar for each. Fabric runs in intermediary, so there is no universal jar.
- This branch holds plain 1.21.1 code. It keeps neither a 26.x form of the source nor main's build script.
- Config files are identical to main's in both directions.
- The API follows 1.21.1's conventions where Minecraft's differ.
- No conversion scripts.

## Dropped

The rule is in [SKILL.md](SKILL.md). Later changes to these on main have nothing to merge into:

- Bundle item selection (added to Minecraft in 1.21.2), `ItemSlotMouseAction` and everything built on it.
- `SlotWidgetMixin` and `SlotWidgetAccess` (slot widgets are 26.4).
- The AFK framerate limiter notification, preedit/IME keyboard callbacks, and aiming with the spear item.
- The `bundle_selected` slot. `selected_bundle_slot` is always false.
- The double-tap part of sprintfix, which vanilla 1.21.1 already handles. The underwater part is still needed.

- Client gametests: Fabric's API for them doesn't exist. The launch test replaces them, see "Verifying".
- The `publish-docs.yml` and `update-gamecontrollerdb.yml` workflows. Main runs both, and the database arrives by merging.

## Verifying

- `./gradlew build` builds both jars and runs the unit tests. `MixinApplyTest` only covers Fabric.
- The launch tests start the real client, apply every mixin, open Controlify's screens and play in a world with a virtual controller.
  They fail on any injector without a match, even an optional one, and on any error that mentions Controlify. Screenshots are in
  `versions/1.21.1/build/launchtest`. On Linux run them under `xvfb-run -a`.
  - `./gradlew :1.21.1:runFabricLaunchTest`
  - `./gradlew :1.21.1:prodFabricLaunchTest`, on the released jar with intermediary names
  - `./gradlew :1.21.1:runNeoforgeLaunchTest --no-configuration-cache`
- When a sync adds a feature with a screen or an in-game effect, extend `src/launchtest` where main would extend its gametests.
- Don't edit sources while a build runs.

## Differences from main

Everything here that is more than a mechanical change. Keep it complete: a merge must not undo these, and main's changes to the
same code may have to be repeated by hand.

### Behaviour
- Custom radial icons of type `model` must be an item id, because there is no `item_model` component. Unknown ids show a book.
- One invalid contextual fact or rule is skipped with an error. Main skips the pack's whole file.
- `selected_bundle_slot` and facts about later content are always false.
- `PlainTextWidget` ignores hover and click styles.
- Configs keep virtual mouse screens that can't be resolved. Main drops them.
- Return on the sign keyboard finishes the sign, and the sign moves up only as far as the keyboard covers it. This is main's
  own behaviour before 26.4.
- Vanilla's sprint threshold covers everything but swimming, so sprintfix only does that part.

### Classes that main doesn't have
- Standing in for vanilla or Java: `ScrollableLayout`, `SpriteWidget`, `CacheSlot`, `PlaceholderLookupProvider`,
  `RegistryContextSwapper`, `MemoryLayout`.
- Reading main's data: `ClientItemPredicate`, `ItemComponentMatchers`, `ClientEntityFlagsPredicate`, `ClientSlotsPredicate`,
  `LaterVersionContent`, `ScreenClassNames`.
- Mixins: `font/FontStringRenderOutputMixin` (no shadow on glyphs), `input/LocalPlayerMixin` (sprint), `input/MinecraftAccessor`,
  `patches/bookfocusfix` (the book screen clears its focus every frame).
- Fabric: `FabricReloadListener`.
- `PlatformClientUtil.canUseElytra`, since 1.21.1 only knows its own elytra item and modded ones need each loader's hook.

### API
- Only Minecraft's types differ: `Identifier` is `ResourceLocation`, `GuiGraphicsExtractor` is `GuiGraphics`, and `ItemInstance`
  is `ItemStack` in `ContextualStateSink`.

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
- `ScrollableLayout` is Controlify's own, in `impl/gui/components`. Keep that import. So is `SpriteWidget`, for a changing `ImageWidget`.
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

### Loaders
- Fabric: payloads use `PayloadTypeRegistry.playS2C()` and `playC2S()`, reload listeners `ResourceManagerHelper`, the HUD
  `HudRenderCallback`, and creative tabs the item group API (`getItemGroupsOnPage`, `getSelectedItemGroup`, `setSelectedItemGroup`).
- NeoForge: reload listeners use `RegisterClientReloadListenersEvent`, without an id, and the HUD `RegisterGuiLayersEvent`.
  Payload handlers go to `playToClient`, and `PacketDistributor.sendToServer` sends.
- FML 4: `FMLEnvironment.dist` and `production` are fields, and the mod list is `FMLLoader.getLoadingModList()`.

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
- The mixin service on NeoForge is called `ModLauncher`, not `FML`.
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
