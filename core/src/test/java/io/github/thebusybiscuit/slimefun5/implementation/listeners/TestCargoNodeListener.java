package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import java.lang.reflect.Field;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;

import io.github.bakedlibs.dough.items.CustomItemStack;
import io.github.bakedlibs.dough.protection.Interaction;
import io.github.bakedlibs.dough.protection.ProtectionManager;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.cargo.CargoInputNode;
import io.github.thebusybiscuit.slimefun5.integrations.IntegrationsManager;
import io.github.thebusybiscuit.slimefun5.test.TestUtilities;
import io.github.thebusybiscuit.slimefun5.test.providers.SlimefunItemsSource;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;

class TestCargoNodeListener {

    private static Slimefun plugin;
    private static CargoNodeListener listener;
    private static ServerMock server;

    @BeforeAll
    public static void load() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(Slimefun.class);
        listener = new CargoNodeListener(plugin);
    }

    @AfterAll
    public static void unload() {
        MockBukkit.unmock();
    }

    @ParameterizedTest
    @DisplayName("Test placing Cargo nodes on valid sides of blocks")
    @SlimefunItemsSource(items = { "CARGO_INPUT_NODE", "CARGO_OUTPUT_NODE", "CARGO_OUTPUT_NODE_2" })
    void testSidePlacement(ItemStack item) {
        Player player = server.addPlayer();
        Location l = new Location(player.getWorld(), 190, 50, 400);
        Block b = l.getBlock();
        Block against = b.getRelative(BlockFace.NORTH);

        BlockPlaceEvent event = new BlockPlaceEvent(b, b.getState(), against, item, player, true, EquipmentSlot.HAND);
        listener.onCargoNodePlace(event);
        Assertions.assertFalse(event.isCancelled());
    }

    @Test
    @DisplayName("Test placing Cargo nodes on invalid sides of blocks")
    void testInvalidSidePlacement() {
        Player player = server.addPlayer();
        Location l = new Location(player.getWorld(), 190, 50, 400);
        Block b = l.getBlock();
        Block against = b.getRelative(BlockFace.DOWN);

        ItemGroup itemGroup = TestUtilities.getItemGroup(plugin, "cargo_test");
        SlimefunItemStack item = new SlimefunItemStack("MOCK_CARGO_NODE", CustomItemStack.create(Material.PLAYER_HEAD, "&4Cargo node!"));
        CargoInputNode node = new CargoInputNode(itemGroup, item, RecipeType.NULL, new ItemStack[9], null);
        node.register(plugin);

        BlockPlaceEvent event = new BlockPlaceEvent(b, b.getState(), against, item.item(), player, true, EquipmentSlot.HAND);
        listener.onCargoNodePlace(event);
        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    @DisplayName("Test placing Cargo nodes on grass")
    void testGrassPlacement() {
        Player player = server.addPlayer();

        Location l = new Location(player.getWorld(), 300, 25, 1200);
        Block b = l.getBlock();
        b.setType(Material.GRASS_BLOCK);

        ItemGroup itemGroup = TestUtilities.getItemGroup(plugin, "cargo_test");
        SlimefunItemStack item = new SlimefunItemStack("MOCK_CARGO_NODE_2", CustomItemStack.create(Material.PLAYER_HEAD, "&4Cargo node!"));
        CargoInputNode node = new CargoInputNode(itemGroup, item, RecipeType.NULL, new ItemStack[9], null);
        node.register(plugin);

        BlockPlaceEvent event = new BlockPlaceEvent(b, b.getState(), b, item.item(), player, true, EquipmentSlot.HAND);
        listener.onCargoNodePlace(event);

        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    @DisplayName("Test non-Cargo node not being affected")
    void testNonCargoNode() {
        Player player = server.addPlayer();
        Location l = new Location(player.getWorld(), 190, 50, 400);
        Block b = l.getBlock();
        Block against = b.getRelative(BlockFace.DOWN);

        ItemStack item = new ItemStack(Material.PLAYER_HEAD);

        BlockPlaceEvent event = new BlockPlaceEvent(b, b.getState(), against, item, player, true, EquipmentSlot.HAND);
        listener.onCargoNodePlace(event);
        Assertions.assertFalse(event.isCancelled());
    }

    @Test
    @DisplayName("Test placing Cargo nodes against a protected block")
    void testProtectedContainer() throws ReflectiveOperationException {
        Player player = server.addPlayer();
        Block b = new Location(player.getWorld(), 40, 50, 40).getBlock();
        BlockState air = b.getState();
        b.setType(Material.PLAYER_WALL_HEAD);
        Directional head = (Directional) b.getBlockData();
        head.setFacing(BlockFace.SOUTH);
        b.setBlockData(head);
        Block chest = b.getRelative(BlockFace.NORTH);

        SlimefunItemStack item = new SlimefunItemStack("MOCK_CARGO_NODE_3", CustomItemStack.create(Material.PLAYER_HEAD, "&4Cargo node!"));
        new CargoInputNode(TestUtilities.getItemGroup(plugin, "cargo_test"), item, RecipeType.NULL, new ItemStack[9], null).register(plugin);

        Field field = IntegrationsManager.class.getDeclaredField("protectionManager");
        field.setAccessible(true);
        Object before = field.get(Slimefun.getIntegrations());
        ProtectionManager protection = Mockito.mock(ProtectionManager.class);
        field.set(Slimefun.getIntegrations(), protection);

        try {
            BlockPlaceEvent denied = new BlockPlaceEvent(b, air, chest, item.item(), player, true, EquipmentSlot.HAND);
            listener.onCargoNodePlace(denied);
            Assertions.assertTrue(denied.isCancelled());

            Mockito.when(protection.hasPermission(player, chest, Interaction.INTERACT_BLOCK)).thenReturn(true);
            BlockPlaceEvent allowed = new BlockPlaceEvent(b, air, chest, item.item(), player, true, EquipmentSlot.HAND);
            listener.onCargoNodePlace(allowed);
            Assertions.assertFalse(allowed.isCancelled());
        } finally {
            field.set(Slimefun.getIntegrations(), before);
        }
    }
}
