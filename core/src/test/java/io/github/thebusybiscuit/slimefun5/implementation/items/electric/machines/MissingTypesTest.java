package io.github.thebusybiscuit.slimefun5.implementation.items.electric.machines;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.function.Function;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import io.github.bakedlibs.dough.protection.ProtectionManager;
import io.github.thebusybiscuit.slimefun5.api.gps.TeleportationManager;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.core.attributes.EnergyNetComponent;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.SlimefunItems;
import io.github.thebusybiscuit.slimefun5.implementation.items.electric.machines.entities.AutoBreeder;
import io.github.thebusybiscuit.slimefun5.implementation.items.magical.runes.VillagerRune;
import io.github.thebusybiscuit.slimefun5.implementation.listeners.TalismanListener;
import io.github.thebusybiscuit.slimefun5.implementation.setup.SlimefunItemSetup;
import io.github.thebusybiscuit.slimefun5.integrations.IntegrationsManager;
import io.github.thebusybiscuit.slimefun5.utils.ChestMenuUtils;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.OlderServer;
import io.github.thebusybiscuit.slimefun5.utils.tags.SlimefunTag;

import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ChestMenu;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineRecipe;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;

/** What used to stop with a NoClassDefFoundError on servers whose Bukkit API lacks a type. */
class MissingTypesTest {

    private static final String PARTICLE = "org.bukkit.Particle";
    private static final String DAMAGEABLE = "org.bukkit.inventory.meta.Damageable";
    private static final String TRIDENT = "org.bukkit.entity.Trident";

    private static ServerMock server;
    private static int count;

    private WorldMock world;
    private PlayerMock player;

    @BeforeAll
    static void load() throws Exception {
        server = MockBukkit.mock();
        Slimefun plugin = MockBukkit.load(Slimefun.class);
        SlimefunTag.reloadAll();
        SlimefunItemSetup.setup(plugin);

        // Is not set up in tests, a rune asks whether it may be used
        ProtectionManager protection = Mockito.mock(ProtectionManager.class);
        Mockito.when(protection.hasPermission(ArgumentMatchers.any(), ArgumentMatchers.any(Location.class), ArgumentMatchers.any())).thenReturn(true);
        Field field = IntegrationsManager.class.getDeclaredField("protectionManager");
        field.setAccessible(true);
        field.set(Slimefun.getIntegrations(), protection);
    }

    @AfterAll
    static void unload() {
        MockBukkit.unmock();
    }

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("missing" + ++count);
        new BlockStorage(world);
        player = server.addPlayer();
        player.setLocation(new Location(world, 0.5, 66, 0.5));
    }

    @Test
    void aTeleporterTakesThePlayerAlongWithoutParticles() throws ReflectiveOperationException {
        Location destination = new Location(world, 40, 70, 40);

        Assertions.assertTimeoutPreemptively(Duration.ofSeconds(60), () -> run(PARTICLE, Teleport.class, new Object[] { player, destination }));
        server.getScheduler().performTicks(400);

        Assertions.assertEquals(destination.getBlockX(), player.getLocation().getBlockX());
    }

    @Test
    void anAutoBreederFeedsAnAnimalWithoutParticles() throws ReflectiveOperationException {
        Block block = world.getBlockAt(0, 64, 0);
        block.getChunk().load();
        Cow cow = world.spawn(block.getLocation().add(1, 0, 1), Cow.class);

        run(PARTICLE, Breed.class, block);

        Assertions.assertTrue(cow.isLoveMode());
        Assertions.assertEquals(1, BlockStorage.getInventory(block).getItemInSlot(10).getAmount());
    }

    @Test
    void aVillagerRuneResetsAVillagerWithoutParticles() throws ReflectiveOperationException {
        Villager villager = Mockito.mock(Villager.class);
        Mockito.when(villager.getProfession()).thenReturn(Villager.Profession.FARMER);
        Mockito.when(villager.getWorld()).thenReturn(world);
        Mockito.when(villager.getLocation()).thenReturn(new Location(world, 0, 64, 0));

        run(PARTICLE, UseRune.class, new PlayerInteractEntityEvent(player, villager, EquipmentSlot.HAND));

        Mockito.verify(villager).setProfession(Villager.Profession.NONE);
    }

    @Test
    void theProgressOfAMachineIsShownWithoutDamageInTheMeta() throws ReflectiveOperationException {
        ItemStack shown = run(DAMAGEABLE, ShowProgress.class, player);

        Assertions.assertEquals(Material.FLINT_AND_STEEL, shown.getType());
        Assertions.assertEquals(shown.getType().getMaxDurability() / 10 * 5, ((Damageable) shown.getItemMeta()).getDamage());
        Assertions.assertTrue(shown.getItemMeta().hasLore());
    }

    @Test
    void anAutoAnvilRepairsWithoutDamageInTheMeta() throws ReflectiveOperationException {
        ItemStack worn = new ItemStack(Material.IRON_PICKAXE);
        Damageable meta = (Damageable) worn.getItemMeta();
        meta.setDamage(200);
        worn.setItemMeta(meta);

        ItemStack repaired = run(DAMAGEABLE, Repair.class, worn);

        Assertions.assertEquals(200 - 250 / 10, ((Damageable) repaired.getItemMeta()).getDamage());
    }

    @Test
    void anArrowHitsAPlayerWithoutTridents() throws ReflectiveOperationException {
        EntityDamageByEntityEvent hit = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(hit.getEntity()).thenReturn(player);
        Mockito.when(hit.getDamager()).thenReturn(Mockito.mock(Arrow.class));
        Mockito.when(hit.getCause()).thenReturn(EntityDamageEvent.DamageCause.PROJECTILE);

        Assertions.assertDoesNotThrow(() -> run(TRIDENT, Hit.class, hit));
    }

    @Test
    void aTalismanSavesAToolWithoutDamageInTheMeta() throws ReflectiveOperationException {
        ItemStack broken = new ItemStack(Material.IRON_PICKAXE);
        Damageable meta = (Damageable) broken.getItemMeta();
        meta.setDamage(249);
        broken.setItemMeta(meta);
        player.getInventory().setItemInMainHand(broken);
        player.getInventory().setItem(20, SlimefunItems.TALISMAN_ANVIL.item());

        run(DAMAGEABLE, Break.class, new PlayerItemBreakEvent(player, broken));
        server.getScheduler().performTicks(5);

        ItemStack saved = player.getInventory().getItemInMainHand();
        Assertions.assertEquals(Material.IRON_PICKAXE, saved.getType());
        Assertions.assertEquals(0, ((Damageable) saved.getItemMeta()).getDamage());
    }

    @SuppressWarnings("unchecked")
    private static <T> T run(String missing, Class<? extends Function<?, ?>> action, Object argument) throws ReflectiveOperationException {
        OlderServer older = new OlderServer(missing, MissingTypesTest.class.getName() + "$", TeleportationManager.class.getName(), AutoBreeder.class.getName(), VillagerRune.class.getName(), ChestMenuUtils.class.getName(), AutoAnvil.class.getName(), TalismanListener.class.getName());
        return ((Function<Object, T>) older.create(action)).apply(argument);
    }

    // The actions below run inside the OlderServer

    static class Teleport implements Function<Object[], Object> {

        @Override
        public Object apply(Object[] arguments) {
            Player player = (Player) arguments[0];
            new TeleportationManager().teleport(player.getUniqueId(), 10_000, player.getLocation(), (Location) arguments[1], false);
            return null;
        }
    }

    static class Breed implements Function<Block, Object> {

        @Override
        public Object apply(Block block) {
            ItemGroup group = SlimefunItem.getById("AUTO_BREEDER").getItemGroup();
            AutoBreeder breeder = new AutoBreeder(group, new SlimefunItemStack("OLD_AUTO_BREEDER", Material.HAY_BLOCK, "Breeder"), RecipeType.NULL, new ItemStack[9]);
            breeder.register(Slimefun.instance());
            block.setType(Material.HAY_BLOCK);
            BlockStorage.addBlockInfo(block, "id", "OLD_AUTO_BREEDER", true);
            ((EnergyNetComponent) breeder).setCharge(block.getLocation(), breeder.getCapacity());
            ItemStack food = SlimefunItems.WHEAT_ORGANIC_FOOD.item().clone();
            food.setAmount(2);
            BlockStorage.getInventory(block).replaceExistingItem(10, food);
            breeder.getBlockTicker().tick(block, breeder, BlockStorage.getLocationInfo(block.getLocation()));
            return null;
        }
    }

    static class UseRune implements Function<PlayerInteractEntityEvent, Object> {

        @Override
        public Object apply(PlayerInteractEntityEvent e) {
            ItemGroup group = SlimefunItem.getById("AUTO_BREEDER").getItemGroup();
            ItemStack item = SlimefunItems.VILLAGER_RUNE.item();
            new VillagerRune(group, new SlimefunItemStack("OLD_VILLAGER_RUNE", Material.FIREWORK_STAR, "Rune"), RecipeType.NULL, new ItemStack[9], item).getItemHandler().onInteract(e, item, false);
            return null;
        }
    }

    static class ShowProgress implements Function<Player, ItemStack> {

        @Override
        public ItemStack apply(Player viewer) {
            ChestMenu menu = new ChestMenu("Machine");
            menu.addItem(4, new ItemStack(Material.STONE));
            menu.open(viewer);
            ChestMenuUtils.updateProgressbar(menu, 4, 5, 10, new ItemStack(Material.FLINT_AND_STEEL));
            return menu.getItemInSlot(4);
        }
    }

    static class Repair implements Function<ItemStack, ItemStack> {

        @Override
        public ItemStack apply(ItemStack worn) {
            ItemGroup group = SlimefunItem.getById("AUTO_BREEDER").getItemGroup();
            Anvil anvil = new Anvil(group);
            BlockMenu menu = Mockito.mock(BlockMenu.class);
            Mockito.when(menu.getItemInSlot(anvil.getInputSlots()[0])).thenReturn(worn);
            Mockito.when(menu.getItemInSlot(anvil.getInputSlots()[1])).thenReturn(SlimefunItems.DUCT_TAPE.item());
            Mockito.when(menu.fits(ArgumentMatchers.any(), ArgumentMatchers.any(int[].class))).thenReturn(true);
            return anvil.find(menu).getOutput()[0];
        }
    }

    static class Anvil extends AutoAnvil {

        Anvil(ItemGroup group) {
            super(group, 10, new SlimefunItemStack("OLD_AUTO_ANVIL", Material.IRON_BLOCK, "Anvil"), RecipeType.NULL, new ItemStack[9]);
        }

        MachineRecipe find(BlockMenu menu) {
            return findNextRecipe(menu);
        }
    }

    static class Hit implements Function<EntityDamageByEntityEvent, Object> {

        @Override
        public Object apply(EntityDamageByEntityEvent e) {
            new TalismanListener(Slimefun.instance()).onDamageGet(e);
            return null;
        }
    }

    static class Break implements Function<PlayerItemBreakEvent, Object> {

        @Override
        public Object apply(PlayerItemBreakEvent e) {
            new TalismanListener(Slimefun.instance()).onItemBreak(e);
            return null;
        }
    }
}
