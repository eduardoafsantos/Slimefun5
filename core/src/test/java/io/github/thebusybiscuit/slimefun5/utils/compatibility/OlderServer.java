package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;

import javax.annotation.Nonnull;

/**
 * Loads the classes under test anew, where one type of the Bukkit API and its nested types do not exist, as on a
 * server older than that type. The compatibility helpers are always loaded anew.
 */
public final class OlderServer extends ClassLoader {

    private final String missing;
    private final String[] underTest;

    /**
     * @param missing
     *            The full name of the type that does not exist
     * @param underTest
     *            What the full names of the classes under test start with
     */
    public OlderServer(@Nonnull String missing, @Nonnull String... underTest) {
        super(OlderServer.class.getClassLoader());
        this.missing = missing;
        this.underTest = underTest;
    }

    /** Creates an instance of a class under test, so everything it reaches sees that server's API. */
    @Nonnull
    public Object create(@Nonnull Class<?> type) throws ReflectiveOperationException {
        Constructor<?> constructor = loadClass(type.getName()).getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.equals(missing) || name.startsWith(missing + "$")) {
            throw new ClassNotFoundException(name);
        }

        if (!isUnderTest(name)) {
            return super.loadClass(name, resolve);
        }

        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : define(name);
        }
    }

    private boolean isUnderTest(String name) {
        for (String prefix : underTest) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }

        // Passed to classes that are not under test, so there may only be one of it
        return name.startsWith("io.github.thebusybiscuit.slimefun5.utils.compatibility.") && !name.equals(SoundCategory.class.getName());
    }

    private Class<?> define(String name) throws ClassNotFoundException {
        try (InputStream input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (input == null) {
                throw new ClassNotFoundException(name);
            }

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];

            for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                bytes.write(buffer, 0, read);
            }

            return defineClass(name, bytes.toByteArray(), 0, bytes.size());
        } catch (IOException x) {
            throw new ClassNotFoundException(name, x);
        }
    }
}
