package io.github.thebusybiscuit.slimefun5.core.networks.cargo;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;

import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ClickAction;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

/** A cargo filter can tell enchantments apart, if the player asks it to (Slimefun4 #3341). */
class EnchantmentFilterTest {

    private static final int BUTTON = 34;
    private static final int[] FILTER = { 19, 20 };

    private static WorldMock world;
    private static PlayerMock player;
    private static int nodes;

    private Block node;

    @BeforeAll
    static void load() {
        ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("filters");
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        new BlockStorage(world);
        SlimefunItemSetup.setup(plugin);
        player = server.addPlayer();
    }

    @AfterAll
    static void unload() {
        MockBukkit.unmock();
    }

    @BeforeEach
    void placeNode() {
        node = place("CARGO_NODE_INPUT");
    }

    @Test
    void untilAskedEveryEnchantedBookIsTheSame() {
        filterFor(book(Enchantment.SMITE, 4));

        Assertions.assertTrue(passes(book(Enchantment.SMITE, 4)));
        Assertions.assertTrue(passes(book(Enchantment.SMITE, 3)));
        Assertions.assertTrue(passes(book(Enchantment.MENDING, 1)));
    }

    @ParameterizedTest
    @ValueSource(strings = { "CARGO_NODE_INPUT", "CARGO_NODE_OUTPUT_ADVANCED" })
    void theButtonTellsBooksApart(String id) {
        node = place(id);
        filterFor(book(Enchantment.SMITE, 4));

        click();

        Assertions.assertTrue(passes(book(Enchantment.SMITE, 4)));
        Assertions.assertFalse(passes(book(Enchantment.SMITE, 3)), "another level");
        Assertions.assertFalse(passes(book(Enchantment.MENDING, 1)), "another enchantment");
        ItemStack both = book(Enchantment.SMITE, 4);
        store(both, Enchantment.MENDING, 1);
        Assertions.assertFalse(passes(both), "one enchantment more");
    }

    @Test
    void aSecondClickTurnsItOffAgain() {
        filterFor(book(Enchantment.SMITE, 4));
        String off = label();

        click();
        Assertions.assertNotEquals(off, label());
        click();

        Assertions.assertEquals(off, label());
        Assertions.assertTrue(passes(book(Enchantment.MENDING, 1)));
    }

    @Test
    void anyBookInTheFilterCounts() {
        filterFor(book(Enchantment.SMITE, 4), book(Enchantment.MENDING, 1));
        click();

        Assertions.assertTrue(passes(book(Enchantment.SMITE, 4)));
        Assertions.assertTrue(passes(book(Enchantment.MENDING, 1)));
        Assertions.assertFalse(passes(book(Enchantment.UNBREAKING, 1)));
    }

    @Test
    void aBlacklistOnlyHoldsBackTheBookItNames() {
        BlockStorage.addBlockInfo(node, "filter-type", "blacklist");
        filterFor(book(Enchantment.SMITE, 4));
        click();

        Assertions.assertFalse(passes(book(Enchantment.SMITE, 4)));
        Assertions.assertTrue(passes(book(Enchantment.SMITE, 3)));
    }

    @Test
    void enchantedToolsAreToldApartToo() {
        ItemStack efficient = tool(Enchantment.EFFICIENCY);
        filterFor(efficient);
        Assertions.assertTrue(passes(tool(Enchantment.UNBREAKING)));

        click();

        Assertions.assertTrue(passes(efficient));
        Assertions.assertFalse(passes(tool(Enchantment.UNBREAKING)));
    }

    @Test
    void itemsWithoutEnchantmentsStillPass() {
        filterFor(new ItemStack(Material.DIAMOND));
        click();

        Assertions.assertTrue(passes(new ItemStack(Material.DIAMOND)));
        Assertions.assertFalse(passes(new ItemStack(Material.EMERALD)));
    }

    private static Block place(String id) {
        Block block = world.getBlockAt(nodes++, 64, 0);
        block.getChunk().load();
        BlockStorage.addBlockInfo(block, "id", id, true);
        BlockStorage.addBlockInfo(block, "filter-type", "whitelist");
        BlockStorage.addBlockInfo(block, "filter-lore", "true");
        return block;
    }

    private void filterFor(ItemStack... items) {
        for (int i = 0; i < items.length; i++) {
            BlockStorage.getInventory(node).replaceExistingItem(FILTER[i], items[i]);
        }
    }

    private void click() {
        BlockMenu menu = BlockStorage.getInventory(node);
        boolean canTake = menu.getMenuClickHandler(BUTTON).onClick(player, BUTTON, menu.getItemInSlot(BUTTON), new ClickAction(false, false));
        Assertions.assertFalse(canTake, "the button can be taken out of the menu");
    }

    private String label() {
        return BlockStorage.getInventory(node).getItemInSlot(BUTTON).getItemMeta().getDisplayName();
    }

    private boolean passes(ItemStack item) {
        return new ItemFilter(node).test(item);
    }

    private static ItemStack book(Enchantment enchantment, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        store(book, enchantment, level);
        return book;
    }

    private static void store(ItemStack book, Enchantment enchantment, int level) {
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.addStoredEnchant(enchantment, level, true);
        book.setItemMeta(meta);
    }

    private static ItemStack tool(Enchantment enchantment) {
        ItemStack tool = new ItemStack(Material.DIAMOND_PICKAXE);
        tool.addUnsafeEnchantment(enchantment, 1);
        return tool;
    }
}
