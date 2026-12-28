package io.github.thebusybiscuit.slimefun5.core.commands.subcommands;

import java.util.Arrays;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/** The give command hands out stacks an item can really have (Slimefun4 #4272). */
class GiveCommandTest {

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void anItemThatDoesNotStackComesOneByOne() {
        Assertions.assertArrayEquals(new int[] { 1, 1, 1 }, amounts(new ItemStack(Material.DIAMOND_SWORD), 3));
    }

    @Test
    void anItemThatStacksComesInFullStacks() {
        Assertions.assertArrayEquals(new int[] { 64, 64, 2 }, amounts(new ItemStack(Material.DIAMOND), 130));
        Assertions.assertArrayEquals(new int[] { 1 }, amounts(new ItemStack(Material.DIAMOND), 1));
    }

    @Test
    void aHugeAmountIsNotSplitEndlesslyAndNotCut() {
        int[] amounts = amounts(new ItemStack(Material.DIAMOND_SWORD), 1_000_000);

        Assertions.assertEquals(65, amounts.length);
        Assertions.assertEquals(1_000_000, Arrays.stream(amounts).sum());
    }

    private static int[] amounts(ItemStack item, int amount) {
        return Arrays.stream(GiveCommand.inStacks(item, amount)).mapToInt(ItemStack::getAmount).toArray();
    }
}
