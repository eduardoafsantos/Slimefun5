package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.inventory.CraftingRecipe;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;

import io.github.bakedlibs.dough.items.CustomItemStack;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.crafting.CrafterListener;
import io.github.thebusybiscuit.slimefun5.test.TestUtilities;

/** A Slimefun item is not taken for the vanilla item it is made of. */
class VanillaUseTest {

    private ServerMock server;
    private ItemStack brass;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        SlimefunItem item = TestUtilities.mockSlimefunItem(Slimefun.instance(), "TEST_BRASS", CustomItemStack.create(Material.GOLD_INGOT, "&6Brass"));
        item.register(Slimefun.instance());
        brass = item.getItem().clone();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theCrafterLeavesSlimefunItems() {
        new CrafterListener(Slimefun.instance());

        Assertions.assertTrue(craft(brass).isCancelled());
        Assertions.assertFalse(craft(new ItemStack(Material.GOLD_INGOT)).isCancelled());
    }

    @Test
    void theResultOfAnOfferPaidWithASlimefunItemIsNotGiven() {
        VillagerTradingListener listener = new VillagerTradingListener(Slimefun.instance());

        Assertions.assertTrue(takeResult(listener, brass, null).isCancelled());
        Assertions.assertTrue(takeResult(listener, null, brass).isCancelled());
        Assertions.assertFalse(takeResult(listener, new ItemStack(Material.GOLD_INGOT), null).isCancelled());
    }

    private CrafterCraftEvent craft(ItemStack ingredient) {
        Inventory inventory = Mockito.mock(Inventory.class);
        Mockito.when(inventory.getContents()).thenReturn(new ItemStack[] { null, ingredient });
        Container state = Mockito.mock(Container.class);
        Mockito.when(state.getInventory()).thenReturn(inventory);
        Block crafter = Mockito.mock(Block.class);
        Mockito.when(crafter.getState()).thenReturn(state);
        CrafterCraftEvent event = new CrafterCraftEvent(crafter, Mockito.mock(CraftingRecipe.class), new ItemStack(Material.GOLD_BLOCK));
        server.getPluginManager().callEvent(event);
        return event;
    }

    private InventoryClickEvent takeResult(VillagerTradingListener listener, ItemStack first, ItemStack second) {
        Inventory merchant = Mockito.mock(Inventory.class);
        Mockito.when(merchant.getType()).thenReturn(InventoryType.MERCHANT);
        Mockito.when(merchant.getSize()).thenReturn(3);
        Mockito.when(merchant.getItem(0)).thenReturn(first);
        Mockito.when(merchant.getItem(1)).thenReturn(second);
        InventoryView view = Mockito.mock(InventoryView.class);
        Player player = server.addPlayer();
        Mockito.when(view.getTopInventory()).thenReturn(merchant);
        Mockito.when(view.getPlayer()).thenReturn(player);
        Mockito.when(view.getInventory(2)).thenReturn(merchant);
        Mockito.when(view.convertSlot(2)).thenReturn(2);
        InventoryClickEvent event = new InventoryClickEvent(view, SlotType.RESULT, 2, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        listener.onPreTrade(event);
        return event;
    }
}
