package io.github.thebusybiscuit.slimefun5.storage.backend.jdbc;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.Properties;
import java.util.function.LongSupplier;
import java.util.logging.Level;

import javax.annotation.Nonnull;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

/**
 * {@link ConnectionProvider} for embedded H2: opens a single {@link Connection} up front and
 * hands out that same instance until H2 closes the database.
 *
 * @implNote H2 closes the database for good when it cannot write to the disk, and drops what it had not written yet.
 *           So nothing is given to it when the disk is nearly full, and it is opened again if it closed all the same.
 */
class EmbeddedH2Provider implements ConnectionProvider {

    /** The SQL state databases that have one for it use. */
    static final String DISK_FULL = "53100";

    static final long RESERVED_BYTES = 64L * 1024 * 1024;

    private static final String FILE_URL = "jdbc:h2:file:";

    private final String jdbcUrl;
    private final LongSupplier freeBytes;
    private final Driver driver;
    private Connection connection;

    EmbeddedH2Provider(@Nonnull String jdbcUrl) {
        this(jdbcUrl, () -> freeBytesFor(jdbcUrl));
    }

    EmbeddedH2Provider(@Nonnull String jdbcUrl, @Nonnull LongSupplier freeBytes) {
        this.jdbcUrl = jdbcUrl;
        this.freeBytes = freeBytes;

        try {
            // H2 is not shaded into the jar; the driver is loaded from the classpath if present
            // (unit tests) or downloaded once into plugins/Slimefun/libraries otherwise. We connect
            // through the Driver instance directly rather than DriverManager, which can't see a driver
            // loaded by a child classloader.
            driver = StorageDriverLoader.loadDriver("org.h2.Driver", Collections.singletonList("com.h2database:h2:2.1.214"));
            connection = open();
        } catch (Exception e) {
            throw new IllegalStateException("Could not open H2 storage at " + jdbcUrl, e);
        }
    }

    @Override
    @Nonnull
    public Connection conn() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT 1");
        } catch (SQLException x) {
            if (!isClosed(x)) {
                throw x;
            }

            requireRoom();
            closeQuietly();
            connection = open();
            Slimefun.logger().log(Level.WARNING, "H2 had closed {0}, which it does when it cannot write to the disk. It is open again.", jdbcUrl);
        }

        return connection;
    }

    @Override
    @Nonnull
    public Connection connForWriting() throws SQLException {
        requireRoom();
        return conn();
    }

    @Nonnull
    private Connection open() throws SQLException {
        Connection opened = driver.connect(jdbcUrl, new Properties());

        if (opened == null) {
            throw new SQLException("H2 driver did not accept the URL " + jdbcUrl);
        }

        opened.setAutoCommit(true);
        return opened;
    }

    /** Whether H2 closed the database, for which it has two codes that are its SQL states as well. */
    static boolean isClosed(@Nonnull SQLException e) {
        return "90098".equals(e.getSQLState()) || "90121".equals(e.getSQLState());
    }

    private void requireRoom() throws SQLException {
        long free = freeBytes.getAsLong();

        if (free < RESERVED_BYTES) {
            throw new SQLException("The disk is nearly full: " + free / 1024 / 1024 + " MB are free, and H2 is only written to with " + RESERVED_BYTES / 1024 / 1024 + " MB or more", DISK_FULL);
        }
    }

    /** What is free on the disk of the database, or {@link Long#MAX_VALUE} when it has none or that is not known. */
    private static long freeBytesFor(String jdbcUrl) {
        if (!jdbcUrl.startsWith(FILE_URL)) {
            return Long.MAX_VALUE;
        }

        try {
            Path folder = Paths.get(jdbcUrl.substring(FILE_URL.length()).split(";")[0]).toAbsolutePath().getParent();
            FileStore disk = Files.getFileStore(folder);
            long free = disk.getUsableSpace();
            return disk.getTotalSpace() <= 0 || free < 0 ? Long.MAX_VALUE : free;
        } catch (IOException | RuntimeException x) {
            return Long.MAX_VALUE;
        }
    }

    private void closeQuietly() {
        try {
            connection.close();
        } catch (SQLException x) {
            Slimefun.logger().log(Level.FINE, x, () -> "H2 had closed the database already");
        }
    }

    @Override
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            Slimefun.logger().log(Level.WARNING, "Error closing H2 storage", e);
        }
    }
}
