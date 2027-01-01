package com.apollo.music.core.nativeaudio

/**
 * JNI/FFI bridge contract for future ultra-low-level C/C++ or Rust audio codecs
 * (libFLAC, FFmpeg/libavcodec, and direct libusb USB-DAC bit-perfect passthrough).
 *
 * Gracefully reports [isNativeBackendLoaded] = false when the optional native shared
 * library (`libapollo_audio.so` / `apollo_audio.dll`) is not bundled yet, allowing
 * Apollo to run seamlessly on Media3 / JVM PCM engines with zero runtime crashes.
 */
object NativeAudioBridge {
    val isNativeBackendLoaded: Boolean = runCatching {
        System.loadLibrary("apollo_audio")
        true
    }.getOrDefault(false)

    /** Returns native engine capabilities banner (e.g. "libFLAC 1.4 + libusb DAC") when loaded. */
    fun capabilitiesSummary(): String =
        if (isNativeBackendLoaded) runCatching { nativeGetCapabilities() }.getOrDefault("Native JNI Ready")
        else "JVM / Media3 Precision Float32 Engine (Native C/C++ JNI hook ready)"

    @JvmStatic
    private external fun nativeGetCapabilities(): String

    @JvmStatic
    private external fun nativeProbeUsbDacCount(): Int

    fun connectedUsbDacCount(): Int =
        if (isNativeBackendLoaded) runCatching { nativeProbeUsbDacCount() }.getOrDefault(0) else 0
}
