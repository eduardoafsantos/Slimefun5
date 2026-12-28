package io.github.thebusybiscuit.slimefun5.implementation.listeners;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.entity.GolemBuildListener;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

import me.mrCookieSlime.Slimefun.api.BlockStorage;

/** Machines that look like the body of a golem do not turn into one (Slimefun4 #2425). */
class GolemBuildListenerTest {

    private static final String ID = "GOLEM_BODY";

    private ServerMock server;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("golems");
        MockBukkit.load(Slimefun.class);
        new BlockStorage(world);
        new GolemBuildListener(Slimefun.instance());
        ItemGroup itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "golems"), new ItemStack(Material.STONE));
        new SlimefunItem(itemGroup, new SlimefunItemStack(ID, Material.IRON_BLOCK), RecipeType.NULL, new ItemStack[9]).register(Slimefun.instance());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aVanillaGolemIsBuilt() {
        Block foot = ironGolem();
        machineAt(foot.getRelative(3, 0, 0), Material.IRON_BLOCK);

        Assertions.assertFalse(spawn(foot, SpawnReason.BUILD_IRONGOLEM).isCancelled());
    }

    @Test
    void noPartOfAnIronGolemMayBeAMachine() {
        int[][] parts = { { 0, 0 }, { 0, 1 }, { -1, 1 }, { 1, 1 } };

        for (int[] part : parts) {
            Block foot = ironGolem();
            Block machine = foot.getRelative(part[0], part[1], 0);
            machineAt(machine, Material.IRON_BLOCK);

            Assertions.assertTrue(spawn(foot, SpawnReason.BUILD_IRONGOLEM).isCancelled());

            BlockStorage.deleteLocationInfoUnsafely(machine.getLocation(), true);
        }
    }

    @Test
    void aGolemThatLiesOnItsBackIsFoundToo() {
        Block foot = world.getBlockAt(0, 64, 0);
        foot.setType(Material.IRON_BLOCK);
        foot.getRelative(0, 0, 1).setType(Material.IRON_BLOCK);
        foot.getRelative(1, 0, 1).setType(Material.IRON_BLOCK);
        machineAt(foot.getRelative(-1, 0, 1), Material.IRON_BLOCK);
        foot.getRelative(0, 0, 2).setType(Material.CARVED_PUMPKIN);

        Assertions.assertTrue(spawn(foot, SpawnReason.BUILD_IRONGOLEM).isCancelled());
    }

    @Test
    void aSnowmanAndAWitherAreHeldBackToo() {
        Block snow = world.getBlockAt(0, 64, 0);
        snow.setType(Material.SNOW_BLOCK);
        machineAt(snow.getRelative(0, 1, 0), Material.SNOW_BLOCK);
        snow.getRelative(0, 2, 0).setType(Material.CARVED_PUMPKIN);
        Assertions.assertTrue(spawn(snow, SpawnReason.BUILD_SNOWMAN).isCancelled());

        Block soul = world.getBlockAt(8, 64, 8);
        soul.setType(Material.SOUL_SAND);

        for (int x = -1; x <= 1; x++) {
            soul.getRelative(x, 1, 0).setType(Material.SOUL_SAND);
            soul.getRelative(x, 2, 0).setType(Material.WITHER_SKELETON_SKULL);
        }

        Assertions.assertFalse(spawn(soul, SpawnReason.BUILD_WITHER).isCancelled());
        machineAt(soul.getRelative(1, 2, 0), Material.WITHER_SKELETON_SKULL);
        Assertions.assertTrue(spawn(soul, SpawnReason.BUILD_WITHER).isCancelled());
    }

    @Test
    void otherSpawnsAreLeftAlone() {
        Block foot = ironGolem();
        machineAt(foot, Material.IRON_BLOCK);

        Assertions.assertFalse(spawn(foot, SpawnReason.VILLAGE_DEFENSE).isCancelled());
    }

    private Block ironGolem() {
        Block foot = world.getBlockAt(0, 64, 0);
        foot.setType(Material.IRON_BLOCK);
        foot.getRelative(0, 1, 0).setType(Material.IRON_BLOCK);
        foot.getRelative(-1, 1, 0).setType(Material.IRON_BLOCK);
        foot.getRelative(1, 1, 0).setType(Material.IRON_BLOCK);
        foot.getRelative(0, 2, 0).setType(Material.CARVED_PUMPKIN);
        return foot;
    }

    private static void machineAt(Block block, Material type) {
        block.setType(type);
        BlockStorage.addBlockInfo(block, "id", ID, true);
    }

    private CreatureSpawnEvent spawn(Block foot, SpawnReason reason) {
        LivingEntity entity = Mockito.mock(LivingEntity.class);
        Mockito.when(entity.getLocation()).thenReturn(new Location(world, foot.getX() + 0.5, foot.getY() + 0.05, foot.getZ() + 0.5));
        CreatureSpawnEvent event = new CreatureSpawnEvent(entity, reason);
        server.getPluginManager().callEvent(event);
        return event;
    }
}
