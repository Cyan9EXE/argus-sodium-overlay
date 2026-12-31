package dev.argusoverlay.core;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class ArgusTelemetrySnapshot {
    public static final int HISTORY_CAPACITY = 48;

    public enum MetricKey {
        CPU_USAGE,
        CPU_TEMP,
        CPU_CLOCK,
        CPU_POWER,
        MEM_USED,
        MEM_TEMP,
        GPU_USAGE,
        VRAM_USAGE,
        GPU_CLOCK,
        GPU_POWER,
        GPU_TEMP,
        DISK_TEMP
    }

    public final boolean connected;
    public final String statusMessage;
    public final long lastUpdatedMs;

    public final String cpuName;
    public final Double cpuUsagePercent;
    public final Double cpuTempC;
    public final Double cpuClockMHz;
    public final Double cpuPowerW;

    public final Double memUsedGiB;
    public final Double memTotalGiB;
    public final Double memUsedPercent;
    public final Double memTempC;

    public final String gpuName;
    public final Double gpuUsagePercent;
    public final Double vramUsedPercent;
    public final Double vramUsedGiB;
    public final Double vramTotalGiB;
    public final Double gpuClockMHz;
    public final Double gpuPowerW;
    public final Double gpuTempC;

    public final Double diskTempC;

    private final Map<MetricKey, float[]> histories;

    public ArgusTelemetrySnapshot(
            boolean connected,
            String statusMessage,
            long lastUpdatedMs,
            String cpuName,
            Double cpuUsagePercent,
            Double cpuTempC,
            Double cpuClockMHz,
            Double cpuPowerW,
            Double memUsedGiB,
            Double memTotalGiB,
            Double memUsedPercent,
            Double memTempC,
            String gpuName,
            Double gpuUsagePercent,
            Double vramUsedPercent,
            Double vramUsedGiB,
            Double vramTotalGiB,
            Double gpuClockMHz,
            Double gpuPowerW,
            Double gpuTempC,
            Double diskTempC,
            Map<MetricKey, float[]> histories
    ) {
        this.connected = connected;
        this.statusMessage = statusMessage;
        this.lastUpdatedMs = lastUpdatedMs;
        this.cpuName = cpuName;
        this.cpuUsagePercent = cpuUsagePercent;
        this.cpuTempC = cpuTempC;
        this.cpuClockMHz = cpuClockMHz;
        this.cpuPowerW = cpuPowerW;
        this.memUsedGiB = memUsedGiB;
        this.memTotalGiB = memTotalGiB;
        this.memUsedPercent = memUsedPercent;
        this.memTempC = memTempC;
        this.gpuName = gpuName;
        this.gpuUsagePercent = gpuUsagePercent;
        this.vramUsedPercent = vramUsedPercent;
        this.vramUsedGiB = vramUsedGiB;
        this.vramTotalGiB = vramTotalGiB;
        this.gpuClockMHz = gpuClockMHz;
        this.gpuPowerW = gpuPowerW;
        this.gpuTempC = gpuTempC;
        this.diskTempC = diskTempC;
        this.histories = histories != null ? histories : new EnumMap<>(MetricKey.class);
    }

    public static ArgusTelemetrySnapshot disconnected(String message) {
        return new ArgusTelemetrySnapshot(
                false, message, 0L,
                "", null, null, null, null,
                null, null, null, null,
                "", null, null, null, null, null, null, null,
                null,
                new EnumMap<>(MetricKey.class)
        );
    }

    public float[] getHistory(MetricKey key) {
        return histories.get(key);
    }

    public boolean isStale(long nowMs, int refreshIntervalMs) {
        if (!connected || lastUpdatedMs <= 0L) return true;
        long staleThreshold = Math.max(8000L, refreshIntervalMs * 5L);
        return (nowMs - lastUpdatedMs) > staleThreshold;
    }

    public static String fmtInt(Double v) {
        if (v == null || v.isNaN() || v.isInfinite()) return "--";
        return String.valueOf(Math.round(v));
    }

    public static String fmtOneDecimal(Double v) {
        if (v == null || v.isNaN() || v.isInfinite()) return "--";
        return String.format(Locale.ROOT, "%.1f", v);
    }

    public static String fmtClockValue(Double mhz) {
        if (mhz == null || mhz.isNaN() || mhz.isInfinite()) return "--";
        if (mhz >= 1000.0) {
            return String.format(Locale.ROOT, "%.2f", mhz / 1000.0);
        }
        return String.valueOf(Math.round(mhz));
    }

    public static String fmtClockUnit(Double mhz) {
        if (mhz == null || mhz.isNaN() || mhz.isInfinite()) return "GHz";
        return mhz >= 1000.0 ? "GHz" : "MHz";
    }

    public static final class RingBuffer {
        private final float[] data = new float[HISTORY_CAPACITY];
        private int count = 0;
        private int head = 0;

        public void push(Double value) {
            if (value == null || value.isNaN() || value.isInfinite()) return;
            data[head] = value.floatValue();
            head = (head + 1) % HISTORY_CAPACITY;
            if (count < HISTORY_CAPACITY) {
                count++;
            }
        }

        public float[] copyOrdered() {
            float[] out = new float[count];
            if (count == 0) return out;
            int start = (head - count + HISTORY_CAPACITY) % HISTORY_CAPACITY;
            for (int i = 0; i < count; i++) {
                out[i] = data[(start + i) % HISTORY_CAPACITY];
            }
            return out;
        }
    }
}
