package me.ghosthitfix;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.logging.Level;
import me.ghosthitfix.commands.GhostHitFixCommand;
import me.ghosthitfix.config.Settings;
import me.ghosthitfix.listeners.CombatListener;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class GhostHitFix extends JavaPlugin {

    private Settings settings;
    private CombatListener combatListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.from(getConfig());

        combatListener = new CombatListener(this);
        getServer().getPluginManager().registerEvents(combatListener, this);

        PluginCommand command = Objects.requireNonNull(getCommand("ghosthitfix"), "command missing in plugin.yml");
        GhostHitFixCommand executor = new GhostHitFixCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    @Override
    public void onDisable() {
        if (combatListener == null) {
            return;
        }
        if (settings.logSummaryOnDisable()) {
            getLogger().info("Early hits accepted this session: " + combatListener.acceptedEarlyHits());
        }
        combatListener.clear();
    }

    public Settings settings() {
        return settings;
    }

    public long acceptedEarlyHits() {
        return combatListener.acceptedEarlyHits();
    }

    /** Re-reads config.yml. Keeps the current settings if the file is invalid. */
    public boolean reloadSettings() {
        if (readConfigFile() == null) {
            return false;
        }
        reloadConfig();
        settings = Settings.from(getConfig());
        combatListener.clear();
        logStateChange("Configuration reloaded.");
        return true;
    }

    public boolean setEnabledState(boolean enabled) {
        if (!writeValue("enabled", enabled)) {
            return false;
        }
        settings = settings.withEnabled(enabled);
        combatListener.clear();
        logStateChange("Combat fix " + (enabled ? "enabled." : "disabled."));
        return true;
    }

    public boolean setDebugState(boolean debug) {
        if (!writeValue("debug", debug)) {
            return false;
        }
        settings = settings.withDebug(debug);
        return true;
    }

    /** Changes one value on disk without discarding other edits or comments. */
    private boolean writeValue(String path, boolean value) {
        YamlConfiguration file = readConfigFile();
        if (file == null) {
            return false;
        }
        file.set(path, value);
        try {
            file.save(new File(getDataFolder(), "config.yml"));
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not save config.yml", exception);
            return false;
        }
        getConfig().set(path, value);
        return true;
    }

    private YamlConfiguration readConfigFile() {
        saveDefaultConfig(); // Only writes the file if it is missing.
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.load(new File(getDataFolder(), "config.yml"));
            return file;
        } catch (IOException | InvalidConfigurationException exception) {
            getLogger().log(Level.SEVERE, "Could not read config.yml", exception);
            return null;
        }
    }

    private void logStateChange(String message) {
        if (settings.logStateChanges()) {
            getLogger().info(message);
        }
    }
}
