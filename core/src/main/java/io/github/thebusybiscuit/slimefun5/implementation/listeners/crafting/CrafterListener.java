package io.github.thebusybiscuit.slimefun5.implementation.listeners.crafting;

import javax.annotation.Nonnull;

import org.bukkit.block.BlockState;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/**
 * Keeps the vanilla Crafter from using a {@link SlimefunItem} as the vanilla item it is made of, as
 * {@link CraftingTableListener} does for the crafting table.
 *
 * @implNote {@code CrafterCraftEvent} is 1.21+, so it is registered by name and not at all where it is missing.
 */
public class CrafterListener implements Listener {

    public CrafterListener(@Nonnull Slimefun plugin) {
        try {
            Class<? extends Event> eventClass = Class.forName("org.bukkit.event.block.CrafterCraftEvent").asSubclass(Event.class);
            plugin.getServer().getPluginManager().registerEvent(eventClass, this, EventPriority.NORMAL, (listener, event) -> onCraft((BlockEvent) event), plugin, true);
        } catch (ClassNotFoundException ignored) {
            // There is no Crafter before 1.21
        }
    }

    private void onCraft(@Nonnull BlockEvent event) {
        BlockState crafter = event.getBlock().getState();

        if (crafter instanceof InventoryHolder) {
            for (ItemStack item : ((InventoryHolder) crafter).getInventory().getContents()) {
                SlimefunItem sfItem = SlimefunItem.getByItem(item);

                if (sfItem != null && !sfItem.isUseableInWorkbench()) {
                    ((Cancellable) event).setCancelled(true);
                    return;
                }
            }
        }
    }

}
