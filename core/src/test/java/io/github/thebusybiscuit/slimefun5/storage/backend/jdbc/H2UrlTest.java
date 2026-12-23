package io.github.thebusybiscuit.slimefun5.storage.backend.jdbc;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class H2UrlTest {

    @Test
    void theDatabaseIsNotClosedBeforeTheLastSave() {
        Assertions.assertTrue(StorageBackendConfig.h2Url().endsWith(";DB_CLOSE_ON_EXIT=FALSE"));
        Assertions.assertTrue(StorageBackendConfig.playersH2Url().endsWith(";DB_CLOSE_ON_EXIT=FALSE"));
    }
}
