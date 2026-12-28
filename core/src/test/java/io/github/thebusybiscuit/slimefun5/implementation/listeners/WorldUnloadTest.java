package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import java.io.File;
import java.io.IOException;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.world.WorldUnloadEvent;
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
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.networks.cargo.CargoNet;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;
import io.github.thebusybiscuit.slimefun5.storage.WorldDataLoader;
import io.github.thebusybiscuit.slimefun5.utils.FileUtils;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** A world that goes away takes its networks with it, one that stays keeps everything (Slimefun4 #3090). */
class WorldUnloadTest {

    private ServerMock server;
    private WorldMock world;
    private WorldMock other;
    private BlockStorage storage;
    private Block block;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("unloaded");
        other = server.addSimpleWorld("stays");
        MockBukkit.load(Slimefun.class);
        storage = new BlockStorage(world);
        new BlockStorage(other);
        new WorldListener(Slimefun.instance(), new WorldDataLoader(Slimefun.instance()));
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "unload"), new ItemStack(Material.STONE));
        new SlimefunItem(group, SlimefunItems.CARGO_MANAGER, RecipeType.NULL, new ItemStack[9]).register(Slimefun.instance());
        block = place(world);
        CargoNet.getNetworkFromLocationOrCreate(block.getLocation());
        CargoNet.getNetworkFromLocationOrCreate(place(other).getLocation());
    }

    @AfterEach
    void tearDown() throws IOException {
        MockBukkit.unmock();
        FileUtils.deleteDirectory(new File("data-storage"));
    }

    @Test
    void itsNetworksAreForgotten() {
        server.getPluginManager().callEvent(new WorldUnloadEvent(world));

        Assertions.assertTrue(storage.isMarkedForRemoval());
        Assertions.assertEquals(1, Slimefun.getNetworkManager().getNetworkList().size());
        Assertions.assertEquals(other, Slimefun.getNetworkManager().getNetworkList().get(0).getRegulator().getWorld());
    }

    @Test
    void aBlockBrokenJustBeforeIsNotSaved() {
        BlockStorage.clearBlockInfo(block);

        server.getPluginManager().callEvent(new WorldUnloadEvent(world));

        Assertions.assertTrue(storage.getRawStorage().isEmpty());
        Assertions.assertFalse(Slimefun.getTickerTask().isDeletedSoon(block.getLocation()));
    }

    @Test
    void aWorldAnotherPluginKeepsLosesNothing() {
        WorldUnloadEvent event = new WorldUnloadEvent(world);
        event.setCancelled(true);

        server.getPluginManager().callEvent(event);

        Assertions.assertFalse(storage.isMarkedForRemoval());
        Assertions.assertEquals(2, Slimefun.getNetworkManager().getNetworkList().size());
    }

    private static Block place(WorldMock world) {
        Block block = world.getBlockAt(0, 64, 0);
        block.setType(Material.PLAYER_HEAD);
        BlockStorage.addBlockInfo(block, "id", SlimefunItems.CARGO_MANAGER.getItemId(), true);
        return block;
    }
}
