package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import javax.annotation.Nullable;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Java-8 universal port: cross-version particle spawning.
 * <p>
 * {@code org.bukkit.Particle} and {@code World#spawnParticle(...)} are 1.9+ APIs that do not exist at
 * the 1.8.8 compile floor. A {@code compileOnly} stub provides the {@code Particle} type/constants, but
 * the {@code spawnParticle} <em>method</em> cannot be stubbed onto {@code World}, so call sites delegate
 * here. This helper invokes the fullest {@code spawnParticle(Particle, Location, int, double, double,
 * double, double, T)} overload reflectively, touching {@code org.bukkit.Particle} only via reflection so
 * this class loads on every version. On 1.8 (no particle API) the calls become no-ops.
 * <p>
 * The {@code particle} argument is typed as {@link Object} on purpose (it is an {@code org.bukkit.Particle}
 * at runtime on 1.9+); this keeps the {@code Particle} type out of this class's signatures.
 *
 * @author Slimefun (Java-8 port)
 */
public final class ParticleCompat {

    private static final Method SPAWN_PARTICLE;

    /** The constructor of {@code Particle.DustOptions}, a 1.13+ type; null on older versions. */
    private static final Constructor<?> DUST_OPTIONS;

    static {
        Method spawn = null;

        try {
            Class<?> particleClass = Class.forName("org.bukkit.Particle");
            spawn = World.class.getMethod("spawnParticle", particleClass, Location.class, int.class, double.class, double.class, double.class, double.class, Object.class);
        } catch (Throwable ignored) {
            // Pre-1.9 server: no particle API. Calls become no-ops.
            spawn = null;
        }

        SPAWN_PARTICLE = spawn;

        Constructor<?> dustOptions = null;

        try {
            dustOptions = Class.forName("org.bukkit.Particle$DustOptions").getConstructor(Color.class, float.class);
        } catch (Throwable ignored) {
            // Pre-1.13 server: the color of dust is passed through the offsets instead.
            dustOptions = null;
        }

        DUST_OPTIONS = dustOptions;
    }

    private ParticleCompat() {}

    private static void invoke(@Nullable World world, @Nullable Object particle, @Nullable Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable Object data) {
        if (SPAWN_PARTICLE == null || world == null || particle == null || location == null) {
            return;
        }

        try {
            SPAWN_PARTICLE.invoke(world, particle, location, count, offsetX, offsetY, offsetZ, extra, data);
        } catch (Throwable ignored) {
            // Particle not supported on this version / invalid data - ignore.
        }
    }

    // --- Location-based overloads (mirror World#spawnParticle signatures) ---

    public static void spawn(World world, Object particle, Location location, int count) {
        invoke(world, particle, location, count, 0, 0, 0, 0, null);
    }

    public static void spawn(World world, Object particle, Location location, int count, double offsetX, double offsetY, double offsetZ) {
        invoke(world, particle, location, count, offsetX, offsetY, offsetZ, 0, null);
    }

    public static void spawn(World world, Object particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        invoke(world, particle, location, count, offsetX, offsetY, offsetZ, extra, null);
    }

    public static void spawn(World world, Object particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, Object data) {
        invoke(world, particle, location, count, offsetX, offsetY, offsetZ, extra, data);
    }

    // --- Coordinate-based overloads ---

    public static void spawn(World world, Object particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        invoke(world, particle, world == null ? null : new Location(world, x, y, z), count, offsetX, offsetY, offsetZ, extra, null);
    }

    public static void spawn(World world, Object particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, Object data) {
        invoke(world, particle, world == null ? null : new Location(world, x, y, z), count, offsetX, offsetY, offsetZ, extra, data);
    }

    // --- Colored dust ---

    /**
     * Spawns one colored dust particle. Before 1.13 the size cannot be chosen, and before 1.9 nothing is shown.
     */
    public static void spawnDust(World world, double x, double y, double z, Color color, float size) {
        if (SPAWN_PARTICLE == null) {
            return;
        }

        if (DUST_OPTIONS != null) {
            Object options;

            try {
                options = DUST_OPTIONS.newInstance(color, size);
            } catch (ReflectiveOperationException ignored) {
                return;
            }

            spawn(world, VersionedParticle.DUST, x, y, z, 1, 0, 0, 0, 1, options);
        } else {
            // With a count of 0 the offsets are the color. The client turns a red of exactly 0 into full red.
            double red = Math.max(color.getRed() / 255.0, 0.001);
            spawn(world, VersionedParticle.DUST, x, y, z, 0, red, color.getGreen() / 255.0, color.getBlue() / 255.0, 1);
        }
    }
}
