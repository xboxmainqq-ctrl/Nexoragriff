package ru.nexora.artifacts;

import cn.nukkit.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the shop sells: 6 spheres, 6 talismans, 6 potions, swords and armor. Names, texts, default prices and effects. */
final class Catalog {
    enum Kind {
        SPHERE("Сферы", "Сфера"), TALISMAN("Талисманы", "Талисман"), POTION("Зелья", "Зелье"),
        SWORD("Мечи", "Меч"), ARMOR("Броня", "Броня");

        final String title;
        final String single;

        Kind(String title, String single) {
            this.title = title;
            this.single = single;
        }
    }

    /** One effect. dur/min are in ticks: it is given again when less than min ticks are left. */
    static final class Fx {
        final int id;
        final int amp;
        final int dur;
        final int min;

        Fx(int id, int amp, int dur, int min) {
            this.id = id;
            this.amp = amp;
            this.dur = dur;
            this.min = min;
        }
    }

    static final class Def {
        final String id;
        final Kind kind;
        final String name;
        final String[] lore;
        final int price;
        /** the vanilla item the thing is made of */
        final String vanilla;
        final Fx[] fx;
        /** armor: id of the set and the slot 0 helmet, 1 chestplate, 2 leggings, 3 boots */
        String set;
        int slot;
        /** false: not sold in /donshop any more (still works when someone owns it or is given it) */
        boolean shop = true;
        /** potions: Bedrock potion data value, so the item is a plain vanilla bottle */
        int meta;
        /** swords and armor */
        int damage, durability, armor, toughness, tier;
        /** vanilla enchantments {id, level} that the item is given */
        int[][] enchants = new int[0][];
        /** NEXORA custom enchantments (tag nexora_ce_<key> = level) and the lore lines that show them */
        Map<String, Integer> custom = Map.of();
        String[] customLore = new String[0];

        Def(String id, Kind kind, String name, int price, String vanilla, String[] lore, Fx... fx) {
            this.id = id;
            this.kind = kind;
            this.name = name;
            this.price = price;
            this.vanilla = vanilla;
            this.lore = lore;
            this.fx = fx;
        }

        String namespaceId() {
            return "nexora:" + id;
        }
    }

    // vanilla effect ids
    static final int SPEED = 1, SLOWNESS = 2, HASTE = 3, STRENGTH = 5, JUMP = 8, REGEN = 10, RESISTANCE = 11,
            FIRE_RES = 12, WATER = 13, NIGHT = 16, HEALTH_BOOST = 21, ABSORPTION = 22, SATURATION = 23;

    private static final Map<String, Def> BY_ID = new LinkedHashMap<>();
    private static final Map<String, ArmorSet> SETS = new LinkedHashMap<>();
    static final String[] PIECE_SLUG = {"helmet", "chest", "legs", "boots"};
    private static final String[] VANILLA_ARMOR = {"helmet", "chestplate", "leggings", "boots"};
    private static final String[] PIECE_NAME = {"шлем", "нагрудник", "поножи", "ботинки"};
    private static final int[] PIECE_POINTS = {3, 8, 6, 3};
    private static final int[] PIECE_DURABILITY = {363, 528, 495, 429};

    private static final Map<String, Def> BY_NAMESPACE = new LinkedHashMap<>();

    /** passive effect: given for 5 s, renewed when less than 1.5 s is left */
    private static Fx on(int id, int amp) {
        return new Fx(id, amp, 100, 30);
    }

    /** night vision flickers below 10 s, so it is renewed early */
    private static Fx night() {
        return new Fx(NIGHT, 0, 400, 260);
    }

    /** drunk effect: seconds */
    private static Fx drink(int id, int amp, int seconds) {
        return new Fx(id, amp, seconds * 20, 0);
    }

    private static void add(Def d) {
        BY_ID.put(d.id, d);
        BY_NAMESPACE.put(d.namespaceId(), d);
    }

    static {
        // ---- spheres: work in the LEFT hand --------------------------------------------------------------
        add(new Def("sph_gale", Kind.SPHERE, "§l§bСфера Вихря", 600, "minecraft:feather",
                new String[]{"§7Лёгкость ветра.", "§aПрыжок II и скорость I", "§aНет урона от падения"},
                on(JUMP, 1), on(SPEED, 0)));
        add(new Def("sph_magma", Kind.SPHERE, "§l§6Сфера Магмы", 700, "minecraft:magma_cream",
                new String[]{"§7Жар земных глубин.", "§aОгнестойкость", "§aТот, кто ударил вас, загорается"},
                on(FIRE_RES, 0)));
        add(new Def("sph_lunar", Kind.SPHERE, "§l§fЛунная сфера", 800, "minecraft:clock",
                new String[]{"§7Свет луны в ладони.", "§aНочное зрение", "§aРегенерация I"},
                night(), on(REGEN, 0)));
        add(new Def("sph_shadow", Kind.SPHERE, "§l§5Сфера Тени", 1100, "minecraft:echo_shard",
                new String[]{"§7Тень не поймать.", "§aСкорость II", "§aШанс уклониться от удара"},
                on(SPEED, 1)));
        add(new Def("sph_vampire", Kind.SPHERE, "§l§cСфера Вампира", 1500, "minecraft:fermented_spider_eye",
                new String[]{"§7Жажда крови.", "§aВозвращает часть нанесённого урона", "§aкак здоровье"}));
        add(new Def("sph_titan", Kind.SPHERE, "§l§6Сфера Титана", 1800, "minecraft:heart_of_the_sea",
                new String[]{"§7Сила гор.", "§aСопротивление II, +2 сердца", "§cМедлительность I"},
                on(RESISTANCE, 1), on(HEALTH_BOOST, 0), on(SLOWNESS, 0)));

        // ---- talismans: work while they lie ANYWHERE in the inventory ---------------------------------------
        add(new Def("tal_hawk", Kind.TALISMAN, "§l§bТалисман Ястреба", 500, "minecraft:totem_of_undying",
                new String[]{"§7Зоркий и быстрый.", "§aСкорость I и прыжок I"},
                on(SPEED, 0), on(JUMP, 0)));
        add(new Def("tal_aqua", Kind.TALISMAN, "§l§3Талисман Водолаза", 400, "minecraft:totem_of_undying",
                new String[]{"§7Вода — дом.", "§aДыхание под водой"},
                on(WATER, 0)));
        add(new Def("tal_miner", Kind.TALISMAN, "§l§6Талисман Шахтёра", 600, "minecraft:totem_of_undying",
                new String[]{"§7Кирка поёт сама.", "§aСпешка II"},
                on(HASTE, 1)));
        add(new Def("tal_satiety", Kind.TALISMAN, "§l§eТалисман Сытости", 500, "minecraft:totem_of_undying",
                new String[]{"§7Голод больше не страшен.", "§aНасыщение"},
                new Fx(SATURATION, 0, 60, 20)));
        add(new Def("tal_aegis", Kind.TALISMAN, "§l§9Талисман Эгиды", 900, "minecraft:totem_of_undying",
                new String[]{"§7Невидимый щит.", "§aСопротивление I", "§aОгнестойкость"},
                on(RESISTANCE, 0), on(FIRE_RES, 0)));
        add(new Def("tal_warlord", Kind.TALISMAN, "§l§cТалисман Воителя", 1000, "minecraft:totem_of_undying",
                new String[]{"§7Сила в каждом ударе.", "§aСила I"},
                on(STRENGTH, 0)));

        // ---- potions: right click to drink ---------------------------------------------------------------
        add(new Def("pot_rage", Kind.POTION, "§l§cЗелье Ярости", 150, "minecraft:potion",
                new String[]{"§aСила II и скорость I", "§760 секунд"},
                drink(STRENGTH, 1, 60), drink(SPEED, 0, 60)));
        add(new Def("pot_swift", Kind.POTION, "§l§bЗелье Стремительности", 120, "minecraft:potion",
                new String[]{"§aСкорость III и прыжок II", "§790 секунд"},
                drink(SPEED, 2, 90), drink(JUMP, 1, 90)));
        add(new Def("pot_stone", Kind.POTION, "§l§7Зелье Каменной кожи", 150, "minecraft:potion",
                new String[]{"§aСопротивление II", "§cМедлительность I", "§760 секунд"},
                drink(RESISTANCE, 1, 60), drink(SLOWNESS, 0, 60)));
        add(new Def("pot_heal", Kind.POTION, "§l§dЭликсир Жизни", 200, "minecraft:potion",
                new String[]{"§aМгновенно лечит до полного здоровья", "§aРегенерация III, поглощение II"},
                drink(REGEN, 2, 15), drink(ABSORPTION, 1, 120)));
        add(new Def("pot_dive", Kind.POTION, "§l§9Зелье Глубины", 100, "minecraft:potion",
                new String[]{"§aДыхание под водой и ночное зрение", "§75 минут"},
                drink(WATER, 0, 300), drink(NIGHT, 0, 300)));
        add(new Def("pot_fire", Kind.POTION, "§l§6Огненная душа", 130, "minecraft:potion",
                new String[]{"§aОгнестойкость на 5 минут", "§aСила I на 60 секунд"},
                drink(FIRE_RES, 0, 300), drink(STRENGTH, 0, 60)));

        // ---- swords: special effect on a hit --------------------------------------------------------------
        add(sword("swd_rage", "§l§cМеч Ярости", 1400, "minecraft:netherite_sword", 9, 2200,
                new String[]{"§7Раскалённый клинок.", "§aУрон 9", "§aПоджигает цель на 4 секунды"}));
        add(sword("swd_frost", "§l§bЛедяной клинок", 1300, "minecraft:netherite_sword", 8, 2200,
                new String[]{"§7Холод, что не отпускает.", "§aУрон 8", "§aЗамедляет цель на 3 секунды"}));
        add(sword("swd_shadow", "§l§5Меч Теней", 1200, "minecraft:netherite_sword", 7, 2000,
                new String[]{"§7Быстрый и тихий.", "§aУрон 7", "§aПосле удара вы ускоряетесь на 3 секунды", "§aШанс ослепить цель"}));
        add(sword("swd_thunder", "§l§eКлинок Грома", 1800, "minecraft:netherite_sword", 8, 2400,
                new String[]{"§7Небо на твоей стороне.", "§aУрон 8", "§aШанс 20% на удар молнии: +4 урона"}));

        add(sword("swd_netherite", "§l§8Незеритовый меч", 2200, "minecraft:netherite_sword", 10, 3000,
                new String[]{"§7Тёмный металл глубин.", "§aУрон 10", "§aШанс иссушить цель (Иссушение, 3 секунды)"}));

        // ---- enchanted swords: real enchantments + NEXORA custom enchantments (read by NEXORA_CustomEnchantments)
        add(enchSword("esw_dawn", "§l§6Клинок Рассвета", 1600,
                new String[]{"§7Каждый удар лечит хозяина.", "§7Острота VI · Добыча III · Починка · Прочность III",
                        "§6▸ Свет зари: каждый удар лечит на ½ сердца", "§6▸ Рассвет: 15% шанс Регенерации II и Скорости"},
                new int[][]{{Enchantment.ID_DAMAGE_ALL, 5}, {Enchantment.ID_LOOTING, 3}, {Enchantment.ID_MENDING, 1},
                        {Enchantment.ID_DURABILITY, 3}},
                Map.of("power", 1, "vampirism", 2, "flame", 1, "sharpness", 6),
                "§cСила I", "§dВампиризм II", "§eОгненный клинок I"));
        add(enchSword("esw_nova", "§l§dКлинок Нова", 1900,
                new String[]{"§7Сила звёзд заключена в клинке.", "§7Острота VII · Добыча III · Прочность III",
                        "§d▸ Сила II · Казнь II", "§d▸ Огненный клинок II"},
                new int[][]{{Enchantment.ID_DAMAGE_ALL, 5}, {Enchantment.ID_LOOTING, 3}, {Enchantment.ID_DURABILITY, 3}},
                Map.of("power", 2, "execution", 2, "flame", 2, "sharpness", 7),
                "§cСила II", "§6Казнь II", "§eОгненный клинок II"));
        add(enchSword("esw_frost", "§l§bЛедяной Клык", 1500,
                new String[]{"§7Враг не уйдёт от холодной стали.", "§7Острота VIII · Добыча III · Прочность III",
                        "§b▸ Обморожение: каждый удар замедляет врага", "§b▸ Ледяной плен: 25% шанс сильного замедления"},
                new int[][]{{Enchantment.ID_DAMAGE_ALL, 5}, {Enchantment.ID_LOOTING, 3}, {Enchantment.ID_DURABILITY, 3}},
                Map.of("power", 2, "vampirism", 1, "execution", 3, "sharpness", 8),
                "§cСила II", "§dВампиризм I", "§6Казнь III"));
        add(enchSword("esw_storm", "§l§eГромовой Раскол", 1800,
                new String[]{"§7Удар, после которого гремит небо.", "§7Острота IX · Возгорание I · Отдача II · Прочность III",
                        "§e▸ Раскат: 20% шанс +4 урона и замедление врага"},
                new int[][]{{Enchantment.ID_DAMAGE_ALL, 5}, {Enchantment.ID_FIRE_ASPECT, 1}, {Enchantment.ID_KNOCKBACK, 2},
                        {Enchantment.ID_DURABILITY, 3}},
                Map.of("power", 2, "execution", 2, "flame", 3, "sharpness", 9),
                "§cСила II", "§6Казнь II", "§eОгненный клинок III"));
        add(enchSword("esw_abyss", "§l§5Клинок Бездны", 2200,
                new String[]{"§7Пьёт жизнь врагов.", "§7Острота X · Добыча III · Прочность III",
                        "§5▸ Иссушение: 30% шанс наложить иссушение", "§5▸ Вампиризм: 15% урона возвращается тебе"},
                new int[][]{{Enchantment.ID_DAMAGE_ALL, 5}, {Enchantment.ID_LOOTING, 3}, {Enchantment.ID_DURABILITY, 3}},
                Map.of("power", 3, "vampirism", 3, "execution", 2, "sharpness", 10),
                "§cСила III", "§dВампиризм III", "§6Казнь II"));

        // ---- armor: 4 sets of 4 pieces, a bonus for the whole set ------------------------------------------
        armorSet("dragon", "§c", "Драконий", "Драконьи",
                new int[]{700, 1200, 1000, 600}, 1.5, 2,
                new String[]{"§aСила I", "§aОгнестойкость"}, on(STRENGTH, 0), on(FIRE_RES, 0));
        armorSet("frost", "§b", "Ледяной", "Ледяные",
                new int[]{600, 1000, 850, 500}, 1.3, 1,
                new String[]{"§aСопротивление I", "§aСкорость I"}, on(RESISTANCE, 0), on(SPEED, 0));
        armorSet("shadow", "§5", "Теневой", "Теневые",
                new int[]{650, 1100, 900, 550}, 1.1, 0,
                new String[]{"§aСкорость II", "§aНочное зрение"}, on(SPEED, 1), night());
        armorSet("royal", "§6", "Королевский", "Королевские",
                new int[]{1000, 1700, 1400, 850}, 2.0, 3,
                new String[]{"§a+4 сердца", "§aСопротивление I"}, on(HEALTH_BOOST, 1), on(RESISTANCE, 0));
        armorSet("netherite", "§8", "Незеритовый", "Незеритовые",
                new int[]{1300, 2200, 1800, 1100}, 2.5, 3,
                new String[]{"§aСопротивление II", "§aСила I", "§aОгнестойкость"}, on(RESISTANCE, 1), on(STRENGTH, 0), on(FIRE_RES, 0));

        // ---- enchanted armor: Protection / Unbreaking on every piece, custom protection, damage cut for the full set
        enchArmorSet("eshadow", "§8", "Призрачный", "Призрачные",
                new int[]{600, 950, 850, 600}, 1.3, 2, 0.08,
                new int[][]{{Enchantment.ID_PROTECTION_ALL, 3}, {Enchantment.ID_DURABILITY, 3}}, 6,
                new String[]{"§aСкорость II", "§aПрыгучесть I", "§aУрон по тебе −8%"}, on(SPEED, 1), on(JUMP, 0));
        enchArmorSet("etitan", "§b", "Титановый", "Титановые",
                new int[]{760, 1210, 1060, 770}, 2.0, 3, 0.10,
                new int[][]{{Enchantment.ID_PROTECTION_ALL, 4}, {Enchantment.ID_THORNS, 3}, {Enchantment.ID_DURABILITY, 3}}, 8,
                new String[]{"§a+4 сердца", "§aУрон по тебе −10%"}, on(HEALTH_BOOST, 1));
        enchArmorSet("edragon", "§5", "Чешуйчатый", "Чешуйчатые",
                new int[]{900, 1440, 1260, 900}, 2.5, 3, 0.12,
                new int[][]{{Enchantment.ID_PROTECTION_ALL, 4}, {Enchantment.ID_MENDING, 1}, {Enchantment.ID_DURABILITY, 3}}, 10,
                new String[]{"§aУрон по тебе −12%", "§aОгнестойкость", "§a+2 сердца"}, on(FIRE_RES, 0), on(HEALTH_BOOST, 0));

        // potions are plain vanilla bottles (the colour of the liquid shows the effect)
        int[][] bottles = {{0, 33}, {1, 16}, {2, 37}, {3, 22}, {4, 19}, {5, 12}};
        String[] potionIds = {"pot_rage", "pot_swift", "pot_stone", "pot_heal", "pot_dive", "pot_fire"};
        for (int[] pair : bottles) {
            BY_ID.get(potionIds[pair[0]]).meta = pair[1];
        }

        // sold in the shop: spheres, talismans, potions, ENCHANTED swords and ENCHANTED armor sets only
        for (Def d : BY_ID.values()) {
            if (d.id.startsWith("swd_")) {
                d.shop = false;
            }
            if (d.kind == Kind.ARMOR && d.set != null && !d.set.startsWith("e")) {
                d.shop = false;
            }
        }
    }

    static final class ArmorSet {
        final String id, color, adjMasc, adjPlural;
        final String[] bonusLines;
        final Fx[] bonus;
        /** share of the damage the full set takes away, 0.08 = 8% */
        double damageCut;

        ArmorSet(String id, String color, String adjMasc, String adjPlural, String[] bonusLines, Fx[] bonus) {
            this.id = id;
            this.color = color;
            this.adjMasc = adjMasc;
            this.adjPlural = adjPlural;
            this.bonusLines = bonusLines;
            this.bonus = bonus;
        }
    }


    /** A sword with vanilla enchantments and NEXORA custom enchantments (nexora_ce_* tags). */
    private static Def enchSword(String id, String name, int price, String[] lore, int[][] enchants,
                                 Map<String, Integer> custom, String... customLore) {
        Def d = sword(id, name, price, "minecraft:netherite_sword", 8, 3000, lore);
        d.enchants = enchants;
        d.custom = custom;
        d.customLore = customLore;
        return d;
    }

    /** An armor set whose pieces carry enchantments and custom protection; the full set cuts incoming damage. */
    private static void enchArmorSet(String id, String color, String adjMasc, String adjPlural, int[] prices,
                                     double durabilityFactor, int toughness, double damageCut, int[][] enchants,
                                     int customProtection, String[] bonusLines, Fx... bonus) {
        armorSet(id, color, adjMasc, adjPlural, prices, durabilityFactor, toughness, bonusLines, bonus);
        SETS.get(id).damageCut = damageCut;
        for (Def piece : piecesOf(id)) {
            piece.enchants = enchants;
            piece.custom = Map.of("protection", customProtection);
            piece.customLore = new String[]{"§b✦ Кастомная защита " + customProtection};
        }
    }


    private static Def sword(String id, String name, int price, String cls, int damage, int durability, String[] lore) {
        Def d = new Def(id, Kind.SWORD, name, price, cls, lore);
        d.damage = damage;
        d.durability = durability;
        d.tier = 6;
        return d;
    }

    private static void armorSet(String id, String color, String adjMasc, String adjPlural, int[] prices,
                                 double durabilityFactor, int toughness, String[] bonusLines, Fx... bonus) {
        SETS.put(id, new ArmorSet(id, color, adjMasc, adjPlural, bonusLines, bonus));
        for (int slot = 0; slot < 4; slot++) {
            String itemId = "arm_" + id + "_" + PIECE_SLUG[slot];
            String adj = slot < 2 ? adjMasc : adjPlural;
            String name = "§l" + color + Character.toUpperCase(adj.charAt(0)) + adj.substring(1) + " " + PIECE_NAME[slot];
            String[] lore = new String[bonusLines.length + 3];
            lore[0] = "§7Броня: §f" + PIECE_POINTS[slot] + "§7, прочность: §f" + (int) (PIECE_DURABILITY[slot] * durabilityFactor);
            lore[1] = "§7Бонус полного комплекта:";
            System.arraycopy(bonusLines, 0, lore, 2, bonusLines.length);
            lore[lore.length - 1] = "§8Надень все 4 части";
            String cls = "minecraft:netherite_" + VANILLA_ARMOR[slot];
            Def d = new Def(itemId, Kind.ARMOR, name, prices[slot], cls, lore);
            d.set = id;
            d.slot = slot;
            d.armor = PIECE_POINTS[slot];
            d.toughness = toughness;
            d.durability = (int) (PIECE_DURABILITY[slot] * durabilityFactor);
            d.tier = 5;
            add(d);
        }
    }

    static ArmorSet set(String id) {
        return SETS.get(id);
    }

    static List<ArmorSet> sets() {
        return new ArrayList<>(SETS.values());
    }

    /** the 4 pieces of a set, helmet first */
    static List<Def> piecesOf(String setId) {
        List<Def> out = new ArrayList<>();
        for (Def d : BY_ID.values()) {
            if (setId.equals(d.set)) {
                out.add(d);
            }
        }
        out.sort((a, b) -> Integer.compare(a.slot, b.slot));
        return out;
    }

    private Catalog() {
    }

    static Def get(String id) {
        return BY_ID.get(id);
    }

    static Def byNamespace(String namespaceId) {
        return namespaceId == null ? null : BY_NAMESPACE.get(namespaceId);
    }

    static List<Def> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    /** what the shop sells of a kind */
    static List<Def> shopOf(Kind kind) {
        List<Def> out = new ArrayList<>();
        for (Def d : BY_ID.values()) {
            if (d.kind == kind && d.shop) {
                out.add(d);
            }
        }
        return out;
    }

    /** armor sets the shop sells (enchanted ones) */
    static List<ArmorSet> shopSets() {
        List<ArmorSet> out = new ArrayList<>();
        for (ArmorSet set : SETS.values()) {
            List<Def> pieces = piecesOf(set.id);
            if (!pieces.isEmpty() && pieces.get(0).shop) {
                out.add(set);
            }
        }
        return out;
    }

    static List<Def> of(Kind kind) {
        List<Def> out = new ArrayList<>();
        for (Def d : BY_ID.values()) {
            if (d.kind == kind) {
                out.add(d);
            }
        }
        return out;
    }
}
