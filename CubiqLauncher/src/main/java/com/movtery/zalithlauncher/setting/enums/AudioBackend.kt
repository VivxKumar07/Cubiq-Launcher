package com.movtery.zalithlauncher.setting.enums

enum class AudioBackend(val driverName: String, val displayName: String) {
    OPENSL("opensl", "OpenSL ES (Default / Compatible)"),
    OBOE("oboe", "Oboe (Low Latency)")
}
