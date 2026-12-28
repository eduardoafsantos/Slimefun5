package io.github.thebusybiscuit.slimefun5.utils.compatibility.packet;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/**
 * The stand-ins mirror the 1.21.5+ server classes: the click packet wraps its slots unmodifiable, and the server's
 * own hashes sit in an {@link IdentityHashMap} while a decoded packet's sit in a {@link HashMap}.
 */
class ShownStackHashesTest {

    /** Outside the {@link Integer} cache, so two equal hashes are two instances, as a decoded one always is. */
    private static final int HASH_BASE = 1_000_000;

    record Stack(String type, int amount, String name) {}

    interface Hashed {
        Hashed EMPTY = new Hashed() {};
    }

    record HashedPatch(Map<String, Integer> added, Set<String> removed) {}

    record HashedActual(String item, int count, HashedPatch components) implements Hashed {}

    record Click(int containerId, short slot, Int2ObjectMap<Hashed> changedSlots, Hashed carried) {
        Click {
            changedSlots = Int2ObjectMaps.unmodifiable(changedSlots);
        }
    }

    private static final Stack SERVER = new Stack("iron", 8, "ELECTRIC_MOTOR");
    private static final Stack SHOWN = new Stack("iron", 8, "Elektromotor");

    private final ShownStackHashes hashes = new ShownStackHashes(
        PacketItemDescriptor.of(Click.class, Hashed.class), stack -> hash((Stack) stack, new IdentityHashMap<>()));

    @SuppressWarnings("removal")
    private static Hashed hash(Stack stack, Map<String, Integer> into) {
        into.put("name", new Integer(HASH_BASE + stack.name().hashCode()));
        return new HashedActual(stack.type(), stack.amount(), new HashedPatch(into, new HashSet<>()));
    }

    private static Hashed fromClient(Stack stack) {
        return hash(stack, new HashMap<>());
    }

    private static Stack amountOf(Stack stack, int amount) {
        return new Stack(stack.type(), amount, stack.name());
    }

    private static Click click(Hashed carried) {
        return new Click(3, (short) 5, new Int2ObjectOpenHashMap<>(), carried);
    }

    private static void assertIsServerStack(Stack expected, Hashed actual) {
        HashedActual hashed = (HashedActual) actual;
        Assertions.assertEquals(expected.type(), hashed.item());
        Assertions.assertEquals(expected.amount(), hashed.count());
        Assertions.assertEquals(HASH_BASE + expected.name().hashCode(), hashed.components().added().get("name"));
    }

    @Test
    void aTranslatedStackOnTheCursorIsRecognisedAsTheServersOwn() {
        hashes.remember(SERVER, SHOWN);

        Click out = (Click) hashes.restore(click(fromClient(SHOWN)));

        assertIsServerStack(SERVER, out.carried());
        Assertions.assertEquals(3, out.containerId());
        Assertions.assertEquals((short) 5, out.slot());
    }

    @Test
    void aSplitStackKeepsTheAmountsTheClientReported() {
        hashes.remember(SERVER, SHOWN);
        Int2ObjectMap<Hashed> changed = new Int2ObjectOpenHashMap<>();
        changed.put(5, fromClient(amountOf(SHOWN, 3)));

        Click out = (Click) hashes.restore(new Click(3, (short) 5, changed, fromClient(amountOf(SHOWN, 5))));

        assertIsServerStack(amountOf(SERVER, 3), out.changedSlots().get(5));
        assertIsServerStack(amountOf(SERVER, 5), out.carried());
    }

    @Test
    void onlyTranslatedSlotsChange() {
        hashes.remember(SERVER, SHOWN);
        Hashed vanilla = fromClient(new Stack("dirt", 1, "Dirt"));
        Int2ObjectMap<Hashed> changed = new Int2ObjectOpenHashMap<>();
        changed.put(1, vanilla);
        changed.put(2, Hashed.EMPTY);
        changed.put(3, fromClient(SHOWN));

        Click out = (Click) hashes.restore(new Click(3, (short) 5, changed, Hashed.EMPTY));

        Assertions.assertSame(vanilla, out.changedSlots().get(1));
        Assertions.assertSame(Hashed.EMPTY, out.changedSlots().get(2));
        assertIsServerStack(SERVER, out.changedSlots().get(3));
        Assertions.assertSame(Hashed.EMPTY, out.carried());
        Assertions.assertEquals(3, out.changedSlots().size());
    }

    @Test
    void aHashThatWasNeverShownIsLeftForTheServerToCorrect() {
        hashes.remember(SERVER, SHOWN);
        Click packet = click(fromClient(new Stack("iron", 8, "Forged")));

        Assertions.assertSame(packet, hashes.restore(packet));
    }

    @Test
    void theSameNameOnAnotherItemIsNotMistakenForIt() {
        hashes.remember(SERVER, SHOWN);
        Click packet = click(fromClient(new Stack("gold", 8, SHOWN.name())));

        Assertions.assertSame(packet, hashes.restore(packet));
    }

    @Test
    void aStackShownInTwoLanguagesIsRecognisedInBoth() {
        Stack portuguese = new Stack("iron", 8, "Motor");
        hashes.remember(SERVER, SHOWN);
        hashes.remember(SERVER, portuguese);

        assertIsServerStack(SERVER, ((Click) hashes.restore(click(fromClient(SHOWN)))).carried());
        assertIsServerStack(SERVER, ((Click) hashes.restore(click(fromClient(portuguese)))).carried());
    }

    @Test
    void anEverChangingDisplayDropsTheLeastRecentlyUsedStackOnly() {
        Stack idle = new Stack("iron", 8, "idle");
        hashes.remember(new Stack("iron", 8, "IDLE"), idle);
        hashes.remember(SERVER, SHOWN);
        for (int i = 0; i < ShownStackHashes.CAPACITY - 1; i++) {
            hashes.restore(click(fromClient(SHOWN)));
            hashes.remember(new Stack("bar", 1, "raw " + i), new Stack("bar", 1, "shown " + i));
        }

        assertIsServerStack(SERVER, ((Click) hashes.restore(click(fromClient(SHOWN)))).carried());
        Click forgotten = click(fromClient(idle));
        Assertions.assertSame(forgotten, hashes.restore(forgotten));
    }

    @Test
    void aStackThatCannotBeHashedIsIgnored() {
        ShownStackHashes failing = new ShownStackHashes(PacketItemDescriptor.of(Click.class, Hashed.class), stack -> {
            throw new IllegalStateException("no codec");
        });
        Click packet = click(fromClient(SHOWN));

        Assertions.assertDoesNotThrow(() -> failing.remember(SERVER, SHOWN));
        Assertions.assertSame(packet, failing.restore(packet));
    }
}
