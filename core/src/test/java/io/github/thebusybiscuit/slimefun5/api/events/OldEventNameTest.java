package io.github.thebusybiscuit.slimefun5.api.events;

import java.util.concurrent.atomic.AtomicInteger;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/** A listener for the event by its name from before the relocation gets the same event as one for the new name. */
class OldEventNameTest {

    private Slimefun plugin;
    private Block block;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        plugin = MockBukkit.load(Slimefun.class);
        block = server.addSimpleWorld("events").getBlockAt(0, 64, 0);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void bothNamesReceiveIt() {
        AtomicInteger old = new AtomicInteger();
        AtomicInteger current = new AtomicInteger();
        Bukkit.getPluginManager().registerEvents(new Listener() {

            @EventHandler
            public void onOldName(io.github.thebusybiscuit.slimefun4.api.events.BlockPlacerPlaceEvent e) {
                old.incrementAndGet();
                e.setCancelled(true);
            }

            @EventHandler(priority = EventPriority.MONITOR)
            public void onNewName(BlockPlacerPlaceEvent e) {
                current.incrementAndGet();
                Assertions.assertTrue(e.isCancelled());
            }
        }, plugin);

        Bukkit.getPluginManager().callEvent(new io.github.thebusybiscuit.slimefun4.api.events.BlockPlacerPlaceEvent(block, new ItemStack(Material.STONE), block));

        Assertions.assertEquals(1, old.get());
        Assertions.assertEquals(1, current.get());
    }
}
