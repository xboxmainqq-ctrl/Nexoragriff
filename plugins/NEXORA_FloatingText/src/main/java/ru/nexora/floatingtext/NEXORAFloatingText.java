package ru.nexora.floatingtext;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.Task;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.*;

public final class NEXORAFloatingText extends PluginBase implements Listener {
    private Config stats;
    private Config holograms;
    private final Map<UUID, Long> joinedAt = new HashMap<>();
    private static final long KILL_CREDIT_WINDOW_MS = 15_000L;
    private final Map<UUID, DamageRecord> lastDamager = new HashMap<>();
    private final Map<String, Object> particles = new HashMap<>();
    private final Map<String, Level> particleLevels = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        stats = new Config(new File(getDataFolder(), "stats.yml"), Config.YAML);
        holograms = new Config(new File(getDataFolder(), "holograms.yml"), Config.YAML);
        getServer().getPluginManager().registerEvents(this, this);

        for (Player player : getServer().getOnlinePlayers().values()) {
            joinedAt.put(player.getUniqueId(), System.currentTimeMillis());
        }
        ensureSpawnText();
        refreshWelcome();
        refreshCaseLabels();
        refreshBoards();
        int seconds = Math.max(15, getConfig().getInt("spawn.update-seconds", 60));
        getServer().getScheduler().scheduleRepeatingTask(this, new Task() {
            @Override public void onRun(int currentTick) {
                refreshBoards();
                refreshCaseLabels();
            }
        }, seconds * 20);
        getLogger().info("NEXORA_FloatingText включён: приветствие, кейсы и 4 топа.");
    }

    @Override
    public void onDisable() {
        for (Map.Entry<UUID, Long> entry : joinedAt.entrySet()) {
            addPlaytime(entry.getKey(), Math.max(0L, (System.currentTimeMillis() - entry.getValue()) / 1000L));
        }
        joinedAt.clear();
        stats.save();
        holograms.save();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        joinedAt.put(id, System.currentTimeMillis());
        stats.set("players." + id + ".name", event.getPlayer().getName());
        stats.save();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Long started = joinedAt.remove(id);
        if (started != null) addPlaytime(id, Math.max(0L, (System.currentTimeMillis() - started) / 1000L));
        lastDamager.remove(id);
        lastDamager.values().removeIf(record -> record.attacker().equals(id));
        stats.save();
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (event.isCancelled()) return;
        if (event.getEntity() instanceof Player victim) {
            Player attacker = resolveAttacker(event.getDamager());
            if (attacker != null && !attacker.getUniqueId().equals(victim.getUniqueId())) {
                lastDamager.put(victim.getUniqueId(), new DamageRecord(attacker.getUniqueId(), System.currentTimeMillis()));
            }
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        DamageRecord record = lastDamager.remove(victim.getUniqueId());
        UUID killer = record != null && System.currentTimeMillis() - record.at() <= KILL_CREDIT_WINDOW_MS
                ? record.attacker() : null;
        if (killer != null && !killer.equals(victim.getUniqueId())) {
            String path = "players." + killer + ".kills";
            stats.set(path, stats.getInt(path, 0) + 1);
            stats.save();
        }
    }

    private Player resolveAttacker(Entity damager) {
        if (damager instanceof Player player) return player;
        for (String methodName : new String[]{"getShooter", "getOwner"}) {
            try {
                Object owner = damager.getClass().getMethod(methodName).invoke(damager);
                if (owner instanceof Player player) return player;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Projectile APIs differ between Nukkit-MOT builds; try the next accessor.
            }
        }
        return null;
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass()
                            .getMethod("hasPermission", java.util.UUID.class, String.class)
                            .invoke(donate, player.getUniqueId(), permission);
                    if (allowed instanceof Boolean) return (Boolean) allowed;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Fall back to the native permission system.
                }
            }
        }
        return sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("floattext")) return false;
        if (!hasUnifiedPermission(sender, "nexora.floatingtext.admin")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cКоманда доступна только в игре.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e/floattext welcome §7— приветствие в твоей точке");
            sender.sendMessage("§e/floattext top <coins|online|kills|clans> §7— поставить топ");
            sender.sendMessage("§e/floattext refresh §7— обновить таблички и кейсы");
            sender.sendMessage("§e/floattext remove <welcome|coins|online|kills|clans> §7— убрать текст");
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("welcome")) {
            saveLocation("welcome", player);
            hideParticle("welcome");
            holograms.set("texts.welcome", getConfig().getString("spawn.welcome"));
            holograms.save();
            spawnText("welcome", player.getLevel(), player, "§l§6✦ NEXORA ✦", "§fДобро пожаловать на сервер!\n§7Приятной игры!");
            player.sendMessage("§aПриветствие установлено в твоей точке.");
            return true;
        }
        if (action.equals("top") && args.length >= 2) {
            String type = normalizeTop(args[1]);
            if (type == null) {
                player.sendMessage("§cТип: coins, online, kills или clans.");
                return true;
            }
            saveLocation(type, player);
            hideParticle(type);
            holograms.save();
            refreshBoards();
            player.sendMessage("§aТоп " + type + " установлен здесь.");
            return true;
        }
        if (action.equals("remove") && args.length >= 2) {
            String id = args[1].toLowerCase(Locale.ROOT);
            if (!Set.of("welcome", "coins", "online", "kills", "clans").contains(id)) {
                player.sendMessage("§cНеизвестный текст.");
                return true;
            }
            holograms.set("locations." + id, null);
            holograms.save();
            hideParticle(id);
            player.sendMessage("§aТочка текста удалена. При необходимости используй /floattext refresh.");
            return true;
        }
        if (action.equals("refresh")) {
            refreshBoards();
            refreshCaseLabels();
            player.sendMessage("§aЛетающий текст обновлён.");
            return true;
        }
        player.sendMessage("§eИспользуй /floattext для списка команд.");
        return true;
    }

    private String normalizeTop(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "coins", "money", "монеты", "деньги" -> "coins";
            case "online", "playtime", "время", "онлайн" -> "online";
            case "kills", "kill", "убийства", "киллы" -> "kills";
            case "clans", "clan", "кланы" -> "clans";
            default -> null;
        };
    }

    private void ensureSpawnText() {
        if (!getConfig().getBoolean("spawn.enabled", true)) return;
        Level level = getServer().getDefaultLevel();
        if (level == null) return;
        Vector3 spawn = level.getSpawnLocation();
        if (!holograms.exists("locations.welcome")) {
            holograms.set("locations.welcome.world", level.getName());
            holograms.set("locations.welcome.x", spawn.x);
            holograms.set("locations.welcome.y", spawn.y + 3.0);
            holograms.set("locations.welcome.z", spawn.z);
            holograms.save();
        }
        String[] ids = {"coins", "online", "kills", "clans"};
        double[][] offsets = {{3.5, 0}, {-3.5, 0}, {0, 3.5}, {0, -3.5}};
        for (int i = 0; i < ids.length; i++) {
            if (!getConfig().getBoolean("spawn.boards." + ids[i], true)) continue;
            String id = ids[i];
            if (!holograms.exists("locations." + id)) {
                holograms.set("locations." + id + ".world", level.getName());
                holograms.set("locations." + id + ".x", spawn.x + offsets[i][0]);
                holograms.set("locations." + id + ".y", spawn.y + 2.4);
                holograms.set("locations." + id + ".z", spawn.z + offsets[i][1]);
            }
        }
        holograms.save();
    }

    private void saveLocation(String id, Player player) {
        holograms.set("locations." + id + ".world", player.getLevel().getName());
        holograms.set("locations." + id + ".x", player.getX());
        holograms.set("locations." + id + ".y", player.getY() + 2.2);
        holograms.set("locations." + id + ".z", player.getZ());
        holograms.save();
    }

    private void refreshWelcome() {
        Location location = location("welcome");
        if (location == null) return;
        String body = holograms.getString("texts.welcome", getConfig().getString("spawn.welcome", "§fДобро пожаловать на сервер!"));
        spawnRaw("welcome", location.level, location.position, "§l§6✦ NEXORA ✦", body);
    }

    private void refreshBoards() {
        refreshBoard("coins", "§l§6ТОП МОНЕТ", topCoins());
        refreshBoard("online", "§l§bТОП ОНЛАЙНА", topPlaytime());
        refreshBoard("kills", "§l§cТОП УБИЙСТВ", topKills());
        refreshBoard("clans", "§l§dТОП КЛАНОВ", topClans());
    }

    private void refreshBoard(String id, String title, List<String> rows) {
        Location location = location(id);
        if (location == null) return;
        StringBuilder text = new StringBuilder("§7Топ игроков сервера\n");
        if (rows.isEmpty()) text.append("§8Пока нет данных");
        else for (String row : rows) text.append(row).append("\n");
        spawnRaw(id, location.level, location.position, title, text.toString());
    }

    private List<String> topCoins() {
        Config economy = survivalConfig("economy.yml");
        if (economy == null) return List.of("§cNEXORA_Survival не найден");
        ConfigSection section = economy.getSection("balances");
        List<Map.Entry<String, Long>> rows = new ArrayList<>();
        for (String uuid : section.getKeys(false)) rows.add(Map.entry(uuid, economy.getLong("balances." + uuid, 0L)));
        rows.sort((a,b) -> Long.compare(b.getValue(), a.getValue()));
        List<String> out = new ArrayList<>();
        for (int i=0; i<Math.min(10, rows.size()); i++) {
            String id=rows.get(i).getKey();
            String name=economy.getString("names."+id, shortId(id));
            out.add(place(i)+" §f"+name+" §8— §e"+rows.get(i).getValue()+" монет");
        }
        return out;
    }

    private List<String> topPlaytime() {
        List<Map.Entry<String, Long>> rows = new ArrayList<>();
        ConfigSection section = stats.getSection("players");
        for (String id : section.getKeys(false)) {
            long seconds = stats.getLong("players."+id+".playtime", 0L);
            try {
                Long started = joinedAt.get(UUID.fromString(id));
                if (started != null) seconds += Math.max(0L,(System.currentTimeMillis()-started)/1000L);
            } catch (IllegalArgumentException malformedId) {
                getLogger().warning("Пропущен некорректный UUID в stats.yml: " + id);
                continue;
            }
            rows.add(Map.entry(id, seconds));
        }
        rows.sort((a,b)->Long.compare(b.getValue(),a.getValue()));
        List<String> out = new ArrayList<>();
        for(int i=0;i<Math.min(10,rows.size());i++){
            String id=rows.get(i).getKey();
            String name=stats.getString("players."+id+".name", shortId(id));
            out.add(place(i)+" §f"+name+" §8— §b"+formatTime(rows.get(i).getValue()));
        }
        return out;
    }

    private List<String> topKills() {
        List<Map.Entry<String, Integer>> rows = new ArrayList<>();
        ConfigSection section = stats.getSection("players");
        for (String id : section.getKeys(false)) rows.add(Map.entry(id, stats.getInt("players."+id+".kills", 0)));
        rows.sort((a,b)->Integer.compare(b.getValue(),a.getValue()));
        List<String> out = new ArrayList<>();
        for(int i=0;i<Math.min(10,rows.size());i++){
            String id=rows.get(i).getKey();
            String name=stats.getString("players."+id+".name", shortId(id));
            out.add(place(i)+" §f"+name+" §8— §c"+rows.get(i).getValue()+" убийств");
        }
        return out;
    }

    private List<String> topClans() {
        Config clans = survivalConfig("clans.yml");
        if (clans == null) return List.of("§cNEXORA_Survival не найден");
        ConfigSection section = clans.getSection("clans");
        List<Map.Entry<String, Integer>> rows = new ArrayList<>();
        for (String id : section.getKeys(false)) {
            String name = clans.getString("clans."+id+".name", id);
            int members = clans.getStringList("clans."+id+".members").size() + 1;
            rows.add(Map.entry(name, members));
        }
        rows.sort((a,b)->Integer.compare(b.getValue(),a.getValue()));
        List<String> out = new ArrayList<>();
        for(int i=0;i<Math.min(10,rows.size());i++){
            Map.Entry<String,Integer> row=rows.get(i);
            out.add(place(i)+" §f"+row.getKey()+" §8— §d"+row.getValue()+" участников");
        }
        return out;
    }

    private Config survivalConfig(String file) {
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) return null;
        File data = new File(survival.getDataFolder(), file);
        return data.exists() ? new Config(data, Config.YAML) : null;
    }

    private void addPlaytime(UUID id, long seconds) {
        String path = "players."+id+".playtime";
        stats.set(path, stats.getLong(path,0L)+seconds);
    }

    private String place(int index) {
        return switch(index) { case 0 -> "§6①"; case 1 -> "§f②"; case 2 -> "§c③"; default -> "§8"+(index+1)+"."; };
    }

    private String formatTime(long seconds) {
        long hours=seconds/3600L, minutes=(seconds%3600L)/60L;
        return hours+"ч "+minutes+"м";
    }

    private String shortId(String id) { return id.length()>8 ? id.substring(0,8) : id; }

    public void refreshCaseHolograms() { refreshCaseLabels(); }

    private void refreshCaseLabels() {
        Set<String> active = new HashSet<>();
        Plugin cases = getServer().getPluginManager().getPlugin("NEXORA_Cases");
        if (cases == null || !cases.isEnabled()) return;
        File file = new File(cases.getDataFolder(), "case-blocks.yml");
        if (!file.exists()) return;
        Config cfg = new Config(file, Config.YAML);
        Map<String,String> labels = Map.of("keys","§l§bКЕЙС КЛЮЧЕЙ","nexcoins","§l§6КЕЙС NEXCOINS","donate","§l§6КЕЙС ДОНАТА","items","§l§dКЕЙС ДОНАТ-ПРЕДМЕТОВ");
        for (String entry : cfg.getStringList("locations")) {
            String[] p = entry.split("\\|",5);
            if(p.length!=5) continue;
            String title=labels.get(p[4].toLowerCase(Locale.ROOT));
            if(title==null) continue;
            Level level=getServer().getLevelByName(p[0]);
            if(level==null) continue;
            try {
                Vector3 pos = new Vector3(Double.parseDouble(p[1]) + 0.5,
                        Double.parseDouble(p[2]) + 1.65, Double.parseDouble(p[3]) + 0.5);
                String id = "case_" + p[0] + "_" + p[1] + "_" + p[2] + "_" + p[3];
                active.add(id);
                spawnRaw(id, level, pos, title, "§7Нажми, чтобы открыть");
            } catch (NumberFormatException malformedLocation) {
                getLogger().warning("Пропущена некорректная координата кейса: " + entry);
            }
        }
        List<String> stale = new ArrayList<>();
        for (String id : particles.keySet()) if (id.startsWith("case_") && !active.contains(id)) stale.add(id);
        for (String id : stale) hideParticle(id);
    }

    private Location location(String id) {
        if (!holograms.exists("locations."+id)) return null;
        String world=holograms.getString("locations."+id+".world","");
        Level level=getServer().getLevelByName(world);
        if(level==null) return null;
        Vector3 pos=new Vector3(holograms.getDouble("locations."+id+".x"),holograms.getDouble("locations."+id+".y"),holograms.getDouble("locations."+id+".z"));
        return new Location(level,pos);
    }

    private void spawnText(String id, Level level, Player player, String title, String body) {
        spawnRaw(id,level,new Vector3(player.getX(),player.getY()+2.2,player.getZ()),title,body);
    }

    private void spawnRaw(String id, Level level, Vector3 pos, String title, String body) {
        try {
            Class<?> type=Class.forName("cn.nukkit.level.particle.FloatingTextParticle");
            Object particle=particles.get(id);
            if(particle!=null && particleLevels.get(id)!=level) {
                hideParticle(id);
                particle=null;
            }
            if(particle==null){
                Constructor<?> constructor=type.getConstructor(Vector3.class,String.class,String.class);
                particle=constructor.newInstance(pos,title,body);
                particles.put(id,particle);
            } else {
                invokeTextSetter(particle,"setTitle",title);
                invokeTextSetter(particle,"setText",body);
            }
            particleLevels.put(id,level);
            sendParticle(level,particle);
        } catch (ReflectiveOperationException error) {
            getLogger().warning("Не удалось создать летающий текст: "+error.getMessage());
        }
    }

    private void hideParticle(String id) {
        Object particle=particles.remove(id);
        Level level=particleLevels.remove(id);
        if(particle==null || level==null) return;
        try {
            particle.getClass().getMethod("setInvisible",boolean.class).invoke(particle,true);
            sendParticle(level,particle);
        } catch (ReflectiveOperationException ignored) {}
    }

    private void sendParticle(Level level,Object particle) throws ReflectiveOperationException {
        for(Method method:level.getClass().getMethods()){
            if(method.getName().equals("addParticle") && method.getParameterCount()==1 && method.getParameterTypes()[0].isInstance(particle)){
                method.invoke(level,particle);
                return;
            }
        }
        getLogger().warning("В этой сборке Nukkit-MOT не найден Level.addParticle для летающего текста.");
    }

    private void invokeTextSetter(Object particle,String methodName,String value) {
        try { particle.getClass().getMethod(methodName,String.class).invoke(particle,value); }
        catch (ReflectiveOperationException ignored) {}
    }

    private record DamageRecord(UUID attacker, long at) {}

    private record Location(Level level, Vector3 position) {}
}
