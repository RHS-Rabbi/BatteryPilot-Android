package com.batterypilot.app.domain.model

enum class BatteryChargeStatus {
    CHARGING,
    DISCHARGING,
    FULL,
    NOT_CHARGING,
    UNKNOWN
}

enum class BatteryPlugType {
    AC,
    USB,
    WIRELESS,
    DOCK,
    NONE,
    UNKNOWN
}

enum class ChargeSpeedCategory {
    SLOW,
    NORMAL,
    FAST,
    ULTRA_FAST,
    UNKNOWN
}

enum class ConfidenceLevel {
    INSUFFICIENT_DATA,
    LOW,
    MEDIUM,
    HIGH
}

enum class DataSourceTag {
    MEASURED,
    ESTIMATED,
    MANUAL,
    UNAVAILABLE
}

enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    BENGALI("bn")
}

enum class TimeRangeFilter(val days: Int?) {
    TODAY(1),
    YESTERDAY(2),
    LAST_7_DAYS(7),
    LAST_30_DAYS(30),
    ALL_TIME(null)
}

enum class DiagnosisSeverity {
    INFO,
    ADVISORY,
    WARNING
}

enum class CurrentUnitMode {
    AUTO,
    MICRO_AMPS,
    MILLI_AMPS
}

enum class CurrentPolarityMode {
    AUTO,
    NORMAL_POSITIVE_CHARGE,
    INVERTED
}
