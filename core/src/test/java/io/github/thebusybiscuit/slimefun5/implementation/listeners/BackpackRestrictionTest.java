package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.player.PlayerBackpack;
import io.github.thebusybiscuit.slimefun5.api.player.PlayerProfile;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.backpacks.SlimefunBackpack;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;
import io.github.thebusybiscuit.slimefun5.test.TestUtilities;
import io.github.thebusybiscuit.slimefun5.utils.tags.SlimefunTag;

/** An open backpack always knows what may not go into it. */
class BackpackRestrictionTest {

    private ServerMock server;
    private PlayerMock player;
    private BackpackListener listener;
    private SlimefunBackpack backpack;
    private ItemStack item;
    private Inventory contents;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        SlimefunTag.reloadAll();
        listener = new BackpackListener();
        listener.register(Slimefun.instance());
        ItemGroup itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "restrictions"), new ItemStack(Material.CHEST));
        backpack = new SlimefunBackpack(9, itemGroup, new SlimefunItemStack("RESTRICTED_BACKPACK", Material.CHEST), RecipeType.NULL, new ItemStack[9]);
        backpack.register(Slimefun.instance());

        player = server.addPlayer();
        PlayerProfile profile = TestUtilities.awaitProfile(player);
        PlayerBackpack stored = profile.createBackpack(9);
        contents = stored.getInventory();
        item = backpack.getItem().clone();
        listener.setBackpackId(player, item, 0, stored.getId());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aBackpackRefusesABackpack() {
        listener.openBackpack(player, item, backpack);
        server.getScheduler().performOneTick();

        assertRestricted();
    }

    /** Slimefun4 #4131 and #4250 */
    @Test
    void anInventoryThatClosesForTheBackpackChangesNothing() {
        // The server closes this one when the backpack opens, which by then is already known to be on its way
        player.openInventory(Bukkit.createInventory(null, 9));
        listener.openBackpack(player, item, backpack);
        server.getScheduler().performOneTick();

        assertRestricted();
    }

    @Test
    void openingTheBackpackTwiceAtOnceChangesNothing() {
        listener.openBackpack(player, item, backpack);
        listener.openBackpack(player, item, backpack);
        server.getScheduler().performOneTick();

        assertRestricted();
    }

    @Test
    void aClosedBackpackRestrictsNothing() {
        listener.openBackpack(player, item, backpack);
        server.getScheduler().performOneTick();
        player.closeInventory();
        player.openInventory(Bukkit.createInventory(null, 9));

        Assertions.assertFalse(moveIn(backpack.getItem().clone()).isCancelled());
    }

    /** Slimefun4 #3406 */
    @Test
    void aBundleCannotCarryABackpackIn() {
        listener.openBackpack(player, item, backpack);
        server.getScheduler().performOneTick();

        Assertions.assertFalse(moveIn(bundle(new ItemStack(Material.DIAMOND))).isCancelled());
        Assertions.assertTrue(moveIn(bundle(backpack.getItem().clone())).isCancelled());
        Assertions.assertTrue(moveIn(bundle(bundle(backpack.getItem().clone()))).isCancelled());
    }

    private void assertRestricted() {
        Assertions.assertEquals(contents, player.getOpenInventory().getTopInventory());
        Assertions.assertFalse(moveIn(new ItemStack(Material.DIAMOND)).isCancelled());
        Assertions.assertTrue(moveIn(backpack.getItem().clone()).isCancelled());
    }

    private InventoryClickEvent moveIn(ItemStack stack) {
        player.getInventory().setItem(7, stack);
        InventoryClickEvent event = new InventoryClickEvent(player.getOpenInventory(), SlotType.CONTAINER, 3, ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP, 7);
        listener.onClick(event);
        return event;
    }

    private static ItemStack bundle(ItemStack content) {
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta meta = (BundleMeta) bundle.getItemMeta();
        meta.addItem(content);
        bundle.setItemMeta(meta);
        return bundle;
    }
}
