package com.astra.core.core.module;

import com.astra.core.AstraCorePlugin;

public abstract class CoreModule {

    protected final AstraCorePlugin plugin;    private final String id;
    private final String displayName;
    private boolean enabled;

    public CoreModule(AstraCorePlugin plugin, String id, String displayName) {
        this.plugin = plugin;
        this.id = id;
        this.displayName = displayName;
    }

    public abstract void onEnable();

    public abstract void onDisable();

    public void onReload() {
    }

    public final void enable() {
        if (enabled) {
            return;
        }
        onEnable();
        enabled = true;
        plugin.getLogger().info("Module enabled: " + id);
    }

    public final void disable() {
        if (!enabled) {
            return;
        }
        onDisable();
        enabled = false;
        plugin.getLogger().info("Module disabled: " + id);
    }

    public final void reload() {
        if (!enabled) {
            throw new IllegalStateException("Module " + id + " is not enabled");
        }
        onReload();
        plugin.getLogger().info("Module reloaded: " + id);
    }

    public final String getId() {
        return id;
    }

    public final String getDisplayName() {
        return displayName;
    }

    public final AstraCorePlugin getPlugin() {
        return plugin;
    }

    public final boolean isEnabled() {
        return enabled;
    }
}
