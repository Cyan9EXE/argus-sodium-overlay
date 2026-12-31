package dev.argusoverlay.core;

import java.lang.reflect.Method;

/**
 * Optional zero-dependency real-time NVIDIA GPU graphics clock reader via Windows nvml.dll,
 * invoked cleanly through Minecraft's bundled LWJGL 3 SharedLibrary + JNI.
 * Falls back silently to null if NVML or LWJGL is unavailable.
 */
public final class NvmlGpuClockReader {
    private static final int NVML_SUCCESS = 0;
    private static final int NVML_CLOCK_GRAPHICS = 0;

    private boolean initialized = false;
    private boolean failed = false;

    private Object sharedLibrary;
    private long fnShutdown;
    private long fnGetClockInfo;
    private long deviceHandle;

    private Method jniCallI;
    private Method jniCallPPI;
    private Method memAlloc;
    private Method memFree;
    private Method memGetInt;
    private Method memGetAddress;

    public synchronized Double readGraphicsClockMHz(int preferredIndex) {
        if (failed) return null;
        if (!initialized) {
            if (!init(Math.max(0, preferredIndex))) {
                failed = true;
                return null;
            }
            initialized = true;
        }
        if (deviceHandle == 0L || fnGetClockInfo == 0L) {
            return null;
        }
        long ptr = 0L;
        try {
            ptr = (Long) memAlloc.invoke(null, 4L);
            if (ptr == 0L) return null;
            int rc = (Integer) jniCallPPI.invoke(null, deviceHandle, NVML_CLOCK_GRAPHICS, ptr, fnGetClockInfo);
            if (rc != NVML_SUCCESS) {
                return null;
            }
            int clockMHz = (Integer) memGetInt.invoke(null, ptr);
            if (clockMHz <= 0 || clockMHz > 10000) {
                return null;
            }
            return (double) clockMHz;
        } catch (Throwable t) {
            return null;
        } finally {
            if (ptr != 0L) {
                try {
                    memFree.invoke(null, ptr);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private boolean init(int deviceIndex) {
        String os = System.getProperty("os.name", "");
        if (!os.toLowerCase(java.util.Locale.ROOT).contains("win")) {
            return false;
        }
        try {
            Class<?> libraryClass = Class.forName("org.lwjgl.system.Library");
            Class<?> sharedLibClass = Class.forName("org.lwjgl.system.SharedLibrary");
            Class<?> fnProviderClass = Class.forName("org.lwjgl.system.FunctionProvider");
            Class<?> jniClass = Class.forName("org.lwjgl.system.JNI");
            Class<?> memUtilClass = Class.forName("org.lwjgl.system.MemoryUtil");

            Method loadNative = libraryClass.getMethod(
                    "loadNative", Class.class, String.class, String.class, boolean.class
            );
            Object lib = loadNative.invoke(null, NvmlGpuClockReader.class, "nvml", "nvml.dll", false);
            if (lib == null) return false;

            Method getFunctionAddress = fnProviderClass.getMethod("getFunctionAddress", CharSequence.class);
            long fnInit = (Long) getFunctionAddress.invoke(lib, "nvmlInit_v2");
            long fnShut = (Long) getFunctionAddress.invoke(lib, "nvmlShutdown");
            long fnGetHandle = (Long) getFunctionAddress.invoke(lib, "nvmlDeviceGetHandleByIndex_v2");
            long fnClock = (Long) getFunctionAddress.invoke(lib, "nvmlDeviceGetClockInfo");

            if (fnInit == 0L || fnGetHandle == 0L || fnClock == 0L) {
                closeLibraryQuietly(sharedLibClass, lib);
                return false;
            }

            Method callI = jniClass.getMethod("callI", long.class);
            Method callPI = jniClass.getMethod("callPI", int.class, long.class, long.class);
            Method callPPI = jniClass.getMethod("callPPI", long.class, int.class, long.class, long.class);

            Method nmemAlloc = memUtilClass.getMethod("nmemAlloc", long.class);
            Method nmemFree = memUtilClass.getMethod("nmemFree", long.class);
            Method getInt = memUtilClass.getMethod("memGetInt", long.class);
            Method getAddress = memUtilClass.getMethod("memGetAddress", long.class);

            int initRc = (Integer) callI.invoke(null, fnInit);
            if (initRc != NVML_SUCCESS) {
                closeLibraryQuietly(sharedLibClass, lib);
                return false;
            }

            long handlePtr = (Long) nmemAlloc.invoke(null, 8L);
            long handle = 0L;
            try {
                int rc = (Integer) callPI.invoke(null, deviceIndex, handlePtr, fnGetHandle);
                if (rc != NVML_SUCCESS && deviceIndex != 0) {
                    rc = (Integer) callPI.invoke(null, 0, handlePtr, fnGetHandle);
                }
                if (rc == NVML_SUCCESS) {
                    handle = (Long) getAddress.invoke(null, handlePtr);
                }
            } finally {
                nmemFree.invoke(null, handlePtr);
            }

            if (handle == 0L) {
                if (fnShut != 0L) {
                    callI.invoke(null, fnShut);
                }
                closeLibraryQuietly(sharedLibClass, lib);
                return false;
            }

            this.sharedLibrary = lib;
            this.fnShutdown = fnShut;
            this.fnGetClockInfo = fnClock;
            this.deviceHandle = handle;
            this.jniCallI = callI;
            this.jniCallPPI = callPPI;
            this.memAlloc = nmemAlloc;
            this.memFree = nmemFree;
            this.memGetInt = getInt;
            this.memGetAddress = getAddress;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public synchronized void shutdown() {
        if (!initialized) return;
        initialized = false;
        try {
            if (fnShutdown != 0L && jniCallI != null) {
                jniCallI.invoke(null, fnShutdown);
            }
        } catch (Throwable ignored) {
        }
        try {
            if (sharedLibrary != null) {
                Class<?> sharedLibClass = Class.forName("org.lwjgl.system.SharedLibrary");
                closeLibraryQuietly(sharedLibClass, sharedLibrary);
            }
        } catch (Throwable ignored) {
        }
        sharedLibrary = null;
        deviceHandle = 0L;
    }

    private static void closeLibraryQuietly(Class<?> sharedLibClass, Object lib) {
        try {
            Method free = sharedLibClass.getMethod("free");
            free.invoke(lib);
        } catch (Throwable ignored) {
        }
    }
}
