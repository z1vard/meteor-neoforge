# PORTING_NOTES — Meteor Client 0.5.8 → NeoForge 21.1.x (MC 1.21.1)

Неофициальный порт. Исходная база: официальный репозиторий MeteorDevelopment/meteor-client,
тег `v0.5.8`, коммит `37c5c5c`. Jar не декомпилировался.

- Целевая платформа: NeoForge `21.1.267`, Minecraft `1.21.1`, Java 21.
- Маппинги: официальные Mojang (`net.minecraft:mappings:1.21.1`), не Yarn.
- Mod id / версия: `meteorclient` / `0.5.8` (namespace ресурсов и папка конфигов
  остались `meteor-client` — NeoForge запрещает дефис в modId).
- Лицензия: GPL-3.0 (`LICENSE` в корне).

> Каталог `_port/` — локальная рабочая папка с инструментами переноса
> (`MixinCheck`, `AuditOverloads`, `AwToAt`, ремаппер и временные jar). В
> репозиторий она не входит и в сборке не участвует.

---

## 1. Что уже сделано (по этапам и файлам)

### Этап 1. Перенос исходников и маппингов

- Исходники (900 `.java`) и ресурсы (48 файлов) перенесены в
  `src/main/java` и `src/main/resources`.
- Yarn → Mojang выполнен через Loom `migrateMappings` (Mercury) в рабочей копии
  `_port\migrate-src` (вне репозитория), затем исходники скопированы в проект.
  `remapJar`/бинарый ремап чужого jar не использовался.
- Удалены Fabric-only compat-пакеты и их конфиги (Sodium позже написан заново
  под 0.8, см. Этап 11):
  - `mixin/sodium` (6 файлов) + `meteor-client-sodium.mixins.json`
  - `mixin/lithium` (2 файла) + `meteor-client-lithium.mixins.json`
  - `mixin/indigo` (2 файла) + `meteor-client-indigo.mixins.json`
  - `mixin/viafabricplus` (1 файл) + `meteor-client-viafabricplus.mixins.json`
  - `fabric.mod.json`, `meteor-client.accesswidener`
- Сохранён `mixin/baritone/ComeCommandMixin.java` ( требует Baritone в classpath).

### Этап 2. Каркас NeoForge

- `build.gradle`
  - плагины: `java`, `net.neoforged.moddev 2.0.148`;
  - `neoForge { version = 21.1.267; validateAccessTransformers = true; runs { client } }`;
  - `options.release = 21`, UTF-8;
  - `jarJar` для 7 библиотек: orbit, starscript, discord-ipc, reflections,
    netty-handler-proxy, netty-codec-socks, WaybackAuthLib;
  - Baritone подключён как `compileOnly files('libs/baritone-1.21-SNAPSHOT-mojmap.jar')`.
- `settings.gradle`, `gradle.properties` (neoforge/mc/mod версии, зависимости),
  Gradle wrapper 9.1.0.
- `src/main/resources/META-INF/neoforge.mods.toml`
  - `modLoader = javafml`, `license = GPL-3.0`;
  - `side = CLIENT`, зависимости `neoforge [21.1.0,)`, `minecraft [1.21.1,1.21.2)`;
  - `[[mixins]] config = "meteor-client.mixins.json"`.
- `src/main/resources/meteor-client.mixins.json`
  - 182 клиентских миксина, `required: true`, `compatibilityLevel: JAVA_21`;
  - без `plugin` и без `refmap` (NeoForge работает на официальных именах).
- `src/main/resources/META-INF/accesstransformer.cfg`
  - 127 записей, сгенерированы утилитой `_port/tools/src/AwToAt.java`
    (Yarn AW → AT, ремап имён/дескрипторов, разрешение иерархии, проверка по
    `mc-named.jar`);
  - учтены переопределения расширяемых методов (иначе NeoForge AT-валидация
    падает); bridge/synthetic методы пропущены.

### Этап 3. Замена Fabric API / entrypoints

- `meteordevelopment/meteorclient/MeteorClient.java` — переписан вход:
  - `@Mod(MOD_ID)` + конструктор с `net.neoforged.bus.api.IEventBus`;
  - `MOD_ID`, `NAME`, `VERSION` из `ModList` (fallback `0.5.8`), `DEV_BUILD = ""`;
  - `MOD_ID = "meteorclient"` (валидный NeoForge id), отдельная константа
    `NAMESPACE = "meteor-client"` для `ResourceLocation`/путей к ресурсам;
  - `FOLDER = FMLPaths.GAMEDIR.get().resolve(NAMESPACE)`;
  - проверка `FMLEnvironment.dist == Dist.CLIENT`;
  - инициализация через `RegisterClientReloadListenersEvent` (событие приходит
    внутри конструктора `Minecraft`) + `ClientTickEvent.Post` как fallback,
    защита `synchronized` + флаг `initialized`;
  - сохранены `INSTANCE`, `ADDON`, `mc`, `EVENT_BUS`, `LOG` и все прежние
    обработчики событий.
- `addons/AddonManager.java` — заглушка: регистрируется только псевдо-аддон
  Meteor (`Meteor Client`, авторы `MineGame159, squidoodly, seasnail`,
  цвет `145,61,226`); сканирование Fabric-entrypoint «meteor» удалено.
- `mixin/MinecraftClientMixin.java` — в `@Inject(method = "<init>", at = TAIL)`
  вызывается `MeteorClient.init()`.
- Удалены (заменены миксинами, т.к. в NeoForge нет `IClassTransformer`):
  - `MixinPlugin.java`
  - `asm/Asm.java`, `asm/AsmTransformer.java`, `asm/Descriptor.java`,
    `asm/FieldInfo.java`, `asm/MethodInfo.java`
  - `asm/transformers/GameRendererTransformer.java`
  - `asm/transformers/PacketInflaterTransformer.java`
- `mixin/GameRendererMixin.java` — Zoom FOV:
  - добавлен `@Shadow private boolean panoramicMode`;
  - `@ModifyReturnValue(method = "getFov", at = RETURN)` возвращает
    `GetFovEvent.get(original).fov` только если `useFovSetting || panoramicMode`
    (повторяет поведение старого ASM-трансформера).
- `mixin/CompressionDecoderMixin.java` — новый, заменяет
  `PacketInflaterTransformer` (AntiPacketKick):
  - MixinExtras `@WrapMethod(method = "decode")`;
  - `@Shadow private boolean validateDecompressed`;
  - читает VarInt размера, при `size > MAXIMUM_UNCOMPRESSED_LENGTH` и активном
    `AntiPacketKick` временно ставит `validateDecompressed = false` вокруг
    `original.call(...)`, затем восстанавливает.
- `systems/modules/render/WallHack.java`, `Xray.java` — убраны
  `MixinPlugin.isSodiumPresent` / `isIrisPresent` и импорты Iris API (на тот
  момент Sodium/Iris не поддерживались); проверки прозрачности сведены к
  значениям настроек. Позже поддержка Sodium/Iris возвращена без жёстких
  зависимостей — см. Этап 11.
- `utils/ReflectInit`, `GL.getTracker` — вызовы, завязанные на FabricLoader/
  MappingResolver, заменены рефлексией/обычными проверками.

### Этап 4. Доведение компиляции (Mojang-имена и API 1.21.1)

Изменённые относительно `migrate-src` файлы (15 изменённых + 1 новый + 8 удалённых):

| Файл | Что сделано |
|---|---|
| `MeteorClient.java` | NeoForge `@Mod`, `ModList`, `FMLPaths`, dist-check, init |
| `addons/AddonManager.java` | заглушка без Fabric entrypoints |
| `mixin/GameRendererMixin.java` | FOV-хук вместо ASM |
| `mixin/MinecraftClientMixin.java` | вызов `MeteorClient.init()` |
| `mixin/SlotMixin.java` | убран дублирующий `@Shadow private int index` (поле уже объявлено) |
| `mixin/CompressionDecoderMixin.java` | **новый**, AntiPacketKick |
| `systems/modules/Modules.java` | `Registry`: `getId→getKey`, `getKey→getResourceKey`, `getRawId→getId`; `new Timer()` → FQN (конфликт с `java.util.Timer`) |
| `utils/network/PacketUtils.java` | те же переименования `Registry` |
| `settings/StorageBlockListSetting.java` | те же переименования; снят `@Override` с `createEntry` |
| `utils/entity/ProjectileEntitySimulator.java` | `getItemUseTime→getTicksUsingItem`, `BowItem.getPullProgress→getPowerForTime(int)`, `ChargedProjectilesComponent→ChargedProjectiles`, `DataComponentTypes→DataComponents`, `EnderPearlItem→EnderpearlItem` |
| `systems/modules/misc/Notifier.java` | `PlayerListS2CPacket→ClientboundPlayerInfoUpdatePacket`, `PlayerRemoveS2CPacket→ClientboundPlayerInfoRemovePacket`, `EntityStatusS2CPacket→ClientboundEntityEventPacket`, `getUuid→getUUID`, `Formatting→ChatFormatting`, `mc.world→mc.level` |
| `systems/modules/combat/HoleFiller.java` | `getEntities(null,…)` → `(Entity) null` (устранена неоднозначность перегрузок), добавлен импорт `Entity` |
| `systems/modules/combat/Surround.java` | то же |
| `systems/modules/render/WallHack.java` | удалены проверки Sodium/Iris (Sodium обрабатывается отдельными миксинами) |
| `systems/modules/render/Xray.java` | удалены проверки Sodium/Iris; в GUI добавлено предупреждение о Sodium |

Удалены: `MixinPlugin.java`, `asm/*` (6 файлов), `asm/transformers/*` (2 файла).

### Этап 5. Baritone

- Официальный артефакт `meteordevelopment:baritone:1.21-SNAPSHOT` приходит с
  intermediary/Yarn-именами и напрямую не компилируется (`class_2338` и т.п.).
- Взят Yarn-ремапленный jar из loom-кэша:
  `_port/migrate-src/.gradle/loom-cache/remapped_mods/.../baritone-1.21-SNAPSHOT.jar`.
- Переименован в Mojang-имена через `tiny-remapper 0.10.3` и
  `_port/out/yarn2moj.tiny` (`named → mojmap`), classpath — merged MC jar.
- Результат: `libs/baritone-1.21-SNAPSHOT-mojmap.jar` (~1.63 MB).
- `build.gradle`: `compileOnly files('libs/baritone-1.21-SNAPSHOT-mojmap.jar')`
  (вместо maven-зависимости). Baritone не шипается в jar.
- **Актуальная схема (см. Этап 10):** этот локально ремапленный jar больше не
  нужен. `build.gradle` сам скачивает официальный
  `baritone-unoptimized-neoforge-1.11.3.jar` (он уже на Mojang-именах) в
  `libs/` и использует его как `compileOnly`; `libs/*.jar` в `.gitignore`.
- `BaritoneUtils.IS_AVAILABLE` выставляется в `PathManagers.init()` рефлексией,
  если `baritone.api.BaritoneAPI` есть в runtime.

---

### Этап 6. Починка миксинов под 1.21.1

- Написан офлайн-валидатор `_port/tools/src/MixinCheck.java` (ASM), который
  сверяет миксины с named-jar (`neoforge-21.1.267-merged.jar`):
  целевые классы, селекторы `method = "..."`, `@At target`, `@Shadow`,
  `@Accessor`/`@Invoker`, а также **наличие `@At`-цели в байткоде указанного
  метода** (это ловит `Critical injection failure`, которое компилятор не видит).
- Yarn→Mojmap замены сделаны не на глаз: валидатор берёт `yarn2moj.tiny`
  (Tiny v2 `named → mojmap`) и подбирает имя по владельцу, дескриптору и
  иерархии. Автоматически применены 93 уникальные замены в 43 миксинах
  (например `drawTooltip→renderTooltip`, `isSneaking→isShiftKeyDown`,
  `getVelocity→getFlow`, `addMessage→addMessageToQueue`,
  `drawTextWithShadow→drawString`, `setupTerrain→setupRender`).
- Вручную исправлено:
  - `CapabilityTrackerMixin` — цель `GlStateManager$b` → `GlStateManager$BooleanState`,
    `b` → `enabled`, `a(Z)V` → `setEnabled(Z)V`;
  - `VertexBufferMixin` — `uploadIndexBuffer` теперь возвращает
    `RenderSystem$AutoStorageIndexBuffer` (было `ShapeIndexBuffer`);
  - `ClientWorldMixin` — `@Shadow getEntityById` → `getEntity`;
  - `TitleScreenMixin` — `GuiGraphics.drawString` больше не вызывается напрямую
    из `TitleScreen.render` (версия рисуется через NeoForge `ClientHooks`),
    точка впрыска перенесена на `@At("HEAD")`.
  - `YggdrasilMinecraftSessionServiceAccessor` оставлен без изменений: класс и
    `protected`-конструктор `(ServicesKeySet, Proxy, Environment)` присутствуют
    в authlib 6.0.54; валидатор просто не видит библиотеки вне MC-jar.
- Итог: **0 проблем** на 182 миксинах (916 проверок). Повторный прогон:
  ```powershell
  java -cp "_port\tools\classes;_port\tools\asm-9.7.1.jar" MixinCheck `
    build\libs\meteor-client-0.5.8-neoforge.jar `
    build\moddev\artifacts\neoforge-21.1.267-merged.jar `
    _port\mixincheck.txt _port\out\yarn2moj.tiny
  ```

### Этап 7. Починка runtime-ошибок (1.21.1)

- `DrawContextMixin` удалён: в 1.21.1 код `GuiGraphics.renderTooltip`, который
  добавлял `MeteorTooltipData` в список компонентов, переехал в
  `net.neoforged.neoforge.client.ClientHooks.gatherTooltipComponents`, поэтому
  миксин в `Optional.ifPresent` больше не срабатывал. Вместо него в
  `MeteorClient` добавлен слушатель
  `RegisterClientTooltipComponentFactoriesEvent`: для каждого
  `*TooltipComponent` регистрируется фабрика `MeteorTooltipData::getComponent`
  (компоненты реализуют и `TooltipComponent`, и `ClientTooltipComponent`).
  Миксин убран из `meteor-client.mixins.json`.
- `GameRendererMixin.onRenderWorld`: в `renderLevel` больше нет локальной
  `float tickDelta` (частичный тик теперь берётся из `DeltaTracker`), из-за чего
  `@Local(ordinal = 1) float` не разрешался. Параметр убран, значение берётся
  как `tickCounter.getGameTimeDeltaPartialTick(true)`; `locals = LocalCapture`
  удалён, остались `@Local`-аннотации MixinExtras.
- `MinecraftClientMixin.onDoItemUseHand`: `LocalCapture.CAPTURE_FAILHARD`
  ожидал 5 захваченных локальных (`InteractionHand[]`, `int`, `int`,
  `InteractionHand`, `ItemStack`), но в Mojmap-байткоде `startUseItem` слоты
  1–3 (массив/длина/индекс цикла) отсутствуют в LVT — остаются только
  `hand`, `inputEvent`, `itemStack`. Хендлер переведён на `@Local ItemStack`.
- Остальные `LocalCapture`-впрыски (ChatHud, ChatInputSuggestor,
  DisconnectedScreen, EntityRenderDispatcher, FireworksSparkParticle) сверены
  с LVT целевых методов вручную — сигнатуры совпадают.
- Проверены все `@Local`/`LocalIntRef`/`LocalRef` (ChatHud, PlayerListHud,
  SoundSystem, WorldRenderer, GameRenderer). `@Local(ordinal = …)` считает и
  аргументы метода, поэтому в `PlayerTabOverlay.render` (есть `int width`)
  `ordinal = 5`/`6` по-прежнему указывают на `k2`/`l2` (строки/столбцы) —
  менять не нужно.
- Проверены ординалы `@At` у `@ModifyArgs`/`@Redirect`/`@ModifyConstant`/
  `@ModifyVariable` (LivingEntityRenderer, EndCrystal, PlayerRenderer,
  InGameHud, MultiPlayerGameMode, LocalPlayer.aiStep, BlockItem, LevelRenderer
  `getLightColor`, ModelBlockRenderer, BossHealthOverlay, SignRenderer,
  PlayerTabOverlay): количество подходящих инструкций достаточно.
- Повторная сборка: **BUILD SUCCESSFUL**, валидатор: **0 проблем**
  на 181 миксине (1147 проверок).
- **Главная причина падения `PostProcessShaders.CHAMS is null`:** `ReflectInit`
  использовал `org.reflections`, а тот не умеет открывать `union:`-URL
  ModLauncher'а (`ReflectionsException: Could not open url connection`,
  `NoSuchFileException: /`). Скан возвращал 0 классов, поэтому **ни один**
  `@PreInit`/`@PostInit` не выполнялся. `ReflectInit` переписан без Reflections:
  имена классов берутся из classpath (`file:`/`jar:` — dev) и из
  `ModList.get().getModFiles()` → `IModFile.getFilePath()` (production),
  классы загружаются через `Class.forName(..., false, loader)` и проверяются
  `getDeclaredMethods()`. Порядок зависимостей `@PreInit(dependencies = …)`
  сохранён.
- `MeteorClient.init()` больше не вызывается из
  `RegisterClientReloadListenersEvent` (событие приходит внутри конструктора
  `Minecraft`, до загрузки ресурсов/шрифтов) — инициализация идёт на первом
  `ClientTickEvent.Post`, как в Fabric-версии после конструктора клиента.
- Сборка: **BUILD SUCCESSFUL**, валидатор: **0 проблем** на 181 миксине
  (1147 проверок).

### Этап 8. Runtime, раунд 2: NeoForge-перегрузки, которые только делегируют

- Запуск подтвердил инициализацию: в логе есть `Initializing Meteor Client`,
  `Found 64 font families.`, `Path Manager: none`, `Loaded in 19 milliseconds`;
  падения `PostProcessShaders.CHAMS is null` больше нет.
- Новый краш: `Tesselating block model` →
  `NullPointerException: ... ThreadLocal.get() is null` в
  `BlockModelRendererMixin.renderQuad_modifyAlpha`. Причина: NeoForge добавил
  перегрузки `tesselateWithAO`/`tesselateWithoutAO(..., ModelData, RenderType)`,
  а 10-аргументные методы стали однострочными делегатами. Рендерер
  (`tesselateBlock` → `LightPipelineAwareModelBlockRenderer`) вызывает
  12-аргументную версию напрямую, поэтому `@Inject` в 10-аргументную не
  срабатывал, `alphas` не выставлялся, и `@ModifyConstant` в `putQuadData`
  разыменовывал `null`. Инъекция перенесена на 12-аргументные перегрузки,
  чтение alpha сделано null-safe.
- Тот же паттерн найден ещё в трёх местах (функциональные баги, не краши):
  - `BlockRenderManagerMixin`: `LevelRenderer` вызывает
    `renderBreakingTexture(..., ModelData)` — миксин переведён на 6-аргументную
    перегрузку (`NoRender.noBlockBreakOverlay`, `BreakIndicators`);
  - `ArmorFeatureRendererMixin`: `HumanoidArmorLayer.render` вызывает
    `renderArmorPiece(..., FFFFFF)` — переведён на 12-параметрическую версию
    (`NoRender.noArmor`);
  - `InGameHudMixin`: `maybeRenderSelectedItemName` вызывает
    `renderSelectedItemName(GuiGraphics, int)` — 1-аргументная версия в игре не
    используется (`NoRender.noHeldItemName`).
- Проверены и оставлены как есть (совпадает с Fabric-версией):
  `ClientConnectionMixin.send(Packet, PacketSendListener)` — единственный прямой
  вызов 3-аргументной версии находится в серверном
  `ServerCommonPacketListenerImpl`; `LivingEntityMixin.swing(InteractionHand)` —
  прямых вызовов `swing(hand, boolean)` в байткоде нет.
- Новый офлайн-инструмент `_port/tools/src/AuditOverloads.java` (ASM): находит
  в миксинах селекторы, у которых в целевом классе есть более широкая
  перегрузка, а узкая лишь делегирует ей, и считает прямые вызовы широкой
  версии.
  ```powershell
  java -cp "_port\tools\classes;_port\tools\asm-9.7.1.jar" AuditOverloads `
    build\moddev\artifacts\neoforge-21.1.267-merged.jar `
    src\main\java\meteordevelopment\meteorclient\mixin `
    _port\overloads.txt
  ```
  Текущий результат: 359 селекторов, 89 с дескриптором, 2 предупреждения
  (оба — известные безопасные случаи выше).
- Сборка: **BUILD SUCCESSFUL**; валидатор: **0 проблем** (181 миксин,
  1147 проверок). jar: 3 497 218 байт, SHA256 `A18672E2…`, коммиты
  `bb3285a`, `f3160ec`.

### Этап 9. Zoom и Xray: миксины, которые молча не срабатывали

- **Zoom.** `GameRendererMixin.meteor$modifyFov` создавал `GetFovEvent`, но не
  отправлял его в шину — `MeteorClient.EVENT_BUS.post(...)` отсутствовал, поэтому
  `Zoom.onGetFov` не вызывался ни разу. Исправлено:
  `return MeteorClient.EVENT_BUS.post(GetFovEvent.get(original)).fov;`, условие
  заменено на `if (!useFovSetting) return original;` (как в исходном
  `GameRendererTransformer`: рука не масштабируется).
- **Xray.** NeoForge выбирает слои чанка не через
  `ItemBlockRenderTypes.getChunkRenderType(BlockState)` (этот метод остался только
  для движущихся блоков/жидкостей), а через
  `BakedModel.getRenderTypes(BlockState, RandomSource, ModelData)` в
  `SectionCompiler.compile`. `SimpleBakedModel`/`WeightedBakedModel`
  переопределяют метод и возвращают заранее посчитанный `ChunkRenderTypeSet`
  (для обычных блоков — `SOLID`), поэтому `RenderLayersMixin` на них не влиял.
  Solid-слой игнорирует vertex alpha, из-за чего скрытые блоки рисовались как
  обычные (только с отсечёнными гранями). Добавлен `SectionCompilerMixin`
  (`@WrapOperation` на вызов `getRenderTypes`): если
  `0 < alpha < 255`, возвращается `ChunkRenderTypeSet.of(RenderType.translucent())`.
  `alpha == 0` по-прежнему полностью отменяет тесселяцию в
  `BlockModelRendererMixin`.
- Валидатор: **182 миксина, 1151 проверка, 0 проблем**. jar 3 498 584 байта,
  SHA256 `8D9FA009…`, коммит `8077584`.
- **Краш при входе в мир (коммит `3a8ae0d`).** `SectionCompilerMixin` компилировался
  нормально, но падал в рантайме:
  `InvalidInjectionException: @WrapOperation operation wrapper ... has an invalid
  signature. Found unexpected argument type Operation at index 0`. MixinExtras
  требует, чтобы `Operation` шёл **после** аргументов перехватываемого вызова
  (у `@Inject`-стиля `CallbackInfo` — наоборот, в конце, и это сбивает).
  Падение происходило не при старте, а при первом `SectionCompiler.<init>` —
  то есть при загрузке/входе в мир. Сигнатура исправлена:
  `(BakedModel, BlockState, RandomSource, ModelData, Operation<ChunkRenderTypeSet>)`.
- **Валидатор научен ловить это.** `MixinCheck` теперь для каждого
  `@WrapOperation` берёт дескриптор цели из `@At.target` и требует, чтобы
  `Operation` стоял ровно после аргументов цели (+1 на ресивер, если целевой
  метод не `static`); параметры до него должны совпадать с типом цели. Это
  дало 1155 проверок вместо 1151. Раньше валидатор смотрел только на
  существование цели, поэтому такой краш проходил мимо него.
- Итог: jar 3 498 584 байта, SHA256 `BE143FB0…`, валидатор
  **182 / 1155 / 0**.
- **Вода/лава в Xray (коммит `3bce5a6`).** Жидкости не являются block model:
  `SectionCompiler.compile` рисует их через
  `BlockRenderDispatcher.renderLiquid(...)`, поэтому ни альфа-трюк, ни подмена
  `ChunkRenderTypeSet` до них не доходят. В `SectionCompilerMixin` добавлен
  второй `@WrapOperation` на `renderLiquid`: если Xray активен и блок жидкости
  не в вайтлисте, вызов пропускается — вода и лава исчезают.
- **Диагностика аур (временная, удалена в `916ecd3`).** В `KillAura.onTick` и
  `CrystalAura` на время поиска причины добавлялись INFO-логи
  `[KA-DIAG]`/`[CA-DIAG]` с причиной раннего выхода и значениями гейтов.
  Именно они показали `pause-on-lag | tickRate=NaN sinceTick=84…`. После
  подтверждения, что KillAura работает, диагностика убрана.
- Валидатор: **182 миксина, 1159 проверок, 0 проблем**.
- **Ауры «не работают»: NeoForge не шлёт `ClientboundSetTimePacket` (коммит
  `b479936`).** Диагностика показала `pause-on-lag | tickRate=NaN sinceTick=84…`
  и растущий `sinceTick`: `TickRate` не получал ни одного обновления времени.
  Причина в `MinecraftServer.synchronizeTime`: NeoForge собирает и
  `ClientboundSetTimePacket`, и `ClientboundCustomSetTimePayload`, но отправляет
  **только payload**, если у клиента есть канал (`ServerGamePacketListenerImpl.
  hasChannel(TYPE)`), а NeoForge-клиент его всегда объявляет. Итог:
  `TickRate.timeLastTimeUpdate` оставался `-1`, `getTimeSinceLastTick()` рос без
  предела, `getTickRate()` возвращал `0/0 = NaN`, и `pause-on-lag` (по умолчанию
  включён) блокировал **каждый тик** у `KillAura`, `CrystalAura` и
  `HighwayBuilder`. Исправлено: новый `utils/network/TimePackets` распознаёт оба
  вида обновления времени; `TickRate` и `TimeChanger` переведены на него,
  `getTickRate()` при отсутствии замеров возвращает 20 вместо NaN.
- Заодно: GUI-переключение модулей в 0.5.8 **не** пишет в чат (сообщение шлют
  только бинд и `/toggle`) — отсутствие строки «Toggled … on» в логе не значит,
  что модуль не включился. В порте это изменено: GUI тоже пишет (см. ниже).
- **KillAura работает (подтверждено пользователем, `b479936`).** Остальные ауры
  не «сломаны» — у них нет целей. `Bed Aura`, `Anchor Aura`, `Auto Trap`,
  `Auto City` берут цель через `TargetUtils.getPlayerTarget`, а он жёстко
  отбрасывает всё, кроме игроков в `GameType.SURVIVAL` (`TargetUtils.java:57-64`).
  В одиночной игре на creative второй игрок не появится никогда, поэтому эти
  модули молчат по задумке апстрима. `CrystalAura` целей берёт из своего
  фильтра `entities` (по умолчанию `end_crystal`, `warden`, `player`, `wither`):
  чтобы она реагировала на мобов, их тип надо добавить в настройку.
  Диагностика в последнем прогоне это подтвердила: `[CA-DIAG] no-targets |
  gm=CREATIVE tickRate=19.9 sinceTick=0.015` — тик идёт, гейты пройдены, просто
  фильтр никого не нашёл.
- **Bed Aura ставила кровати, но не взрывала (исправлено).** `BedAura.breakBed`
  правой кнопкой бил по кровати **off-hand**'ом (`InteractionHand.OFF_HAND`).
  С 1.21 взрыв кровати живёт в `BedBlock.useWithoutItem`, а игра вызывает его
  только для **главной руки**: и в `MultiPlayerGameMode.performUseItemOn`
  (клиент), и в `ServerPlayerGameMode.useItemOn` (сервер) перед вызовом стоит
  условие `hand == InteractionHand.MAIN_HAND`, off-hand уходит в `PASS`.
  Поэтому пакет уходил, сервер его молча игнорировал, `breakPos` сбрасывался —
  и модуль ставил следующую кровать. Заменено на `MAIN_HAND` (это ровно то, что
  делает игрок руками: с кроватью в руке ПКМ по кровати её взрывает).
  Та же ловушка есть в `AnchorAura.breakAnchor` в ветке `anchor.isOffhand()` —
  якорь в офхенде не сдетонирует; обычный путь (якорь в хотбаре) использует
  `MAIN_HAND` и работает.
- **GUI-переключение теперь пишет «Toggled … on/off» (отклонение от апстрима).**
  В 0.5.8 `Module.toggle()` не отправляет сообщение, а `sendToggledMsg()` зовут
  только бинд и `/toggle`; клик по модулю в GUI молчал, из-за чего настройка
  `Chat Feedback` выглядела сломанной. Добавлен `sendToggledMsg()` в
  `WMeteorModule.onPressed` и в чекбокс `Active` на `ModuleScreen`.

---

Команда:

```powershell
$env:JAVA_HOME='<путь к JDK 21>'
cd meteor-neoforge
.\gradlew.bat --no-daemon build --console=plain
```

Результат: **BUILD SUCCESSFUL** (ошибок нет), хвост лога:

```
> Task :createMinecraftArtifacts UP-TO-DATE
> Task :compileJava UP-TO-DATE
> Task :processResources
> Task :classes
> Task :jarJar
> Task :jar
> Task :sourcesJar
> Task :assemble
> Task :compileTestJava NO-SOURCE
> Task :processTestResources NO-SOURCE
> Task :testClasses UP-TO-DATE
> Task :test NO-SOURCE
> Task :check UP-TO-DATE
> Task :build

BUILD SUCCESSFUL in 10s
6 actionable tasks: 4 executed, 2 up-to-date
```

Артефакты `build/libs/`:

- `meteor-client-0.5.8-neoforge.jar` — 3.33 MB, 1397 записей;
- `meteor-client-0.5.8-neoforge-sources.jar` — 1.68 MB.

В jar: `meteor-client.mixins.json`, `META-INF/neoforge.mods.toml`,
`META-INF/accesstransformer.cfg`, ресурсы и 7 библиотек в
`META-INF/jarjar/`.

**Что не проверено (не собирается/не запускалось):**

- `runClient` ни разу не запускался — каталога `run/` нет.
- Не проверено применение 182 миксинов в runtime.
- Не проверено применение AT в runtime (в dev — при компиляции, в проде —
  NeoForge применяет AT из jar).
- Не проверены GUI, шрифты, конфиги, HUD.
- `test` — NO-SOURCE (тестов в проекте нет).

---

### Этап 10. Baritone в runtime (NeoForge 1.21.1)

- Интеграция Meteor не зависит от сборки Baritone на этапе компиляции: в
  `PathManagers.init()` стоит `Class.forName("baritone.api.BaritoneAPI")`, и при
  наличии класса поднимается `BaritonePathManager`. Используются только
  `baritone.api.*` (проверено по `javap` на jar 1.11.3: `IBaritone.getLookBehavior/
  getPathingBehavior/getCustomGoalProcess/getMineProcess/getFollowProcess/
  getPathingControlManager/getInputOverrideHandler`, `Settings$Setting.value/
  defaultValue/getName`, `SettingsUtil.save/maybeCensor`, `PathingCommand(Goal,
  PathingCommandType)`, `IBaritoneProcess`, `Rotation.getYaw/getPitch`,
  `GoalGetToBlock`, `GoalXZ`).
- **Какой jar ставить.** Официальный релиз `v1.11.3` (MC 1.21/1.21.1, NeoForge)
  есть в трёх видах, и это не косметика:
  - `baritone-standalone-neoforge` и `baritone-api-neoforge` прогнаны через
    ProGuard — имена внутренних классов переименованы (`baritone/a.class`…),
    в `baritone/command/defaults/` остаётся только `FollowCommand`. API
    (`baritone.api.*`) цел, поэтому ауры путей и `Excavator` работают, но
    `ComeCommandMixin` (`/come` + Freecam) прицепиться не к чему.
  - `baritone-unoptimized-neoforge` **не** обфусцирован: 52 класса команд,
    `baritone.command.defaults.ComeCommand` на месте. Он и поставлен в инстанс.
  - Проверено, что `ComeCommand.execute` действительно вызывает
    `ICustomGoalProcess.setGoalAndPath(Goal)` — ровно то, что перехватывает
    `@ModifyArgs`.
- `BaritoneMixinPlugin` теперь проверяет не только наличие `BaritoneAPI`, но и
  наличие целевого класса `baritone.command.defaults.ComeCommand`: на
  обфусцированной сборке миксин пропускается вместо ошибки применения.
- `BaritoneAPI` инициализирует провайдера в своём static-блоке (рефлексия
  `new baritone.BaritoneProvider()`), поэтому `PathManagers` можно звать из
  `@PreInit` — порядок загрузки модов не важен.
- modId у Baritone — `baritoe` (опечатка апстрима, не наша), `neoforge.mods.toml`
  не объявляет зависимость от neoforge, только `minecraft [1.21,1.21.1]`.
  Миксины подключаются через манифест (`MixinConfigs: mixins.baritone.json`).

---

### Этап 11. Sodium 0.8 и Iris 1.8 (Xray и пост-процесс)

Пользователь играет с `sodium-neoforge-0.8.13` + `iris-neoforge-1.8.14-beta.1`
(+ `sodium-extra`), и после переноса всплыли три проблемы.

- **Xray с Sodium не работал вообще.** Sodium не использует ванильный
  `SectionCompiler` → `BlockModelRenderer`/`FluidRenderer` путь: он собирает
  меши чанков сам, из собственного снимка мира
  (`net.caffeinemc.mods.sodium.client.world.LevelSlice`), поэтому
  `SectionCompilerMixin`, `BlockModelRendererMixin`, `FluidRendererMixin` и
  `RenderLayersMixin` не выполняются ни разу. Порция `Xray.getAlpha`,
  зависевшая от Sodium/Iris, к тому же была вырезана при переносе.
- **Решение — отдельный конфиг `meteor-client-sodium.mixins.json`** с одним
  миксином `mixin/sodium/SodiumLevelSliceMixin`:
  - цель задана строкой `@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)`,
    поэтому Sodium не нужен ни на этапе компиляции, ни в зависимостях;
  - `@ModifyReturnValue` на `getBlockState(III)` возвращает
    `Blocks.AIR.defaultBlockState()` для блоков, скрытых Xray. Это убирает и
    сам блок, и его жидкость, и — так как соседние грани запрашиваются через
    тот же снимок — снимает отсечение орехов соседними блоками;
  - `@ModifyReturnValue` на `getBrightness(LightLayer, BlockPos)` возвращает
    15, чтобы орехи в неосвещённых пещерах не были чёрными силуэтами;
  - `SodiumMixinPlugin` проверяет наличие Sodium через `LoadingModList` (и, как
    запасной вариант, поиск ресурса `LevelSlice.class`), **не загружая классы**:
    `Class.forName` в плагине загружал `LevelSlice` до того, как Mixin готовил
    собственный конфиг Sodium, и клиент падал с
    `MixinTargetAlreadyLoadedException: ... LevelSlice was loaded too early`.
    Конфиг помечен `"required": false`, поэтому в худшем случае миксин просто не
    применится, а не уронит игру.
  - Ограничение: настраиваемая прозрачность (`opacity`) при Sodium не
    действует — Sodium решает сам, что рисовать, и скрытые блоки просто
    исчезают. В GUI `Xray` добавлено предупреждение через `ModList`.
- **Iris + шейдеры: артефакты Chams/ESP.** `ChamsShader`, `EntityOutlineShader`
  и `StorageOutlineShader` рисуют в собственный framebuffer и переключают
  `mc.getMainRenderTarget()`, что конфликтует с framebuffer'ами Iris (shadow
  map и пайплайн шейдерпака) — отсюда «висящие» куски чанков и гигантские
  тёмные фигуры на скриншотах. Добавлен `utils/misc/IrisCompat` — рефлексивный
  мост к публичному `net.irisshaders.iris.api.v0.IrisApi`
  (`isShaderPackInUse`, `isRenderingShadowPass`), без импортов Iris.
  `PostProcessShader.canRender()` возвращает `false` во время shadow pass
  шейдерпака, и все три шейдера проверяют его в `shouldDraw`.
- **Chams/ESP: «призраки» сущностей при Iris (коммит `2870371`).**
  `OutlineBufferSource.getBuffer()` пишет обычную (не контурную) копию сущности
  в делегат. Делегатом был `mc.renderBuffers().bufferSource()`, захваченный при
  инициализации — до того, как Iris подменяет геттер на
  `FullyBufferedMultiBufferSource`. Поэтому с Iris эта копия не сбрасывалась
  после прохода сущностей, а сливалась позже
  (`ItemInHandRenderer.renderHandsWithItems` → `bufferSource.endBatch()`) с
  матрицей руки — отсюда «летающие» сущности с обычной текстурой. Делегат
  заменён на `DiscardingBufferSource` (подкласс `MultiBufferSource.BufferSource`
  с no-op `VertexConsumer`), неиспользуемая копия просто отбрасывается.
- **Chams/ESP не работали при включённом шейдерпаке (коммит `5eaf5bb`).**
  Iris рендерит уровень в собственные target'ы и пишет финальную картинку в
  `mc.getMainRenderTarget()` только в конце `LevelRenderer.renderLevel`
  (`finalizeLevelRendering()`). Полноэкранный квад рисовался раньше, внутри
  `renderLevel`, и затирался финальным проходом Iris. Теперь проход разделён:
  `captureSilhouette()` сливает силуэт в свой framebuffer в прежнем месте, а
  `drawEffect()` вызывается из `GameRendererMixin` сразу после
  `LevelRenderer.renderLevel` — после композита Iris, но до руки и HUD. При
  захвате сохраняются и восстанавливаются привязанный framebuffer и viewport,
  чтобы остальной рендер уровня продолжал идти в target Iris.
- **Freecam не поворачивал камеру, а WASD ехали наоборот.** NeoForge заменил ванильный
  вызов `Camera.setRotation(FF)` в `Camera#setup` на трёхаргументный
  `setRotation(FFF)` (с roll); двухаргументный остался только в ветке сна. Старый
  хук на `setRotation(FF)` поэтому не срабатывал: мышь меняла `Freecam.yaw`, но
  камера продолжала смотреть по yaw игрока. Из-за этого при включении Freecam в
  виде от третьего лица «спереди» (`yaw += 180` в `onActivate`) направление
  движения оказывалось ровно противоположным картинке — W/S и A/D менялись
  местами. Теперь поворот применяется в `@Inject(TAIL)` метода `setup` через
  `setRotation(yaw, pitch)`, то есть не зависит от того, какую перегрузку
  использует NeoForge.
- **Не покрыто:** режим `Luminance` у `Fullbright` с Sodium (пересвечивает только
  ванильные меши; `Gamma` работает всегда), а также прозрачность Xray (см. выше).
- Валидатор: **183 миксина, 1161 проверка, 0 проблем** (миксин с не-MC целью
  пропускается с пометкой `skip non-mc target`). jar 3 508 138 байт,
  SHA256 `9A66D8B8…`.

---

## 3. Модули и миксины: что перенесено, что нет

### Модули

Файлы модулей (`systems/modules`), 198 `.java`:

| Категория | Файлов |
|---|---|
| combat | 28 |
| misc | 21 |
| movement | 44 |
| player | 28 |
| render | 47 |
| world | 26 |
| корневые (`Module`, `Modules`, `Category`, `Categories`) | 4 |

**Не перенесённых модулей нет** — присутствуют все модули v0.5.8.
Ограничения по поведению:

- `WallHack` / `Xray` — без прямых зависимостей от Sodium/Iris. При
  установленном Sodium Xray работает через отдельные миксины (Этап 11), но
  скрывает блоки полностью, а не с настраиваемой прозрачностью.
- Модули, использующие Baritone (`Excavator`, часть `LocateCommand`,
  pathing-модули), работают только если в runtime установлен Baritone.
- `ServerSpoof` сохраняет Fabric-бренд по умолчанию (`"fabric"` в списке
  значений) — это данные, а не зависимость.

### Миксины

- В `meteor-client.mixins.json`: **182** миксина (181 из оригинала + новый
  `CompressionDecoderMixin`).
- Отдельный конфиг `meteor-client-sodium.mixins.json` (**1** миксин,
  `SodiumLevelSliceMixin`), подключается через `[[mixins]]` в
  `neoforge.mods.toml`. Применяется только при наличии Sodium — плагин
  `mixin/sodium/SodiumMixinPlugin` проверяет класс
  `net.caffeinemc.mods.sodium.client.world.LevelSlice` в runtime.
- Отдельный конфиг `meteor-client-baritone.mixins.json` (**1** миксин,
  `ComeCommandMixin`), подключается через `[[mixins]]` в `neoforge.mods.toml`.
  Применяется только при наличии Baritone — плагин
  `mixin/BaritoneMixinPlugin` проверяет `baritone.api.BaritoneAPI` в runtime.
- Файлов в `mixin/`: **186** (182 + `ComeCommandMixin` + `BaritoneMixinPlugin`
  + `SodiumLevelSliceMixin` + `SodiumMixinPlugin`).

**Не перенесены:**

| Пакет | Файлов | Причина |
|---|---|---|
| `mixin/sodium` (исходный) | 6 | Fabric-версия; заменён новой реализацией под Sodium 0.8 (Этап 11) |
| `mixin/lithium` | 2 | Lithium не поддерживается |
| `mixin/indigo` | 2 | Indigo (Fabric renderer) не поддерживается |
| `mixin/viafabricplus` | 1 | ViaFabricPlus не поддерживается |

**Заменены:**

- `asm/transformers/GameRendererTransformer` → `GameRendererMixin` (FOV/Zoom);
- `asm/transformers/PacketInflaterTransformer` → `CompressionDecoderMixin`
  (AntiPacketKick).

---

## 4. Baritone и аддоны

### Baritone

- Версия API: `baritone_version=1.11.3` (в `gradle.properties`).
- Компиляция: `build.gradle` регистрирует задачу `downloadBaritone`, которая
  скачивает официальный `baritone-unoptimized-neoforge-1.11.3.jar` в `libs/`
  (проверка SHA-256) и подключает его как `compileOnly`. Jar в репозиторий не
  коммитится (`libs/*.jar` в `.gitignore`).
- Runtime: Baritone **не входит** в jar. `PathManagers.init()` рефлексией
  проверяет `baritone.api.BaritoneAPI`; если мод установлен — включает
  `BaritonePathManager`, иначе остаётся `NopPathManager`.
- `BaritoneUtils.IS_AVAILABLE` — флаг доступности.
- Runtime-jar: `baritone-unoptimized-neoforge-1.11.3.jar` (официальный релиз
  cabaletta/baritone для 1.21.1 NeoForge). Взят именно *unoptimized*, потому что
  `standalone`/`api-neoforge` обфусцированы ProGuard и в них нет
  `baritone.command.defaults.ComeCommand` — `/come` + Freecam тогда не работают.
  Подробности — Этап 10.
- `BaritoneMixinPlugin` применяет `ComeCommandMixin` только если целевой класс
  существует, поэтому обфусцированная сборка не ломает загрузку.
- Лицензия Baritone — LGPL-3.0; jar в `libs/` является официальным релизом
  cabaletta/baritone (не ремапится и не входит в поставку мода).

### Аддоны

- Fabric-механизм entrypoints (`FabricLoader.getEntrypointContainers("meteor", …)`)
  в NeoForge отсутствует.
- `AddonManager.init()` оставлен, но регистрирует только псевдо-аддон самого
  Meteor; внешние аддоны **не поддерживаются**.
- Следствия:
  - `MeteorAddon.commit = null`, поэтому `TitleScreenCredits` пропускает
    GitHub-проверку обновлений для базового аддона;
  - сторонние аддоны, собранные под Fabric, загружаться не будут.

---

## 5. Внешние серверы, к которым обращается код

Ничего не отключено — всё поведение оригинального Meteor сохранено.

| Адрес | Где | Что отправляется / получается |
|---|---|---|
| `https://meteorclient.com/api/capeowners` | `utils/network/Capes.java` | GET списка «UUID → имя плаща» (текстовые строки) |
| `https://meteorclient.com/api/capes` | `utils/network/Capes.java` | GET списка «имя плаща → URL текстуры» |
| URL текстур плащей с `meteorclient.com` | `utils/network/Capes.java` | GET PNG-текстуры |
| `https://meteorclient.com/api/online/ping` | `utils/network/OnlinePlayers.java` | POST без тела, раз в 5 минут (факт запуска клиента; IP виден серверу) |
| `https://meteorclient.com/api/online/leave` | `utils/network/OnlinePlayers.java` | POST без тела при shutdown |
| `https://meteorclient.com/api/stats` | `mixin/TitleScreenMixin.java` | GET, чтение поля `version` для проверки обновлений |
| `https://meteorclient.com/` | `TitleScreenMixin` | открытие в браузере по кнопке «обновиться» |
| `https://api.github.com/repos/%s/compare/%s...%s` | `gui/screens/CommitsScreen.java` | GET сравнения коммитов аддона (owner/commit/branch) |
| `https://api.github.com/repos/%s/branches/%s` | `utils/player/TitleScreenCredits.java` | GET последнего коммита ветки аддона |
| `https://github.com/...` | `CommitsScreen`, `TitleScreenCredits` | открытие страниц в браузере |
| `https://laby.net/api/v2/user/<uuid>/get-profile` | `commands/commands/NameHistoryCommand.java` | GET истории ников по UUID |
| `https://laby.net/@<name>` | `NameHistoryCommand` | открытие профиля в браузере |
| `https://api.mojang.com/users/profiles/minecraft/<name>` | `systems/friends/Friend.java` | GET UUID по нику при добавлении друга |
| `https://sessionserver.mojang.com/session/minecraft/profile/<uuid>` | `utils/render/PlayerHeadUtils.java`, `systems/modules/render/EntityOwner.java` | GET профиля (имя, скин) |
| `https://login.live.com/oauth20_authorize.srf` | `systems/accounts/MicrosoftLogin.java` | открытие окна Microsoft OAuth (client_id + redirect на `http://127.0.0.1:<port>`) |
| `https://login.live.com/oauth20_token.srf` | `MicrosoftLogin` | POST OAuth-токен (code/refresh_token) |
| `https://user.auth.xboxlive.com/user/authenticate` | `MicrosoftLogin` | POST Xbox Live auth (access token) |
| `https://xsts.auth.xboxlive.com/xsts/authorize` | `MicrosoftLogin` | POST XSTS (XBL token) |
| `https://api.minecraftservices.com/authentication/login_with_xbox` | `MicrosoftLogin` | POST обмена XSTS на Minecraft-токен |
| `https://api.minecraftservices.com/entitlements/mcstore` | `MicrosoftLogin` | GET проверки владения игрой |
| `https://api.minecraftservices.com/minecraft/profile` | `MicrosoftLogin` | GET профиля (UUID, имя) |
| `http://authserver.thealtening.com`, `http://sessionserver.thealtening.com` | `systems/accounts/types/TheAlteningAccount.java` | альтернативный вход TheAltening (по явному выбору пользователя) |

Особенности:

- `utils/network/Http.java` всегда ставит браузерный `User-Agent`
  (`Mozilla/5.0 … Chrome/112`), для GitHub может добавлять
  `Authorization: Bearer <token>`.
- Discord Rich Presence идёт не по HTTP, а через локальный IPC
  (`discord-ipc`), внешний сервер не задействован.
- Прокси-поддержка (`netty-handler-proxy`) — только если пользователь явно
  настроил прокси.

---

## 6. Что осталось сделать, по порядку

Статус: п.5 и п.7 выполнены; миксины прогнаны валидатором (0 проблем);
исправлены первые runtime-ошибки (Этап 7); п.1–4 и п.6 — ручное тестирование
в клиенте.

1. **Запустить `runClient`** и убедиться, что клиент стартует:
   - нет `Mixin apply failed` / `NoSuchMethodError`;
   - в логе есть `Initializing Meteor Client`, `Path Manager: …`;
   - создаётся каталог `run/meteor-client`.
2. **Проверить GUI**: открытие меню (Right Shift по умолчанию), вкладки,
   редактор HUD, настройки, сохранение/загрузка конфига, шрифты, темы.
3. **Проверить миксины и AT в runtime** — особое внимание:
   - `MinecraftClientMixin` (инициализация),
   - `GameRendererMixin` (Zoom),
   - `CompressionDecoderMixin` (AntiPacketKick),
   - `SlotMixin`, `PlayerRenderer` AT (`getArmPose`), `ModelPart` AT.
4. **Прогнать группы модулей** с перезапуском после каждой:
   - combat (CrystalAura, KillAura, Surround, AutoTotem, …),
   - movement (Flight, Speed, ElytraFly, Scaffold, …),
   - render (ESP, Xray, WallHack, Nametags, Chams, …),
   - world (Excavator, Nuker, VeinMiner, StashFinder, …),
   - player/misc (AutoTotem, InvUtils, Notifier, DiscordPresence, …).
   Чинить runtime-ошибки по логам; компиляция уже зелёная.
5. **Сделано.** `ComeCommandMixin` вынесен в отдельный конфиг
   `meteor-client-baritone.mixins.json` с плагином `BaritoneMixinPlugin`:
   миксин применяется только если `baritone.api.BaritoneAPI` есть в runtime,
   поэтому без Baritone клиент не падает. В `@Mixin` добавлен `remap = false`
   (Baritone не обфусцирован).
6. **Проверить работу с установленным Baritone** (если нужна поддержка):
   положить `baritone-1.21.x` (NeoForge-совместимый) в `mods`, убедиться, что
   `Path Manager: Baritone` и `Excavator`/`Locate` работают.
7. **Публикация** — выполнено:
   - `README.md` — unofficial notice, ссылка на оригинал, установка NeoForge
     21.1.x + jar в `mods`, сборка на JDK 21, предупреждение о банах,
     ограничения (аддоны не поддерживаются), раздел внешних вызовов;
   - `.gitignore` — `build/`, `.gradle/`, `run/`, `.idea/`, `out/`,
     `*.log`, `crash-reports/`, `hs_err_pid*`, `.vscode/`, `*.iml` и т.п.;
   - скан на персональные данные: локальные пути и имя пользователя из
     документации убраны, токенов/ключей/паролей в исходниках нет;
   - `git init`, `git add .`, `git commit -m "Initial commit: Meteor Client NeoForge port"`.
8. **Опционально**: реализовать NeoForge-аналог обнаружения аддонов
   (свой реестр/сервис-лоадер), если нужна поддержка аддонов.

---

## 7. Известные проблемы и опробованные решения

### Сработало

- **Yarn-остатки в миксинах**: офлайн-валидатор `MixinCheck` + `yarn2moj.tiny`
  дали точные замены по дескриптору вместо подбора «на глаз»; 71 исходная
  ошибка (и ещё ~120 скрытых в owner-less селекторах) сведены к нулю.
- **`@At` в несуществующих вызовах**: проверка «цель реально вызывается из
  указанного метода» нашла `TitleScreenMixin` (в 1.21.1 версия рисуется через
  NeoForge `ClientHooks`, а не `GuiGraphics.drawString`).
- **Yarn → Mojang**: Loom `migrateMappings` на официальные маппинги; исходники
  компилируются без Yarn-имён.
- **modId с дефисом**: NeoForge 21.1 валидирует id по `^[a-z][a-z0-9_]{1,63}$`
  и отвергает `meteor-client` («is not a valid mod file»). Mod id изменён на
  `meteorclient` в `neoforge.mods.toml`, `@Mod` и `build.gradle`; namespace
  ассетов и папка конфигов остались `meteor-client`.
- **AW → AT**: генератор `AwToAt` + валидация по `mc-named.jar`.
  NeoForge применяет AT к исходникам MC до перекомпиляции, поэтому пришлось
  расширять не только объявления, но и все переопределения расширяемых методов.
- **ASM-трансформеры → миксины**: в NeoForge нет `IClassTransformer`, поэтому
  FOV и AntiPacketKick переписаны на `@ModifyReturnValue` и
  MixinExtras `@WrapMethod`.
- **Инициализация клиента**: регистрация `RegisterClientReloadListenersEvent`
  из `@Mod`-конструктора (событие приходит внутри `Minecraft.<init>`) +
  `ClientTickEvent.Post` как страховка; повторный вход блокируется флагом.
- **Registry 1.21.1**: `getId(T) → getKey(T)`, `getKey(T) → getResourceKey(T)`,
  `getRawId(T) → getId(T)`; `createEntry` больше не переопределяется;
  `getRawId` в API отсутствует.
- **Baritone**: ремап Yarn-ремапленного jar в Mojang-имена через
  `tiny-remapper 0.10.3` + `yarn2moj.tiny`; после этого
  `BaritonePathManager`, `LocateCommand`, `Excavator`, `MeteorStarscript`
  компилируются.
- **Опциональный Baritone-миксин**: `ComeCommandMixin` вынесен в
  `meteor-client-baritone.mixins.json`, плагин `BaritoneMixinPlugin` проверяет
  наличие `baritone.api.BaritoneAPI` и иначе не применяет миксин — клиент
  работает и без Baritone.
- **`BowItem.getPullProgress`**: в 1.21.1 это `getPowerForTime(int)`
  (public static), заменено без аксессора.
- **`getEntities(null, …)`**: в 1.21.1 перегрузки неоднозначны — приведение
  `(Entity) null` в `HoleFiller` и `Surround`.
- **`Slot.index`**: поле интерфейса + `@Shadow` давали дубль — shadow удалён.
- **`Timer`**: конфликт `meteordevelopment…world.Timer` с `java.util.Timer` —
  использовано полное имя.
- **`IEventBus`**: конфликт orbit и NeoForge — параметр конструктора
  полностью квалифицирован.
- **`MixinPlugin`**: удалён; его флаги `isSodiumPresent`/`isIrisPresent`
  заменены на отдельные механизмы без жёстких зависимостей (Этап 11).

### Не сработало / отброшено

- **Ремап готового Fabric-jar Meteor** — отброшено: jar содержит собственные
  миксины/refmap и Fabric-зависимости; порт сделан из исходников.
- **Использование intermediary Baritone-jar напрямую** — не компилируется:
  в сигнатурах остаются `class_2338`, `class_2248`, `class_1297`
  (`BlockPos`, `Block`, `Entity`), а также ломается разрешение перегрузок
  `scanChunkRadius`. Решение — ремап в Mojang-имена.
- **Сохранение `MixinPlugin`** — невозможно: он опирался на FabricLoader и
  условную загрузку конфигов; в NeoForge аналога нет.
- **Условные mixin-конфиги для Lithium/Indigo/ViaFabricPlus** — удалены вместе с
  пакетами; в порте эти моды не поддерживаются. Для Sodium условный конфиг
  написан заново на строковых target'ах (Этап 11).
- **AT на bridge/synthetic методы** — NeoForge-валидация падает; генератор
  такие методы пропускает.
- **`@Override` на `createEntry`** — метода нет в mojmap-интерфейсе
  `MappedRegistry`; аннотация снята (метод остаётся вспомогательным).
- **`getItemUseTime()` / `getUuid()` / `Formatting`** — Yarn-остатки;
  заменены на `getTicksUsingItem()`, `getUUID()`, `ChatFormatting`.
- **`ChargedProjectilesComponent` / `DataComponentTypes`** — заменены на
  `ChargedProjectiles` / `DataComponents` (1.21.1).
- **`EnderPearlItem`** — в mojmap `EnderpearlItem` (регистр).

### Открытые проблемы

1. Runtime не проверялся: все имена в миксин-аннотациях сверены с MC-jar
   (0 проблем), но поведение инъекций, сигнатуры хендлеров и AT в продакшене
   ещё не подтверждены запуском.
2. AT-файл включён в jar; в dev-сборке он применяется при компиляции, но
   поведение в продакшене (запуск с jar в `mods`) ещё не проверено.
3. В `gradle.properties` остался неиспользуемый `baritone_version`.
4. Сборка выдаёт предупреждение об устаревших возможностях Gradle
   (совместимость с Gradle 10) — на работу не влияет.
5. Версия мода читается из `ModList`; `DEV_BUILD` пустой — экран «Updates»
   для базового аддона отключён (commit = null).

---

## Полезные команды

```powershell
# Сборка
$env:JAVA_HOME='<путь к JDK 21>'
cd meteor-neoforge
.\gradlew.bat --no-daemon build --console=plain

# Запуск клиента (ещё не выполнялся)
.\gradlew.bat --no-daemon runClient

# Перегенерация AT (если понадобится)
# java -cp "_port\tools\classes;_port\tools\asm-9.7.1.jar" AwToAt \
#   _port\out\yarn2moj.tiny _port\out\mc-moj.jar \
#   meteor-client.accesswidener out\accesstransformer.cfg _port\out\mc-named.jar

# Перегенерация Baritone (Mojang-имена)
# tiny-remapper <yarn-baritone.jar> libs\baritone-1.21-SNAPSHOT-mojmap.jar \
#   _port\out\yarn2moj.tiny named mojmap <merged-mc.jar>
```

> Примечание: системный `java` в этом окружении — 1.8, поэтому `JAVA_HOME`
> нужно выставлять в каждой сессии (JDK 21 лежит в
> `<путь к JDK 21>`).
