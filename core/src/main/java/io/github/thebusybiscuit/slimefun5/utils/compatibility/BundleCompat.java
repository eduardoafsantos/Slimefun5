package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Reads what a bundle holds. {@code BundleMeta} is absent from the 1.8.8 API this module compiles against.
 */
public final class BundleCompat {

    private static final Class<?> BUNDLE_META = findBundleMeta();

    private BundleCompat() {}

    @Nullable
    private static Class<?> findBundleMeta() {
        try {
            return Class.forName("org.bukkit.inventory.meta.BundleMeta");
        } catch (ClassNotFoundException x) {
            return null;
        }
    }

    /**
     * @param item
     *            Any {@link ItemStack}
     *
     * @return The items in it, empty when it is no bundle
     */
    @Nonnull
    @SuppressWarnings("unchecked")
    public static List<ItemStack> getContents(@Nonnull ItemStack item) {
        if (BUNDLE_META == null || !item.hasItemMeta()) {
            return Collections.emptyList();
        }

        ItemMeta meta = item.getItemMeta();

        if (!BUNDLE_META.isInstance(meta)) {
            return Collections.emptyList();
        }

        try {
            Method getItems = BUNDLE_META.getMethod("getItems");
            return (List<ItemStack>) getItems.invoke(meta);
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException("Could not read the contents of a bundle", x);
        }
    }
}
