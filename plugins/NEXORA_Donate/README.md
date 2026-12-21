# NEXORA_Donate

Каталог донат-привилегий NEXORA, выдача рангов и управление доступом к дополнительным командам.

## Команды

- `/donate` — открыть каталог привилегий. Если включён `NEXORA_Menus`, откроется красивое меню-сундук с отдельными иконками рангов; без него используется стандартное окно.
- `/donaterank <игрок> <ВИП|ПРЕМИУМ|КРЕАТИВ|КОРОЛЬ|ФЕНИКС|ГРИФЕР|МАГИСТР|СОЗДАТЕЛЬ|ХРАНИТЕЛИ|remove>` — выдать или снять привилегию. Доступно оператору или обладателю `nexora.donate.manage`.
- Игрок может быть офлайн, если он хотя бы один раз заходил на сервер.

## Настройка config.yml

Файл обновляется до `config-version: 17`. В каталоге отображаются привилегии: ВИП, ПРЕМИУМ, КРЕАТИВ, КОРОЛЬ, ФЕНИКС, ГРИФЕР, МАГИСТР, СОЗДАТЕЛЬ и ХРАНИТЕЛИ. Старые внутренние ID сохранены для совместимости с уже выданными рангами игроков.

Для каждого ранга в `privileges.<rank>` доступны:

- `label` — цветной префикс ранга.
- `homes` — максимальное число домов.
- `kits` — доступные наборы; наборы более низких рангов включены в следующие уровни.
- `commands` — дополнительные команды, доступные рангу.
- `permissions` — узлы прав, которые плагины NEXORA могут проверять через API.

Для административных рангов `helper`, `junior_moder`, `moder`, `senior_moder`, `admin` и `staff` используются отдельные списки `staff-ranks.<rank>.commands` и `staff-ranks.<rank>.permissions`. По умолчанию `commands: ["*"]` сохраняет прежний доступ персонала. Ранги `admin` и `staff` получают административные узлы NEXORA; остальные ранги — только если узлы явно добавлены в конфиг. Списки можно изменить под свою иерархию.
- `description`, `short`, `benefits`, `price` — описание для каталога.

Список `managed-commands` определяет команды, для которых включена проверка рангов. Для этих команд доступ выдаётся из `privileges.<rank>.commands`. Игрокам без донат-ранга выдаются команды из `default-commands`.

Проверки административных разрешений используют единый API `NEXORA_Donate`. Уже подключены `NEXORA_Survival`, `NEXORA_Regions`, `NEXORA_Raids`, `NEXORA_Quests`, `NEXORA_Beasts`, `NEXORA_MapBuilder`, `NEXORA_PluginManager` и `NEXORA_RealisticWorldGen`. `NEXORA_PvP` получает наборы через единый API, включая наборы административных рангов.

Для `staff-ranks.<rank>.permissions` доступны следующие узлы, если нужно выдать соответствующие возможности рангу:

- `nexora.regions.admin`
- `nexora.raids.admin`
- `nexora.quests.admin`
- `nexora.beasts.admin`
- `nexora.admin` (MapBuilder)
- `nexora.pluginmanager.admin`
- `nexora.worldgen.create`

Права команд `NEXORA_Survival` по-прежнему интегрированы отдельно:

| Ранг | Дополнительные команды |
|---|---|
| Без ранга | `/back`, `/rtp`, `/hat` |
| ВИП | `/back`, `/rtp`, `/hat` |
| ПРЕМИУМ | Всё из ВИП + `/enderchest` |
| КРЕАТИВ | Всё из ПРЕМИУМ + `/trash` |
| КОРОЛЬ и выше | Всё из КРЕАТИВ + `/fly` |

Право `nexora.survival.fly` выдаётся с ECLIPSE и выше. Операторы и администраторы Survival сохраняют административный доступ.

## API для других плагинов

- `getRankId(UUID)`
- `getPrefix(UUID)`
- `getHomesLimit(UUID)`
- `hasKit(UUID, String)`
- `hasCommand(UUID, String)`
- `hasPermission(UUID, String)` / `hasAccess(UUID, String)`
- Для административных рангов API получает роль через публичный `NEXORA_AdminRanks.getAdminRankId(UUID)`.
- `setRank(UUID, String)`
- `removeRank(UUID)`

## Сборка

Текущая версия — `2.3.0`. Java-исходники находятся в `src/main/java`, Maven-проект — в `pom.xml`. Целевая платформа — Nukkit-MOT, Java 21.

Контрольный бинарный архив находится в `artifacts/`; он не заменяет Maven-исходники.
