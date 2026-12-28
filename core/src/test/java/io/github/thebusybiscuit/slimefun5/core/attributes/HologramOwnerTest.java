package io.github.thebusybiscuit.slimefun5.core.attributes;

import java.lang.reflect.Field;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.services.holograms.HologramsService;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** No hologram appears above a block that was already broken (Slimefun4 #3176). */
class HologramOwnerTest {

    private HologramsService holograms;
    private HologramOwner owner;
    private Block block;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        WorldMock world = MockBukkit.mock().addSimpleWorld("hologram");
        MockBukkit.load(Slimefun.class);
        new BlockStorage(world);
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "hologram"), new ItemStack(Material.STONE));
        new SlimefunItem(group, SlimefunItems.CARGO_MANAGER, RecipeType.NULL, new ItemStack[9]).register(Slimefun.instance());
        holograms = Mockito.mock(HologramsService.class);
        Mockito.when(holograms.getDefaultOffset()).thenReturn(new Vector());

        for (Field field : Slimefun.class.getDeclaredFields()) {
            if (field.getType() == HologramsService.class) {
                field.setAccessible(true);
                field.set(Slimefun.instance(), holograms);
            }
        }

        owner = Mockito.mock(HologramOwner.class, Mockito.CALLS_REAL_METHODS);
        block = world.getBlockAt(0, 64, 0);
        block.setType(Material.PLAYER_HEAD);
        BlockStorage.addBlockInfo(block, "id", SlimefunItems.CARGO_MANAGER.getItemId(), true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aStandingBlockGetsItsText() {
        owner.updateHologram(block, "text");

        Mockito.verify(holograms).setHologramLabel(block.getLocation(), "text");
    }

    @Test
    void aBrokenBlockGetsNone() {
        BlockStorage.clearBlockInfo(block);
        owner.updateHologram(block, "text");
        Slimefun.getTickerTask().run();
        owner.updateHologram(block, "text");

        Mockito.verify(holograms, Mockito.never()).setHologramLabel(Mockito.any(), Mockito.any());
    }
}
