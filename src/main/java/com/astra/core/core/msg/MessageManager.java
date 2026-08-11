package com.astra.core.core.msg;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.config.ConfigFile;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

public class MessageManager {

    private final AstraCorePlugin plugin;
    private final ConfigFile primary;
    private final ConfigFile fallback;

    public MessageManager(AstraCorePlugin plugin, String locale) {
        this.plugin = plugin;
        this.primary = new ConfigFile(plugin, "messages_" + locale + ".yml");
        this.fallback = "en".equals(locale)
                ? primary
                : new ConfigFile(plugin, "messages_en.yml");
    }

    public String get(String key, String... replacements) {
        String value = primary.getConfig().getString(key);
        if (value == null) {
            value = fallback.getConfig().getString(key);
        }
        if (value == null) {
            return key;
        }
        String message = ChatColor.translateAlternateColorCodes('&', value);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            message = message.replace("%" + replacements[i] + "%", replacements[i + 1]);
        }
        return message;
    }

    public void send(CommandSender sender, String key, String... replacements) {
        sender.sendMessage(get(key, replacements));
    }
}
