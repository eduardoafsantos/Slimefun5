package io.github.thebusybiscuit.slimefun5.api.network;

import io.github.thebusybiscuit.slimefun5.utils.compatibility.ParticleCompat;

import javax.annotation.Nonnull;

import org.apache.commons.lang.Validate;
import org.bukkit.Color;
import org.bukkit.Location;

/**
 * This class represents the visualizer task of a given {@link Network}.
 * 
 * @author TheBusyBiscuit
 *
 */
class NetworkVisualizer implements Runnable {

    /**
     * The size of our particles, on versions which let us choose it.
     */
    private static final float PARTICLE_SIZE = 3F;

    /**
     * The {@link Color} of our particles.
     */
    private final Color color;

    /**
     * This is our {@link Network} instance.
     */
    private final Network network;

    /**
     * This creates a new {@link NetworkVisualizer} for the given {@link Network}.
     * 
     * @param network
     *            The {@link Network} to visualize
     */
    NetworkVisualizer(@Nonnull Network network, @Nonnull Color color) {
        Validate.notNull(network, "The network should not be null.");
        Validate.notNull(color, "The color cannot be null.");

        this.network = network;
        this.color = color;
    }

    @Override
    public void run() {
        for (Location l : network.connectorNodes) {
            spawnParticles(l);
        }

        for (Location l : network.terminusNodes) {
            spawnParticles(l);
        }
    }

    /**
     * This method will spawn the actual particles.
     * 
     * @param l
     *            The {@link Location} of our node
     */
    private void spawnParticles(@Nonnull Location l) {
        ParticleCompat.spawnDust(l.getWorld(), l.getX() + 0.5, l.getY() + 0.5, l.getZ() + 0.5, color, PARTICLE_SIZE);
    }

}

