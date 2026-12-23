package io.github.thebusybiscuit.slimefun5.implementation.items.electric.machines;

import java.lang.reflect.Method;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import io.github.thebusybiscuit.slimefun5.api.MinecraftVersion;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.electric.machines.enchanting.BookBinder;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;
import io.github.thebusybiscuit.slimefun5.utils.compatibility.SimulatedVersion;

import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.AContainer;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.abstractItems.MachineRecipe;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;

/** What the Auto Brewer and the Book Binder take is worth what they give. */
class BrewerAndBinderTest {

    private Location location;
    private ItemGroup itemGroup;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        ServerMock server = MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
        SimulatedVersion.set(MinecraftVersion.MINECRAFT_1_21);
        location = new Location(server.addSimpleWorld("brewing"), 0, 65, 0);
        itemGroup = new ItemGroup(new NamespacedKey(Slimefun.instance(), "brewing"), new ItemStack(Material.STONE));
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        SimulatedVersion.set(MinecraftVersion.UNIT_TEST);
        MockBukkit.unmock();
    }

    @ParameterizedTest
    @CsvSource({ "NIGHT_VISION,REDSTONE,LONG_NIGHT_VISION", "SWIFTNESS,REDSTONE,LONG_SWIFTNESS", "SWIFTNESS,GLOWSTONE_DUST,STRONG_SWIFTNESS", "HEALING,GLOWSTONE_DUST,STRONG_HEALING" })
    void anIngredientChangesThePotion(PotionType from, Material ingredient, PotionType to) throws ReflectiveOperationException {
        PotionMeta potion = potion(from);

        Assertions.assertNotNull(brew(ingredient, potion));
        Assertions.assertEquals(to, potion.getBasePotionType());
    }

    @ParameterizedTest
    @CsvSource({ "HEALING,REDSTONE", "NIGHT_VISION,GLOWSTONE_DUST", "LONG_SWIFTNESS,GLOWSTONE_DUST", "STRONG_SWIFTNESS,REDSTONE", "LONG_SWIFTNESS,REDSTONE" })
    void anIngredientWithoutUseIsKept(PotionType from, Material ingredient) throws ReflectiveOperationException {
        Assertions.assertNull(brew(ingredient, potion(from)));
    }

    @Test
    void oneConflictDoesNotCostTheOtherEnchantments() {
        Binder binder = new Binder();
        ItemStack smite = book(Enchantment.SMITE, Enchantment.MENDING);
        ItemStack others = book(Enchantment.SHARPNESS, Enchantment.UNBREAKING, Enchantment.LOOTING, Enchantment.KNOCKBACK, Enchantment.EFFICIENCY);

        ItemStack bound = binder.findNextRecipe(menu(binder, smite, others)).getOutput()[0];

        // Which of the two that conflict wins depends on the slot, the other six do not conflict with anything
        Assertions.assertEquals(6, ((EnchantmentStorageMeta) bound.getItemMeta()).getStoredEnchants().size());
    }

    private BlockMenu menu(AContainer machine, ItemStack first, ItemStack second) {
        machine.register(Slimefun.instance());
        BlockMenu menu = new BlockMenu(BlockMenuPreset.getPreset(machine.getId()), location);
        menu.replaceExistingItem(machine.getInputSlots()[0], first);
        menu.replaceExistingItem(machine.getInputSlots()[1], second);
        return menu;
    }

    /** Not through the machine: every item has an ItemMeta under MockBukkit, and the machine refuses such an ingredient. */
    private Object brew(Material ingredient, PotionMeta potion) throws ReflectiveOperationException {
        Method brew = AutoBrewer.class.getDeclaredMethod("brew", Material.class, Material.class, PotionMeta.class);
        brew.setAccessible(true);
        return brew.invoke(new Brewer(), ingredient, Material.POTION, potion);
    }

    private static PotionMeta potion(PotionType type) {
        PotionMeta meta = (PotionMeta) new ItemStack(Material.POTION).getItemMeta();
        meta.setBasePotionType(type);
        return meta;
    }

    private static ItemStack book(Enchantment... enchantments) {
        ItemStack item = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) item.getItemMeta();

        for (Enchantment enchantment : enchantments) {
            meta.addStoredEnchant(enchantment, 1, false);
        }

        item.setItemMeta(meta);
        return item;
    }

    private final class Brewer extends AutoBrewer {

        private Brewer() {
            super(itemGroup, new SlimefunItemStack("TEST_BREWER", Material.SMOKER), RecipeType.NULL, new ItemStack[9]);
            setCapacity(10).setEnergyConsumption(1).setProcessingSpeed(1);
        }
    }

    private final class Binder extends BookBinder {

        private Binder() {
            super(itemGroup, new SlimefunItemStack("TEST_BINDER", Material.BOOKSHELF), RecipeType.NULL, new ItemStack[9]);
            setCapacity(10).setEnergyConsumption(1).setProcessingSpeed(1);
        }

        @Override
        protected MachineRecipe findNextRecipe(BlockMenu menu) {
            return super.findNextRecipe(menu);
        }
    }
}
