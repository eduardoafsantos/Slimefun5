package me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems;

import java.io.File;
import java.io.IOException;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.BlockListener;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;
import io.github.thebusybiscuit.slimefun5.utils.FileUtils;

import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

/** What a machine took for an item is not lost when it never finishes that item (Slimefun4 #4268, #2711). */
class UnfinishedOperationTest {

    private static final String ID = "UNFINISHED";
    private static final int FIRST_INPUT = 19;
    private static final int SECOND_INPUT = 20;
    private static final int FIRST_OUTPUT = 24;

    private ServerMock server;
    private WorldMock world;
    private AContainer machine;
    private Block block;
    private BlockStorage storage;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("unfinished");
        MockBukkit.load(Slimefun.class);
        storage = new BlockStorage(world);
        new BlockListener(Slimefun.instance());
        machine = machine();
        machine.registerRecipe(10, new ItemStack[] { new ItemStack(Material.COBBLESTONE, 8), new ItemStack(Material.LAVA_BUCKET) }, new ItemStack[] { new ItemStack(Material.OBSIDIAN) });
        block = world.getBlockAt(0, 64, 0);
        block.setType(Material.IRON_BLOCK);
        block.getChunk().load();
        BlockStorage.addBlockInfo(block, "id", ID, true);
        machine.setCharge(block.getLocation(), 100);
        menu().replaceExistingItem(FIRST_INPUT, new ItemStack(Material.COBBLESTONE, 10));
        menu().replaceExistingItem(SECOND_INPUT, new ItemStack(Material.LAVA_BUCKET));
    }

    @AfterEach
    void tearDown() throws IOException {
        MockBukkit.unmock();
        FileUtils.deleteDirectory(new File("data-storage"));
    }

    @Test
    void breakingTheMachineGivesTheIngredientsBack() {
        tick(3);
        Assertions.assertEquals(2, amountIn(FIRST_INPUT));

        server.getPluginManager().callEvent(new BlockBreakEvent(block, server.addPlayer()));

        Assertions.assertEquals(10, onTheGround(Material.COBBLESTONE));
        Assertions.assertEquals(1, onTheGround(Material.LAVA_BUCKET));
        Assertions.assertEquals(0, onTheGround(Material.OBSIDIAN));
        Assertions.assertNull(machine.getMachineProcessor().getOperation(block));
    }

    @Test
    void anIdleMachineGivesNothingExtra() {
        server.getPluginManager().callEvent(new BlockBreakEvent(block, server.addPlayer()));

        Assertions.assertEquals(10, onTheGround(Material.COBBLESTONE));
        Assertions.assertEquals(1, onTheGround(Material.LAVA_BUCKET));
    }

    @Test
    void theIngredientsAreBackInTheSlotsBeforeTheLastSave() {
        tick(3);

        storage.saveAndRemove();

        Assertions.assertEquals(10, amountIn(FIRST_INPUT));
        Assertions.assertEquals(Material.LAVA_BUCKET, menu().getItemInSlot(SECOND_INPUT).getType());
        Assertions.assertNull(machine.getMachineProcessor().getOperation(block));

        storage.saveAndRemove();
        Assertions.assertEquals(10, amountIn(FIRST_INPUT));
    }

    @Test
    void whatNoLongerFitsIntoTheSlotsLiesOnTheGround() {
        tick(3);
        menu().replaceExistingItem(FIRST_INPUT, new ItemStack(Material.DIRT, 64));
        menu().replaceExistingItem(SECOND_INPUT, new ItemStack(Material.DIRT, 64));
        menu().replaceExistingItem(FIRST_OUTPUT, new ItemStack(Material.DIRT, 64));
        menu().replaceExistingItem(FIRST_OUTPUT + 1, new ItemStack(Material.DIRT, 64));

        storage.saveAndRemove();

        Assertions.assertEquals(8, onTheGround(Material.COBBLESTONE));
        Assertions.assertEquals(1, onTheGround(Material.LAVA_BUCKET));
    }

    @Test
    void anotherWorldKeepsWorking() {
        tick(3);

        new BlockStorage(server.addSimpleWorld("another")).saveAndRemove();

        Assertions.assertNotNull(machine.getMachineProcessor().getOperation(block));
    }

    @Test
    void aFinishedOperationGivesItsResultOnly() {
        tick(40);

        Assertions.assertEquals(Material.OBSIDIAN, menu().getItemInSlot(FIRST_OUTPUT).getType());
        storage.saveAndRemove();

        Assertions.assertEquals(2, amountIn(FIRST_INPUT));
        Assertions.assertEquals(1, amountIn(FIRST_OUTPUT));
    }

    /** Slimefun4 #4333 */
    @Test
    void aMachineDoesNotMakeADisabledItem() {
        SlimefunItem enabled = output("MADE_ENABLED", true);
        SlimefunItem disabled = output("MADE_DISABLED", false);
        machine.registerRecipe(10, new ItemStack[] { new ItemStack(Material.APPLE) }, new ItemStack[] { disabled.getItem().clone() });
        machine.registerRecipe(10, new ItemStack[] { new ItemStack(Material.BREAD) }, new ItemStack[] { enabled.getItem().clone() });
        menu().replaceExistingItem(FIRST_INPUT, new ItemStack(Material.APPLE, 3));
        menu().replaceExistingItem(SECOND_INPUT, null);

        tick(3);

        Assertions.assertEquals(3, amountIn(FIRST_INPUT));
        Assertions.assertNull(machine.getMachineProcessor().getOperation(block));
        Assertions.assertFalse(machine.getDisplayRecipes().contains(disabled.getItem()));

        menu().replaceExistingItem(FIRST_INPUT, new ItemStack(Material.BREAD, 3));
        tick(3);

        Assertions.assertEquals(2, amountIn(FIRST_INPUT));
        Assertions.assertTrue(machine.getDisplayRecipes().contains(enabled.getItem()));
    }

    private static SlimefunItem output(String id, boolean isEnabled) {
        Slimefun.getItemCfg().setValue(id + ".enabled", isEnabled);
        SlimefunItem item = new SlimefunItem(new ItemGroup(new NamespacedKey(Slimefun.instance(), id.toLowerCase(java.util.Locale.ROOT)), new ItemStack(Material.STONE)), new SlimefunItemStack(id, Material.PAPER), RecipeType.NULL, new ItemStack[9]);
        item.register(Slimefun.instance());
        return item;
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            machine.tick(block);
        }
    }

    private BlockMenu menu() {
        return BlockStorage.getInventory(block);
    }

    private int amountIn(int slot) {
        ItemStack stack = menu().getItemInSlot(slot);
        return stack == null ? 0 : stack.getAmount();
    }

    private int onTheGround(Material type) {
        return world.getEntitiesByClass(Item.class).stream().map(Item::getItemStack).filter(stack -> stack.getType() == type).mapToInt(ItemStack::getAmount).sum();
    }

    private static AContainer machine() {
        ItemGroup itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "unfinished"), new ItemStack(Material.IRON_BLOCK));
        AContainer machine = new AContainer(itemGroup, new SlimefunItemStack(ID, Material.IRON_BLOCK), RecipeType.NULL, new ItemStack[9]) {

            @Override
            public ItemStack getProgressBar() {
                return new ItemStack(Material.FLINT_AND_STEEL);
            }

            @Override
            public String getMachineIdentifier() {
                return ID;
            }
        };
        machine.setCapacity(100).setEnergyConsumption(1).setProcessingSpeed(1);
        machine.register(Slimefun.instance());
        return machine;
    }
}
