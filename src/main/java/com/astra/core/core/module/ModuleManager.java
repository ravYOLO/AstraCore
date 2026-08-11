package com.astra.core.core.module;

import com.astra.core.AstraCorePlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ModuleManager {

    private final AstraCorePlugin plugin;
    private final Map<String, CoreModule> modules = new LinkedHashMap<String, CoreModule>();

    public ModuleManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void register(CoreModule module) {
        if (modules.containsKey(module.getId())) {
            throw new IllegalArgumentException("Module already registered: " + module.getId());
        }
        modules.put(module.getId(), module);
    }

    public void enableAll() {
        for (CoreModule module : modules.values()) {
            try {
                module.enable();
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to enable module " + module.getId() + ": " + e.getMessage());
            }
        }
    }

    public void disableAll() {
        List<CoreModule> reversed = new ArrayList<CoreModule>(modules.values());
        Collections.reverse(reversed);
        for (CoreModule module : reversed) {
            try {
                module.disable();
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to disable module " + module.getId() + ": " + e.getMessage());
            }
        }
    }

    public void reloadAll() {
        for (CoreModule module : modules.values()) {
            try {
                module.reload();
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to reload module " + module.getId() + ": " + e.getMessage());
            }
        }
    }

    public CoreModule get(String id) {
        return modules.get(id);
    }

    public Collection<CoreModule> getModules() {
        return modules.values();
    }
}
