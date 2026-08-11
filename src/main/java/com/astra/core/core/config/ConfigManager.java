package com.astra.core.core.config;

import com.astra.core.AstraCorePlugin;

import java.util.LinkedHashMap;
import java.util.Map;

public class ConfigManager {

    private final AstraCorePlugin plugin;
    private final Map<String, ConfigFile> files = new LinkedHashMap<String, ConfigFile>();
    private final MigrationManager migrations = new MigrationManager();

    public ConfigManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public ConfigFile register(String id, String fileName) {
        return register(id, fileName, fileName);
    }

    public ConfigFile register(String id, String fileName, String resourcePath) {
        ConfigFile file = new ConfigFile(plugin, fileName, resourcePath);
        migrations.apply(file, id);
        files.put(id, file);
        return file;
    }

    public ConfigFile get(String id) {
        return files.get(id);
    }

    public void reloadAll() {
        for (ConfigFile file : files.values()) {
            file.reload();
        }
    }

    public MigrationManager getMigrations() {
        return migrations;
    }
}
