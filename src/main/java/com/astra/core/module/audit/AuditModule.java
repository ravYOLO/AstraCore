package com.astra.core.module.audit;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.scheduler.BukkitRunnable;

public class AuditModule extends CoreModule {

    private AuditManager manager;

    public AuditModule(AstraCorePlugin plugin) {
        super(plugin, "audit", "Audit");
        plugin.getSchemaMigrator().register("audit",
                "CREATE TABLE IF NOT EXISTS audit(id INTEGER PRIMARY KEY AUTOINCREMENT, time BIGINT, module TEXT, actor_uuid TEXT, target_uuid TEXT, action TEXT, data TEXT)",
                "CREATE INDEX IF NOT EXISTS idx_audit_target ON audit(target_uuid, id DESC)");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("audit", "audit.yml");
        manager = new AuditManager(getPlugin());
        getPlugin().getCommand("audit").setExecutor(new AuditCommand(getPlugin()));
        new BukkitRunnable() {
            @Override
            public void run() {
                manager.purgeOld();
            }
        }.runTaskTimer(plugin, 72000L, 72000L);
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("audit").reload();
    }

    public AuditManager getManager() {
        return manager;
    }
}
