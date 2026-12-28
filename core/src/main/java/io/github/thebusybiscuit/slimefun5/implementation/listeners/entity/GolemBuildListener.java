package io.github.thebusybiscuit.slimefun5.implementation.listeners.entity;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/**
 * This {@link Listener} keeps golems, snowmen and withers from being built out of the block of a
 * {@link SlimefunItem}, which would take the block away but leave its data behind (Slimefun4 #2425).
 *
 * @implNote The server calls the event before it removes the blocks. It accepts the shape in any rotation and spawns
 *           the creature in the lowest block of the body, except for a copper golem, which spawns in its head.
 */
public class GolemBuildListener implements Listener {

    private static final BlockFace[] FACES = { BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST };

    public GolemBuildListener(@Nonnull Slimefun plugin) {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBuild(CreatureSpawnEvent e) {
        Block foot = e.getLocation().getBlock();

        // By name, as the oldest supported servers do not know the last one
        switch (e.getSpawnReason().name()) {
            case "BUILD_IRONGOLEM":
                e.setCancelled(isBuiltFromSlimefunBlocks(foot, "IRON_BLOCK", 1, 0));
                break;
            case "BUILD_SNOWMAN":
                e.setCancelled(isBuiltFromSlimefunBlocks(foot, "SNOW_BLOCK", 0, 0));
                break;
            case "BUILD_WITHER":
                e.setCancelled(isBuiltFromSlimefunBlocks(foot, "SOUL_", 1, 1));
                break;
            case "BUILD_COPPERGOLEM":
                for (BlockFace face : FACES) {
                    Block body = foot.getRelative(face);

                    if (body.getType().name().contains("COPPER") && (BlockStorage.check(body) != null || BlockStorage.check(foot) != null)) {
                        e.setCancelled(true);
                    }
                }
                break;
            default:
                break;
        }
    }

    /**
     * @param foot
     *            The lowest {@link Block} of the body
     * @param body
     *            What the names of the materials of the body start with
     * @param armWidth
     *            How far the body reaches to either side
     * @param headWidth
     *            How far the heads reach to either side
     */
    @ParametersAreNonnullByDefault
    private static boolean isBuiltFromSlimefunBlocks(Block foot, String body, int armWidth, int headWidth) {
        for (BlockFace up : FACES) {
            for (BlockFace side : FACES) {
                if (side == up || side == up.getOppositeFace()) {
                    continue;
                }

                List<Block> blocks = new ArrayList<>();
                blocks.add(foot);
                addRow(blocks, foot.getRelative(up), side, armWidth);

                if (blocks.stream().allMatch(block -> block.getType().name().startsWith(body))) {
                    addRow(blocks, foot.getRelative(up, 2), side, headWidth);

                    if (blocks.stream().noneMatch(Block::isEmpty) && blocks.stream().anyMatch(block -> BlockStorage.check(block) != null)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    @ParametersAreNonnullByDefault
    private static void addRow(List<Block> blocks, Block center, BlockFace side, int width) {
        for (int i = -width; i <= width; i++) {
            blocks.add(center.getRelative(side, i));
        }
    }

}
