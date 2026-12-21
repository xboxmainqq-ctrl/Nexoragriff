package ru.nexora.medievalspawn;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.Task;

import java.util.List;

/**
 * NEXORA_MedievalSpawn: команда /spawnbuild строит средневековый город с замком вокруг игрока.
 */
public class MedievalSpawnPlugin extends PluginBase {
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    private static final int STEPS_PER_TICK = 2;

    private boolean building = false;

    @Override
    public void onEnable() {
        getLogger().info("NEXORA_MedievalSpawn enabled. Use /spawnbuild");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("spawnbuild")) return false;
        if (!(sender instanceof Player)) {
            sender.sendMessage(PREFIX + "§cКоманду можно использовать только в игре.");
            return true;
        }
        Player p = (Player) sender;
        if (!p.hasPermission("nexora.medievalspawn.build")) {
            p.sendMessage(PREFIX + "§cНет прав.");
            return true;
        }
        if (building) {
            p.sendMessage(PREFIX + "§eСпавн уже строится, подождите.");
            return true;
        }
        Level level = p.getLevel();
        int gy = p.getFloorY() - 1;
        int ox = p.getFloorX();
        int oz = p.getFloorZ();
        int half = SpawnGenerator.HALF;

        if (gy < SpawnGenerator.DEPTH_NEEDED + 4 || gy + SpawnGenerator.HEIGHT_NEEDED > 250) {
            p.sendMessage(PREFIX + "§cСлишком низко или высоко для постройки (нужно место на "
                    + SpawnGenerator.HEIGHT_NEEDED + " блоков вверх). Встаньте на землю на высоте 10–180.");
            return true;
        }
        boolean confirm = args.length > 0 && args[0].equalsIgnoreCase("confirm");
        if (!confirm) {
            p.sendMessage(PREFIX + "§eСпавн займёт квадрат §f" + (half * 2 + 1) + "×" + (half * 2 + 1)
                    + " §eблоков вокруг вас: от §f" + (ox - half) + ", " + (oz - half) + " §eдо §f"
                    + (ox + half) + ", " + (oz + half) + "§e.");
            p.sendMessage(PREFIX + "§cВсё в этой области будет стёрто! Сделайте копию мира.");
            p.sendMessage(PREFIX + "§aВстаньте в центр будущего спавна и введите §f/spawnbuild confirm");
            return true;
        }

        building = true;
        p.sendMessage(PREFIX + "§aНачинаю строительство... Это займёт около минуты.");

        final BlockSink sink = new LevelSink(level);
        final List<Runnable> steps = new SpawnGenerator(sink, ox, gy, oz).steps();
        final int total = steps.size();
        final int[] index = {0};
        final int[] lastPercent = {0};
        final String name = p.getName();

        getServer().getScheduler().scheduleRepeatingTask(this, new Task() {
            @Override
            public void onRun(int currentTick) {
                try {
                    for (int i = 0; i < STEPS_PER_TICK && index[0] < total; i++) {
                        steps.get(index[0]++).run();
                    }
                } catch (Throwable t) {
                    getLogger().error("Ошибка при строительстве спавна", t);
                    building = false;
                    Player pl = getServer().getPlayerExact(name);
                    if (pl != null) pl.sendMessage(PREFIX + "§cОшибка при строительстве, смотрите консоль.");
                    getHandler().cancel();
                    return;
                }
                int percent = index[0] * 100 / total;
                if (percent >= lastPercent[0] + 20 && percent < 100) {
                    lastPercent[0] = percent;
                    Player pl = getServer().getPlayerExact(name);
                    if (pl != null) pl.sendMessage(PREFIX + "§7Готово " + percent + "%");
                }
                if (index[0] >= total) {
                    finish(level, ox, gy, oz, name);
                    getHandler().cancel();
                }
            }
        }, 1);
        return true;
    }

    private void finish(Level level, int ox, int gy, int oz, String name) {
        building = false;
        int sx = ox + SpawnGenerator.SPAWN_X;
        int sz = oz + SpawnGenerator.SPAWN_Z;
        level.setSpawnLocation(new Vector3(sx + 0.5, gy + 1, sz + 0.5));
        Player pl = getServer().getPlayerExact(name);
        if (pl != null) {
            pl.sendMessage(PREFIX + "§aСпавн построен! Точка спавна мира перенесена на площадь.");
            pl.teleport(new Vector3(sx + 0.5, gy + 1, sz + 0.5));
        }
        getLogger().info("Medieval spawn built at " + ox + ", " + gy + ", " + oz);
    }

    /** Запись блоков прямо в мир Nukkit. */
    private static final class LevelSink implements BlockSink {
        private final Level level;

        LevelSink(Level level) {
            this.level = level;
        }

        @Override
        public void set(int x, int y, int z, int id, int meta) {
            level.setBlock(new Vector3(x, y, z), Block.get(id, meta), false, false);
        }

        @Override
        public int get(int x, int y, int z) {
            return level.getBlockIdAt(x, y, z);
        }
    }
}
