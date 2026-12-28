package io.github.thebusybiscuit.slimefun5.utils.compatibility.packet;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.entity.Player;

/**
 * Lets the server recognise a translated stack in a click packet, which from 1.21.5 carries only a hash of each
 * stack. The client hashes the translated copy it was shown, the server compares that with its own stack, and
 * without this it takes every such stack for a wrong prediction and sends a correction, which reaches the client
 * after a faster player has already put the item down: a ghost item on the cursor.
 *
 * <p>
 * One instance belongs to one player's channel. It remembers which stack each translated copy stood for and puts
 * that stack's hash into the packet instead. A hash it does not know stays as it is, so the server corrects the
 * client as usual, and the correction makes it known.
 *
 * @implNote A hash only tells the server what the client already displays; it never becomes a stack. Everything is
 *           located by type, never by an obfuscated name.
 */
public final class ShownStackHashes {

    /** Ample for every stack a player has in view, while a menu with an ever-changing display cannot grow it forever. */
    static final int CAPACITY = 1024;

    private static final String CLICK_PACKET = "net.minecraft.network.protocol.game.ServerboundContainerClickPacket";
    private static final String CLICK_PACKET_SPIGOT = "net.minecraft.network.protocol.game.PacketPlayInWindowClick";
    private static final String HASHED_STACK = "net.minecraft.network.HashedStack";
    private static final String SYNCHRONIZER = "net.minecraft.world.inventory.ContainerSynchronizer";

    private final PacketItemDescriptor clickPacket;
    private final UnaryOperator<Object> hasher;

    /** The hashed original's record components by the identity of the translated copy's hash, least recently used first. */
    private final Map<Object, Object[]> originals = new LinkedHashMap<Object, Object[]>(64, 0.75F, true) {

        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Object, Object[]> eldest) {
            return size() > CAPACITY;
        }
    };

    /**
     * @param clickPacket describes the click packet, with the hashed stack as its item class
     * @param hasher      turns a server stack into the hashed stack a client showing it would send
     */
    ShownStackHashes(@Nonnull PacketItemDescriptor clickPacket, @Nonnull UnaryOperator<Object> hasher) {
        this.clickPacket = clickPacket;
        this.hasher = hasher;
    }

    /** The hashes for this player's channel, or {@code null} where clicks do not carry hashes or they cannot be read. */
    @Nullable
    public static ShownStackHashes forPlayer(@Nonnull Player player) {
        try {
            Class<?> hashedStack = tryClass(HASHED_STACK);
            Class<?> click = tryClass(CLICK_PACKET);
            if (click == null) {
                click = tryClass(CLICK_PACKET_SPIGOT);
            }
            if (hashedStack == null || click == null) {
                return null;
            }
            Method factory = factoryOf(hashedStack);
            Object generator = factory == null ? null : generatorOf(player, factory.getParameterTypes()[1]);
            if (generator == null) {
                return null;
            }
            return new ShownStackHashes(PacketItemDescriptor.of(click, hashedStack), nmsItem -> hash(factory, nmsItem, generator));
        } catch (Throwable unsupported) {
            return null;
        }
    }

    /** The static factory making a hashed stack from a stack and a hash generator. */
    @Nullable
    private static Method factoryOf(Class<?> hashedStack) {
        Class<?> nmsItem = PacketItemDescriptor.resolveNmsItemClass();
        for (Method method : hashedStack.getDeclaredMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (Modifier.isStatic(method.getModifiers()) && method.getReturnType() == hashedStack
                    && parameters.length == 2 && parameters[0] == nmsItem) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    /**
     * The very generator the server compares this player's clicks with, taken from a slot tracker its synchronizer
     * creates; creating one has no effect on the player.
     */
    @Nullable
    private static Object generatorOf(Player player, Class<?> generatorType) throws ReflectiveOperationException {
        Class<?> synchronizerType = tryClass(SYNCHRONIZER);
        Object nmsPlayer = player.getClass().getMethod("getHandle").invoke(player);
        Object synchronizer = synchronizerType == null ? null : PacketReflect.fieldValueOfType(nmsPlayer, synchronizerType);
        if (synchronizer == null) {
            return null;
        }
        for (Method method : synchronizerType.getMethods()) {
            if (method.getParameterCount() == 0 && !method.getReturnType().isPrimitive()) {
                method.setAccessible(true);
                Object generator = PacketReflect.fieldValueOfType(method.invoke(synchronizer), generatorType);
                if (generator != null) {
                    return generator;
                }
            }
        }
        return null;
    }

    @Nullable
    private static Object hash(Method factory, Object nmsItem, Object generator) {
        try {
            return factory.invoke(null, nmsItem, generator);
        } catch (ReflectiveOperationException unhashable) {
            return null;
        }
    }

    /** Records that the client is about to be shown {@code shown} in place of {@code original}. Never throws. */
    public void remember(@Nonnull Object original, @Nonnull Object shown) {
        try {
            Object[] shownParts = partsOf(hasher.apply(shown));
            Object[] originalParts = partsOf(hasher.apply(original));
            if (shownParts == null || originalParts == null) {
                return;
            }
            Object shownIdentity = identityOf(shownParts);
            if (shownIdentity.equals(identityOf(originalParts))) {
                return;
            }
            synchronized (originals) {
                originals.put(shownIdentity, originalParts);
            }
        } catch (Throwable unhashable) {
            // the click is then corrected by the server, as if nothing had been recorded
        }
    }

    public boolean matches(@Nullable Object packet) {
        return clickPacket.matches(packet);
    }

    /**
     * The click packet with each translated stack's hash replaced by that of the stack it stood for, or the same
     * packet when it holds none. Never throws.
     */
    @Nonnull
    public Object restore(@Nonnull Object packet) {
        return clickPacket.rewrite(packet, this::restoreStack);
    }

    private Object restoreStack(Object hashedStack) {
        try {
            Object[] parts = partsOf(hashedStack);
            if (parts == null) {
                return hashedStack;
            }
            Object[] original;
            synchronized (originals) {
                original = originals.get(identityOf(parts));
            }
            if (original == null) {
                return hashedStack;
            }
            Object[] restored = original.clone();
            for (int i = 0; i < parts.length; i++) {
                if (isAmount(parts[i])) {
                    restored[i] = parts[i];
                }
            }
            return RecordShape.of(hashedStack.getClass()).construct(restored);
        } catch (Throwable unreadable) {
            return hashedStack;
        }
    }

    /** The record components of a hashed stack, or {@code null} for the empty one, which is not a record. */
    @Nullable
    private static Object[] partsOf(@Nullable Object hashedStack) throws ReflectiveOperationException {
        RecordShape shape = hashedStack == null ? null : RecordShape.of(hashedStack.getClass());
        return shape == null ? null : shape.components(hashedStack);
    }

    private static boolean isAmount(@Nullable Object part) {
        return part instanceof Integer;
    }

    /** What the hashed stack is, whatever its amount: a player may split or merge the stack they were shown. */
    private static Object identityOf(Object[] parts) throws ReflectiveOperationException {
        List<Object> identity = new ArrayList<>(parts.length);
        for (Object part : parts) {
            if (!isAmount(part)) {
                identity.add(comparable(part));
            }
        }
        return identity;
    }

    /**
     * @implNote The server's own factory collects the component hashes in an {@link java.util.IdentityHashMap}, which
     *           never equals the ordinary map a decoded packet holds, so both are copied into ordinary collections.
     */
    private static Object comparable(@Nullable Object part) throws ReflectiveOperationException {
        if (part instanceof Map) {
            return new HashMap<>((Map<?, ?>) part);
        }
        if (part instanceof Collection) {
            return new HashSet<>((Collection<?>) part);
        }
        Object[] nested = partsOf(part);
        if (nested == null) {
            return part;
        }
        List<Object> parts = new ArrayList<>(nested.length);
        for (Object nestedPart : nested) {
            parts.add(comparable(nestedPart));
        }
        return parts;
    }

    @Nullable
    private static Class<?> tryClass(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable absent) {
            return null;
        }
    }
}
