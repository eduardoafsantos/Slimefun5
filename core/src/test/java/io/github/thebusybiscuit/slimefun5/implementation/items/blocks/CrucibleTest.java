package io.github.thebusybiscuit.slimefun5.implementation.items.blocks;

import java.lang.reflect.Method;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

class CrucibleTest {

    private Block above;
    private Crucible crucible;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        above = server.addSimpleWorld("crucible").getBlockAt(0, 65, 0);
        new BlockStorage(above.getWorld());
        ItemGroup itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "crucible"), new ItemStack(Material.STONE));
        crucible = new Crucible(itemGroup, new SlimefunItemStack("TEST_CRUCIBLE", Material.TERRACOTTA), RecipeType.NULL, new ItemStack[9]);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aMachineAboveKeepsItsData() throws ReflectiveOperationException {
        above.setType(Material.FURNACE);
        BlockStorage.addBlockInfo(above, "id", "SOME_MACHINE");

        placeLava();

        Assertions.assertEquals(Material.FURNACE, above.getType());
        Assertions.assertEquals("SOME_MACHINE", BlockStorage.getLocationInfo(above.getLocation(), "id"));
        Assertions.assertFalse(Slimefun.getTickerTask().isDeletedSoon(above.getLocation()));
    }

    @Test
    void lavaStillFillsAFreeBlock() throws ReflectiveOperationException {
        placeLava();
        Assertions.assertEquals(Material.LAVA, above.getType());
    }

    private void placeLava() throws ReflectiveOperationException {
        Method method = Crucible.class.getDeclaredMethod("placeLiquid", Block.class, boolean.class);
        method.setAccessible(true);
        method.invoke(crucible, above, false);
    }
}
