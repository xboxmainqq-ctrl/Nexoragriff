# NEXORA_NPC
NPC-торговцы с человеческим скином. ПКМ или удар по NPC открывает меню нужного плагина (команда выполняется от имени игрока).

Типы по умолчанию (`config.yml`): `dshop` → `/dshop`, `seller` → `/seller`, `shop` → `/menu shop`, `teleporter` → `/menu warps`, `cases` → `/cases`, `auction` → `/ah`, `quests` → `/quests`, `farmer` → собственные одноразовые фермерские квесты, `arena` → `/arena`, `kits` → `/kit`.
Если команда кейсов у тебя другая, поменяй `types.cases.command` или `/npc cmd <id> <команда>`.

Команды (право `nexora.npc.admin`, по умолчанию op):
- `/npc create <id> <тип>` ставит NPC там, где ты стоишь (смотрит так же, как ты)
- `/npc move|remove <id>`, `/npc list`, `/npc reload`
- `/npc name <id> <текст>`, `/npc cmd <id> <команда>`, `/npc skin <id> <файл.png>`

Свои скины: положи 64x64 png в `plugins/NEXORA_NPC/skins/` и выполни `/npc skin <id> файл.png`.
NPC сами возвращаются после рестарта и выгрузки чанка, смотрят на игроков в радиусе 6 блоков, урона не получают.
