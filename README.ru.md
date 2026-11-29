[English](README.md) | Русский

# Meteor Client — неофициальный порт на NeoForge (Minecraft 1.21.1)

Неофициальный порт [Meteor Client](https://github.com/MeteorDevelopment/meteor-client)
(версия `0.5.8`) с Fabric на **NeoForge**. Все заслуги за сам клиент, его модули и дизайн
принадлежат **Meteor Development** и участникам Meteor Client. В этом репозитории лежит
только работа по переносу на другой загрузчик и API.

- Minecraft: **1.21.1**
- Загрузчик: **NeoForge 21.1.x** (собрано и проверено на `21.1.267`)
- Java: **21**
- Mod id: `meteorclient`, версия `0.5.8`
- Лицензия: **GPL-3.0** (см. [LICENSE](LICENSE)) — как и у оригинала

## Состояние

Что есть в порте:

- все **194 модуля** из 0.5.8, **38 команд**, GUI, HUD, конфиги, друзья, вейпоинты,
  макросы и профили;
- **183 миксина** и access transformer, перенесённые на маппинги 1.21.1 / NeoForge;
- два Fabric-трансформера на ASM заменены обычными миксинами
  (`GameRendererMixin` для FOV/Zoom, `CompressionDecoderMixin` для AntiPacketKick).

Список найденных и исправленных при переносе ошибок — в [CHANGELOG.md](CHANGELOG.md).

Проверено в игре (вручную, запуском собранного jar):

- запуск клиента, вход в мир, загрузка и сохранение конфига, отрисовка GUI и HUD;
- **Zoom**, **Xray** (блоки и жидкости, с Sodium и без него), **KillAura**,
  **CrystalAura**, **Bed Aura** (установка и подрыв кроватей), сообщение в чат при
  переключении модулей;
- **Tracers**, **Chams** и **ESP** — и без модов, и с Sodium + Iris при включённом
  шейдерпаке.

Не проверено / не работает:

- **Аддоны не поддерживаются.** Механизма entrypoints `meteor` из Fabric в NeoForge нет,
  поэтому регистрируется только встроенный аддон Meteor. Сторонние аддоны, собранные под
  Fabric, не загрузятся, а проверка обновлений аддонов фактически неактивна: у встроенного
  аддона не заданы репозиторий и коммит.
- **Baritone необязателен и не входит в сборку.** Если в runtime есть
  `baritone.api.BaritoneAPI`, path manager Baritone включается автоматически, иначе
  используется пустой path manager (`Path Manager: none` в логе). Зависящие от Baritone
  функции (`Excavator`, `Infinity Miner`, `Locate` с построением пути, pathing-модули)
  работают только с установленным Baritone.
- **Sodium и Iris поддерживаются, остальные Fabric-only compat-моды — нет.**
  Sodium заменяет ванильный конвейер сборки мешей чанков, поэтому Xray реализован
  отдельными миксинами со строковыми целями (`meteor-client-sodium.mixins.json`),
  которые применяются только при загруженном Sodium. При установленном Sodium
  скрытые блоки удаляются из меша, а не рисуются с заданной прозрачностью, поэтому
  настройка `opacity` не действует, а в настройках Xray показывается предупреждение.
  Пост-процесс-шейдеры Meteor (Chams, обводка ESP, обводка хранилищ) работают и с
  шейдерпаками Iris: силуэт сущностей рисуется во время прохода уровня, а
  полноэкранный квад — уже после того, как Iris скомпонует уровень в основной
  render target, поэтому финальный проход шейдерпака его не затирает. Во время
  отрисовки shadow pass они по-прежнему пропускаются, чтобы не портить shadow map.
  Миксины для Lithium, Indigo и
  ViaFabricPlus не переносились. Режим `Luminance` у `Fullbright` пересвечивает только
  ванильные меши чанков, поэтому при Sodium используйте режим `Gamma` (по умолчанию).
- Большинство модулей **не проверялось по отдельности**. Они компилируются и
  регистрируются, но в живой игре проверены только перечисленные выше функции.
- Ауры и другие модули выбора цели сохраняют апстримные правила: `TargetUtils.getPlayerTarget`
  принимает только игроков в режиме survival, поэтому сообщения «не работает» часто
  описывают поведение оригинала, а не ошибку порта.

## Установка

1. Установите **NeoForge 21.1.x** для Minecraft 1.21.1.
2. Положите `meteor-client-0.5.8-neoforge.jar` (из раздела Releases, когда он появится,
   или соберите сами) в папку `mods` инстанса.
3. Запустите игру и откройте меню по **Right Shift**.

Собственные библиотеки Meteor (Orbit, Starscript, discord-ipc, reflections, Netty proxy
handlers, WaybackAuthLib) упакованы в jar, ничего дополнительно скачивать не нужно.

## Сборка

Нужен JDK **21**. Gradle использует toolchain, поэтому `JAVA_HOME` должен указывать на JDK 21.

```powershell
$env:JAVA_HOME='C:\path\to\jdk-21'
cd meteor-neoforge
.\gradlew.bat build
```

В Linux/macOS — `./gradlew build`. Результат:
`build/libs/meteor-client-0.5.8-neoforge.jar` (и рядом `-sources.jar`).

При первой сборке в `libs/` скачивается закреплённый релиз Baritone
(`baritone-unoptimized-neoforge-1.11.3.jar`, LGPL-3.0, из
[cabaletta/baritone](https://github.com/cabaletta/baritone/releases)). Он нужен **только для
компиляции** необязательной интеграции, никогда не попадает в jar мода, а `libs/*.jar`
исключён из git. Для офлайн-сборки положите этот файл в `libs/` вручную.

Клиент для разработки: `.\gradlew.bat runClient`.

## Внешние соединения

Относительно оригинального Meteor ничего не отключено и не удалено. Код делает следующие
исходящие запросы; «по умолчанию» — поведение без изменения настроек.

| Адрес | Назначение | Что отправляется | Включено по умолчанию |
|---|---|---|---|
| `https://meteorclient.com/api/capeowners`, `https://meteorclient.com/api/capes`, URL текстур плащей | Плащи Meteor (`utils/network/Capes.java`) | GET; кроме самого запроса ничего не передаётся (сервер видит ваш IP) | **Да**, при каждом запуске клиента |
| `https://meteorclient.com/api/online/ping` | Счётчик игроков онлайн | POST с пустым телом, повтор каждые 5 минут, пока клиент запущен | **Да** |
| `https://meteorclient.com/api/online/leave` | Счётчик игроков онлайн | POST с пустым телом при закрытии клиента | **Да** |
| `https://meteorclient.com/api/stats` | Проверка обновлений на первом титульном экране | GET; читается поле `version` из ответа, ничего не выгружается | **Да**, один раз за запуск (пропускается, только если версию мода не удалось прочитать) |
| `https://api.github.com/repos/...` | Проверка коммитов/обновлений аддонов (`CommitsScreen`, `TitleScreenCredits`) | GET; необязательный `Authorization: Bearer` из `meteor.github.authorization` или токена аддона | **Нет** на практике: у встроенного аддона нет репозитория и коммита, а экран открывается только из него |
| `https://laby.net/api/v2/user/<uuid>/get-profile` | Команда `/namehistory` | GET с UUID цели | Только при использовании команды |
| `https://api.mojang.com/users/profiles/minecraft/<name>` | Получение UUID при добавлении друга по нику | GET с ником | Только при добавлении друга |
| `https://sessionserver.mojang.com/session/minecraft/profile/<uuid>` | Загрузка головы/скина игрока (`PlayerHeadUtils`, `EntityOwner`) | GET с UUID | Только когда нужно получить скин |
| `https://login.live.com/oauth20_authorize.srf`, `https://login.live.com/oauth20_token.srf` | Вход в аккаунт Microsoft (`MicrosoftLogin`) | OAuth code / refresh token, `client_id`, редирект на `http://127.0.0.1:<port>` | Только при добавлении аккаунта Microsoft |
| `https://user.auth.xboxlive.com/user/authenticate`, `https://xsts.auth.xboxlive.com/xsts/authorize` | Аутентификация Xbox Live / XSTS | Токен Xbox Live, запрос XSTS | Только при добавлении аккаунта Microsoft |
| `https://api.minecraftservices.com/authentication/login_with_xbox`, `/entitlements/mcstore`, `/minecraft/profile` | Сессия Minecraft и проверка владения игрой | XSTS-токен, затем токен Minecraft | Только при добавлении аккаунта Microsoft |
| `http://authserver.thealtening.com`, `http://sessionserver.thealtening.com` | Альтернативный вход TheAltening | Токен TheAltening | Только если добавить аккаунт TheAltening |
| Discord Rich Presence (`discord-ipc`) | Статус в Discord | Только локальный IPC-сокет, без HTTP | **Нет**: модуль `discord-presence` по умолчанию выключен |
| Swarm (`ServerSocket` / `Socket`) | Управление своим «роем» клиентов | Локальный TCP между вашими клиентами | Только когда вы запускаете Swarm |
| Прокси (`netty-handler-proxy`) | Прокси SOCKS4/5 | Только тот трафик, который вы сами направляете через прокси | Только если прокси настроен |

Примечания:

- Все HTTP-запросы идут через `utils/network/Http.java`, который всегда отправляет
  браузерный `User-Agent` (`Mozilla/5.0 … Chrome/112`).
- Никакой телеметрии сверх перечисленных адресов `meteorclient.com` нет: ни отправки
  крашей, ни аналитики.
- Настройки, аккаунты и конфиги Meteor хранятся локально в `.minecraft/meteor-client/`.

## Отказ от ответственности

Meteor Client — утилитарный мод для **анархии и одиночной игры**. Подобные клиенты
запрещены на многих серверах, и их использование может привести к бану аккаунта или IP.
Вы используете это ПО на свой риск и сами отвечаете за соблюдение правил серверов, к
которым подключаетесь.

Этот порт не связан с Meteor Development и не одобрен ими. Это неофициальная сборка
сообщества: сообщайте о проблемах порта здесь, а не в апстрим-проект.

## Лицензия

Проект распространяется под **GNU General Public License v3.0** — полный текст в
[LICENSE](LICENSE). Исходный код открыт. Meteor Client лицензирован под GPL-3.0
Meteor Development; порт сохраняет ту же лицензию и оригинальные заголовки копирайта.
