package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import java.util.logging.Level;

import javax.annotation.Nonnull;

import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;

import io.github.thebusybiscuit.slimefun5.core.checks.sandbox.Sandbox;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.storage.WorldDataLoader;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

public class WorldListener implements Listener {

    private final WorldDataLoader loader;

    public WorldListener(@Nonnull Slimefun plugin, @Nonnull WorldDataLoader loader) {
        this.loader = loader;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        if (isChecksWorld(e.getWorld())) {
            Slimefun.getWorldSettingsService().loadDefaults(e.getWorld());
        } else {
            Slimefun.getWorldSettingsService().load(e.getWorld());
        }

        loader.load(e.getWorld());
    }

    /**
     * The checks' worlds keep their data in memory and are gone after the run, so they must not leave a
     * world-settings file.
     */
    private static boolean isChecksWorld(@Nonnull World world) {
        return Sandbox.covers(null, world);
    }

    /** @implNote Last of all, since another plugin may keep the world, which must not lose its block data then. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent e) {
        BlockStorage storage = BlockStorage.getStorage(e.getWorld());

        if (storage != null) {
            Slimefun.getTickerTask().finishWorld(e.getWorld());
            Slimefun.getTickerTask().forgetWorld(e.getWorld());
            storage.saveAndRemove();
        } else if (!loader.forget(e.getWorld())) {
            Slimefun.logger().log(Level.SEVERE, "Could not save Slimefun Blocks for World \"{0}\"", e.getWorld().getName());
        }

        Slimefun.getNetworkManager().forgetWorld(e.getWorld());
    }

}

