package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.VanillaItem;
import io.github.thebusybiscuit.slimefun5.implementation.items.misc.SyntheticEmerald;

/**
 * This {@link Listener} prevents any {@link SlimefunItem} from being used to trade with
 * Villagers, with one exception being {@link SyntheticEmerald}.
 * 
 * @author TheBusyBiscuit
 *
 */
public class VillagerTradingListener implements Listener {

    private static final int RESULT_SLOT = 2;

    public VillagerTradingListener(@Nonnull Slimefun plugin) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPreTrade(InventoryClickEvent e) {
        Inventory clickedInventory = e.getClickedInventory();
        Inventory topInventory = e.getInventory();

        if (clickedInventory != null && topInventory.getType() == InventoryType.MERCHANT) {
            if (e.getAction() == InventoryAction.HOTBAR_SWAP) {
                e.setCancelled(true);
                return;
            }

            if (clickedInventory.getType() == InventoryType.MERCHANT) {
                e.setCancelled(isUnallowed(SlimefunItem.getByItem(e.getCursor())) || (e.getSlot() == RESULT_SLOT && isPaidWithUnallowedItems(topInventory)));
            } else {
                e.setCancelled(isUnallowed(SlimefunItem.getByItem(e.getCurrentItem())));
            }

            if (e.getResult() == Result.DENY) {
                Slimefun.getLocalization().sendMessage((Player) e.getWhoClicked(), "villagers.no-trading", true);
            }
        }
    }

    /** Choosing an offer from the list moves the payment into its slots without any click on the items. */
    private boolean isPaidWithUnallowedItems(@Nonnull Inventory merchant) {
        for (int slot = 0; slot < RESULT_SLOT; slot++) {
            if (isUnallowed(SlimefunItem.getByItem(merchant.getItem(slot)))) {
                return true;
            }
        }

        return false;
    }

    private boolean isUnallowed(@Nullable SlimefunItem item) {
        return item != null && !(item instanceof VanillaItem) && !(item instanceof SyntheticEmerald) && !item.isDisabled();
    }
}

