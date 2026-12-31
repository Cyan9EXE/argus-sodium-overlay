package dev.argusoverlay.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background telemetry client speaking the official read-only Argus MCP protocol (`argus.exe --mcp`)
 * over stdio, supplemented by optional real-time NVML GPU graphics clock readings.
 */
public final class ArgusMcpClient {
    private static final String INIT_REQUEST =
            "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"argus-sodium-overlay\",\"version\":\"1.0.0\"}}}";
    private static final String INIT_NOTIFY =
            "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";

    private final ArgusOverlayConfig config;
    private final NvmlGpuClockReader nvmlClockReader = new NvmlGpuClockReader();
    private final EnumMap<ArgusTelemetrySnapshot.MetricKey, ArgusTelemetrySnapshot.RingBuffer> historyBuffers =
            new EnumMap<>(ArgusTelemetrySnapshot.MetricKey.class);
    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile ArgusTelemetrySnapshot latestSnapshot = ArgusTelemetrySnapshot.disconnected("连接 Argus 中...");
    private Thread workerThread;
    private volatile Process currentProcess;

    private int requestId = 10;
    private long lastHistoryMomentPollMs = 0L;
    private Double cachedArgusGpuClockMHz = null;

    public ArgusMcpClient(ArgusOverlayConfig config) {
        this.config = config;
        for (ArgusTelemetrySnapshot.MetricKey key : ArgusTelemetrySnapshot.MetricKey.values()) {
            historyBuffers.put(key, new ArgusTelemetrySnapshot.RingBuffer());
        }
    }

    public ArgusTelemetrySnapshot getSnapshot() {
        return latestSnapshot;
    }

    public synchronized void start() {
        if (running.getAndSet(true)) return;
        workerThread = new Thread(this::pollLoop, "Argus-MCP-Telemetry");
        workerThread.setDaemon(true);
        workerThread.start();
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "Argus-MCP-Shutdown"));
    }

    public void stop() {
        running.set(false);
        destroyProcess();
        nvmlClockReader.shutdown();
        Thread t = workerThread;
        if (t != null) {
            t.interrupt();
        }
    }

    private void pollLoop() {
        long backoffMs = 1500L;
        BufferedWriter stdin = null;
        BufferedReader stdout = null;

        while (running.get()) {
            try {
                if (!config.enabled) {
                    sleepQuietly(500L);
                    continue;
                }

                if (currentProcess == null || !currentProcess.isAlive() || stdin == null || stdout == null) {
                    destroyProcess();
                    stdin = null;
                    stdout = null;

                    Path exe = resolveArgusExecutable();
                    if (exe == null) {
                        latestSnapshot = ArgusTelemetrySnapshot.disconnected("未找到 argus.exe");
                        sleepQuietly(backoffMs);
                        backoffMs = Math.min(10000L, backoffMs * 2L);
                        continue;
                    }

                    ProcessBuilder pb = new ProcessBuilder(exe.toString(), "--mcp");
                    pb.redirectErrorStream(false);
                    Process proc = pb.start();
                    currentProcess = proc;

                    // Drain stderr quietly on daemon thread so child process never blocks
                    Thread errDrain = new Thread(() -> drainStderr(proc), "Argus-MCP-Stderr");
                    errDrain.setDaemon(true);
                    errDrain.start();

                    stdin = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8));
                    stdout = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));

                    stdin.write(INIT_REQUEST);
                    stdin.newLine();
                    stdin.flush();

                    String initLine = stdout.readLine();
                    if (initLine == null || initLine.isEmpty()) {
                        throw new IOException("Argus MCP initialize returned EOF");
                    }

                    stdin.write(INIT_NOTIFY);
                    stdin.newLine();
                    stdin.flush();

                    backoffMs = 1500L;
                }

                JsonObject overview = callTool(stdin, stdout, "get_overview", "{}");
                if (overview == null) {
                    latestSnapshot = ArgusTelemetrySnapshot.disconnected("请开启 Argus AI 访问");
                    sleepQuietly(2500L);
                    continue;
                }

                long now = System.currentTimeMillis();
                Double gpuClockMHz = null;

                // Try real-time NVML graphics clock first when NVIDIA GPU is selected
                SelectedGpu selectedGpu = selectGpu(overview);
                boolean isNvidia = selectedGpu != null && selectedGpu.name != null
                        && selectedGpu.name.toLowerCase(Locale.ROOT).contains("nvidia");
                if (isNvidia) {
                    gpuClockMHz = nvmlClockReader.readGraphicsClockMHz(0);
                }

                // Fallback or periodic refresh from Argus get_history_moment for GPU clock
                if (gpuClockMHz == null) {
                    if (cachedArgusGpuClockMHz == null || (now - lastHistoryMomentPollMs) >= 3500L) {
                        JsonObject moment = callTool(stdin, stdout, "get_history_moment", "{\"at\":\"now\",\"limit\":1}");
                        if (moment != null) {
                            Double parsedClock = extractGpuClockFromMoment(moment, selectedGpu);
                            if (parsedClock != null) {
                                cachedArgusGpuClockMHz = parsedClock;
                            }
                            lastHistoryMomentPollMs = now;
                        }
                    }
                    gpuClockMHz = cachedArgusGpuClockMHz;
                }

                latestSnapshot = buildSnapshot(overview, selectedGpu, gpuClockMHz, now);
                sleepQuietly(Math.max(250, config.refreshIntervalMs));
            } catch (Throwable t) {
                destroyProcess();
                stdin = null;
                stdout = null;
                latestSnapshot = ArgusTelemetrySnapshot.disconnected("Argus 未连接");
                sleepQuietly(backoffMs);
                backoffMs = Math.min(8000L, backoffMs + 1500L);
            }
        }
        destroyProcess();
    }

    private JsonObject callTool(BufferedWriter stdin, BufferedReader stdout, String toolName, String argsJson) throws IOException {
        int id = requestId++;
        String req = "{\"jsonrpc\":\"2.0\",\"id\":" + id
                + ",\"method\":\"tools/call\",\"params\":{\"name\":\"" + toolName
                + "\",\"arguments\":" + argsJson + "}}";
        stdin.write(req);
        stdin.newLine();
        stdin.flush();

        String line = stdout.readLine();
        if (line == null) {
            throw new IOException("Argus MCP stream closed");
        }
        JsonElement rootEl = JsonParser.parseString(line);
        if (!rootEl.isJsonObject()) return null;
        JsonObject root = rootEl.getAsJsonObject();
        if (root.has("error")) return null;
        JsonObject result = getObject(root, "result");
        if (result == null) return null;
        if (result.has("isError") && result.get("isError").isJsonPrimitive() && result.get("isError").getAsBoolean()) {
            return null;
        }
        JsonArray content = getArray(result, "content");
        if (content == null || content.size() == 0) return null;
        JsonObject first = content.get(0).isJsonObject() ? content.get(0).getAsJsonObject() : null;
        if (first == null || !first.has("text")) return null;
        String text = first.get("text").getAsString();
        JsonElement inner = JsonParser.parseString(text);
        return inner.isJsonObject() ? inner.getAsJsonObject() : null;
    }

    private ArgusTelemetrySnapshot buildSnapshot(JsonObject overview, SelectedGpu gpu, Double gpuClockMHz, long nowMs) {
        JsonObject cpu = getObject(overview, "cpu");
        String cpuName = cpu != null ? getString(cpu, "name", "") : "";
        Double cpuUsage = cpu != null ? getDouble(cpu, "usagePercent") : null;
        Double cpuTemp = cpu != null ? getDouble(cpu, "packageCelsius") : null;
        Double cpuClock = cpu != null ? getDouble(cpu, "clockMHz") : null;
        Double cpuPower = cpu != null ? getDouble(cpu, "packageWatts") : null;

        JsonObject mem = getObject(overview, "memory");
        Double memUsedMiB = mem != null ? getDouble(mem, "usedMiB") : null;
        Double memTotalMiB = mem != null ? getDouble(mem, "totalMiB") : null;
        Double memUsedGiB = memUsedMiB != null ? memUsedMiB / 1024.0 : null;
        Double memTotalGiB = memTotalMiB != null ? memTotalMiB / 1024.0 : null;
        Double memUsedPct = mem != null ? getDouble(mem, "usedPercent") : null;
        Double memTemp = mem != null ? getDouble(mem, "hottestModuleCelsius") : null;

        String gpuName = gpu != null ? gpu.name : "";
        Double gpuUsage = gpu != null ? gpu.usagePercent : null;
        Double vramUsedGiB = (gpu != null && gpu.dedicatedUsedMiB != null) ? gpu.dedicatedUsedMiB / 1024.0 : null;
        Double vramTotalGiB = (gpu != null && gpu.dedicatedTotalMiB != null) ? gpu.dedicatedTotalMiB / 1024.0 : null;
        Double vramUsedPct = null;
        if (gpu != null && gpu.dedicatedUsedMiB != null && gpu.dedicatedTotalMiB != null && gpu.dedicatedTotalMiB > 0.0) {
            vramUsedPct = Math.max(0.0, Math.min(100.0, (gpu.dedicatedUsedMiB / gpu.dedicatedTotalMiB) * 100.0));
        }
        Double gpuPower = gpu != null ? gpu.watts : null;
        Double gpuTemp = gpu != null ? gpu.celsius : null;

        Double diskTemp = extractHottestDiskTemp(overview);

        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.CPU_USAGE).push(cpuUsage);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.CPU_TEMP).push(cpuTemp);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.CPU_CLOCK).push(cpuClock);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.CPU_POWER).push(cpuPower);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.MEM_USED).push(memUsedGiB);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.MEM_TEMP).push(memTemp);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.GPU_USAGE).push(gpuUsage);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.VRAM_USAGE).push(vramUsedPct);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.GPU_CLOCK).push(gpuClockMHz);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.GPU_POWER).push(gpuPower);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.GPU_TEMP).push(gpuTemp);
        historyBuffers.get(ArgusTelemetrySnapshot.MetricKey.DISK_TEMP).push(diskTemp);

        EnumMap<ArgusTelemetrySnapshot.MetricKey, float[]> histCopy =
                new EnumMap<>(ArgusTelemetrySnapshot.MetricKey.class);
        for (Map.Entry<ArgusTelemetrySnapshot.MetricKey, ArgusTelemetrySnapshot.RingBuffer> entry : historyBuffers.entrySet()) {
            histCopy.put(entry.getKey(), entry.getValue().copyOrdered());
        }

        return new ArgusTelemetrySnapshot(
                true, "OK", nowMs,
                cpuName, cpuUsage, cpuTemp, cpuClock, cpuPower,
                memUsedGiB, memTotalGiB, memUsedPct, memTemp,
                gpuName, gpuUsage, vramUsedPct, vramUsedGiB, vramTotalGiB, gpuClockMHz, gpuPower, gpuTemp,
                diskTemp,
                histCopy
        );
    }

    private SelectedGpu selectGpu(JsonObject overview) {
        JsonArray gpus = getArray(overview, "gpus");
        if (gpus == null || gpus.size() == 0) return null;

        int preferredIdx = config.gpuIndex;
        if (preferredIdx >= 0 && preferredIdx < gpus.size() && gpus.get(preferredIdx).isJsonObject()) {
            return parseGpu(gpus.get(preferredIdx).getAsJsonObject());
        }

        // Auto-select primary discrete GPU (largest dedicated VRAM, preferring NVIDIA/AMD discrete)
        SelectedGpu best = null;
        double bestScore = -1.0;
        for (int i = 0; i < gpus.size(); i++) {
            if (!gpus.get(i).isJsonObject()) continue;
            SelectedGpu candidate = parseGpu(gpus.get(i).getAsJsonObject());
            double vram = candidate.dedicatedTotalMiB != null ? candidate.dedicatedTotalMiB : 0.0;
            double bonus = 0.0;
            String lower = candidate.name.toLowerCase(Locale.ROOT);
            if (lower.contains("nvidia") || lower.contains("rtx") || lower.contains("gtx") || lower.contains("rx ")) {
                bonus = 2048.0;
            }
            double score = vram + bonus;
            if (best == null || score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    private static SelectedGpu parseGpu(JsonObject obj) {
        SelectedGpu g = new SelectedGpu();
        g.name = getString(obj, "name", "");
        g.usagePercent = getDouble(obj, "usagePercent");
        g.dedicatedUsedMiB = getDouble(obj, "dedicatedUsedMiB");
        g.dedicatedTotalMiB = getDouble(obj, "dedicatedTotalMiB");
        g.celsius = getDouble(obj, "celsius");
        g.watts = getDouble(obj, "watts");
        return g;
    }

    private static Double extractGpuClockFromMoment(JsonObject moment, SelectedGpu selectedGpu) {
        JsonObject system = getObject(moment, "system");
        if (system == null) return null;

        double targetBytes = (selectedGpu != null && selectedGpu.dedicatedTotalMiB != null)
                ? selectedGpu.dedicatedTotalMiB * 1024.0 * 1024.0
                : -1.0;

        String bestPrefix = null;
        double bestDiff = Double.MAX_VALUE;
        double maxDedicated = -1.0;

        for (Map.Entry<String, JsonElement> entry : system.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("gpu.") && key.endsWith(".clock")) {
                String prefix = key.substring(0, key.length() - ".clock".length());
                Double clockVal = asDouble(entry.getValue());
                if (clockVal == null) continue;
                Double dedTotal = getDouble(system, prefix + ".dedicatedTotal");
                if (targetBytes > 0.0 && dedTotal != null) {
                    double diff = Math.abs(dedTotal - targetBytes);
                    if (diff < bestDiff) {
                        bestDiff = diff;
                        bestPrefix = prefix;
                    }
                } else {
                    double v = dedTotal != null ? dedTotal : 0.0;
                    if (bestPrefix == null || v > maxDedicated) {
                        maxDedicated = v;
                        bestPrefix = prefix;
                    }
                }
            }
        }
        return bestPrefix != null ? getDouble(system, bestPrefix + ".clock") : null;
    }

    private static Double extractHottestDiskTemp(JsonObject overview) {
        JsonArray disks = getArray(overview, "disks");
        if (disks == null) return null;
        Double maxTemp = null;
        for (int i = 0; i < disks.size(); i++) {
            if (!disks.get(i).isJsonObject()) continue;
            Double c = getDouble(disks.get(i).getAsJsonObject(), "celsius");
            if (c != null && (maxTemp == null || c > maxTemp)) {
                maxTemp = c;
            }
        }
        return maxTemp;
    }

    private Path resolveArgusExecutable() {
        String override = config.argusExecutablePath;
        if (override != null && !override.trim().isEmpty()) {
            Path p = Paths.get(override.trim());
            if (Files.isRegularFile(p)) return p;
        }
        String programFiles = System.getenv("ProgramFiles");
        String programFilesX86 = System.getenv("ProgramFiles(x86)");
        String localAppData = System.getenv("LOCALAPPDATA");

        Path[] candidates = new Path[]{
                Paths.get(programFiles != null ? programFiles : "C:\\Program Files", "Argus", "argus.exe"),
                Paths.get(localAppData != null ? localAppData : "", "Programs", "Argus", "argus.exe"),
                Paths.get(programFilesX86 != null ? programFilesX86 : "C:\\Program Files (x86)", "Argus", "argus.exe"),
                Paths.get("C:\\Program Files\\Argus\\argus.exe")
        };
        for (Path p : candidates) {
            if (p != null && Files.isRegularFile(p)) {
                return p;
            }
        }
        return null;
    }

    private void destroyProcess() {
        Process p = currentProcess;
        currentProcess = null;
        if (p != null) {
            try {
                p.destroy();
            } catch (Throwable ignored) {
            }
            try {
                if (p.isAlive()) {
                    p.destroyForcibly();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static void drainStderr(Process proc) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getErrorStream(), StandardCharsets.UTF_8))) {
            while (br.readLine() != null) {
                // discard stderr
            }
        } catch (IOException ignored) {
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static JsonObject getObject(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return null;
        JsonElement el = obj.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    private static JsonArray getArray(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return null;
        JsonElement el = obj.get(key);
        return el != null && el.isJsonArray() ? el.getAsJsonArray() : null;
    }

    private static String getString(JsonObject obj, String key, String def) {
        if (obj == null || !obj.has(key)) return def;
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive()) ? el.getAsString() : def;
    }

    private static Double getDouble(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return null;
        return asDouble(obj.get(key));
    }

    private static Double asDouble(JsonElement el) {
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return null;
        try {
            return el.getAsDouble();
        } catch (Exception e) {
            return null;
        }
    }

    private static final class SelectedGpu {
        String name;
        Double usagePercent;
        Double dedicatedUsedMiB;
        Double dedicatedTotalMiB;
        Double celsius;
        Double watts;
    }
}
