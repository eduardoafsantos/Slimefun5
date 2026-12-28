package io.github.thebusybiscuit.slimefun5.utils;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.utils.itemstack.ItemStackWrapper;

/** An item that was repaired in an anvil is still the same item to a recipe (Slimefun4 #2582). */
class RepairedItemTest {

    private ItemStack plain;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        // The mock says that every item has a meta, a server only says so once something was changed
        plain = Mockito.spy(new ItemStack(Material.ELYTRA));
        Mockito.doReturn(false).when(plain).hasItemMeta();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theCostOfTheNextRepairDoesNotMatter() {
        ItemStack repaired = repaired();

        Assertions.assertTrue(SlimefunUtils.isItemSimilar(repaired, plain, true));
        Assertions.assertTrue(SlimefunUtils.isItemSimilar(plain, repaired, true));
        Assertions.assertTrue(SlimefunUtils.isItemSimilar(ItemStackWrapper.wrap(repaired), plain, true));
        Assertions.assertEquals(3, ((Repairable) repaired.getItemMeta()).getRepairCost());
    }

    @Test
    void anythingElseStillDoes() {
        ItemStack named = repaired();
        ItemMeta meta = named.getItemMeta();
        meta.setDisplayName("Wings");
        named.setItemMeta(meta);
        Assertions.assertFalse(SlimefunUtils.isItemSimilar(named, plain, true));

        ItemStack worn = repaired();
        meta = worn.getItemMeta();
        ((Damageable) meta).setDamage(10);
        worn.setItemMeta(meta);
        Assertions.assertFalse(SlimefunUtils.isItemSimilar(worn, plain, true));
    }

    private ItemStack repaired() {
        ItemStack item = new ItemStack(Material.ELYTRA);
        ItemMeta meta = item.getItemMeta();
        ((Repairable) meta).setRepairCost(3);
        item.setItemMeta(meta);
        return item;
    }
}
