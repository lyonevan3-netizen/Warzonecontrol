package dev.rbst.warzone.listener;

import dev.rbst.warzone.WarzoneControlPlugin;
import dev.rbst.warzone.item.ForbiddenItemService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

public final class ForbiddenItemListener implements Listener {
    private final WarzoneControlPlugin plugin;
    private final ForbiddenItemService items;

    public ForbiddenItemListener(WarzoneControlPlugin plugin, ForbiddenItemService items) {
        this.plugin = plugin;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && player.isOp()) return;
        boolean blockedCurrent = items.isForbiddenWeapon(event.getCurrentItem());
        boolean blockedCursor = items.isForbiddenWeapon(event.getCursor());
        if (blockedCurrent || blockedCursor) {
            event.setCancelled(true);
            if (blockedCurrent) {
                event.setCurrentItem(null);
            }
            if (blockedCursor) {
                event.setCursor(null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && player.isOp()) return;
        if (items.isForbiddenWeapon(event.getOldCursor())) {
            event.setCancelled(true);
            event.getWhoClicked().setItemOnCursor(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && player.isOp()) return;
        items.cleanInventory(event.getInventory());
        if (event.getPlayer() instanceof Player player) {
            items.cleanPlayer(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        if (items.isForbiddenWeapon(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryPickup(InventoryPickupItemEvent event) {
        if (items.isForbiddenWeapon(event.getItem().getItemStack())) {
            event.setCancelled(true);
            event.getItem().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (event.getView().getPlayer() instanceof Player player && player.isOp()) return;
        if (items.isForbiddenWeapon(event.getInventory().getResult())) {
            event.getInventory().setResult(new ItemStack(Material.AIR));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (event.getWhoClicked() instanceof Player player && player.isOp()) return;
        if (items.isForbiddenWeapon(event.getRecipe().getResult())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && player.isOp()) return;
        if (items.isForbiddenWeapon(event.getItem().getItemStack())) {
            event.setCancelled(true);
            event.getItem().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (items.isForbiddenWeapon(event.getEntity().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDrop(PlayerDropItemEvent event) {
        if (event.getPlayer().isOp()) return;
        if (items.isForbiddenWeapon(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            items.cleanPlayer(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getPlayer().isOp()) return;
        ItemStack held = event.getItem();
        if (items.isForbiddenWeapon(held)) {
            event.setCancelled(true);
            items.cleanPlayer(event.getPlayer());
            return;
        }
        if (items.isWindCharge(held)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player && player.isOp()) return;
        if (plugin.restrictionEnabled("restrictions.disable-wind-charges", true)
                && event.getEntity().getType().name().contains("WIND_CHARGE")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        if (event.getPlayer().isOp()) return;
        items.cleanPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHeldSlotChange(PlayerItemHeldEvent event) {
        if (event.getPlayer().isOp()) return;
        items.cleanPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (event.getPlayer().isOp()) return;
        if (items.isForbiddenWeapon(event.getMainHandItem()) || items.isForbiddenWeapon(event.getOffHandItem())) {
            event.setCancelled(true);
            items.cleanPlayer(event.getPlayer());
        }
    }
}
