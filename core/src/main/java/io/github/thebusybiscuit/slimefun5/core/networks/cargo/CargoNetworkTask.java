package io.github.thebusybiscuit.slimefun5.core.networks.cargo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import io.github.bakedlibs.dough.blocks.BlockPosition;
import io.github.thebusybiscuit.slimefun5.api.items.ItemSpawnReason;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.core.networks.NetworkManager;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun5.utils.SlimefunUtils;
import io.github.thebusybiscuit.slimefun5.utils.itemstack.ItemStackWrapper;

import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.DirtyChestMenu;

/**
 * The {@link CargoNetworkTask} is the actual {@link Runnable} responsible for moving {@link ItemStack ItemStacks}
 * around the {@link CargoNet}.
 * 
 * Inbefore this was just a method in the {@link CargoNet} class.
 * However for aesthetic reasons but mainly to prevent the Cargo Task from showing up as
 * "lambda:xyz-123" in timing reports... this was moved.
 * 
 * @see CargoNet
 * @see CargoUtils
 * @see AbstractItemNetwork
 *
 */
class CargoNetworkTask implements Runnable {

    private final NetworkManager manager;
    private final CargoNet network;
    private final Map<Location, Inventory> inventories = new HashMap<>();

    private final Map<Location, Integer> inputs;
    private final Map<Integer, List<Location>> outputs;

    @ParametersAreNonnullByDefault
    CargoNetworkTask(CargoNet network, Map<Location, Integer> inputs, Map<Integer, List<Location>> outputs) {
        this.network = network;
        this.manager = Slimefun.getNetworkManager();

        this.inputs = inputs;
        this.outputs = outputs;
    }

    @Override
    public void run() {
        long timestamp = System.nanoTime();

        try {
            // Everything is driven from the input nodes (ChestTerminal buses are handled separately).
            SlimefunItem inputNode = SlimefunItems.CARGO_INPUT_NODE.getItem();
            for (Map.Entry<Location, Integer> entry : inputs.entrySet()) {
                long nodeTimestamp = System.nanoTime();
                Location input = entry.getKey();
                Optional<Block> attachedBlock = network.getAttachedBlock(input);

                attachedBlock.ifPresent(block -> serveInput(input, block, entry.getValue()));

                // This will prevent this timings from showing up for the Cargo Manager
                timestamp += Slimefun.getProfiler().closeEntry(entry.getKey(), inputNode, nodeTimestamp);
            }
        } catch (Exception | LinkageError x) {
            Slimefun.logger().log(Level.SEVERE, x, () -> "An Exception was caught while ticking a Cargo network @ " + new BlockPosition(network.getRegulator()));
        }

        // Submit a timings report
        Slimefun.getProfiler().closeEntry(network.getRegulator(), SlimefunItems.CARGO_MANAGER.getItem(), timestamp);
    }

    @ParametersAreNonnullByDefault
    private void serveInput(Location inputNode, Block inputTarget, int frequency) {
        try {
            routeItems(inputNode, inputTarget, frequency, outputs);
        } catch (Exception | LinkageError x) {
            network.reportFault(inputTarget, x);
        }
    }

    @ParametersAreNonnullByDefault
    private void routeItems(Location inputNode, Block inputTarget, int frequency, Map<Integer, List<Location>> outputNodes) {
        List<Location> destinations = outputNodes.get(frequency);

        if (destinations == null) {
            return;
        }

        ItemStackAndInteger first = CargoUtils.withdraw(network, inventories, inputNode.getBlock(), inputTarget, 0, null);

        if (first == null) {
            return;
        }

        ItemStack refused = first.getItem().clone();

        if (!routeItem(inputNode, inputTarget, first, destinations)) {
            routeAnotherItem(inputNode, inputTarget, destinations, refused);
        }
    }

    /**
     * Tries one more item after nothing took the first one, or that would block all others behind it.
     *
     * @implNote One further slot per run keeps a full chest of refused items cheap. The slot is kept while its items
     *           move, and is the next one otherwise, so every slot gets its turn.
     */
    @ParametersAreNonnullByDefault
    private void routeAnotherItem(Location inputNode, Block inputTarget, List<Location> destinations, ItemStack refused) {
        int from = network.nextSlots.getOrDefault(inputNode, 0);
        ItemStackAndInteger next = CargoUtils.withdraw(network, inventories, inputNode.getBlock(), inputTarget, from, refused);

        if (next == null) {
            network.nextSlots.remove(inputNode);
        } else {
            boolean hasMoved = routeItem(inputNode, inputTarget, next, destinations);
            network.nextSlots.put(inputNode, hasMoved ? next.getInt() : next.getInt() + 1);
        }
    }

    /** @return whether any of the item was taken, what was not is put back */
    @ParametersAreNonnullByDefault
    private boolean routeItem(Location inputNode, Block inputTarget, ItemStackAndInteger slot, List<Location> destinations) {
        ItemStack stack = slot.getItem();
        int amount = stack.getAmount();
        int previousSlot = slot.getInt();
        stack = distributeItem(stack, inputNode, destinations);

        if (stack != null) {
            putBack(inputTarget, previousSlot, stack);
        }

        return stack == null || stack.getAmount() != amount;
    }

    @ParametersAreNonnullByDefault
    private void putBack(Block inputTarget, int previousSlot, ItemStack stack) {
        try {
            insertItem(inputTarget, previousSlot, stack);
        } catch (Exception | LinkageError x) {
            network.reportFault(inputTarget, x);
            SlimefunUtils.spawnItem(inputTarget.getRelative(BlockFace.UP).getLocation(), stack, ItemSpawnReason.CARGO_OVERFLOW);
        }
    }

    @ParametersAreNonnullByDefault
    private void insertItem(Block inputTarget, int previousSlot, ItemStack item) {
        Inventory inv = inventories.get(inputTarget.getLocation());

        if (inv != null) {
            // Check if the original slot hasn't been occupied in the meantime
            if (inv.getItem(previousSlot) == null) {
                inv.setItem(previousSlot, item);
            } else {
                // Try to add the item into another available slot then
                ItemStack rest = inv.addItem(item).get(0);

                if (rest != null && !manager.isItemDeletionEnabled()) {
                    // If the item still couldn't be inserted, simply drop it on the ground
                    SlimefunUtils.spawnItem(inputTarget.getLocation().add(0, 1, 0), rest, ItemSpawnReason.CARGO_OVERFLOW);
                }
            }
        } else {
            DirtyChestMenu menu = CargoUtils.getChestMenu(inputTarget);

            if (menu != null) {
                if (menu.getItemInSlot(previousSlot) == null) {
                    menu.replaceExistingItem(previousSlot, item);
                } else if (!manager.isItemDeletionEnabled()) {
                    SlimefunUtils.spawnItem(inputTarget.getLocation().add(0, 1, 0), item, ItemSpawnReason.CARGO_OVERFLOW);
                }
            }
        }
    }

    @Nullable
    @ParametersAreNonnullByDefault
    private ItemStack distributeItem(ItemStack stack, Location inputNode, List<Location> outputNodes) {
        ItemStack item = stack;

        Config cfg = BlockStorage.getLocationInfo(inputNode);
        boolean roundrobin = Objects.equals(cfg.getString("round-robin"), "true");
        boolean smartFill = Objects.equals(cfg.getString("smart-fill"), "true");

        int index = 0;
        Collection<Location> destinations;
        if (roundrobin) {
            // The current round-robin index of the (unsorted) outputNodes list,
            // or the index at which to start searching for valid output nodes
            index = network.roundRobin.getOrDefault(inputNode, 0);
            // ArrayDeque, not LinkedList: the element count is fixed and iteration is faster, and roundRobinSort only needs addLast(removeFirst).
            Deque<Location> tempDestinations = new ArrayDeque<>(outputNodes);
            roundRobinSort(index, tempDestinations);
            destinations = tempDestinations;
        } else {
            // Using an ArrayList here since we won't need to sort the destinations
            // The ArrayList has the best performance for iteration bar a primitive array
            destinations = new ArrayList<>(outputNodes);
        }

        ItemStackWrapper wrapper = null;

        for (Location output : destinations) {
            Optional<Block> target = network.getAttachedBlock(output);

            if (target.isPresent()) {
                /*
                 * Insertion either consumes the stack outright or leaves the very same instance with a
                 * smaller amount, so the cached meta stays valid across outputs. Only a changed amount
                 * forces a re-wrap, since a menu preset may read it off the wrapper.
                 */
                if (wrapper == null || wrapper.getAmount() != item.getAmount()) {
                    wrapper = ItemStackWrapper.wrap(item);
                }

                item = insertOrKeep(output, target.get(), smartFill, item, wrapper);

                if (item == null) {
                    if (roundrobin) {
                        // The output was valid, set the round robin index to the node after this one
                        network.roundRobin.put(inputNode, (index + 1) % outputNodes.size());
                    }
                    break;
                }
            }
            index++;
        }

        return item;
    }

    /** @return what the target did not take, which is everything when it throws */
    @Nullable
    @ParametersAreNonnullByDefault
    private ItemStack insertOrKeep(Location outputNode, Block target, boolean smartFill, ItemStack item, ItemStackWrapper wrapper) {
        try {
            return CargoUtils.insert(network, inventories, outputNode.getBlock(), target, smartFill, item, wrapper);
        } catch (Exception | LinkageError x) {
            network.reportFault(target, x);
            return item;
        }
    }

    /**
     * This method sorts a given {@link Deque} of output node locations using a semi-accurate
     * round-robin method.
     * 
     * @param index
     *            The round-robin index of the input node
     * @param outputNodes
     *            A {@link Deque} of {@link Location Locations} of the output nodes
     */
    private void roundRobinSort(int index, Deque<Location> outputNodes) {
        if (index < outputNodes.size()) {
            // Not ideal but actually not bad performance-wise over more elegant alternatives
            for (int i = 0; i < index; i++) {
                Location temp = outputNodes.removeFirst();
                outputNodes.add(temp);
            }
        }
    }

}

