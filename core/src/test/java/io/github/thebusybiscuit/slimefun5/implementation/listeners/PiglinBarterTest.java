package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.Piglin;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.attributes.PiglinBarterDrop;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.entity.PiglinListener;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

/** Every bartering drop gets the same chance to be the one that is rolled first (Slimefun4 #4326). */
class PiglinBarterTest {

    private static final int BARTERS = 400;

    private PiglinListener listener;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        listener = new PiglinListener(Slimefun.instance());
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "barter"), new ItemStack(Material.STONE));
        Slimefun.getRegistry().getBarteringDrops().clear();

        for (Material type : new Material[] { Material.SLIME_BALL, Material.PAPER }) {
            SlimefunItem item = new Drop(group, new SlimefunItemStack("BARTER_" + type, type));
            item.register(Slimefun.instance());
            Slimefun.getRegistry().getBarteringDrops().add(item.getRecipeOutput());
        }
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void neitherDropCrowdsOutTheOther() {
        Item dropped = Mockito.mock(Item.class);

        for (int i = 0; i < BARTERS; i++) {
            listener.onPiglinDropItem(new EntityDropItemEvent(Mockito.mock(Piglin.class), dropped));
        }

        ArgumentCaptor<ItemStack> given = ArgumentCaptor.forClass(ItemStack.class);
        Mockito.verify(dropped, Mockito.atLeast(BARTERS / 2)).setItemStack(given.capture());

        for (Material type : new Material[] { Material.SLIME_BALL, Material.PAPER }) {
            long amount = given.getAllValues().stream().filter(item -> item.getType() == type).count();
            Assertions.assertTrue(amount > BARTERS / 5, () -> type + " was given " + amount + " times");
        }
    }

    private static final class Drop extends SlimefunItem implements PiglinBarterDrop {

        private Drop(ItemGroup group, SlimefunItemStack item) {
            super(group, item, RecipeType.NULL, new ItemStack[9]);
        }

        @Override
        public int getBarteringLootChance() {
            return 99;
        }
    }
}
