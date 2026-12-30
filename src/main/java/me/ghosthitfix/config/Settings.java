package me.ghosthitfix.config;

import org.bukkit.configuration.file.FileConfiguration;

/** Immutable snapshot of config.yml with all numbers clamped to safe ranges. */
public record Settings(
        boolean enabled,
        boolean debug,
        boolean syncEnabled,
        int baseToleranceTicks,
        int highPingThresholdMs,
        int highPingExtraTicks,
        int maxToleranceTicks,
        double maxDistance,
        double minAttackCooldown,
        boolean requireLineOfSight,
        boolean logStateChanges,
        boolean logSummaryOnDisable) {

    private static final int TOLERANCE_LIMIT = 4;

    public static Settings from(FileConfiguration config) {
        return new Settings(
                config.getBoolean("enabled", true),
                config.getBoolean("debug", false),
                config.getBoolean("combat-synchronization.enabled", true),
                clamp(config.getInt("combat-synchronization.base-tolerance-ticks", 1), 0, TOLERANCE_LIMIT),
                Math.max(0, config.getInt("combat-synchronization.high-ping-threshold-ms", 120)),
                clamp(config.getInt("combat-synchronization.high-ping-extra-ticks", 1), 0, TOLERANCE_LIMIT),
                clamp(config.getInt("combat-synchronization.max-tolerance-ticks", 2), 0, TOLERANCE_LIMIT),
                Math.max(0.0, config.getDouble("hit-validation.max-distance", 4.5)),
                Math.max(0.0, Math.min(1.0, config.getDouble("hit-validation.min-attack-cooldown", 0.9))),
                config.getBoolean("hit-validation.require-line-of-sight", true),
                config.getBoolean("logging.log-state-changes", true),
                config.getBoolean("logging.log-summary-on-disable", true));
    }

    /** Tolerance in ticks for an attacker with the given ping. */
    public int toleranceFor(int pingMs) {
        int extra = pingMs >= highPingThresholdMs ? highPingExtraTicks : 0;
        return Math.min(baseToleranceTicks + extra, maxToleranceTicks);
    }

    public Settings withEnabled(boolean value) {
        return new Settings(value, debug, syncEnabled, baseToleranceTicks, highPingThresholdMs,
                highPingExtraTicks, maxToleranceTicks, maxDistance, minAttackCooldown,
                requireLineOfSight, logStateChanges, logSummaryOnDisable);
    }

    public Settings withDebug(boolean value) {
        return new Settings(enabled, value, syncEnabled, baseToleranceTicks, highPingThresholdMs,
                highPingExtraTicks, maxToleranceTicks, maxDistance, minAttackCooldown,
                requireLineOfSight, logStateChanges, logSummaryOnDisable);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
