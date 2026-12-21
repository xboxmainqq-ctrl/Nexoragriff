package ru.nexora.diagnostics;

import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.Task;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Map;

public final class NEXORADiagnostics extends PluginBase {
    private static final long SLOW_TICK_NS = 100_000_000L;
    private long previousTickNs;
    private long sampleStartNs;
    private long tickCount;
    private long slowTicks;
    private long maxTickNs;
    private long totalTickNs;
    private long lastReportedGcCount;
    private long lastReportedGcMs;
    private BufferedWriter csv;
    private Path dataDir;

    @Override
    public void onEnable() {
        dataDir = getDataFolder().toPath();
        try {
            Files.createDirectories(dataDir);
            Path csvPath = dataDir.resolve("ticks.csv");
            boolean header = !Files.exists(csvPath) || Files.size(csvPath) == 0;
            csv = Files.newBufferedWriter(csvPath, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (header) csv.write("time,interval_ms,ticks_per_sample,avg_tick_ms,max_tick_ms,slow_ticks,online,heap_used_mb,heap_committed_mb,gc_count,gc_time_ms\n");
            csv.flush();
        } catch (IOException e) {
            getLogger().error("Cannot open diagnostics CSV", e);
        }
        previousTickNs = System.nanoTime();
        sampleStartNs = previousTickNs;
        getServer().getScheduler().scheduleRepeatingTask(this, new Task() {
            @Override public void onRun(int currentTick) { sampleTick(); }
        }, 1);
        getLogger().info("NEXORA_Diagnostics 1.0.0 enabled. Use /nexoradiag after reproducing a freeze.");
    }

    private void sampleTick() {
        long now = System.nanoTime();
        long interval = Math.max(0L, now - previousTickNs);
        previousTickNs = now;
        tickCount++;
        totalTickNs += interval;
        maxTickNs = Math.max(maxTickNs, interval);
        if (interval >= SLOW_TICK_NS) slowTicks++;

        if (now - sampleStartNs >= 1_000_000_000L) {
            writeSample(now, interval);
            sampleStartNs = now;
            tickCount = 0;
            totalTickNs = 0;
            maxTickNs = 0;
            slowTicks = 0;
        }
    }

    private void writeSample(long now, long lastInterval) {
        if (csv == null) return;
        try {
            MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
            MemoryUsage heap = memory.getHeapMemoryUsage();
            long gcCount = 0, gcMs = 0;
            for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
                if (gc.getCollectionCount() > 0) gcCount += gc.getCollectionCount();
                if (gc.getCollectionTime() > 0) gcMs += gc.getCollectionTime();
            }
            double avg = tickCount == 0 ? 0 : (totalTickNs / 1_000_000.0) / tickCount;
            double max = maxTickNs / 1_000_000.0;
            double interval = lastInterval / 1_000_000.0;
            csv.write(String.format(java.util.Locale.ROOT,
                    "%s,%.3f,%d,%.3f,%.3f,%d,%d,%d,%d,%d,%d%n",
                    Instant.now(), interval, tickCount, avg, max, slowTicks,
                    getServer().getOnlinePlayers().size(), heap.getUsed() / 1048576L,
                    heap.getCommitted() / 1048576L, gcCount, gcMs));
            csv.flush();
        } catch (Exception e) {
            getLogger().warning("Diagnostics sample failed: " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("nexoradiag")) return false;
        try {
            Files.createDirectories(dataDir);
            Path report = dataDir.resolve("report-" + System.currentTimeMillis() + ".txt");
            long gcCount = 0, gcMs = 0;
            StringBuilder out = new StringBuilder();
            out.append("NEXORA Diagnostics 1.0.0\n");
            out.append("Generated: ").append(Instant.now()).append('\n');
            out.append("Server: ").append(getServer().getName()).append('\n');
            out.append("Online players: ").append(getServer().getOnlinePlayers().size()).append('\n');
            out.append("Java: ").append(System.getProperty("java.version")).append('\n');
            out.append("OS: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version")).append('\n');
            MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            out.append("Heap used/committed/max MB: ").append(heap.getUsed()/1048576L).append('/')
                    .append(heap.getCommitted()/1048576L).append('/').append(heap.getMax()/1048576L).append('\n');
            for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
                out.append("GC ").append(gc.getName()).append(": count=").append(gc.getCollectionCount())
                        .append(", time_ms=").append(gc.getCollectionTime()).append('\n');
                if (gc.getCollectionCount() > 0) gcCount += gc.getCollectionCount();
                if (gc.getCollectionTime() > 0) gcMs += gc.getCollectionTime();
            }
            out.append("GC_TOTAL count=").append(gcCount).append(", time_ms=").append(gcMs).append('\n');
            out.append("\nTHREAD DUMP\n");
            for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
                Thread thread = entry.getKey();
                out.append("\n--- ").append(thread.getName()).append(" id=").append(thread.getId())
                        .append(" state=").append(thread.getState()).append(" daemon=").append(thread.isDaemon()).append(" ---\n");
                for (StackTraceElement frame : entry.getValue()) out.append("    at ").append(frame).append('\n');
            }
            Files.writeString(report, out.toString(), StandardCharsets.UTF_8);
            sender.sendMessage("§a[NEXORA] Отчёт сохранён: plugins/NEXORA_Diagnostics/" + report.getFileName());
            sender.sendMessage("§eОтправь сюда этот TXT и файл ticks.csv.");
            getLogger().info("Diagnostics report written: " + report.getFileName());
        } catch (Exception e) {
            sender.sendMessage("§cНе удалось сохранить отчёт: " + e.getMessage());
            getLogger().error("Could not write diagnostics report", e);
        }
        return true;
    }

    @Override
    public void onDisable() {
        if (csv != null) {
            try { csv.flush(); csv.close(); } catch (IOException ignored) { }
        }
    }
}
