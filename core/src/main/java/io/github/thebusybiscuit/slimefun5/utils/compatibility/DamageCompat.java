package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import javax.annotation.Nonnull;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * The damage of an item. It is part of the {@link ItemMeta} since 1.13 ({@link Damageable}), before that it is the
 * data value of the {@link ItemStack} itself.
 */
public final class DamageCompat {

    private static final boolean IS_IN_META = isInMeta();

    private DamageCompat() {}

    private static boolean isInMeta() {
        try {
            Class.forName("org.bukkit.inventory.meta.Damageable");
            return true;
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }

    public static int getDamage(@Nonnull ItemStack item) {
        if (!IS_IN_META) {
            return item.getType().getMaxDurability() > 0 ? item.getDurability() : 0;
        }

        ItemMeta meta = item.getItemMeta();
        return isDamageable(meta) ? ((Damageable) meta).getDamage() : 0;
    }

    /**
     * Sets the damage of an item. Does nothing to an item that cannot be damaged.
     */
    public static void setDamage(@Nonnull ItemStack item, int damage) {
        if (!IS_IN_META) {
            // The data value of anything else says which item it is, as the color of a dye
            if (item.getType().getMaxDurability() > 0) {
                item.setDurability((short) damage);
            }

            return;
        }

        ItemMeta meta = item.getItemMeta();

        if (isDamageable(meta)) {
            ((Damageable) meta).setDamage(damage);
            item.setItemMeta(meta);
        }
    }

    private static boolean isDamageable(ItemMeta meta) {
        return meta instanceof Damageable;
    }
}
