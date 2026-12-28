package io.github.thebusybiscuit.slimefun5.core.services.localization;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.PdcCompat;

class ShownOriginalTest {

    @BeforeAll
    public static void load() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
    }

    @AfterAll
    public static void unload() {
        MockBukkit.unmock();
    }

    private static ItemStack stack(String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    /** A stack as versions 5.3.3.4 to 5.3.3.8 showed it: translated, with the server's name and lore stored on it. */
    private static ItemStack stashed(String name, List<String> lore, String stash) {
        ItemStack item = stack(name, lore);
        ItemMeta meta = item.getItemMeta();
        PdcCompat.setString(meta, Slimefun.getRegistry().getShownOriginalKey(), stash);
        item.setItemMeta(meta);
        return item;
    }

    private static String stash(ItemStack item) {
        return PdcCompat.getString(item.getItemMeta(), Slimefun.getRegistry().getShownOriginalKey());
    }

    @Test
    void textMayContainEveryDelimiter() {
        ShownOriginal decoded = ShownOriginal.decode("4:~1:#5#0:3:3:x1:~3:#2#12:§7DNA: 12:34");

        Assertions.assertEquals("~1:#", decoded.name());
        Assertions.assertEquals(Arrays.asList("", "3:x", "~", "#2#", "§7DNA: 12:34"), decoded.lore());
    }

    @Test
    void absentNameAndLoreStayAbsentRatherThanEmpty() {
        ShownOriginal absent = ShownOriginal.decode("~~");
        ShownOriginal empty = ShownOriginal.decode("0:0#");

        Assertions.assertNull(absent.name());
        Assertions.assertNull(absent.lore());
        Assertions.assertEquals("", empty.name());
        Assertions.assertEquals(Collections.emptyList(), empty.lore());
    }

    @Test
    void malformedValuesDecodeToNothing() {
        Assertions.assertNull(ShownOriginal.decode(null));
        Assertions.assertNull(ShownOriginal.decode(""));
        Assertions.assertNull(ShownOriginal.decode("9:short~"));
        Assertions.assertNull(ShownOriginal.decode("~~trailing"));
    }

    @Test
    void aStackFromAnEarlierVersionIsRestoredExactly() {
        ItemStack shown = stashed("Taschenhuhn", Arrays.asList("Beschreibung"), "14:POCKET_CHICKEN1#13:§7DNA: 010110");

        Assertions.assertTrue(ShownOriginal.unstash(shown));
        Assertions.assertEquals(stack("POCKET_CHICKEN", Arrays.asList("§7DNA: 010110")), shown);
        Assertions.assertNull(stash(shown));
    }

    @Test
    void anOriginalWithoutLoreIsRestoredWithoutLore() {
        ItemStack shown = stashed("Name", Arrays.asList("Lore"), "6:RAW_ID~");

        Assertions.assertTrue(ShownOriginal.unstash(shown));
        Assertions.assertEquals("RAW_ID", shown.getItemMeta().getDisplayName());
        Assertions.assertFalse(shown.getItemMeta().hasLore());
    }

    @Test
    void aStackWithoutAStashIsLeftAlone() {
        ItemStack renamed = stack("My own name", Arrays.asList("written by a player"));

        Assertions.assertFalse(ShownOriginal.unstash(renamed));
        Assertions.assertEquals("My own name", renamed.getItemMeta().getDisplayName());
    }

    @Test
    void aForgedLineCountReservesNoMemory() {
        com.sun.management.ThreadMXBean memory = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().getId();
        ShownOriginal.decode("~1#~");
        long before = memory.getThreadAllocatedBytes(thread);

        Assertions.assertNull(ShownOriginal.decode("~10000000#"));

        // Ten million lines take 40 MB before the first one is read
        Assertions.assertTrue(memory.getThreadAllocatedBytes(thread) - before < 1_000_000);
    }
}
