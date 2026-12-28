package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Predicate;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;

/**
 * Compatibility helpers for entity-related API that changed across Minecraft versions.
 *
 * <p>
 * The predicate-filtered {@code World#getNearbyEntities(Location, double, double, double, Predicate)}
 * overload was only added in 1.9. The unfiltered four-argument variant has existed since 1.8, so we
 * fetch with that and apply the predicate in Java, which behaves identically on every version.
 */
public final class EntityCompat {

    /** {@code Animals#setLoveModeTicks}, null on servers without it. */
    private static final Method SET_LOVE_MODE_TICKS = findSetLoveModeTicks();

    private EntityCompat() {}

    /**
     * Version-independent equivalent of the predicate-filtered {@code getNearbyEntities} overload.
     *
     * @param world
     *            The {@link World} to search in
     * @param location
     *            The center {@link Location}
     * @param x
     *            Half the box length in the x direction
     * @param y
     *            Half the box length in the y direction
     * @param z
     *            Half the box length in the z direction
     * @param filter
     *            The predicate to filter entities, or {@code null} for no filtering
     *
     * @return The matching entities
     */
    public static Collection<Entity> getNearbyEntities(World world, Location location, double x, double y, double z, Predicate<Entity> filter) {
        Collection<Entity> nearby = world.getNearbyEntities(location, x, y, z);

        if (filter == null) {
            return nearby;
        }

        Collection<Entity> result = new ArrayList<>();

        for (Entity entity : nearby) {
            if (filter.test(entity)) {
                result.add(entity);
            }
        }

        return result;
    }

    /**
     * Resolves an {@link EntityType} by name, returning {@code null} when the constant does not exist
     * on the running server version (rather than throwing). Lets code reference entity types added in
     * later versions without a hard compile or runtime dependency on the constant.
     *
     * @param name
     *            The {@link EntityType} constant name (e.g. {@code "PIGLIN"})
     *
     * @return The matching {@link EntityType}, or {@code null} if absent on this version
     */
    public static EntityType entityType(String name) {
        try {
            return EntityType.valueOf(name);
        } catch (Throwable e) {
            return null;
        }
    }

    /**
     * Reflective {@code LivingEntity#isGliding()} (1.9+). Returns {@code false} on older servers, which
     * have no elytra gliding.
     *
     * @param entity
     *            The entity (a {@code LivingEntity} at runtime)
     *
     * @return Whether the entity is gliding
     */
    public static boolean isGliding(Object entity) {
        return Boolean.TRUE.equals(ReflectionCompat.invoke(entity, "isGliding"));
    }

    /**
     * Reflective {@code Entity#getFacing()} (1.13+). Falls back to {@link BlockFace#NORTH} on older
     * servers where the method is absent.
     *
     * @param entity
     *            The entity (an {@code Entity} at runtime)
     *
     * @return The facing direction, or {@link BlockFace#NORTH} if unavailable
     */
    public static BlockFace getFacing(Object entity) {
        Object result = ReflectionCompat.invoke(entity, "getFacing");
        return result instanceof BlockFace ? (BlockFace) result : BlockFace.NORTH;
    }

    /**
     * Whether an entity is of a type that older servers may not have, where nothing is.
     *
     * @param entity
     *            The entity
     * @param className
     *            The full name of the type (e.g. {@code "org.bukkit.entity.Trident"})
     *
     * @return Whether the type exists and the entity is of it
     */
    public static boolean isInstance(Entity entity, String className) {
        try {
            return Class.forName(className).isInstance(entity);
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Whether an animal is looking for a mate.
     *
     * @param animal
     *            The animal
     *
     * @return Whether it is in love mode
     */
    public static boolean isInLove(Animals animal) {
        Object isInLove = SET_LOVE_MODE_TICKS != null ? ReflectionCompat.invoke(animal, "isLoveMode") : ReflectionCompat.invoke(ReflectionCompat.invoke(animal, "getHandle"), "isInLove");
        return Boolean.TRUE.equals(isInLove);
    }

    /**
     * Makes an animal look for a mate for 30 seconds, as if a player had fed it.
     *
     * @param animal
     *            The animal
     *
     * @return Whether this worked
     *
     * @implNote Servers without {@code Animals#setLoveModeTicks} only have the method that vanilla calls after feeding
     *           an animal: the one of {@code EntityAnimal} which takes nothing but the player, who may be missing.
     */
    public static boolean setInLove(Animals animal) {
        try {
            if (SET_LOVE_MODE_TICKS != null) {
                SET_LOVE_MODE_TICKS.invoke(animal, 600);
                return true;
            }

            Object handle = ReflectionCompat.invoke(animal, "getHandle");

            for (Class<?> type = handle == null ? null : handle.getClass(); type != null; type = type.getSuperclass()) {
                if (type.getSimpleName().equals("EntityAnimal")) {
                    for (Method method : type.getDeclaredMethods()) {
                        if (isFedByPlayer(method)) {
                            invokeWithoutPlayer(method, handle);
                            return isInLove(animal);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Reported to the caller below
        }

        return false;
    }

    private static void invokeWithoutPlayer(Method method, Object handle) throws IllegalAccessException {
        try {
            method.invoke(handle, (Object) null);
        } catch (InvocationTargetException ignored) {
            // 1.12.2 asks the missing player for the food in their hand, but only once the animal is in love mode
        }
    }

    private static boolean isFedByPlayer(Method method) {
        Class<?>[] parameters = method.getParameterTypes();
        return method.getReturnType() == void.class && Modifier.isPublic(method.getModifiers()) && parameters.length == 1 && parameters[0].getSimpleName().equals("EntityHuman");
    }

    private static Method findSetLoveModeTicks() {
        try {
            return Animals.class.getMethod("setLoveModeTicks", int.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }
}
