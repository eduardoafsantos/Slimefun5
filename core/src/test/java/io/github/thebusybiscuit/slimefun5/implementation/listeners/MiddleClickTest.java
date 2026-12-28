package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** Copying an item in the creative inventory does not turn it into the block behind it (Slimefun4 #4330). */
class MiddleClickTest {

    private MiddleClickListener listener;
    private Block block;
    private SlimefunItem lookedAt;
    private SlimefunItem copied;

    @BeforeEach
    void setUp() {
        WorldMock world = MockBukkit.mock().addSimpleWorld("middle-click");
        MockBukkit.load(Slimefun.class);
        new BlockStorage(world);
        listener = new MiddleClickListener(Slimefun.instance());
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "middle_click"), new ItemStack(Material.STONE));
        lookedAt = registered(new SlimefunItem(group, new SlimefunItemStack("LOOKED_AT", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        copied = registered(new SlimefunItem(group, new SlimefunItemStack("COPIED", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        block = world.getBlockAt(0, 64, 0);
        block.setType(Material.PLAYER_WALL_HEAD);
        BlockStorage.addBlockInfo(block, "id", lookedAt.getId(), true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aPickedBlockBecomesItsItem() {
        InventoryCreativeEvent event = click(new ItemStack(Material.PLAYER_HEAD));

        Mockito.verify(event).setCursor(Mockito.argThat(lookedAt::isItem));
    }

    @Test
    void aCopiedItemStaysWhatItIs() {
        InventoryCreativeEvent event = click(copied.getItem().clone());

        Mockito.verify(event, Mockito.never()).setCursor(Mockito.any());
        Mockito.verify(event, Mockito.never()).setCancelled(true);
    }

    private InventoryCreativeEvent click(ItemStack cursor) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getTargetBlockExact(5)).thenReturn(block);
        Mockito.when(player.getInventory()).thenReturn(Mockito.mock(PlayerInventory.class));
        InventoryCreativeEvent event = Mockito.mock(InventoryCreativeEvent.class);
        Mockito.when(event.getClick()).thenReturn(ClickType.CREATIVE);
        Mockito.when(event.getSlotType()).thenReturn(InventoryType.SlotType.QUICKBAR);
        Mockito.when(event.getWhoClicked()).thenReturn(player);
        Mockito.when(event.getCursor()).thenReturn(cursor);
        Mockito.when(event.getCurrentItem()).thenReturn(new ItemStack(Material.AIR));
        listener.onInventoryCreativeEvent(event);
        return event;
    }

    private static SlimefunItem registered(SlimefunItem item) {
        item.register(Slimefun.instance());
        return item;
    }
}
