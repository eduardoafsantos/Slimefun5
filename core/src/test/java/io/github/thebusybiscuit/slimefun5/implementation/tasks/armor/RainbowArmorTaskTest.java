package io.github.thebusybiscuit.slimefun5.implementation.tasks.armor;

import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

import io.github.thebusybiscuit.slimefun5.api.items.HashedArmorpiece;
import io.github.thebusybiscuit.slimefun5.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun5.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun5.api.player.PlayerProfile;
import io.github.thebusybiscuit.slimefun5.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;
import io.github.thebusybiscuit.slimefun5.implementation.items.armor.RainbowArmorPiece;
import io.github.thebusybiscuit.slimefun5.libraries.keys.NamespacedKey;

/** Rainbow armor does not colour the armor that was put on in its place (Slimefun4 #3931). */
class RainbowArmorTaskTest {

    private static final int BOOTS = 0;

    private Player player;
    private PlayerProfile profile;
    private RainbowArmorPiece boots;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        MockBukkit.load(Slimefun.class);
        ItemGroup group = new ItemGroup(new NamespacedKey(Slimefun.instance(), "rainbow"), new ItemStack(Material.STONE));
        boots = new RainbowArmorPiece(group, new SlimefunItemStack("RAINBOW_TEST_BOOTS", Material.LEATHER_BOOTS, "&dBoots"), RecipeType.NULL, new ItemStack[9], new DyeColor[] { DyeColor.LIME });
        boots.register(Slimefun.instance());

        HashedArmorpiece[] armor = new HashedArmorpiece[4];
        for (int i = 0; i < armor.length; i++) {
            armor[i] = new HashedArmorpiece();
        }
        armor[BOOTS].update(boots.getItem(), boots);
        profile = Mockito.mock(PlayerProfile.class);
        Mockito.when(profile.getArmor()).thenReturn(armor);
        Mockito.when(profile.hasUnlocked(Mockito.any())).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theArmorItselfIsColoured() {
        Assertions.assertEquals(DyeColor.LIME.getColor(), colorAfterTick(boots.getItem().clone()));
    }

    @Test
    void otherLeatherKeepsItsColour() {
        ItemStack red = new ItemStack(Material.LEATHER_BOOTS);
        LeatherArmorMeta meta = (LeatherArmorMeta) red.getItemMeta();
        meta.setColor(Color.RED);
        red.setItemMeta(meta);

        Assertions.assertEquals(Color.RED, colorAfterTick(red));
    }

    private Color colorAfterTick(ItemStack worn) {
        ItemStack[] contents = { worn, null, null, null };
        Player wearer = Mockito.spy(player);
        org.bukkit.inventory.PlayerInventory inventory = Mockito.mock(org.bukkit.inventory.PlayerInventory.class);
        Mockito.when(inventory.getArmorContents()).thenReturn(contents);
        Mockito.doReturn(inventory).when(wearer).getInventory();
        new RainbowArmorTask().onPlayerTick(wearer, profile);
        return ((LeatherArmorMeta) worn.getItemMeta()).getColor();
    }
}
