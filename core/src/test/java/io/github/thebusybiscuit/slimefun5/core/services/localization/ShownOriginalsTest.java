package io.github.thebusybiscuit.slimefun5.core.services.localization;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.ItemMetaCompat;

class ShownOriginalsTest {

    private static final String ITEM_ID = "ELECTRIC_MOTOR";

    private final ShownOriginals originals = new ShownOriginals();

    @BeforeAll
    public static void load() {
        MockBukkit.mock();
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        SlimefunItemSetup.setup(plugin);
        Slimefun.getItemTranslationService().loadTranslationsForTest("de", new ByteArrayInputStream(
            (ITEM_ID + ":\n  name: '&aElektromotor'\n  type: '&7Bauteil'\n").getBytes(StandardCharsets.UTF_8)));
        Slimefun.getItemTranslationService().clearRenderCache();
    }

    @AfterAll
    public static void unload() {
        MockBukkit.unmock();
    }

    private static ItemStack stack(String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.PAPER);
        return withText(item, name, lore);
    }

    private static ItemStack withText(ItemStack item, String name, List<String> lore) {
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        copy.setItemMeta(meta);
        return copy;
    }

    private static ItemStack withModelData(ItemStack item, int modelData) {
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        ItemMetaCompat.setCustomModelData(meta, modelData);
        copy.setItemMeta(meta);
        return copy;
    }

    private ItemStack show(ItemStack server, String name, List<String> lore) {
        ItemStack shown = withText(server, name, lore);
        originals.remember(shown, ShownOriginal.of(server));
        return shown;
    }

    private static ItemStack inGerman(ItemStack server) {
        ItemStack shown = server.clone();
        PacketItemRewriter.applyPacketTranslation(shown, ITEM_ID, "de", TranslationConfig.FallbackMode.ENGLISH, true);
        return shown;
    }

    private static boolean restoreFromTemplate(ItemStack incoming, String language) {
        return ShownOriginals.restoreFromTemplate(incoming, language, TranslationConfig.FallbackMode.ENGLISH, true);
    }

    @Test
    void aTranslatedStackSentBackIsRestoredExactly() {
        ItemStack server = stack("POCKET_CHICKEN", Arrays.asList("§7DNA: 010110"));
        ItemStack shown = show(server, "Taschenhuhn", Arrays.asList("Beschreibung", "§7DNA: 010110"));

        Assertions.assertTrue(originals.restore(shown));
        Assertions.assertEquals(server, shown);
    }

    @Test
    void anOriginalWithoutNameOrLoreIsRestoredWithoutThem() {
        ItemStack shown = show(new ItemStack(Material.PAPER), "Name", Arrays.asList("Lore"));

        Assertions.assertTrue(originals.restore(shown));
        Assertions.assertFalse(shown.getItemMeta().hasDisplayName());
        Assertions.assertFalse(shown.getItemMeta().hasLore());
    }

    @Test
    void aSplitStackIsRestoredAndKeepsTheClientsAmount() {
        ItemStack server = stack("RAW_ID", null);
        server.setAmount(64);
        ItemStack half = show(server, "Name", null);
        half.setAmount(32);

        Assertions.assertTrue(originals.restore(half));
        Assertions.assertEquals("RAW_ID", half.getItemMeta().getDisplayName());
        Assertions.assertEquals(32, half.getAmount());
    }

    @Test
    void stacksShownAlikeAreToldApartByTheRestOfTheirData() {
        ItemStack first = show(withModelData(stack("FIRST", null), 1), "Name", null);
        ItemStack second = show(withModelData(stack("SECOND", null), 2), "Name", null);

        originals.restore(first);
        originals.restore(second);

        Assertions.assertEquals("FIRST", first.getItemMeta().getDisplayName());
        Assertions.assertEquals("SECOND", second.getItemMeta().getDisplayName());
    }

    @Test
    void aStackThatWasNeverShownIsLeftAlone() {
        show(stack("RAW_ID", null), "Name", null);
        ItemStack renamed = stack("My own name", null);

        Assertions.assertFalse(originals.restore(renamed));
        Assertions.assertEquals("My own name", renamed.getItemMeta().getDisplayName());
    }

    @Test
    void anUntranslatedStackIsNotRemembered() {
        ItemStack shown = show(stack("SAME", Arrays.asList("same")), "SAME", Arrays.asList("same"));

        Assertions.assertFalse(originals.restore(shown));
    }

    @Test
    void theLongestUnusedStackIsForgottenFirst() {
        ItemStack kept = show(stack("KEPT", null), "Kept", null);
        ItemStack dropped = show(stack("DROPPED", null), "Dropped", null);
        for (int i = 0; i < ShownOriginals.CAPACITY - 1; i++) {
            originals.restore(kept.clone());
            show(stack("DISPLAY", null), "Energy: " + i, null);
        }

        Assertions.assertTrue(originals.restore(kept));
        Assertions.assertFalse(originals.restore(dropped));
    }

    @Test
    void aForgottenStackIsRestoredFromItsItem() {
        ItemStack server = withModelData(SlimefunItem.getById(ITEM_ID).getItem(), 7421);
        ItemStack shown = inGerman(server);
        Assertions.assertNotEquals(server, shown);

        Assertions.assertTrue(restoreFromTemplate(shown, "de"));
        Assertions.assertEquals(server, shown);
    }

    @Test
    void aForgottenStackWithTextOfItsOwnIsLeftAlone() {
        ItemStack shown = inGerman(SlimefunItem.getById(ITEM_ID).getItem());
        ItemStack renamed = withText(shown, "My own name", shown.getItemMeta().getLore());
        ItemStack before = renamed.clone();

        Assertions.assertFalse(restoreFromTemplate(renamed, "de"));
        Assertions.assertEquals(before, renamed);
        Assertions.assertFalse(restoreFromTemplate(stack("Vanilla", null), "de"));
    }
}
