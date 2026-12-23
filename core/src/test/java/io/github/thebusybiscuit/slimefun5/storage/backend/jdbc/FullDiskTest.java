package io.github.thebusybiscuit.slimefun5.storage.backend.jdbc;

import java.io.File;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** H2 closes its file for good when the disk is full, so it is spared that and opened again. */
class FullDiskTest {

    private final AtomicLong freeBytes = new AtomicLong(Long.MAX_VALUE);
    private World world;
    private EmbeddedH2Provider provider;
    private JdbcBackend backend;
    private BlockStorage storage;

    @TempDir
    File folder;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("full");
        MockBukkit.load(Slimefun.class);
        provider = new EmbeddedH2Provider("jdbc:h2:file:" + folder.getAbsolutePath() + "/full;DB_CLOSE_ON_EXIT=FALSE", freeBytes::get);
        backend = new JdbcBackend(new H2Dialect(), provider);
        Slimefun.setBlockStorageBackendForTesting(backend);
        storage = new BlockStorage(world);
    }

    @AfterEach
    void tearDown() {
        backend.close();
        MockBukkit.unmock();
    }

    @Test
    void whatIsNotWrittenToANearlyFullDiskIsWrittenOnceThereIsRoom() {
        freeBytes.set(EmbeddedH2Provider.RESERVED_BYTES - 1);
        BlockStorage.addBlockInfo(at(1), "id", "A");
        storage.save();
        Assertions.assertTrue(backend.loadWorldBlocks(world).isEmpty());

        freeBytes.set(EmbeddedH2Provider.RESERVED_BYTES);
        storage.save();
        Assertions.assertEquals(Collections.singleton(at(1)), backend.loadWorldBlocks(world).get("A").keySet());
    }

    @Test
    void aDatabaseThatClosedItselfIsOpenedAgain() throws SQLException {
        BlockStorage.addBlockInfo(at(1), "id", "A");
        storage.save();

        try (Statement statement = provider.conn().createStatement()) {
            statement.execute("SHUTDOWN");
        }

        BlockStorage.addBlockInfo(at(2), "id", "A");
        storage.save();

        Assertions.assertEquals(2, backend.loadWorldBlocks(world).get("A").size());
    }

    @Test
    void aFullDiskCountsAsUnavailable() {
        freeBytes.set(0);
        SQLException full = Assertions.assertThrows(SQLException.class, provider::connForWriting);
        Assertions.assertTrue(JdbcBackend.isUnavailable(full));
    }

    private Location at(int x) {
        return new Location(world, x, 64, 0);
    }
}
