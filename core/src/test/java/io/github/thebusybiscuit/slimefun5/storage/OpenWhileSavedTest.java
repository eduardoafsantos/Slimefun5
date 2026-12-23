package io.github.thebusybiscuit.slimefun5.storage;

import java.lang.reflect.Method;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import io.github.thebusybiscuit.slimefun5.api.player.PlayerBackpack;
import io.github.thebusybiscuit.slimefun5.api.player.PlayerProfile;
import io.github.thebusybiscuit.slimefun5.core.services.AutoSavingService;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.test.TestUtilities;

import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.MenuListener;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;

/** An auto-save that runs while something is open does not lose what is changed in it afterwards. */
class OpenWhileSavedTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aBackpackOfSomeoneWhoLeftStaysWhileItIsOpen() throws Exception {
        PlayerMock owner = server.addPlayer();
        PlayerMock friend = server.addPlayer();
        PlayerProfile profile = TestUtilities.awaitProfile(owner);
        PlayerBackpack backpack = profile.createBackpack(9);
        backpack.getInventory().setItem(0, new ItemStack(Material.DIAMOND));
        friend.openInventory(backpack.getInventory());
        owner.disconnect();
        profile.markForDeletion();

        autoSavePlayers();
        Assertions.assertSame(profile, PlayerProfile.find(owner).orElse(null));

        friend.closeInventory();
        autoSavePlayers();
        Assertions.assertFalse(PlayerProfile.find(owner).isPresent());
    }

    @Test
    void anOpenBackpackIsSavedEveryTime() throws Exception {
        PlayerMock owner = server.addPlayer();
        PlayerProfile profile = TestUtilities.awaitProfile(owner);
        PlayerBackpack backpack = profile.createBackpack(9);
        profile.saveChanges();
        Assertions.assertFalse(profile.saveChanges());

        owner.openInventory(backpack.getInventory());

        Assertions.assertTrue(profile.saveChanges());
    }

    @Test
    void aMachineMenuIsUnsavedAgainOnceItIsClosed() {
        World world = server.addSimpleWorld("open");
        new MenuListener(Slimefun.instance());
        new Preset();
        BlockMenu menu = new BlockMenu(BlockMenuPreset.getPreset("OPEN_MENU"), new Location(world, 1, 64, 1));
        Player player = server.addPlayer();
        menu.open(player);
        menu.markSaved(menu.getUnsavedChanges());
        Assertions.assertEquals(0, menu.getUnsavedChanges());

        server.getPluginManager().callEvent(new InventoryCloseEvent(player.getOpenInventory()));

        Assertions.assertTrue(menu.getUnsavedChanges() > 0);
    }

    private static void autoSavePlayers() throws ReflectiveOperationException {
        Method save = AutoSavingService.class.getDeclaredMethod("saveAllPlayers");
        save.setAccessible(true);
        save.invoke(new AutoSavingService());
    }

    private static final class Preset extends BlockMenuPreset {

        private Preset() {
            super("OPEN_MENU", "Open");
        }

        @Override
        public void init() {
            setSize(9);
        }

        @Override
        public boolean canOpen(Block b, Player p) {
            return true;
        }

        @Override
        public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
            return new int[0];
        }
    }
}
