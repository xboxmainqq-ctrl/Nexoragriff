package ru.nexora.artifacts;

import cn.nukkit.item.Item;
import cn.nukkit.item.customitem.CustomItem;
import cn.nukkit.item.customitem.CustomItemDefinition;
import cn.nukkit.item.customitem.ItemCustom;
import cn.nukkit.network.protocol.types.inventory.creative.CreativeItemCategory;
import cn.nukkit.plugin.PluginBase;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** The standalone Reaper Scythe custom item and its Bedrock resource pack. */
final class ReaperItem {
    static final String ID = "reaper_scythe";
    static final String PACK_FILE = "NEXORA_Reaper_Scythe.mcpack";

    private ReaperItem() {
    }

    /** Must be called from PluginBase.onLoad(), before clients can join. */
    static void register(PluginBase plugin) {
        try {
            var result = Item.registerCustomItem(Reaper.class);
            if (result.ok()) {
                plugin.getLogger().info("Кастомный предмет nexora:" + ID + " зарегистрирован.");
            } else {
                plugin.getLogger().warning("Коса Жнеца не зарегистрирована: " + result);
            }
        } catch (Throwable error) {
            plugin.getLogger().warning("Ошибка регистрации косы Жнеца: " + error);
        }
    }

    /** Copies the attachable/model pack into the server resource pack directory. */
    static void installPack(PluginBase plugin) {
        try (InputStream in = plugin.getResource(PACK_FILE)) {
            if (in == null) {
                plugin.getLogger().warning("В JAR отсутствует " + PACK_FILE + ".");
                return;
            }
            File folder = new File(plugin.getServer().getDataPath(), "resource_packs");
            if (!folder.isDirectory() && !folder.mkdirs()) {
                plugin.getLogger().warning("Не удалось создать папку resource_packs для косы Жнеца.");
                return;
            }
            byte[] bundled = in.readAllBytes();
            File target = new File(folder, PACK_FILE);
            if (target.isFile() && target.length() == bundled.length
                    && Arrays.equals(Files.readAllBytes(target.toPath()), bundled)) {
                return;
            }
            Files.copy(new ByteArrayInputStream(bundled), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.getLogger().warning("Ресурспак " + PACK_FILE + " установлен. Перезапусти сервер, чтобы клиенты получили 3D-модель косы.");
        } catch (Exception error) {
            plugin.getLogger().warning("Не удалось установить ресурспак косы Жнеца: " + error);
        }
    }

    public static final class Reaper extends ItemCustom {
        public Reaper() {
            super("nexora:" + ID, "Коса Жнеца", "nexora_reaper_scythe");
        }

        @Override
        public CustomItemDefinition getDefinition() {
            return CustomItemDefinition.simpleBuilder(this, CreativeItemCategory.ITEMS)
                    .allowOffHand(false)
                    .handEquipped(true)
                    .foil(true)
                    .build();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
