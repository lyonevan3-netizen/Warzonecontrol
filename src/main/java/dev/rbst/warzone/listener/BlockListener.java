package dev.rbst.warzone.listener;

import dev.rbst.warzone.WarzoneControlPlugin;
import dev.rbst.warzone.expiry.BlockExpiryService;
import dev.rbst.warzone.region.RegionService;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.inventory.ItemStack;

public final class BlockListener implements Listener {
    private final WarzoneControlPlugin plugin;
    private final RegionService regions;
    private final BlockExpiryService expiry;

    public BlockListener(WarzoneControlPlugin plugin, RegionService regions, BlockExpiryService expiry) {
        this.plugin = plugin;
        this.regions = regions;
        this.expiry = expiry;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getPlayer().isOp()) {
            return;
        }

        Block placed = event.getBlockPlaced();

        if (isLava(placed.getType()) && lavaRestricted() && regions.isSwordOrWzzz(placed.getLocation())) {
            event.setCancelled(true);
            return;
        }

        if (!regions.isSword(placed.getLocation())) {
            return;
        }

        if (event instanceof BlockMultiPlaceEvent multiPlaceEvent) {
            // Doors, beds and other multi-block placements: register every changed block.
            for (var replacedState : multiPlaceEvent.getReplacedBlockStates()) {
                Block part = replacedState.getBlock();
                registerPlacedBlock(part);
            }
        } else {
            registerPlacedBlock(placed);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (event.getPlayer().isOp()) {
            return;
        }

        // Paper exposes the actual affected/placement block separately from the clicked block.
        // This is important when water is emptied directly into a cobweb's block space.
        Material bucket = event.getBucket();
        Block target = event.getBlock();

        if (bucket == Material.LAVA_BUCKET && lavaRestricted()
                && regions.isSwordOrWzzz(target.getLocation())) {
            event.setCancelled(true);
            return;
        }

        if (bucket == Material.WATER_BUCKET && regions.isSword(target.getLocation())) {
            // Register the expected liquid immediately. If another plugin later cancels
            // placement, the expiry check sees that no water exists and safely does nothing.
            expiry.register(target, Material.WATER,
                    plugin.durationTicks("durations.water", 20L));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDispenserDispense(BlockDispenseEvent event) {
        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }

        Material type = item.getType();
        if (plugin.restrictionEnabled("restrictions.disable-wind-charges", true)
                && type.name().contains("WIND_CHARGE")) {
            event.setCancelled(true);
            return;
        }

        if (!(event.getBlock().getBlockData() instanceof Directional directional)) {
            return;
        }

        Block target = event.getBlock().getRelative(directional.getFacing());
        if (type == Material.LAVA_BUCKET && lavaRestricted() && regions.isSwordOrWzzz(target.getLocation())) {
            event.setCancelled(true);
            return;
        }

        if (type == Material.WATER_BUCKET && regions.isSword(target.getLocation())) {
            expiry.register(target, Material.WATER,
                    plugin.durationTicks("durations.water", 20L));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onWaterFlow(BlockFromToEvent event) {
        if (event.getBlock().getType() != Material.WATER) {
            return;
        }

        Block from = event.getBlock();
        Block to = event.getToBlock();

        // Sword is nested inside wzzz and has the higher priority. Therefore,
        // a block inside sword must be treated as sword, not as wzzz.
        // Allow flow throughout sword and wzzz; stop only at the outward
        // sword -> surrounding-wzzz boundary and when entering spawn.
        if (regions.isForbiddenWaterBoundary(from.getLocation(), to.getLocation())) {
            event.setCancelled(true);
            return;
        }

        // WorldGuard may cancel flow due to region flags or liquid-boundary
        // protection. Restore it for movement within or out of sword/wzzz,
        // except for the two explicit boundaries checked above.
        if (regions.isSwordOrWzzz(from.getLocation())
                || regions.isSwordOrWzzz(to.getLocation())) {
            event.setCancelled(false);
        }

        // Every flowing block inherits the source's original deadline, so
        // the entire stream disappears together rather than outliving its source.
        if (expiry.isTrackedWater(from)) {
            if (!expiry.propagateWaterExpiry(from, to)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        // In sword, only tracked player placements may be broken, and only
        // before their expiry deadline. Natural and expired blocks are protected.
        if (event.getPlayer().isOp()) {
            return;
        }

        if (regions.isSword(event.getBlock().getLocation())
                && !expiry.canPlayerBreak(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSuccessfulBlockBreak(BlockBreakEvent event) {
        if (event.getPlayer().isOp()) {
            return;
        }
        if (regions.isSword(event.getBlock().getLocation())) {
            expiry.forget(event.getBlock());
        }
    }

    private void registerPlacedBlock(Block block) {
        Material type = block.getType();
        if (type.isAir() || type == Material.WATER || type == Material.LAVA) {
            return;
        }

        long lifetime;
        if (type == Material.COBWEB) {
            lifetime = plugin.durationTicks("durations.cobweb", 30L);
        } else {
            lifetime = plugin.durationTicks("durations.other-blocks", 60L);
        }
        expiry.register(block, lifetime);
    }

    private boolean lavaRestricted() {
        return plugin.restrictionEnabled("restrictions.disable-lava-in-sword-and-wzzz", true);
    }

    private boolean isLava(Material material) {
        return material == Material.LAVA;
    }
}
