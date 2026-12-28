package io.github.thebusybiscuit.slimefun5.implementation.items.electric.machines;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Cow;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.misc.OrganicFertilizer;
import io.github.thebusybiscuit.slimefun5.implementation.items.misc.OrganicFood;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;
import io.github.thebusybiscuit.slimefun5.utils.tags.SlimefunTag;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** The farming machines take every food and every fertilizer that can be crafted. */
class OrganicSupplyTest {

    private static final int SLOT = 10;

    private static ServerMock server;
    private static int worlds;

    private WorldMock world;
    private Block block;

    @BeforeAll
    static void load() throws Exception {
        server = MockBukkit.mock();
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        SlimefunTag.reloadAll();
        SlimefunItemSetup.setup(plugin);
    }

    @AfterAll
    static void unload() {
        MockBukkit.unmock();
    }

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("supply" + ++worlds);
        new BlockStorage(world);
        block = world.getBlockAt(0, 64, 0);
        block.getChunk().load();
    }

    @Test
    void anAutoBreederFeedsEveryFood() {
        for (SlimefunItem food : all(OrganicFood.class)) {
            Cow cow = world.spawn(block.getLocation().add(1, 0, 1), Cow.class);

            Assertions.assertEquals(1, ticksWith("AUTO_BREEDER", food), food.getId());
            cow.remove();
        }
    }

    @Test
    void anAnimalGrowthAcceleratorFeedsEveryFood() {
        for (SlimefunItem food : all(OrganicFood.class)) {
            Cow calf = world.spawn(block.getLocation().add(1, 0, 1), Cow.class);
            calf.setBaby();

            Assertions.assertEquals(1, ticksWith("ANIMAL_GROWTH_ACCELERATOR", food), food.getId());
            calf.remove();
        }
    }

    @Test
    void aCropGrowthAcceleratorSpreadsEveryFertilizer() {
        for (SlimefunItem fertilizer : all(OrganicFertilizer.class)) {
            Block crop = block.getRelative(1, 0, 1);
            crop.setType(Material.WHEAT);
            Ageable wheat = (Ageable) crop.getBlockData();
            wheat.setAge(0);
            crop.setBlockData(wheat);

            Assertions.assertEquals(1, ticksWith("CROP_GROWTH_ACCELERATOR", fertilizer), fertilizer.getId());
        }
    }

    @Test
    void anythingElseIsLeftAlone() {
        world.spawn(block.getLocation().add(1, 0, 1), Cow.class);

        Assertions.assertEquals(0, ticksWith("AUTO_BREEDER", all(OrganicFertilizer.class).get(0)));
    }

    private static List<SlimefunItem> all(Class<? extends SlimefunItem> type) {
        List<SlimefunItem> items = Slimefun.getRegistry().getAllSlimefunItems().stream().filter(type::isInstance).collect(Collectors.toList());
        Assertions.assertTrue(items.size() > 5, type.getSimpleName().toLowerCase(Locale.ROOT) + ": " + Arrays.toString(items.toArray()));
        return items;
    }

    /** Runs the machine once with two of the item, and returns how many it used. */
    private int ticksWith(String id, SlimefunItem supply) {
        SlimefunItem machine = SlimefunItem.getById(id);
        block.setType(machine.getItem().getType());
        BlockStorage.addBlockInfo(block, "id", id, true);
        ((EnergyNetComponent) machine).setCharge(block.getLocation(), ((EnergyNetComponent) machine).getCapacity());
        ItemStack stack = supply.getItem().clone();
        stack.setAmount(2);
        BlockStorage.getInventory(block).replaceExistingItem(SLOT, stack);

        machine.getBlockTicker().tick(block, machine, BlockStorage.getLocationInfo(block.getLocation()));

        return 2 - BlockStorage.getInventory(block).getItemInSlot(SLOT).getAmount();
    }
}
