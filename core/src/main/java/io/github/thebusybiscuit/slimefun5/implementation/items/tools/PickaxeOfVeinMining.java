package io.github.thebusybiscuit.slimefun5.implementation.items.tools;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import javax.annotation.Nonnull;
import javax.annotation.ParametersAreNonnullByDefault;

import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import io.github.bakedlibs.dough.blocks.Vein;
import io.github.bakedlibs.dough.protection.Interaction;
import io.github.thebusybiscuit.slimefun5.api.MinecraftVersion;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.ItemSetting;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.items.settings.IntRangeSetting;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.handlers.ToolUseHandler;
import io.github.thebusybiscuit.slimefun5.integrations.Protections;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.SimpleSlimefunItem;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.VersionedEnchantment;
import io.github.thebusybiscuit.slimefun5.utils.tags.SlimefunTag;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/**
 * The {@link PickaxeOfVeinMining} is a powerful tool which allows you to mine an entire vein of ores
 * at once. It even works with the fortune {@link Enchantment}.
 *
 * @author TheBusyBiscuit
 * @author Linox
 *
 */
public class PickaxeOfVeinMining extends SimpleSlimefunItem<ToolUseHandler> {

    private final ItemSetting<Integer> maxBlocks = new IntRangeSetting(this, "max-blocks", 1, 16, Integer.MAX_VALUE);

    @ParametersAreNonnullByDefault
    public PickaxeOfVeinMining(ItemGroup itemGroup, SlimefunItemStack item, RecipeType recipeType, ItemStack[] recipe) {
        super(itemGroup, item, recipeType, recipe);
        addItemSetting(maxBlocks);
    }

    @Override
    public @Nonnull ToolUseHandler getItemHandler() {
        return (e, tool, fortune, drops) -> {
            if (isOre(e.getBlock())) {
                List<Block> blocks = Vein.find(e.getBlock(), maxBlocks.getValue(), PickaxeOfVeinMining::isOre);
                breakBlocks(e.getPlayer(), blocks, tool);
            }
        };
    }

    private static boolean isOre(@Nonnull Block b) {
        return SlimefunTag.PICKAXE_OF_VEIN_MINING_BLOCKS.isTagged(b.getType()) && !BlockStorage.hasBlockInfo(b);
    }

    @ParametersAreNonnullByDefault
    private void breakBlocks(Player p, List<Block> blocks, ItemStack tool) {
        for (Block b : blocks) {
            if (Protections.hasPermission(p, b.getLocation(), Interaction.BREAK_BLOCK)) {
                b.getWorld().playEffect(b.getLocation(), Effect.STEP_SOUND, b.getType());

                if (tool.containsEnchantment(Enchantment.SILK_TOUCH)) {
                    b.getWorld().dropItemNaturally(b.getLocation(), new ItemStack(b.getType()));
                } else {
                    for (ItemStack drop : b.getDrops(tool)) {
                        b.getWorld().dropItemNaturally(b.getLocation(), withFortune(drop, tool));
                    }
                }

                b.setType(Material.AIR);
            }
        }
    }

    /**
     * @implNote A vein can hold several ores, so each block has its own roll and never the one of the block that was
     *           clicked (see Slimefun4 #4304). From 1.14 {@link Block#getDrops(ItemStack)} rolls it by itself.
     */
    @ParametersAreNonnullByDefault
    private static ItemStack withFortune(ItemStack drop, ItemStack tool) {
        int level = tool.getEnchantmentLevel(VersionedEnchantment.FORTUNE);

        if (level > 0 && !drop.getType().isBlock() && Slimefun.getMinecraftVersion().isBefore(MinecraftVersion.MINECRAFT_1_14)) {
            drop.setAmount(drop.getAmount() * Math.max(1, ThreadLocalRandom.current().nextInt(level + 2)));
        }

        return drop;
    }

}

