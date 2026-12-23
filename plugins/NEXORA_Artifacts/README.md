# NEXORA_Artifacts

Донат-магазин `/donshop` (алиасы `/dshop`, `/arts`, `/донатшоп`): сферы, талисманы, зелья, мечи и броня за NexCoin.

- Сборка: GitHub Actions `Build NEXORA_Artifacts`, локально `mvn -f plugins/NEXORA_Artifacts/pom.xml clean package`.
- Ядро: Nukkit-MOT, Java 21.
- Настройки и цены: `plugins/NEXORA_Artifacts/config.yml`.

## Коса Жнеца

Добавлен отдельный предмет `nexora:reaper_scythe` с 3D attachable-моделью и собственной текстурой в
`runtime/NEXORA_Reaper_Scythe.mcpack`. Плагин регистрирует предмет при `onLoad` и копирует пак в
`resource_packs/` при запуске. После первого копирования нужен перезапуск сервера.
Выдать предмет: `/donshop give <игрок> reaper_scythe` (короткий алиас `reaper`).
Базовый урон — 9; шанс замедлить цель на 2 секунды настраивается через `reaper-scythe-slow-chance` (по умолчанию 18%).
На предмете также стоят теги NEXORA Custom Enchantments: Сила I, Вампиризм I и Острота VI.

## Зачарованные мечи и броня

Из старого DonShop перенесены лучшие зачарованные вещи. Они несут ванильные чары и теги `nexora_ce_*`, которые читает
плагин **NEXORA_CustomEnchantments** (сила, вампиризм, казнь, огненный клинок, кастомная острота и защита).
Без этого плагина работают только ванильные чары.

- **Мечи** (раздел «Мечи»): Клинок Рассвета (1600), Клинок Нова (1900), Ледяной Клык (1500), Громовой Раскол (1800), Клинок Бездны (2200).
- **Броня** (раздел «Броня», комплекты по 4 части, скидка за комплект как у остальных): Призрачный (≈3000), Титановый (≈3800),
  Чешуйчатый (≈4500). На каждой части Защита III–IV, Прочность III и кастомная защита 6/8/10.
  Бонус полного комплекта: эффекты и срезание входящего урона на 8%, 10% или 12% (делает сам Artifacts).
- Чарованные мечи тоже могут носить скины, чары при этом сохраняются.

## 1.1.0: скины предметов

Скин — это другой внешний вид предмета (своя текстура), статы и эффекты не меняются.
Тем пять: **Ледник, Инферно, Токсин, Бездна, Солнечное золото**. Каждая тема есть для мечей, сфер, талисманов и зелий,
всего 20 кастомных предметов `nexora:sk_<тема>_<тип>`. У брони скинов нет.

### Как играть

1. `/donshop` → кнопка **СКИНЫ** (или сразу `/donshop skin`).
2. Купить скин за NexCoin. Купленные скины хранятся навсегда в `plugins/NEXORA_Artifacts/skins.yml`.
3. Взять в руку меч, сферу, талисман или зелье из магазина (сферу можно оставить в левой руке) и нажать на купленный скин.
4. Кнопка **Снять скин** возвращает обычный вид. Название, описание и эффекты предмета сохраняются.

Команды игрока: `/donshop skin`, `/donshop skin list`, `/donshop skin apply <id>`, `/donshop skin reset`.

Команды админа (право `nexora.artifacts.admin`): `/donshop skin give <игрок> <id>`, `/donshop skin take <игрок> <id>`.

### Кейсы

Скины выпадают из NEXORA_Cases обычной наградой-командой. Добавь строки в `plugins/NEXORA_Cases/config.yml`
в раздел `cases.items.rewards` и перезапусти сервер:

```yaml
      - {name: "§b§lСкин «Ледник»", weight: 12, type: command, commands: ["donshop skin give %player% glacier"], icon: "nexora:sk_glacier_sword"}
      - {name: "§6§lСкин «Инферно»", weight: 10, type: command, commands: ["donshop skin give %player% inferno"], icon: "nexora:sk_inferno_sword"}
      - {name: "§a§lСкин «Токсин»", weight: 6, type: command, commands: ["donshop skin give %player% toxin"], icon: "nexora:sk_toxin_sword"}
      - {name: "§5§lСкин «Бездна»", weight: 4, type: command, commands: ["donshop skin give %player% void"], icon: "nexora:sk_void_sword"}
      - {name: "§e§lСкин «Солнечное золото»", weight: 2, type: command, commands: ["donshop skin give %player% solar"], icon: "nexora:sk_solar_sword"}
```

Если скин выпал повторно, игрок получает `skins.duplicate-refund-percent` процентов его цены в NexCoin (по умолчанию 50%).

### Ресурспак

Текстуры лежат в `NEXORA_Artifact_Skins.mcpack`. Он зашит в jar, и плагин сам копирует его в `resource_packs/` сервера.
После первого копирования **перезапусти сервер**, иначе клиенты не получат текстуры. Если регистрация предметов не удалась,
раздел «Скины» просто скрывается, остальной магазин работает.

### Как добавить новый скин

1. Допиши тему в `THEMES` в `resource-packs/build/make_artifact_skins.py` (цвета и знак: `flame`, `crystal`, `drop`, `rune`, `sun`).
2. Допиши её же в список `LIST` в `src/ru/nexora/artifacts/Skins.java` и цену в `config.yml`.
3. Запусти `python3 resource-packs/build/make_artifact_skins.py` (нужны Pillow, numpy, scipy). Скрипт пересоберёт текстуры, `.mcpack` и `SkinItems.java`.

### Что нужно проверить в игре

Код написан без доступа к серверному ядру и не компилировался на этой машине, проверен только синтаксис.

- Сборка в GitHub Actions проходит без ошибок.
- Меч со скином бьёт как незеритовый (кастомный предмет не имеет своего урона, поэтому урон ставит плагин: `skins.sword-base-damage`). Сила и крит работают чуть иначе, чем у ванильного меча.
- Сфера со скином ложится в левую руку и работает, зелья пьются, талисман действует из любого слота.
- Текстуры видны на телефонах и ПК после перезапуска сервера.
