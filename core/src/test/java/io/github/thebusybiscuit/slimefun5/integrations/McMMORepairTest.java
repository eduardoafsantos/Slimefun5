package io.github.thebusybiscuit.slimefun5.integrations;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

/** mcMMO neither uses up a Slimefun item to repair something nor repairs one (Slimefun4 #4181). */
class McMMORepairTest {

    private McMMOIntegration integration;
    private ItemStack slimefunItem;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        integration = new McMMOIntegration(Slimefun.instance());
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "repair"), new ItemStack(Material.STONE));
        SlimefunItem item = new SlimefunItem(group, new SlimefunItemStack("REPAIR_MATERIAL", Material.IRON_INGOT), RecipeType.NULL, new ItemStack[9]);
        item.register(Slimefun.instance());
        slimefunItem = item.getItem();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void slimefunItemsStayOutOfIt() {
        Assertions.assertTrue(isCancelled(new ItemStack(Material.IRON_PICKAXE), slimefunItem));
        Assertions.assertTrue(isCancelled(slimefunItem, new ItemStack(Material.IRON_INGOT)));
    }

    @Test
    void vanillaItemsAreStillRepaired() {
        Assertions.assertFalse(isCancelled(new ItemStack(Material.IRON_PICKAXE), new ItemStack(Material.IRON_INGOT)));
    }

    private boolean isCancelled(ItemStack repaired, ItemStack material) {
        RepairEvent event = new RepairEvent(repaired, material);
        integration.onItemRepair(event);
        return event.isCancelled;
    }

    /** Has the methods of mcMMO's McMMOPlayerRepairCheckEvent, which is not on the class path. */
    public static final class RepairEvent {

        private final ItemStack repaired;
        private final ItemStack material;
        private boolean isCancelled;

        private RepairEvent(ItemStack repaired, ItemStack material) {
            this.repaired = repaired;
            this.material = material;
        }

        public ItemStack getRepairedObject() {
            return repaired;
        }

        public ItemStack getRepairMaterial() {
            return material;
        }

        public void setCancelled(boolean cancelled) {
            isCancelled = cancelled;
        }
    }
}
