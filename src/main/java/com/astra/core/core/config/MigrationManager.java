package com.astra.core.core.config;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

public class MigrationManager {

    private final Map<String, Map<Integer, Consumer<YamlConfiguration>>> migrations = new java.util.HashMap<String, Map<Integer, Consumer<YamlConfiguration>>>();

    public void register(String configId, int fromVersion, Consumer<YamlConfiguration> migration) {
        Map<Integer, Consumer<YamlConfiguration>> chain = migrations.get(configId);
        if (chain == null) {
            chain = new TreeMap<Integer, Consumer<YamlConfiguration>>();
            migrations.put(configId, chain);
        }
        chain.put(fromVersion, migration);
    }

    public void apply(ConfigFile file, String configId) {
        Map<Integer, Consumer<YamlConfiguration>> chain = migrations.get(configId);
        if (chain == null || chain.isEmpty()) {
            return;
        }
        YamlConfiguration config = file.getConfig();
        int version = config.getInt("config-version", 1);
        int target = 1 + java.util.Collections.max(chain.keySet());
        if (version >= target) {
            return;
        }
        for (int v = version; v < target; v++) {
            Consumer<YamlConfiguration> step = chain.get(v);
            if (step == null) {
                continue;
            }
            step.accept(config);
            config.set("config-version", v + 1);
        }
        file.save();
    }
}
