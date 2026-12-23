package io.github.thebusybiscuit.slimefun4.api.events;

import javax.annotation.ParametersAreNonnullByDefault;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

/**
 * The {@link io.github.thebusybiscuit.slimefun5.api.events.BlockPlacerPlaceEvent} under its name from before the
 * relocation, which plugins such as AuraSkills listen for.
 *
 * @implNote This is the class that is really fired. It has no handler list of its own, so listeners for either name are in
 *           the same one and get the same event.
 */
public class BlockPlacerPlaceEvent extends io.github.thebusybiscuit.slimefun5.api.events.BlockPlacerPlaceEvent {

    @ParametersAreNonnullByDefault
    public BlockPlacerPlaceEvent(Block blockPlacer, ItemStack placedItem, Block block) {
        super(blockPlacer, placedItem, block);
    }
}
