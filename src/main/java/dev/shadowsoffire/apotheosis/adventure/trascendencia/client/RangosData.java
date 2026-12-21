package dev.shadowsoffire.apotheosis.adventure.trascendencia.client;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.adventure.AdventureModule;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Rango (posición rango.décima) y rareza de cada ítem del pack, leídos de
 * assets/apotheosis/trascendencia/rangos.json. El archivo lo genera rangos_mod.py desde el catálogo.
 * Un resource pack puede reemplazarlo para cambiar rangos sin recompilar.
 */
public final class RangosData extends SimplePreparableReloadListener<Map<ResourceLocation, RangosData.Entry>> {

    public static final RangosData INSTANCE = new RangosData();
    static final ResourceLocation FILE = new ResourceLocation(Apotheosis.MODID, "trascendencia/rangos.json");

    /** pos10 = rango x 10 (52 = 5.2); rarity = 0 Común ... 8 Única; category = categoria/subcategoria del catálogo. */
    public static record Entry(int pos10, int rarity, String category) {}

    /** Colores de las 9 rarezas del diseño de marcos. */
    static final int[] COLORS = { 0xB8B8B8, 0x55FF55, 0x6AA8FF, 0xC27BFF, 0xFFAA00, 0xFF5555, 0x9FF4FF, 0xFF7AE6, 0xFFD700 };
    /** Cuánto adorno lleva el marco (Frame.draw): brillo desde 4, esquinas desde 5, estrella en 6. */
    static final int[] FRAME_TIER = { 0, 1, 2, 3, 4, 5, 6, 5, 6 };

    private static Map<Item, Entry> map = Map.of();

    private RangosData() {}

    public static Entry get(ItemStack stack) {
        return stack.isEmpty() ? null : map.get(stack.getItem());
    }

    static int color(Entry e) {
        return COLORS[Math.min(Math.max(e.rarity(), 0), COLORS.length - 1)];
    }

    static int frameTier(Entry e) {
        return FRAME_TIER[Math.min(Math.max(e.rarity(), 0), FRAME_TIER.length - 1)];
    }

    static Component rarityName(Entry e) {
        return Component.translatable("rarity.trascendencia." + e.rarity());
    }

    static Component rank(Entry e) {
        return Component.translatable("tooltip.trascendencia.rank", (e.pos10() / 10) + "." + (e.pos10() % 10));
    }

    static Component category(Entry e) {
        return Component.translatable("category.trascendencia." + e.category().replace('/', '.'));
    }

    @Override
    protected Map<ResourceLocation, Entry> prepare(ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Entry> out = new HashMap<>();
        Optional<Resource> res = rm.getResource(FILE);
        if (res.isEmpty()) return out;
        try (Reader r = res.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            JsonArray cats = root.getAsJsonArray("categorias");
            for (Map.Entry<String, JsonElement> en : root.getAsJsonObject("items").entrySet()) {
                JsonArray a = en.getValue().getAsJsonArray();
                ResourceLocation id = ResourceLocation.tryParse(en.getKey());
                if (id == null) continue;
                out.put(id, new Entry(a.get(0).getAsInt(), a.get(1).getAsInt(), cats.get(a.get(2).getAsInt()).getAsString()));
            }
        }
        catch (Exception ex) {
            AdventureModule.LOGGER.error("No se pudo leer {}: {}", FILE, ex.toString());
        }
        return out;
    }

    @Override
    protected void apply(Map<ResourceLocation, Entry> data, ResourceManager rm, ProfilerFiller profiler) {
        Map<Item, Entry> m = new HashMap<>();
        for (Map.Entry<ResourceLocation, Entry> en : data.entrySet()) {
            Item item = ForgeRegistries.ITEMS.getValue(en.getKey());
            if (item != null && ForgeRegistries.ITEMS.getKey(item).equals(en.getKey())) m.put(item, en.getValue());
        }
        map = m;
        AdventureModule.LOGGER.info("Trascendencia: rango y rareza de {} ítems", m.size());
    }
}
