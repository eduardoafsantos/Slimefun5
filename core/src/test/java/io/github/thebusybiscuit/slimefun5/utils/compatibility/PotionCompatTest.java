package io.github.thebusybiscuit.slimefun5.utils.compatibility;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import io.github.thebusybiscuit.slimefun5.implementation.Slimefun;

class PotionCompatTest {

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkit.load(Slimefun.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** The values that brewing gives them on 1.8. */
    @Test
    void theKindIsTheDataValueBefore19() {
        Assertions.assertEquals(8200, PotionCompat.getDataValue(PotionType.WEAKNESS));
        Assertions.assertEquals(8196, PotionCompat.getDataValue(PotionType.POISON));
        Assertions.assertEquals(8206, PotionCompat.getDataValue(PotionType.INVISIBILITY));
        Assertions.assertEquals(0, PotionCompat.getDataValue(PotionType.WATER));
    }

    @Test
    void theKindIsInTheMetaSince1202() {
        ItemStack potion = PotionCompat.createPotion(PotionType.WEAKNESS);

        Assertions.assertEquals(Material.POTION, potion.getType());
        Assertions.assertEquals(PotionType.WEAKNESS, ((PotionMeta) potion.getItemMeta()).getBasePotionType());
    }
}
