package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.shadowsoffire.apotheosis.adventure.AdventureModule;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Trascendencia: rareza de cada pieza de equipo y cuántas ranuras de gemas trae de base por esa rareza.
 * Se lee de data/apotheosis/trascendencia/equipo.json (lo genera rangos_mod.py). Las ranuras que agrega el
 * sigilo o el botín se suman encima de las de base.
 */
public final class EquipoRarezas extends SimpleJsonResourceReloadListener {

    public static final EquipoRarezas INSTANCE = new EquipoRarezas();

    private static Map<Item, Integer> rarity = Map.of();
    private static int[] sockets = new int[0];

    private EquipoRarezas() {
        super(new Gson(), "trascendencia");
    }

    public static void register(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    /** Ranuras de base de la pieza por su rareza; 0 si no es equipo de Trascendencia. */
    public static int baseSockets(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Integer r = rarity.get(stack.getItem());
        return r == null || r < 0 || r >= sockets.length ? 0 : sockets[r];
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<Item, Integer> m = new HashMap<>();
        int[] s = new int[0];
        for (Map.Entry<ResourceLocation, JsonElement> en : files.entrySet()) {
            if (!en.getKey().getPath().equals("equipo")) continue;
            try {
                JsonObject root = en.getValue().getAsJsonObject();
                JsonArray sk = root.getAsJsonArray("sockets");
                s = new int[sk.size()];
                for (int i = 0; i < s.length; i++)
                    s[i] = sk.get(i).getAsInt();
                for (Map.Entry<String, JsonElement> it : root.getAsJsonObject("items").entrySet()) {
                    ResourceLocation id = ResourceLocation.tryParse(it.getKey());
                    if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) continue;
                    m.put(ForgeRegistries.ITEMS.getValue(id), it.getValue().getAsInt());
                }
            }
            catch (Exception ex) {
                AdventureModule.LOGGER.error("Trascendencia: could not read {}: {}", en.getKey(), ex.toString());
            }
        }
        rarity = m;
        sockets = s;
        AdventureModule.LOGGER.info("Trascendencia: {} pieces of gear with base gem sockets", m.size());
    }
}
