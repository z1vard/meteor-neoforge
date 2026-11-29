# Changelog

## 0.5.8-neoforge — NeoForge 21.1.267 / Minecraft 1.21.1

Unofficial NeoForge port of Meteor Client `0.5.8`. This file lists the problems found and
fixed while porting the client, in the order they were found. The detailed log with
diagnostics is in [PORTING_NOTES.md](PORTING_NOTES.md).

### Port and build

- Sources migrated from Yarn to the official Mojang mappings (Loom `migrateMappings`), then
  moved into a NeoForge project (`net.neoforged.moddev`, NeoForge `21.1.267`, Java 21).
- NeoForge entry point (`@Mod`), mod id `meteorclient` (a dash is not allowed); the resource
  namespace and the config folder stay `meteor-client`.
- `neoforge.mods.toml`, mixin configs, and a 127-entry access transformer generated from the
  Fabric access widener.
- Fabric-only compat mixins (original Sodium, Lithium, Indigo, ViaFabricPlus) removed;
  Sodium 0.8 support was reimplemented separately (see below).
- The two Fabric ASM transformers were replaced with regular mixins:
  `GameRendererTransformer` → `GameRendererMixin` (Zoom FOV),
  `PacketInflaterTransformer` → `CompressionDecoderMixin` (AntiPacketKick).
- Baritone integration compiles against the official
  `baritone-unoptimized-neoforge-1.11.3.jar`: `compileOnly`, downloaded and SHA-256 pinned
  at build time, never bundled into the mod jar.

### Startup and world-join crashes

- **No `@PreInit`/`@PostInit` ran at all** (`PostProcessShaders.CHAMS is null`): `ReflectInit`
  used `org.reflections`, which cannot open ModLauncher's `union:` URLs, so the scan found
  zero classes. Rewritten without Reflections: classpath and `ModList` scanning,
  `Class.forName(..., false, loader)` + `getDeclaredMethods()`.
- **Init order**: `MeteorClient.init()` was called from `RegisterClientReloadListenersEvent`,
  which fires inside the `Minecraft` constructor, before resources and fonts are loaded.
  Moved to the first `ClientTickEvent.Post`, like the Fabric build.
- **Block model crash** (`ThreadLocal.get() is null` in `BlockModelRendererMixin`): NeoForge
  added wider `tesselateWithAO`/`tesselateWithoutAO` overloads, and the narrower ones are
  now one-line delegates, so the injection never ran and the alpha array stayed `null`.
  Moved to the 12-argument overloads and made the alpha lookup null-safe.
- **`@WrapOperation` crash on world join**: MixinExtras requires `Operation` to be the *last*
  parameter; the `SectionCompilerMixin` signature was fixed (the offline validator now
  checks this too).
- **Tooltip components**: `GuiGraphics.renderTooltip` no longer adds the data itself; the
  code moved to `ClientHooks.gatherTooltipComponents`. `DrawContextMixin` was removed and a
  `RegisterClientTooltipComponentFactoriesEvent` listener added instead.

### Mixins that silently did nothing

NeoForge adds wider overloads whose narrow versions only delegate, so hooks on the narrow
version never fire. Moved to the versions that are actually called:

- `BlockRenderManagerMixin` → 6-argument `renderBreakingTexture`
  (`NoRender.noBlockBreakOverlay`, `BreakIndicators`);
- `ArmorFeatureRendererMixin` → 12-argument `renderArmorPiece` (`NoRender.noArmor`);
- `InGameHudMixin` → `renderSelectedItemName(GuiGraphics, int)` (`NoRender.noHeldItemName`);
- `GameRendererMixin.onRenderWorld`: the `tickDelta` local no longer exists (partial tick
  comes from `DeltaTracker`); switched to `getGameTimeDeltaPartialTick(true)` and
  MixinExtras `@Local`;
- `MinecraftClientMixin.onDoItemUseHand`: `LocalCapture.CAPTURE_FAILHARD` expected five
  locals that are not in the LVT of `startUseItem`; switched to `@Local ItemStack`.

### Modules

- **Zoom** did nothing: the FOV event was created but never posted to the event bus. Fixed,
  and the FOV hook now matches the old transformer (the hand is not scaled).
- **Xray** did nothing: NeoForge selects chunk layers through
  `BakedModel.getRenderTypes(...)` inside `SectionCompiler`, not through
  `ItemBlockRenderTypes`, so the old `RenderLayersMixin` was never consulted. Added
  `SectionCompilerMixin` (0 < alpha < 255 → translucent layer, alpha 0 → skip tessellation)
  and a `renderLiquid` hook so water and lava disappear as well.
- **Auras "not working"**: NeoForge sends only `ClientboundCustomSetTimePayload` (the vanilla
  time packet is skipped when the client advertises the channel), so `TickRate` never
  updated, `getTickRate()` returned `NaN`, and `pause-on-lag` blocked every tick of
  `KillAura`, `CrystalAura` and `HighwayBuilder`. Added `utils/network/TimePackets`;
  `getTickRate()` falls back to 20 when there are no measurements.
- **Bed Aura** placed beds but never detonated them: it used the off-hand, and since 1.21 a
  bed only explodes when used with the main hand (`BedBlock.useWithoutItem`). Switched to
  `MAIN_HAND`.
- **GUI toggles** now print "Toggled … on/off". Upstream only prints for keybinds and
  `/toggle`, which made the `Chat Feedback` setting look broken.
- **Freecam** did not rotate the camera and WASD moved in the wrong direction: NeoForge calls
  the three-argument `Camera.setRotation(FFF)` in `Camera.setup`, so the old hook on
  `setRotation(FF)` never ran. The rotation is now applied in `Camera.setup` TAIL.

### Sodium 0.8 and Iris 1.8

- **Xray with Sodium**: Sodium builds chunk meshes from its own `LevelSlice` snapshot, so
  none of the vanilla rendering hooks run. Added `meteor-client-sodium.mixins.json` with a
  string-targeted `SodiumLevelSliceMixin` (`getBlockState` → air for hidden blocks,
  `getBrightness` → 15). `SodiumMixinPlugin` never loads Sodium classes (doing so caused
  `MixinTargetAlreadyLoadedException`), and the config is `required: false`.
- **Chams/ESP with Iris**: the passes are skipped during Iris' shadow pass, so the shadow
  map is not polluted.
- **Chams/ESP ghost entities with Iris**: `OutlineBufferSource` writes a normal copy of every
  entity next to the outline copy. That copy went into the shared buffer source captured at
  init; under Iris the getter is swapped for its own deferred source, so the captured buffer
  was never flushed after the entity pass and was drained later by the first-person hand —
  drawing textured entity ghosts at the hand's transform. The delegate is now a
  `DiscardingBufferSource` that drops the unused copy.
- **Chams/ESP invisible with a shader pack**: Iris renders the level into its own targets and
  only writes the final image into the main render target at the end of
  `LevelRenderer.renderLevel` (`finalizeLevelRendering()`), so the fullscreen quad drawn
  during the level was overwritten by its final pass. The pass is now split:
  `captureSilhouette()` during the level, `drawEffect()` right after the level has been
  composited (before the first-person hand and the HUD). The framebuffer and viewport that
  were bound during the capture are restored so the rest of the level render keeps going
  into Iris' target.

### Known limitations

- Addons are not supported: Fabric's `meteor` entrypoint mechanism does not exist on
  NeoForge.
- Baritone is optional and not bundled; Baritone-dependent features need it installed.
- With Sodium, Xray removes hidden blocks instead of drawing them with the configured
  opacity.
- `Fullbright`'s `Luminance` mode only affects vanilla chunk meshes; use `Gamma` with Sodium.
- Most modules were not individually tested.
