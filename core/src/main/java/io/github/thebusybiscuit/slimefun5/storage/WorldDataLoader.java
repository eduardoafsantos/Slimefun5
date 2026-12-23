package io.github.thebusybiscuit.slimefun5.storage;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import io.github.thebusybiscuit.slimefun5.core.checks.sandbox.Sandbox;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.storage.backend.StorageLoadException;
import io.github.thebusybiscuit.slimefun5.storage.backend.migration.MigrationService;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/**
 * Loads the block data of worlds. While the database does not hand it out, that is tried again and again, and the blocks
 * of the world cannot be changed: its machines look like vanilla blocks until then, and would be lost.
 */
public class WorldDataLoader implements Listener {

    /** Longer than a failed connection is remembered, see {@code MySqlProvider}. */
    private static final long TICKS_BETWEEN_TRIES = 120;

    private final Slimefun plugin;
    private final Set<World> waiting = new HashSet<>();
    private boolean isTryScheduled = false;

    public WorldDataLoader(@Nonnull Slimefun plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /** Loads a world now if possible, or else as soon as it is. */
    public void load(@Nonnull World world) {
        try {
            MigrationService migration = Slimefun.getStorageMigration();

            // The checks' worlds are only in memory, and must not leave a migration flag in the real database
            if (migration != null && !Sandbox.covers(null, world)) {
                migration.migrateWorldIfNeeded(world);
            }

            BlockStorage.getOrCreate(world);

            if (waiting.remove(world)) {
                Slimefun.logger().log(Level.INFO, "The Slimefun data of world \"{0}\" is loaded now, its blocks can be changed again.", world.getName());
            }
        } catch (StorageLoadException x) {
            if (waiting.add(world)) {
                Slimefun.logger().log(Level.SEVERE, x, () -> "Could not load the Slimefun data of world \"" + world.getName() + "\". Nothing is lost: it is tried again until it works, and until then no block of that world can be changed. This is said once.");
            }

            scheduleTry();
        }
    }

    public boolean isWaitingFor(@Nonnull World world) {
        return waiting.contains(world);
    }

    /** Stops trying to load a world, returns whether there was any need to. */
    public boolean forget(@Nonnull World world) {
        return waiting.remove(world);
    }

    /** @implNote Asks for the connection on another thread, since a server that does not answer takes seconds to fail. */
    private void scheduleTry() {
        if (!isTryScheduled) {
            isTryScheduled = true;
            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                boolean isReachable = Slimefun.getBlockStorageBackend().isReachable();

                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, () -> tryAgain(isReachable));
                }
            }, TICKS_BETWEEN_TRIES);
        }
    }

    private void tryAgain(boolean isReachable) {
        isTryScheduled = false;

        if (isReachable) {
            for (World world : new HashSet<>(waiting)) {
                try {
                    load(world);
                } catch (RuntimeException x) {
                    Slimefun.logger().log(Level.SEVERE, x, () -> "Could not load the Slimefun data of world \"" + world.getName() + "\"");
                    scheduleTry();
                }
            }
        } else if (!waiting.isEmpty()) {
            scheduleTry();
        }
    }

    private void protect(@Nonnull World world, @Nonnull Cancellable event, @Nullable Player player) {
        if (waiting.contains(world)) {
            event.setCancelled(true);

            if (player != null) {
                Slimefun.getLocalization().sendMessage(player, "messages.world-not-loaded", true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent e) {
        protect(e.getBlock().getWorld(), e, e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent e) {
        protect(e.getBlock().getWorld(), e, e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getClickedBlock() != null) {
            protect(e.getClickedBlock().getWorld(), e, null);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDispense(BlockDispenseEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLiquidFlow(BlockFromToEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBurn(BlockBurnEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockExplode(BlockExplodeEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityExplode(EntityExplodeEvent e) {
        protect(e.getLocation().getWorld(), e, null);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        protect(e.getBlock().getWorld(), e, null);
    }

}
