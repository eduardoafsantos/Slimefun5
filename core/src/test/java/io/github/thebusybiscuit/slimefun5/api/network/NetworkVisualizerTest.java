package io.github.thebusybiscuit.slimefun5.api.network;

import java.util.function.Consumer;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.core.networks.NetworkManager;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.OlderServer;

/** A cargo network shows its particles, or none, on servers which lack parts of the particle API. */
class NetworkVisualizerTest {

    private World world;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        world = Mockito.mock(World.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void nothingIsShownWithoutAParticleApi() throws ReflectiveOperationException {
        visualizeWithout("org.bukkit.Particle");

        Mockito.verify(world, Mockito.never()).spawnParticle(ArgumentMatchers.any(), ArgumentMatchers.any(Location.class), ArgumentMatchers.anyInt(), ArgumentMatchers.anyDouble(), ArgumentMatchers.anyDouble(), ArgumentMatchers.anyDouble(), ArgumentMatchers.anyDouble(), ArgumentMatchers.<Object>any());
    }

    @Test
    void theColorIsPassedAsOffsetsWithoutDustOptions() throws ReflectiveOperationException {
        visualizeWithout("org.bukkit.Particle$DustOptions");

        Mockito.verify(world).spawnParticle(ArgumentMatchers.eq(Particle.DUST), ArgumentMatchers.any(Location.class), ArgumentMatchers.eq(0), ArgumentMatchers.eq(0.001), ArgumentMatchers.eq(0.0), ArgumentMatchers.eq(1.0), ArgumentMatchers.eq(1.0), ArgumentMatchers.<Object>isNull());
    }

    @Test
    void theColorAndSizeAreKeptWithDustOptions() throws ReflectiveOperationException {
        visualizeWithout("nothing");

        ArgumentCaptor<Object> data = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(world).spawnParticle(ArgumentMatchers.eq(Particle.DUST), ArgumentMatchers.any(Location.class), ArgumentMatchers.eq(1), ArgumentMatchers.eq(0.0), ArgumentMatchers.eq(0.0), ArgumentMatchers.eq(0.0), ArgumentMatchers.eq(1.0), data.capture());
        Particle.DustOptions options = (Particle.DustOptions) data.getValue();
        Assertions.assertEquals(Color.BLUE, options.getColor());
        Assertions.assertEquals(3F, options.getSize());
    }

    @SuppressWarnings("unchecked")
    private void visualizeWithout(String missing) throws ReflectiveOperationException {
        ((Consumer<World>) new OlderServer(missing, "io.github.thebusybiscuit.slimefun5.api.network.").create(Visualization.class)).accept(world);
    }

    /** Runs inside {@link OlderServer}, so everything it reaches sees that server's API. */
    static class Visualization implements Consumer<World> {

        @Override
        public void accept(World world) {
            Network network = new Network(new NetworkManager(10), new Location(world, 0, 0, 0)) {

                @Override
                public int getRange() {
                    return 1;
                }

                @Override
                public NetworkComponent classifyLocation(Location l) {
                    return null;
                }

                @Override
                public void onClassificationChange(Location l, NetworkComponent from, NetworkComponent to) {
                    // Nothing is ever classified
                }
            };

            network.connectorNodes.add(new Location(world, 1, 2, 3));
            new NetworkVisualizer(network, Color.BLUE).run();
        }
    }
}
