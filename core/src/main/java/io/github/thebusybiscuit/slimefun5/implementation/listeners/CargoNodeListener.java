package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import io.github.bakedlibs.dough.protection.Interaction;
import io.github.thebusybiscuit.slimefun5.integrations.Protections;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.BlockDataCompat;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.MaterialCompat;

import javax.annotation.Nonnull;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.cargo.CargoNode;

/**
 * This {@link Listener} is solely responsible for preventing Cargo Nodes from being placed
 * on the top or bottom of a block.
 * 
 * @author TheBusyBiscuit
 *
 */
public class CargoNodeListener implements Listener {

    public CargoNodeListener(@Nonnull Slimefun plugin) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCargoNodePlace(BlockPlaceEvent e) {
        Block b = e.getBlock();

        if ((b.getY() != e.getBlockAgainst().getY() || !MaterialCompat.isAir(e.getBlockReplacedState().getType())) && isCargoNode(e.getItemInHand())) {
            Slimefun.getLocalization().sendMessage(e.getPlayer(), "machines.CARGO_NODES.must-be-placed", true);
            e.setCancelled(true);
        } else if (isCargoNode(e.getItemInHand()) && !mayAttach(e.getPlayer(), b)) {
            Slimefun.getLocalization().sendMessage(e.getPlayer(), "inventory.no-access", true);
            e.setCancelled(true);
        }
    }

    /** A node moves the items of the block it hangs on, which may lie in a claim the node itself does not. */
    private boolean mayAttach(@Nonnull Player p, @Nonnull Block node) {
        BlockFace facing = BlockDataCompat.getWallHeadFacing(node);

        return facing == null
            || p.hasPermission("slimefun.cargo.bypass")
            || Protections.hasPermission(p, node.getRelative(facing.getOppositeFace()), Interaction.INTERACT_BLOCK);
    }

    private boolean isCargoNode(@Nonnull ItemStack item) {
        return SlimefunItem.getByItem(item) instanceof CargoNode;
    }
}

