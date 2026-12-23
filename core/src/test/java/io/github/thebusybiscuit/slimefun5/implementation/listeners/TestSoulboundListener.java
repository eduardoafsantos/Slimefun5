package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Material;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.bakedlibs.dough.items.CustomItemStack;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.magical.SoulboundItem;
import io.github.thebusybiscuit.slimefun5.test.TestUtilities;
import io.github.thebusybiscuit.slimefun5.utils.SlimefunUtils;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockbukkit.mockbukkit.matcher.plugin.PluginManagerFiredEventFilterMatcher.hasFiredFilteredEvent;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class TestSoulboundListener {

    private static Slimefun plugin;
    private static ServerMock server;
    private static SoulboundListener listener;

    @BeforeAll
    public static void load() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(Slimefun.class);
        listener = new SoulboundListener(plugin);
    }

    @AfterAll
    public static void unload() {
        MockBukkit.unmock();
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @DisplayName("Test if the soulbound item is dropped or not")
    void testItemDrop(boolean soulbound) {
        PlayerMock player = server.addPlayer();
        ItemStack item = CustomItemStack.create(Material.DIAMOND_SWORD, "&4Cool Sword");
        SlimefunUtils.setSoulbound(item, soulbound);
        player.getInventory().setItem(6, item);
        player.setHealth(0);

        assertThat(server.getPluginManager(), hasFiredFilteredEvent(EntityDeathEvent.class, event -> {
            return soulbound != event.getDrops().contains(item);
        }));
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @DisplayName("Test if soulbound item is dropped if disabled")
    void testItemDropIfItemDisabled(boolean enabled) {
        PlayerMock player = server.addPlayer();

        SlimefunItemStack item = new SlimefunItemStack("SOULBOUND_ITEM_" + (enabled ? "ENABLED" : "DISABLED"), Material.DIAMOND_SWORD, "&5Soulbound Sword");
        SoulboundItem soulboundItem = new SoulboundItem(TestUtilities.getItemGroup(plugin, "soulbound"), item, RecipeType.NULL, new ItemStack[9]);
        soulboundItem.register(plugin);

        if (!enabled) {
            Slimefun.getWorldSettingsService().setEnabled(player.getWorld(), soulboundItem, false);
        }

        player.getInventory().setItem(0, item.item());
        player.setHealth(0);

        assertThat(server.getPluginManager(), hasFiredFilteredEvent(EntityDeathEvent.class, event -> {
            // If the item is enabled, we don't want it to drop.
            return enabled == !event.getDrops().contains(item.item());
        }));
        Slimefun.getRegistry().getEnabledSlimefunItems().remove(soulboundItem);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    @DisplayName("Test if soulbound item is returned to player")
    void testItemRecover(boolean soulbound) {
        PlayerMock player = server.addPlayer();
        ItemStack item = CustomItemStack.create(Material.DIAMOND_SWORD, "&4Cool Sword");
        SlimefunUtils.setSoulbound(item, soulbound);
        player.getInventory().setItem(6, item);
        player.setHealth(0);
        player.respawn();

        assertThat(server.getPluginManager(), hasFiredFilteredEvent(PlayerRespawnEvent.class, event -> {
            ItemStack stack = player.getInventory().getItem(6);
            return SlimefunUtils.isItemSimilar(stack, item, true) == soulbound;
        }));
    }

    @Test
    @DisplayName("Test if soulbound items survive a restart before the respawn")
    void testItemsSurviveRestart() {
        PlayerMock player = dieWithSoulboundItem(false);

        // A new listener knows nothing of the death, as after a restart
        HandlerList.unregisterAll(listener);
        listener = new SoulboundListener(plugin);
        player.getInventory().clear();
        player.respawn();
        Assertions.assertEquals(Material.DIAMOND_SWORD, player.getInventory().getItem(6).getType());

        player.getInventory().clear();
        server.getPluginManager().callEvent(new PlayerRespawnEvent(player, player.getLocation(), false));
        Assertions.assertNull(player.getInventory().getItem(6), "they are returned only once");
    }

    @Test
    @DisplayName("Test if a cancelled death gives no second copy")
    void testCancelledDeath() {
        PlayerMock player = dieWithSoulboundItem(true);
        player.getInventory().clear();

        server.getPluginManager().callEvent(new PlayerRespawnEvent(player, player.getLocation(), false));

        Assertions.assertNull(player.getInventory().getItem(6));
    }

    private PlayerMock dieWithSoulboundItem(boolean cancelled) {
        Listener canceller = new Listener() {};
        server.getPluginManager().registerEvent(PlayerDeathEvent.class, canceller, EventPriority.HIGH, (l, e) -> ((PlayerDeathEvent) e).setCancelled(cancelled), plugin);
        PlayerMock player = server.addPlayer();
        ItemStack item = CustomItemStack.create(Material.DIAMOND_SWORD, "&4Cool Sword");
        SlimefunUtils.setSoulbound(item, true);
        player.getInventory().setItem(6, item);
        player.setHealth(0);
        HandlerList.unregisterAll(canceller);
        return player;
    }
}
