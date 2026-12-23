package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

import io.github.thebusybiscuit.slimefun5.core.attributes.Soulbound;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;
import io.github.thebusybiscuit.slimefun5.utils.SlimefunUtils;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.PdcCompat;

/**
 * This {@link Listener} is responsible for handling any {@link Soulbound} items.
 * A {@link Soulbound} {@link ItemStack} will not drop upon a {@link Player Player's} death.
 * Instead the {@link ItemStack} is saved and given back to the {@link Player} when they respawn.
 * 
 * @author TheBusyBiscuit
 *
 */
public class SoulboundListener implements Listener {

    private final Map<UUID, Map<Integer, ItemStack>> soulbound = new HashMap<>();
    private final Map<UUID, Map<Integer, ItemStack>> dying = new HashMap<>();
    private final NamespacedKey storageKey;

    public SoulboundListener(@Nonnull Slimefun plugin) {
        storageKey = new NamespacedKey(plugin, "soulbound_items");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(PlayerDeathEvent e) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Player p = e.getEntity();

        for (int slot = 0; slot < p.getInventory().getSize(); slot++) {
            ItemStack item = p.getInventory().getItem(slot);

            // Store soulbound items for later retrieval
            if (SlimefunUtils.isSoulbound(item, p.getWorld())) {
                items.put(slot, item.clone());
            }
        }

        dying.put(p.getUniqueId(), items);

        // Remove soulbound items from our drops
        e.getDrops().removeIf(itemStack -> SlimefunUtils.isSoulbound(itemStack, p.getWorld()));
    }

    /** A death another plugin called off leaves the items with the player, who must not get them a second time. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Map<Integer, ItemStack> items = dying.remove(p.getUniqueId());

        if (items == null || items.isEmpty() || (e instanceof Cancellable && ((Cancellable) e).isCancelled())) {
            return;
        }

        // There shouldn't even be any items in there, but let's be extra safe!
        Map<Integer, ItemStack> pending = soulbound.computeIfAbsent(p.getUniqueId(), id -> new HashMap<>());
        pending.putAll(items);
        store(p, pending);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        returnSoulboundItems(e.getPlayer());
    }

    private void returnSoulboundItems(@Nonnull Player p) {
        Map<Integer, ItemStack> items = soulbound.remove(p.getUniqueId());

        if (items == null) {
            items = readStored(p);
        }

        if (items != null) {
            for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                p.getInventory().setItem(entry.getKey(), entry.getValue());
            }

            if (PdcCompat.isSupported()) {
                PdcCompat.remove(p, storageKey);
            }
        }
    }

    /**
     * Keeps the items with the player too, so they outlast a restart before the respawn.
     *
     * @implNote Saved in the same file as the inventory, so after a crash both are from the same moment and nothing
     *           is there twice. Servers without persistent data (before 1.14) have no such place.
     */
    private void store(@Nonnull Player p, @Nonnull Map<Integer, ItemStack> items) {
        if (PdcCompat.isSupported()) {
            YamlConfiguration yaml = new YamlConfiguration();
            items.forEach((slot, item) -> yaml.set(String.valueOf(slot), item));
            PdcCompat.set(p, storageKey, "BYTE_ARRAY", yaml.saveToString().getBytes(StandardCharsets.UTF_8));
        }
    }

    @Nullable
    private Map<Integer, ItemStack> readStored(@Nonnull Player p) {
        Object stored = PdcCompat.isSupported() ? PdcCompat.get(p, storageKey, "BYTE_ARRAY") : null;

        if (!(stored instanceof byte[])) {
            return null;
        }

        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(new String((byte[]) stored, StandardCharsets.UTF_8));
            Map<Integer, ItemStack> items = new HashMap<>();

            for (String slot : yaml.getKeys(false)) {
                items.put(Integer.parseInt(slot), yaml.getItemStack(slot));
            }

            return items;
        } catch (InvalidConfigurationException | IllegalArgumentException x) {
            Slimefun.logger().log(Level.SEVERE, x, () -> "Could not read the soulbound items of " + p.getName());
            return null;
        }
    }
}
