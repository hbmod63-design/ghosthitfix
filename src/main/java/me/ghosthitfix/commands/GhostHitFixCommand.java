package me.ghosthitfix.commands;

import java.util.List;
import java.util.Locale;
import me.ghosthitfix.GhostHitFix;
import me.ghosthitfix.config.Settings;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

public final class GhostHitFixCommand implements TabExecutor {

    private static final String ADMIN = "ghosthitfix.admin";
    private static final String USE = "ghosthitfix.use";
    private static final List<String> SUBCOMMANDS = List.of("on", "off", "reload", "status", "debug");

    private final GhostHitFix plugin;

    public GhostHitFixCommand(GhostHitFix plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!sender.hasPermission(USE) && !sender.hasPermission(ADMIN)) {
                send(sender, "no-permission");
                return true;
            }
            send(sender, "info", Placeholder.unparsed("version", plugin.getPluginMeta().getVersion()));
            if (sender.hasPermission(ADMIN)) {
                send(sender, "usage");
            }
            return true;
        }
        if (!sender.hasPermission(ADMIN)) {
            send(sender, "no-permission");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "on" -> send(sender, plugin.setEnabledState(true) ? "enabled" : "config-error");
            case "off" -> send(sender, plugin.setEnabledState(false) ? "disabled" : "config-error");
            case "reload" -> send(sender, plugin.reloadSettings() ? "reloaded" : "config-error");
            case "debug" -> {
                boolean debug = !plugin.settings().debug();
                if (!plugin.setDebugState(debug)) {
                    send(sender, "config-error");
                } else {
                    send(sender, debug ? "debug-on" : "debug-off");
                }
            }
            case "status" -> sendStatus(sender);
            default -> send(sender, "usage");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !sender.hasPermission(ADMIN)) {
            return List.of();
        }
        String typed = args[0].toLowerCase(Locale.ROOT);
        return SUBCOMMANDS.stream().filter(option -> option.startsWith(typed)).toList();
    }

    private void sendStatus(CommandSender sender) {
        Settings settings = plugin.settings();
        send(sender, "status",
                Placeholder.unparsed("state", onOff(settings.enabled())),
                Placeholder.unparsed("sync", onOff(settings.syncEnabled())),
                Placeholder.unparsed("debug", onOff(settings.debug())),
                Placeholder.unparsed("count", Long.toString(plugin.acceptedEarlyHits())));
    }

    private String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private void send(CommandSender sender, String key, TagResolver... resolvers) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, key);
        sender.sendMessage(MiniMessage.miniMessage().deserialize(prefix + message, resolvers));
    }
}
