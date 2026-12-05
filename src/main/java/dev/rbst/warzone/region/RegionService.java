package dev.rbst.warzone.region;

import dev.rbst.warzone.WarzoneControlPlugin;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;

import java.util.Locale;

/** Main-thread WorldGuard point queries. WorldGuard's RegionQuery has a short-lived query cache. */
public final class RegionService {
    private final String swordId;
    private final String spawnId;
    private final String wzzzId;
    private final RegionQuery query;

    public RegionService(WarzoneControlPlugin plugin) {
        this.swordId = normalize(plugin.getConfig().getString("regions.sword", "sword"));
        this.spawnId = normalize(plugin.getConfig().getString("regions.spawn", "spawn"));
        this.wzzzId = normalize(plugin.getConfig().getString("regions.wzzz", "wzzz"));
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        this.query = container.createQuery();
    }

    public boolean isSword(Location location) {
        return contains(location, swordId);
    }

    public boolean isSpawn(Location location) {
        return contains(location, spawnId);
    }

    public boolean isWzzz(Location location) {
        return contains(location, wzzzId);
    }

    public boolean isSwordOrWzzz(Location location) {
        return contains(location, swordId) || contains(location, wzzzId);
    }

    /**
     * Water may flow within sword and wzzz. Stop it only when it crosses
     * outward from sword into the surrounding wzzz area, or enters spawn.
     * Sword is deliberately treated as overriding its containing wzzz region.
     */
    public boolean isForbiddenWaterBoundary(Location from, Location to) {
        Membership fromMembership = membership(from);
        Membership toMembership = membership(to);

        boolean leavesSwordIntoWzzz = fromMembership.sword()
                && toMembership.wzzz()
                && !toMembership.sword();
        boolean entersSpawn = !fromMembership.spawn() && toMembership.spawn();

        return leavesSwordIntoWzzz || entersSpawn;
    }

    public boolean isSwordOrWzzz(Location location) {
        Membership membership = membership(location);
        return membership.sword() || membership.wzzz();
    }

    private boolean contains(Location location, String regionId) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        for (ProtectedRegion region : query.getApplicableRegions(BukkitAdapter.adapt(location)).getRegions()) {
            if (region.getId().toLowerCase(Locale.ROOT).equals(regionId)) {
                return true;
            }
        }
        return false;
    }

    private Membership membership(Location location) {
        if (location == null || location.getWorld() == null) {
            return new Membership(false, false, false);
        }
        boolean sword = false;
        boolean spawn = false;
        boolean wzzz = false;
        for (ProtectedRegion region : query.getApplicableRegions(BukkitAdapter.adapt(location)).getRegions()) {
            String id = region.getId().toLowerCase(Locale.ROOT);
            if (id.equals(swordId)) sword = true;
            else if (id.equals(spawnId)) spawn = true;
            else if (id.equals(wzzzId)) wzzz = true;
        }
        return new Membership(sword, spawn, wzzz);
    }

    private record Membership(boolean sword, boolean spawn, boolean wzzz) { }

    private static String normalize(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }
}
