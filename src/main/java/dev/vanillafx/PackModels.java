package dev.vanillafx;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Modelos propios del resource pack, seleccionados por CustomModelData sobre FLINT. */
public final class PackModels {
    public static final int HAMMER = 7770001;
    public static final int SPIT = 7770002;

    private PackModels() {
    }

    @SuppressWarnings("deprecation") // setCustomModelData es la unica forma comun a 1.19.4 y 26.x
    public static ItemStack of(int customModelData) {
        ItemStack item = new ItemStack(Material.FLINT);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(customModelData);
        item.setItemMeta(meta);
        return item;
    }
}
