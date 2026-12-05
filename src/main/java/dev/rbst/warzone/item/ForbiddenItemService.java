package dev.rbst.warzone.item;

import dev.rbst.warzone.WarzoneControlPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

public final class ForbiddenItemService {
    private final WarzoneControlPlugin plugin;
    private BukkitTask scanTask;

    public ForbiddenItemService(WarzoneControlPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long period = plugin.getConfig().getLong("performance.forbidden-inventory-scan-period-ticks", 20L);
        if (period <= 0L) {
            return;
        }
        scanTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.restrictionEnabled("restrictions.disable-maces-and-spears", true)) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                cleanPlayer(player);
            }
        }, period, period);
    }

    public void stop() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
    }

    public boolean isForbiddenWeapon(ItemStack item) {
        if (!plugin.restrictionEnabled("restrictions.disable-maces-and-spears", true)
                || isEmpty(item)) {
            return false;
        }
        String name = item.getType().name();
        return name.contains("MACE") || name.contains("SPEAR");
    }

    public boolean isWindCharge(ItemStack item) {
        return plugin.restrictionEnabled("restrictions.disable-wind-charges", true)
                && !isEmpty(item)
                && item.getType().name().contains("WIND_CHARGE");
    }

    public boolean isBlockedItem(ItemStack item) {
        return isForbiddenWeapon(item) || isWindCharge(item);
    }

    public void cleanPlayer(Player player) {
        if (player == null || player.isOp()) {
            return;
        }
        if (plugin.restrictionEnabled("restrictions.disable-maces-and-spears", true)) {
            cleanInventory(player.getInventory());
            cleanInventory(player.getEnderChest());
            if (isForbiddenWeapon(player.getItemOnCursor())) {
                player.setItemOnCursor(null);
            }
        }
    }

    public void cleanInventory(Inventory inventory) {
        if (!plugin.restrictionEnabled("restrictions.disable-maces-and-spears", true)) {
            return;
        }
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (isForbiddenWeapon(contents[slot])) {
                inventory.setItem(slot, null);
            }
        }
    }

    private boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }
}
