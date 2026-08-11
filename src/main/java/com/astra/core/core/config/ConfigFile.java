package com.astra.core.core.config;

import com.astra.core.AstraCorePlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class ConfigFile {

    private final AstraCorePlugin plugin;
    private final File file;
    private final String resourcePath;
    private YamlConfiguration config;

    public ConfigFile(AstraCorePlugin plugin, String fileName) {
        this(plugin, fileName, fileName);
    }

    public ConfigFile(AstraCorePlugin plugin, String fileName, String resourcePath) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), fileName);
        this.resourcePath = resourcePath;
        saveDefault();
        reload();
    }

    private void saveDefault() {
        if (file.exists()) {
            return;
        }
        InputStream in = plugin.getResource(resourcePath);
        try {
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            if (in == null) {
                file.createNewFile();
                return;
            }
            Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to create config " + file.getName() + ": " + e.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public void reload() {
        config = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save config " + file.getName() + ": " + e.getMessage());
        }
    }

    public YamlConfiguration getConfig() {
        return config;
    }

    public File getFile() {
        return file;
    }
}
