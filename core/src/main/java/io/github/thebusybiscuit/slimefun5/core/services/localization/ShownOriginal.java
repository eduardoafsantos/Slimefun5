package io.github.thebusybiscuit.slimefun5.core.services.localization;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.PdcCompat;

/**
 * The server's own name and lore of a stack that a client is shown translated. See {@link ShownOriginals}.
 *
 * @implNote Versions 5.3.3.4 to 5.3.3.8 carried this on the shown copy itself, as a string in its persistent data. Such
 *           a stack can still be in a saved creative hotbar, or in the world where restoring it failed, so that string
 *           is still read and removed, but never written.
 */
final class ShownOriginal {

    private static final char ABSENT = '~';

    @Nullable
    private final String name;
    @Nullable
    private final List<String> lore;

    private ShownOriginal(@Nullable String name, @Nullable List<String> lore) {
        this.name = name;
        this.lore = lore;
    }

    @Nonnull
    static ShownOriginal of(@Nonnull ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return new ShownOriginal(null, null);
        }
        return new ShownOriginal(meta.hasDisplayName() ? meta.getDisplayName() : null,
            meta.hasLore() ? new ArrayList<>(meta.getLore()) : null);
    }

    /** Whether {@code meta} has exactly this name and lore. */
    boolean isOn(@Nonnull ItemMeta meta) {
        return Objects.equals(name, meta.hasDisplayName() ? meta.getDisplayName() : null)
            && Objects.equals(lore, meta.hasLore() ? meta.getLore() : null);
    }

    /** Gives {@code stack} this name and lore. */
    void applyTo(@Nonnull ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            applyTo(meta);
            stack.setItemMeta(meta);
        }
    }

    private void applyTo(ItemMeta meta) {
        meta.setDisplayName(name);
        meta.setLore(lore);
    }

    /** Returns {@code stack} to the name and lore an earlier version stored on it, if it carries them. */
    static boolean unstash(@Nonnull ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        ShownOriginal original = decode(PdcCompat.getString(meta, key()));
        if (original == null) {
            return false;
        }
        original.applyTo(meta);
        PdcCompat.remove(meta, key());
        stack.setItemMeta(meta);
        return true;
    }

    @Nonnull
    private static io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey key() {
        return Slimefun.getRegistry().getShownOriginalKey();
    }

    /**
     * Reads a stored original, or {@code null} for an absent or malformed value. It is length-prefixed, so no character
     * a name or lore line may contain can break it: {@code ~} for an absent name, else {@code <length>:<name>}; then
     * {@code ~} for absent lore, else {@code <count>#} followed by one {@code <length>:<line>} per line.
     */
    @Nullable
    static ShownOriginal decode(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        try {
            Cursor cursor = new Cursor(raw);
            String name = cursor.entry();
            List<String> lore = null;
            if (!cursor.takeAbsent()) {
                int count = cursor.count();
                lore = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    lore.add(cursor.entry());
                }
            }
            return cursor.atEnd() ? new ShownOriginal(name, lore) : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    @Nullable
    String name() {
        return name;
    }

    @Nullable
    List<String> lore() {
        return lore;
    }

    private static final class Cursor {

        private final String raw;
        private int position;

        Cursor(String raw) {
            this.raw = raw;
        }

        boolean takeAbsent() {
            if (raw.charAt(position) == ABSENT) {
                position++;
                return true;
            }
            return false;
        }

        @Nullable
        String entry() {
            if (takeAbsent()) {
                return null;
            }
            int length = number(':');
            String text = raw.substring(position, position + length);
            position += length;
            return text;
        }

        int number(char terminator) {
            int end = raw.indexOf(terminator, position);
            int value = Integer.parseInt(raw.substring(position, end));
            if (value < 0) {
                throw new IllegalArgumentException("negative length");
            }
            position = end + 1;
            return value;
        }

        /** @implNote The value comes from the client, so a count is only believed when that many entries can follow. */
        int count() {
            int count = number('#');
            if (count > raw.length() - position) {
                throw new IllegalArgumentException("more lines than text");
            }
            return count;
        }

        boolean atEnd() {
            return position == raw.length();
        }
    }
}
