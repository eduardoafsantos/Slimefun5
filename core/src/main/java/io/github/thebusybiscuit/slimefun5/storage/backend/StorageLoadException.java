package io.github.thebusybiscuit.slimefun5.storage.backend;

import javax.annotation.Nonnull;

/**
 * Thrown when stored data could not be read. It is still there, so nothing may go on as if there were none, or the next
 * save would write that over it.
 */
public class StorageLoadException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public StorageLoadException(@Nonnull String message, @Nonnull Throwable cause) {
        super(message, cause);
    }
}
