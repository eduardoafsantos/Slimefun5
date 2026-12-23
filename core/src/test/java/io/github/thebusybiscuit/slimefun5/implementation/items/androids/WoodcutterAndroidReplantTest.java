package io.github.thebusybiscuit.slimefun5.implementation.items.androids;

import java.lang.reflect.Method;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;

class WoodcutterAndroidReplantTest {

    private static WorldMock world;
    private static WoodcutterAndroid android;

    @BeforeAll
    static void load() {
        ServerMock server = MockBukkit.mock();
        SlimefunItemSetup.setup(MockBukkit.load(Slimefun.class));
        world = server.addSimpleWorld("woodcutter");
        android = (WoodcutterAndroid) SlimefunItem.getById("PROGRAMMABLE_ANDROID_WOODCUTTER");
    }

    @AfterAll
    static void unload() {
        MockBukkit.unmock();
    }

    @ParameterizedTest
    @DisplayName("Test the bottom log being replaced by its sapling")
    @CsvSource({ "OAK_LOG, OAK_SAPLING", "CHERRY_WOOD, CHERRY_SAPLING", "STRIPPED_CHERRY_WOOD, CHERRY_SAPLING", "MANGROVE_WOOD, MANGROVE_PROPAGULE", "STRIPPED_MANGROVE_WOOD, MANGROVE_PROPAGULE" })
    void testReplant(Material log, Material sapling) throws ReflectiveOperationException {
        Assertions.assertEquals(sapling, replant(log, Material.DIRT));
    }

    @Test
    @DisplayName("Test a log without a known sapling being removed instead of left to be chopped again")
    void testUnknownLog() throws ReflectiveOperationException {
        Assertions.assertEquals(Material.AIR, replant(Material.BAMBOO_BLOCK, Material.DIRT));
    }

    private static Material replant(Material log, Material soil) throws ReflectiveOperationException {
        Block block = world.getBlockAt(0, 10, 0);
        block.getRelative(BlockFace.DOWN).setType(soil);
        block.setType(log);

        Method method = WoodcutterAndroid.class.getDeclaredMethod("replant", Block.class);
        method.setAccessible(true);
        method.invoke(android, block);
        return block.getType();
    }
}
