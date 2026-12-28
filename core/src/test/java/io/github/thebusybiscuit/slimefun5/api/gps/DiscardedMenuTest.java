package io.github.thebusybiscuit.slimefun5.api.gps;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.elevator.ElevatorPlate;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;

import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.MenuListener;
import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** Nothing can be put into a menu that is thrown away when it closes (Slimefun4 #4260). */
class DiscardedMenuTest {

    private static ServerMock server;
    private static PlayerMock player;
    private static Block block;

    @BeforeAll
    static void load() {
        server = MockBukkit.mock();
        WorldMock world = server.addSimpleWorld("menus");
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        new BlockStorage(world);
        new MenuListener(plugin);
        SlimefunItemSetup.setup(plugin);
        player = server.addPlayer();
        block = world.getBlockAt(0, 64, 0);
        block.getChunk().load();
    }

    @AfterAll
    static void unload() {
        MockBukkit.unmock();
    }

    @Test
    void theTransmitterPanel() {
        Slimefun.getGPSNetwork().openTransmitterControlPanel(player);

        assertNothingGoesIn();
    }

    @Test
    void theWaypointPanel() {
        Slimefun.getGPSNetwork().openWaypointControlPanel(player);
        server.getScheduler().waitAsyncTasksFinished();
        server.getScheduler().performTicks(2);

        assertNothingGoesIn();
    }

    @Test
    void theTeleporter() {
        new TeleportationManager().openTeleporterGUI(player, player.getUniqueId(), block, 100);
        server.getScheduler().waitAsyncTasksFinished();
        server.getScheduler().performTicks(2);

        assertNothingGoesIn();
    }

    @Test
    void theElevatorEditor() {
        BlockStorage.addBlockInfo(block, "id", "ELEVATOR_PLATE", true);
        BlockStorage.addBlockInfo(block, "floor", "&rFloor");
        ((ElevatorPlate) SlimefunItem.getById("ELEVATOR_PLATE")).openEditor(player, block);

        assertNothingGoesIn();
    }

    private void assertNothingGoesIn() {
        Inventory menu = player.getOpenInventory().getTopInventory();
        List<ItemStack> items = Arrays.asList(menu.getContents());
        Assertions.assertTrue(items.stream().anyMatch(item -> item != null && item.getType() != Material.AIR), "no menu is open");
        int empty = 0;

        for (int slot = 0; slot < menu.getSize(); slot++) {
            if (items.get(slot) == null || items.get(slot).getType() == Material.AIR) {
                empty++;
                player.getInventory().setItem(3, new ItemStack(Material.DIAMOND));
                InventoryClickEvent event = new InventoryClickEvent(player.getOpenInventory(), SlotType.CONTAINER, slot, ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP, 3);
                server.getPluginManager().callEvent(event);
                Assertions.assertTrue(event.isCancelled(), "slot " + slot);

                ItemStack diamond = new ItemStack(Material.DIAMOND);
                InventoryDragEvent drag = new InventoryDragEvent(player.getOpenInventory(), null, diamond, false, Collections.singletonMap(slot, diamond));
                server.getPluginManager().callEvent(drag);
                Assertions.assertTrue(drag.isCancelled(), "drag onto slot " + slot);
            }
        }

        Assertions.assertTrue(empty > 0);
    }
}
