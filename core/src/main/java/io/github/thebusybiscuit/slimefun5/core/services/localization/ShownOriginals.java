package io.github.thebusybiscuit.slimefun5.core.services.localization;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/**
 * The server's own name and lore of the translated stacks one player was shown, so that a stack their client sends
 * back (creative mode, pre-1.21.5 clicks) can be returned to what the server sent instead of being stored with the
 * translation baked in.
 *
 * <p>
 * One instance belongs to one player's channel.
 *
 * @implNote Nothing is written onto the shown copy: a resource pack may select a model by comparing an item's whole
 *           custom data, which any additional key would break.
 */
final class ShownOriginals {

    /** Ample for every stack a player has in view, while a menu with an ever-changing display cannot grow it forever. */
    static final int CAPACITY = 1024;

    /** Least recently used first. */
    private final Map<Look, ShownOriginal> originals = new LinkedHashMap<Look, ShownOriginal>(64, 0.75F, true) {

        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Look, ShownOriginal> eldest) {
            return size() > CAPACITY;
        }
    };

    /** Records that the client is about to be shown {@code shown}, whose name and lore were {@code original}. */
    void remember(@Nonnull ItemStack shown, @Nonnull ShownOriginal original) {
        Look look = Look.of(shown);
        if (look == null || original.isOn(look.meta)) {
            return;
        }
        synchronized (originals) {
            originals.put(look, original);
        }
    }

    /** Returns {@code incoming} to the name and lore the server had, if this player was shown such a stack. */
    boolean restore(@Nonnull ItemStack incoming) {
        Look look = Look.of(incoming);
        if (look == null) {
            return false;
        }
        ShownOriginal original;
        synchronized (originals) {
            original = originals.get(look);
        }
        if (original == null) {
            return false;
        }
        original.applyTo(incoming);
        return true;
    }

    /**
     * Returns {@code incoming} to its item's own name and lore if translating those gives exactly what it shows. This
     * recognises a stack no longer remembered, such as one from a creative hotbar saved in an earlier session.
     */
    static boolean restoreFromTemplate(@Nonnull ItemStack incoming, @Nullable String language,
            @Nonnull TranslationConfig.FallbackMode fallback, boolean includeDescription) {
        String id = Slimefun.getItemDataService().getItemData(incoming).orElse(null);
        SlimefunItem item = id == null ? null : SlimefunItem.getById(id);
        if (item == null) {
            return false;
        }
        ShownOriginal original = ShownOriginal.of(item.getItem());
        ItemStack candidate = incoming.clone();
        original.applyTo(candidate);
        PacketItemRewriter.applyPacketTranslation(candidate, id, language, fallback, includeDescription);
        if (!ShownOriginal.of(candidate).isOn(incoming.getItemMeta())) {
            return false;
        }
        original.applyTo(incoming);
        return true;
    }

    /** Everything a stack is apart from its amount, which a player may change by splitting or merging it. */
    private static final class Look {

        private final Material type;
        private final ItemMeta meta;

        private Look(Material type, ItemMeta meta) {
            this.type = type;
            this.meta = meta;
        }

        @Nullable
        static Look of(ItemStack stack) {
            ItemMeta meta = stack.getItemMeta();
            return meta == null ? null : new Look(stack.getType(), meta);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Look && type == ((Look) other).type && meta.equals(((Look) other).meta);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, meta);
        }
    }
}
