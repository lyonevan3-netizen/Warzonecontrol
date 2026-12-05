package dev.rbst.warzone.expiry;

import dev.rbst.warzone.WarzoneControlPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitTask;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * One main-thread min-heap scheduler for all temporary blocks.
 * Stale queue entries are invalidated by identity in the active map; no task is created per block.
 */
public final class BlockExpiryService {
    private final WarzoneControlPlugin plugin;
    private final PriorityQueue<Entry> queue = new PriorityQueue<>(Comparator.comparingLong(Entry::dueNanos));
    private final Map<BlockKey, Entry> active = new HashMap<>();
    private BukkitTask task;

    public BlockExpiryService(WarzoneControlPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long period = Math.max(1L, plugin.getConfig().getLong("performance.expiry-check-period-ticks", 5L));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::processDueEntries, period, period);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        queue.clear();
        active.clear();
    }

    public void register(Block block, long durationTicks) {
        if (block != null) {
            register(block, block.getType(), durationTicks);
        }
    }

    /** Register a future block state (used by bucket events before vanilla places the liquid). */
    public void register(Block block, Material expectedType, long durationTicks) {
        if (block == null || expectedType == null || expectedType.isAir()) {
            return;
        }
        BlockKey key = BlockKey.of(block);
        long due = System.nanoTime() + (Math.max(1L, durationTicks) * 50_000_000L);
        Entry entry = new Entry(key, expectedType, due);
        active.put(key, entry);
        queue.offer(entry);
        compactIfNeeded();
    }

    /**
     * True only for a tracked player placement whose exact expiry deadline
     * has not passed. Does not wait for the periodic expiry sweep.
     */
    public boolean canPlayerBreak(Block block) {
        if (block == null) {
            return false;
        }
        Entry entry = active.get(BlockKey.of(block));
        return entry != null
                && entry.expectedType() == block.getType()
                && entry.dueNanos() > System.nanoTime();
    }

    /**
     * Whether this block is water whose lifetime is currently managed by this service.
     */
    public boolean isTrackedWater(Block block) {
        if (block == null) {
            return false;
        }
        Entry entry = active.get(BlockKey.of(block));
        return entry != null && entry.expectedType() == Material.WATER;
    }

    /**
     * Give a newly-flowed water block the source block's original expiry deadline.
     * The flow therefore cannot extend the lifetime of the water source.
     * Returns false when the source has already reached its expiry deadline.
     */
    public boolean propagateWaterExpiry(Block source, Block destination) {
        if (source == null || destination == null) {
            return false;
        }

        Entry sourceEntry = active.get(BlockKey.of(source));
        if (sourceEntry == null || sourceEntry.expectedType() != Material.WATER) {
            return false;
        }

        long due = sourceEntry.dueNanos();
        if (due <= System.nanoTime()) {
            return false;
        }

        // BlockFromToEvent fires before the destination is changed to water,
        // so register the expected future state even when the block is still air.
        BlockKey destinationKey = BlockKey.of(destination);
        Entry destinationEntry = new Entry(destinationKey, Material.WATER, due);
        active.put(destinationKey, destinationEntry);
        queue.offer(destinationEntry);
        compactIfNeeded();
        return true;
    }

    public void forget(Block block) {
        if (block != null) {
            active.remove(BlockKey.of(block));
        }
    }

    private void processDueEntries() {
        long now = System.nanoTime();
        int processed = 0;
        int maxPerRun = Math.max(1, plugin.getConfig().getInt("performance.max-expirations-per-run", 512));
        while (!queue.isEmpty() && queue.peek().dueNanos() <= now && processed < maxPerRun) {
            Entry entry = queue.poll();
            processed++;
            if (active.get(entry.key()) != entry) {
                continue;
            }

            World world = Bukkit.getWorld(entry.key().worldId());
            if (world == null) {
                active.remove(entry.key(), entry);
                continue;
            }

            int chunkX = entry.key().x() >> 4;
            int chunkZ = entry.key().z() >> 4;
            if (!world.isChunkLoaded(chunkX, chunkZ)) {
                // Do not load chunks just to expire a block. Retry after one second.
                Entry retry = new Entry(entry.key(), entry.expectedType(), now + 1_000_000_000L);
                active.put(entry.key(), retry);
                queue.offer(retry);
                continue;
            }

            Block block = world.getBlockAt(entry.key().x(), entry.key().y(), entry.key().z());
            if (block.getType() == entry.expectedType()) {
                block.setType(Material.AIR, false);
            }
            active.remove(entry.key(), entry);
        }
        compactIfNeeded();
    }

    private void compactIfNeeded() {
        // Prevent stale heap entries from accumulating if a location is repeatedly re-registered.
        if (queue.size() > Math.max(256, active.size() * 4)) {
            queue.clear();
            queue.addAll(active.values());
        }
    }

    private record BlockKey(UUID worldId, int x, int y, int z) {
        private static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    private record Entry(BlockKey key, Material expectedType, long dueNanos) { }
}
