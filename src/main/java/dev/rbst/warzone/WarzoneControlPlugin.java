package dev.rbst.warzone;

import dev.rbst.warzone.expiry.BlockExpiryService;
import dev.rbst.warzone.item.ForbiddenItemService;
import dev.rbst.warzone.listener.BlockListener;
import dev.rbst.warzone.listener.ForbiddenItemListener;
import dev.rbst.warzone.region.RegionService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class WarzoneControlPlugin extends JavaPlugin {
    private BlockExpiryService expiryService;
    private RegionService regionService;
    private ForbiddenItemService forbiddenItemService;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        Plugin worldGuard = Bukkit.getPluginManager().getPlugin("WorldGuard");
        if (worldGuard == null || !worldGuard.isEnabled()) {
            getLogger().severe("WorldGuard is required. Disabling WarzoneControl.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.regionService = new RegionService(this);
        this.expiryService = new BlockExpiryService(this);
        this.forbiddenItemService = new ForbiddenItemService(this);

        Bukkit.getPluginManager().registerEvents(
                new BlockListener(this, regionService, expiryService), this);
        Bukkit.getPluginManager().registerEvents(
                new ForbiddenItemListener(this, forbiddenItemService), this);

        expiryService.start();
        forbiddenItemService.start();

        getLogger().info("WarzoneControl 1.0.3 enabled. Regions: sword, spawn, wzzz.");
    }

    @Override
    public void onDisable() {
        if (expiryService != null) {
            expiryService.stop();
        }
        if (forbiddenItemService != null) {
            forbiddenItemService.stop();
        }
    }

    public long durationTicks(String path, long fallbackSeconds) {
        long seconds = Math.max(1L, getConfig().getLong(path, fallbackSeconds));
        return seconds * 20L;
    }

    public boolean restrictionEnabled(String path, boolean fallback) {
        return getConfig().getBoolean(path, fallback);
    }
}
