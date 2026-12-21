# Generates runtime/config.yml: a single linear chain of 40 farmer quests.
import math
CROPS = [  # (item, meta-spec, name, genitive-ish title, base amount, coin value per item)
 ("296","Пшеница",64,50), ("391","Морковь",64,50), ("392","Картофель",64,50), ("457","Свёкла",48,55),
 ("338","Сахарный тростник",64,50), ("360","Арбуз",64,30), ("86","Тыква",32,150), ("260","Яблоко",32,50),
 ("351:3","Какао-бобы",32,80), ("81","Кактус",48,50), ("477","Ягоды",32,60), ("39","Бурые грибы",32,70),
 ("40","Красные грибы",32,70), ("335","Ламинария",64,30), ("372","Незерский нарост",24,150), ("432","Плод хоруса",12,250),
]
KEYS = {"296":"wheat","391":"carrot","392":"potato","457":"beetroot","338":"sugar_cane","360":"melon_slice","86":"pumpkin",
        "260":"apple","351:3":"cocoa_beans","81":"cactus","477":"sweet_berries","39":"brown_mushroom","40":"red_mushroom",
        "335":"kelp","372":"nether_wart","432":"chorus_fruit"}
ROMAN = ["I","II","III"]
STAGES = ["Новичок","Земледелец","Агроном","Мастер-фермер","Легенда полей"]
EXTRA = {4:("give {player} iron_ingot 16","16 железных слитков"),
         9:("give {player} gold_ingot 16","16 золотых слитков"),
         14:("give {player} diamond 4","4 алмаза"),
         19:("give {player} emerald 8","8 изумрудов"),
         24:("give {player} diamond 12","12 алмазов"),
         29:("give {player} golden_apple 8","8 золотых яблок"),
         34:("give {player} diamond 24","24 алмаза"),
         39:("give {player} diamond_block 8","8 алмазных блоков")}
out = ['''# NEXORA_Farmer. Одна цепочка заданий: следующее открывается после выполнения предыдущего.
# item: числовой id предмета, как в sell-prices NEXORA_Survival ("296") или "id:мета" ("351:3").
# commands: команды от консоли после награды ({player} - ник игрока).
config-version: 3
# Бонус за каждые 8 выполненных заданий (одноразовый)
milestones:
  - {count: 8, coins: 10000}
  - {count: 16, coins: 30000}
  - {count: 24, coins: 80000}
  - {count: 32, coins: 200000}
  - {count: 40, coins: 500000}
quests:''']
prev = 0
for i in range(40):
    item, name, base, unit = CROPS[i % 16]
    r = i // 16
    amount = max(8, int(round(base * (1 + i * 0.22) / 8.0)) * 8)
    coins = int(round(amount * unit * (1.3 + i * 0.05) / 50.0)) * 50
    coins = max(coins, int(round(prev * 1.06 / 50.0)) * 50 + 50)
    prev = coins
    xp = 10 + i * 5
    title = f"{name} {ROMAN[r]}"
    stage = STAGES[i // 8]
    desc = f"Этап «{stage}». Принеси {amount} шт. и получи награду."
    out.append(f'  - id: q{i+1:02d}\n    item: "{item}"\n    key: "{KEYS[item]}"\n    title: "{title}"\n    amount: {amount}\n    coins: {coins}\n    xp: {xp}\n    description: "{desc}"')
    if i in EXTRA:
        out.append(f'    commands: ["{EXTRA[i][0]}"]\n    reward-text: "{EXTRA[i][1]}"')
open("runtime/config.yml","w",encoding="utf-8").write("\n".join(out)+"\n")
print("ok")
