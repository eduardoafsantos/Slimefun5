package io.github.thebusybiscuit.slimefun5.implementation.items.androids;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Mockito;

import io.github.bakedlibs.dough.protection.ProtectionManager;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.ButcherAndroidListener;
import io.github.thebusybiscuit.slimefun5.integrations.IntegrationsManager;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

/** An android may do no more in a claim than its owner. */
class AndroidProtectionTest {

    private ServerMock server;
    private Block android;
    private Block target;
    private ItemGroup itemGroup;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "claimed"), new ItemStack(Material.STONE));
        WorldMock world = new WorldMock() {

            @Override
            public <T> void playEffect(Location location, Effect effect, T data) {}
        };
        server.addWorld(world);
        new BlockStorage(world);
        android = world.getBlockAt(0, 65, 0);
        target = android.getRelative(BlockFace.NORTH);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aFarmerLeavesTheCropsOfAClaim() {
        FarmerAndroid farmer = place(new FarmerAndroid(itemGroup, 1, new SlimefunItemStack("CLAIM_FARMER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        BlockMenu menu = BlockStorage.getInventory(android);
        target.setType(Material.WHEAT);
        Ageable ripe = (Ageable) target.getBlockData();
        ripe.setAge(7);
        target.setBlockData(ripe);

        allow(false);
        farmer.farm(android, menu, target, false);
        Assertions.assertEquals(7, ((Ageable) target.getBlockData()).getAge());

        allow(true);
        farmer.farm(android, menu, target, false);
        Assertions.assertEquals(0, ((Ageable) target.getBlockData()).getAge());
    }

    @Test
    void aButcherLeavesTheAnimalsOfAClaim() {
        ButcherAndroid butcher = place(new ButcherAndroid(itemGroup, 1, new SlimefunItemStack("CLAIM_BUTCHER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        LivingEntity cow = (LivingEntity) android.getWorld().spawnEntity(android.getRelative(BlockFace.NORTH, 2).getLocation(), EntityType.COW);
        double health = cow.getHealth();

        allow(false);
        butcher.attack(android, BlockFace.NORTH, entity -> true);
        Assertions.assertEquals(health, cow.getHealth());

        allow(true);
        butcher.attack(android, BlockFace.NORTH, entity -> true);
        Assertions.assertTrue(cow.getHealth() < health);
    }

    @Test
    void aMobThatSurvivesTheButcherIsNoLongerItsKill() {
        ButcherAndroid butcher = place(new ButcherAndroid(itemGroup, 1, new SlimefunItemStack("MARK_BUTCHER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        LivingEntity cow = (LivingEntity) android.getWorld().spawnEntity(android.getRelative(BlockFace.NORTH, 2).getLocation(), EntityType.COW);
        double health = cow.getHealth();

        allow(true);
        butcher.attack(android, BlockFace.NORTH, entity -> true);

        Assertions.assertTrue(cow.getHealth() > 0 && cow.getHealth() < health);
        Assertions.assertFalse(cow.hasMetadata("android_killer"));
    }

    @Test
    void theDropsStayWhereTheyAreWhenTheButcherIsGone() {
        ButcherAndroid butcher = place(new ButcherAndroid(itemGroup, 1, new SlimefunItemStack("GONE_BUTCHER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));

        Assertions.assertTrue(dropsLeftAfterAKillOf(butcher, false).isEmpty());
        Assertions.assertFalse(dropsLeftAfterAKillOf(butcher, true).isEmpty());
    }

    private List<Item> dropsLeftAfterAKillOf(ButcherAndroid butcher, boolean isGone) {
        Location place = android.getRelative(BlockFace.NORTH, 2).getLocation();
        Item drop = android.getWorld().dropItem(place, new ItemStack(Material.LEATHER));
        LivingEntity cow = Mockito.mock(LivingEntity.class);
        Mockito.when(cow.hasMetadata("android_killer")).thenReturn(true);
        Mockito.when(cow.getMetadata("android_killer")).thenReturn(Collections.singletonList(new FixedMetadataValue(Slimefun.instance(), new AndroidInstance(butcher, android))));
        Mockito.when(cow.getNearbyEntities(0.5D, 0.5D, 0.5D)).thenReturn(Collections.singletonList(drop));
        Mockito.when(cow.getType()).thenReturn(EntityType.COW);
        Mockito.when(cow.getWorld()).thenReturn(android.getWorld());
        Mockito.when(cow.getLocation()).thenReturn(place);
        EntityDeathEvent event = Mockito.mock(EntityDeathEvent.class);
        Mockito.when(event.getEntity()).thenReturn(cow);
        Mockito.when(event.getEntityType()).thenReturn(EntityType.COW);

        if (isGone) {
            BlockStorage.deleteLocationInfoUnsafely(android.getLocation(), true);
        }

        new ButcherAndroidListener(Slimefun.instance()).onDeath(event);

        return drop.isValid() ? Collections.singletonList(drop) : Collections.emptyList();
    }

    @Test
    void noAndroidMovesIntoAClaim() {
        ButcherAndroid mover = place(new ButcherAndroid(itemGroup, 1, new SlimefunItemStack("CLAIM_MOVER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));

        allow(false);
        mover.move(android, BlockFace.NORTH, target);

        Assertions.assertEquals(Material.AIR, target.getType());
        Assertions.assertEquals("CLAIM_MOVER", BlockStorage.checkID(android));
    }

    @Test
    void scriptsAreOnlyUploadedWithThePermission() throws ReflectiveOperationException {
        ButcherAndroid uploader = place(new ButcherAndroid(itemGroup, 1, new SlimefunItemStack("CLAIM_UPLOADER", Material.PLAYER_HEAD), RecipeType.NULL, new ItemStack[9]));
        Player player = Mockito.mock(Player.class);
        Method upload = ProgrammableAndroid.class.getDeclaredMethod("uploadScript", Player.class, Block.class, int.class);
        upload.setAccessible(true);

        upload.invoke(uploader, player, android, 1);

        Mockito.verify(player, Mockito.never()).closeInventory();

        Mockito.when(player.hasPermission("slimefun.android.upload-script")).thenReturn(true);
        Mockito.when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        upload.invoke(uploader, player, android, 1);
        Mockito.verify(player).closeInventory();
    }

    private <T extends ProgrammableAndroid> T place(T item) {
        item.register(Slimefun.instance());
        android.setType(Material.PLAYER_HEAD);
        BlockStorage.addBlockInfo(android, "id", item.getId(), true);
        BlockStorage.addBlockInfo(android, "owner", UUID.randomUUID().toString());
        return item;
    }

    private static void allow(boolean allowed) {
        ProtectionManager protection = Mockito.mock(ProtectionManager.class);
        Mockito.when(protection.hasPermission(Mockito.any(), Mockito.any(Location.class), Mockito.any())).thenReturn(allowed);

        try {
            Field field = IntegrationsManager.class.getDeclaredField("protectionManager");
            field.setAccessible(true);
            field.set(Slimefun.getIntegrations(), protection);
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException(x);
        }
    }
}
