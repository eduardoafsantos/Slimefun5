package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;

import io.github.thebusybiscuit.slimefun5.api.MinecraftVersion;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/**
 * Java-8 universal port: compatibility helpers for the base-potion API that does not exist at the
 * 1.8.8 compile floor.
 * <p>
 * {@code PotionMeta#getBasePotionData}/{@code setBasePotionData} (and the {@link PotionData} class)
 * arrived in 1.9, while {@code getBasePotionType}/{@code setBasePotionType} replaced them in 1.20.2.
 * {@code PotionType#isExtendable}/{@code isUpgradeable} are likewise absent on legacy. All are reached
 * reflectively so the code compiles against 1.8.8 while keeping full behaviour on modern servers.
 */
public final class PotionCompat {

    /** Before 1.9 the kind of a potion is its data value: this bit for one to drink, plus the position in this list. */
    private static final int DRINKABLE = 8192;
    private static final List<String> KINDS = Arrays.asList("", "REGEN", "SPEED", "FIRE_RESISTANCE", "POISON", "INSTANT_HEAL", "NIGHT_VISION", "", "WEAKNESS", "STRENGTH", "SLOWNESS", "JUMP", "INSTANT_DAMAGE", "WATER_BREATHING", "INVISIBILITY");

    private PotionCompat() {}

    /**
     * Creates a potion to drink of the given kind, neither extended nor upgraded.
     *
     * @param type
     *            The {@link PotionType}
     *
     * @return The potion
     */
    @Nonnull
    public static ItemStack createPotion(@Nonnull PotionType type) {
        ItemStack potion = new ItemStack(Material.POTION);
        MinecraftVersion version = Slimefun.getMinecraftVersion();

        if (version.isBefore(MinecraftVersion.MINECRAFT_1_9)) {
            potion.setDurability(getDataValue(type));
            return potion;
        }

        PotionMeta meta = (PotionMeta) potion.getItemMeta();

        if (version.isBefore(20, 2)) {
            setBasePotionData(meta, type, false, false);
        } else {
            setBasePotionType(meta, type);
        }

        potion.setItemMeta(meta);
        return potion;
    }

    /** The data value of a potion to drink before 1.9, which is 0 for water. */
    static short getDataValue(@Nonnull PotionType type) {
        int kind = KINDS.indexOf(type.name());
        return (short) (kind > 0 ? DRINKABLE | kind : 0);
    }

    @Nullable
    public static PotionType getBasePotionType(PotionMeta meta) {
        return (PotionType) ReflectionCompat.invoke(meta, "getBasePotionType");
    }

    public static void setBasePotionType(PotionMeta meta, PotionType type) {
        ReflectionCompat.invoke(meta, "setBasePotionType", type);
    }

    @Nullable
    public static PotionData getBasePotionData(PotionMeta meta) {
        return (PotionData) ReflectionCompat.invoke(meta, "getBasePotionData");
    }

    public static void setBasePotionData(PotionMeta meta, PotionData data) {
        ReflectionCompat.invoke(meta, "setBasePotionData", data);
    }

    /**
     * Builds a {@code PotionData} reflectively from its components and applies it, so callers never
     * reference the {@link PotionData} type directly in their bytecode. {@link PotionData} only exists
     * from 1.9 onwards; on a 1.8 server this is a no-op (the potion simply keeps no base potion data).
     *
     * @param meta
     *            The {@link PotionMeta} to modify
     * @param type
     *            The {@link PotionType}
     * @param extended
     *            Whether the potion is extended
     * @param upgraded
     *            Whether the potion is upgraded
     */
    public static void setBasePotionData(PotionMeta meta, PotionType type, boolean extended, boolean upgraded) {
        try {
            Class<?> potionDataClass = Class.forName("org.bukkit.potion.PotionData");
            Object data = potionDataClass.getConstructor(PotionType.class, boolean.class, boolean.class)
                .newInstance(type, extended, upgraded);
            ReflectionCompat.invoke(meta, "setBasePotionData", data);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // PotionData is 1.9+; legacy servers have no base potion data
        }
    }

    public static boolean hasBasePotionType(PotionMeta meta) {
        return Boolean.TRUE.equals(ReflectionCompat.invoke(meta, "hasBasePotionType"));
    }

    public static boolean isExtendable(PotionType type) {
        return Boolean.TRUE.equals(ReflectionCompat.invoke(type, "isExtendable"));
    }

    public static boolean isUpgradeable(PotionType type) {
        return Boolean.TRUE.equals(ReflectionCompat.invoke(type, "isUpgradeable"));
    }
}
