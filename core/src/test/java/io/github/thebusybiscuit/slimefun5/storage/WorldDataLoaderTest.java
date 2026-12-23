package io.github.thebusybiscuit.slimefun5.storage;

import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockBreakEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.storage.backend.StorageLoadException;
import io.github.thebusybiscuit.slimefun5.storage.backend.jdbc.JdbcBackend;
import io.github.thebusybiscuit.slimefun5.storage.backend.jdbc.PickyDatabase;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** A database that is away while a world loads does not make the world an empty one. */
class WorldDataLoaderTest {

    private ServerMock server;
    private WorldMock world;
    private PickyDatabase database;
    private JdbcBackend backend;
    private WorldDataLoader loader;
    private Location machine;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        world = server.addSimpleWorld("unreadable");
        machine = new Location(world, 1, 64, 1);
        database = new PickyDatabase("jdbc:h2:mem:unreadable_" + UUID.randomUUID().toString().replace('-', '_') + ";DB_CLOSE_DELAY=-1", value -> false);
        backend = database.blockStorage();
        Slimefun.setBlockStorageBackendForTesting(backend);
        Slimefun.getRegistry().getWorlds().remove(world.getName());

        BlockStorage storage = new BlockStorage(world);
        BlockStorage.addBlockInfo(machine, "id", "A");
        storage.save();
        Slimefun.getRegistry().getWorlds().remove(world.getName());
        loader = new WorldDataLoader(plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void whatCannotBeReadIsNotTakenForEmpty() {
        database.setDown(true);

        Assertions.assertThrows(StorageLoadException.class, () -> backend.loadWorldBlocks(world));
        Assertions.assertThrows(StorageLoadException.class, () -> backend.loadChunksForWorld(world));
        Assertions.assertThrows(StorageLoadException.class, () -> backend.loadWorldInventories(world));
        Assertions.assertThrows(StorageLoadException.class, () -> backend.loadUniversalInventories());
        Assertions.assertThrows(StorageLoadException.class, () -> backend.getMeta("migrated.players"));
    }

    @Test
    void aWorldIsLoadedOnceTheDatabaseIsBack() throws InterruptedException {
        database.setDown(true);
        loader.load(world);
        Assertions.assertTrue(loader.isWaitingFor(world));
        Assertions.assertFalse(BlockStorage.isWorldLoaded(world));

        waitForNextTry();
        waitForNextTry();
        Assertions.assertTrue(loader.isWaitingFor(world));

        database.setDown(false);
        waitUntilLoaded();
        Assertions.assertFalse(loader.isWaitingFor(world));
        Assertions.assertEquals("A", BlockStorage.checkID(machine));
    }

    @Test
    void blocksCannotBeBrokenUntilTheirDataIsThere() throws InterruptedException {
        Block block = machine.getBlock();
        block.setType(Material.FURNACE);

        database.setDown(true);
        loader.load(world);
        Assertions.assertTrue(breakBlock(block).isCancelled());

        database.setDown(false);
        waitUntilLoaded();
        Assertions.assertFalse(breakBlock(block).isCancelled());
    }

    @Test
    void otherWorldsStayAsTheyAre() {
        database.setDown(true);
        loader.load(world);

        Assertions.assertFalse(breakBlock(server.addSimpleWorld("readable").getBlockAt(0, 64, 0)).isCancelled());
    }

    @Test
    void aWorldThatIsUnloadedIsNotLoadedAnymore() {
        database.setDown(true);
        loader.load(world);

        Assertions.assertTrue(loader.forget(world));
        database.setDown(false);
        waitForNextTry();

        Assertions.assertFalse(BlockStorage.isWorldLoaded(world));
    }

    private BlockBreakEvent breakBlock(Block block) {
        BlockBreakEvent event = new BlockBreakEvent(block, server.addPlayer());
        loader.onBreak(event);
        return event;
    }

    /** @implNote The scheduler does not wait for a thread that is only about to start, so the result is waited for instead. */
    private void waitUntilLoaded() throws InterruptedException {
        for (int i = 0; loader.isWaitingFor(world) && i < 1000; i++) {
            server.getScheduler().performTicks(10);
            Thread.sleep(10);
        }
    }

    private void waitForNextTry() {
        server.getScheduler().performTicks(121);
        server.getScheduler().waitAsyncTasksFinished();
        server.getScheduler().performTicks(1);
    }
}
