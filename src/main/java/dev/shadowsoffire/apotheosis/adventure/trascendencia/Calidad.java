package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

import dev.shadowsoffire.apotheosis.adventure.AdventureModule;
import dev.shadowsoffire.attributeslib.api.ALObjects;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.ItemCraftedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Trascendencia: calidad de las armas, de 0 a 100 (Illya, 21-12-2026).
 * Rota 0-19, Desgastada 20-39, Usada 40-59, Nueva 60-79, Perfecta 80-99, Radiante 100.
 * Las armas de cofres y de mobs salen con calidad al azar; las fabricadas siempre salen Nuevas (60-79).
 * La calidad cambia el daño, las ranuras de gemas y da stats extra a Perfecta y Radiante. Es aparte de la rareza.
 * Las armas son las de data/apotheosis/trascendencia/armas.json (lo genera rango1.py).
 */
public final class Calidad extends SimpleJsonResourceReloadListener {

    public static final Calidad INSTANCE = new Calidad();
    public static final String KEY = "trascendencia_calidad";
    public static final String EXTRA = "trascendencia_calidad_extra";

    public static final String[] NOMBRES = { "rota", "desgastada", "usada", "nueva", "perfecta", "radiante" };
    static final ChatFormatting[] COLORES = { ChatFormatting.DARK_GRAY, ChatFormatting.GRAY, ChatFormatting.WHITE, ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.GOLD };
    /** Daño al principio y al final de cada calidad. */
    static final double[][] DANO = { { 0.5, 0.65 }, { 0.7, 0.8 }, { 0.85, 0.95 }, { 1.0, 1.1 }, { 1.15, 1.3 }, { 1.5, 1.5 } };
    static final int[] RANURAS = { 0, 1, 2, 3, 5, 8 };
    /** Probabilidad de cada calidad en cofres y mobs, en %: suma 100. */
    static final int[] PROB = { 20, 30, 27, 16, 6, 1 };
    static final UUID UUID_DANO = UUID.fromString("6f6c8a3e-9b1d-4c52-a7e2-1d3b5c7e9a01");
    static final UUID UUID_FLECHA = UUID.fromString("6f6c8a3e-9b1d-4c52-a7e2-1d3b5c7e9a02");
    static final UUID UUID_EXTRA = UUID.fromString("6f6c8a3e-9b1d-4c52-a7e2-1d3b5c7e9a10");

    private static Set<Item> armas = Set.of();
    /** Daño base de cada arma (curva de rango1.py): por golpe, o por flecha en arcos y ballestas. */
    private static Map<Item, Double> danoGolpe = Map.of(), danoFlecha = Map.of();
    static final UUID UUID_BASE_DANO = UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    static final UUID UUID_BASE_FLECHA = UUID.fromString("6f6c8a3e-9b1d-4c52-a7e2-1d3b5c7e9a03");
    /** Daño de una flecha vanilla a tensado completo, para pasar el daño de la tabla a multiplicador. */
    static final double FLECHA_VANILLA = 6.0;

    private Calidad() {
        super(new Gson(), "trascendencia");
    }

    public static void register(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Set<Item> s = new HashSet<>();
        JsonElement el = files.get(new ResourceLocation("apotheosis", "armas"));
        if (el != null) {
            for (JsonElement id : el.getAsJsonObject().getAsJsonArray("armas")) {
                ResourceLocation rl = ResourceLocation.tryParse(id.getAsString());
                if (rl != null && ForgeRegistries.ITEMS.containsKey(rl)) s.add(ForgeRegistries.ITEMS.getValue(rl));
            }
        }
        armas = s;
        Map<Item, Double> g = new java.util.HashMap<>(), f = new java.util.HashMap<>();
        JsonElement dn = files.get(new ResourceLocation("apotheosis", "danos"));
        if (dn != null) {
            for (Map.Entry<String, JsonElement> en : dn.getAsJsonObject().getAsJsonObject("armas").entrySet()) {
                ResourceLocation rl = ResourceLocation.tryParse(en.getKey());
                if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) continue;
                var arr = en.getValue().getAsJsonArray();
                (arr.get(1).getAsString().equals("flecha") ? f : g).put(ForgeRegistries.ITEMS.getValue(rl), arr.get(0).getAsDouble());
            }
        }
        danoGolpe = g;
        danoFlecha = f;
        AdventureModule.LOGGER.info("Trascendencia: {} weapons with quality, {} melee and {} ranged base damages", s.size(), g.size(), f.size());
    }

    public static boolean esArma(ItemStack stack) {
        return !stack.isEmpty() && armas.contains(stack.getItem());
    }

    public static boolean tiene(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(KEY, Tag.TAG_INT);
    }

    public static int puntos(ItemStack stack) {
        return Math.max(0, Math.min(100, stack.getTag().getInt(KEY)));
    }

    /** 0 Rota ... 5 Radiante. */
    public static int nivel(int p) {
        return p >= 100 ? 5 : p / 20;
    }

    public static double dano(int p) {
        int n = nivel(p);
        if (n == 5) return DANO[5][0];
        double t = (p - n * 20) / 19.0;
        return DANO[n][0] + (DANO[n][1] - DANO[n][0]) * t;
    }

    public static int ranuras(ItemStack stack) {
        return RANURAS[nivel(puntos(stack))];
    }

    /** Calidad al azar de un arma de cofre o de mob. */
    public static int tirar(RandomSource r) {
        int x = r.nextInt(100), acc = 0;
        for (int n = 0; n < PROB.length; n++) {
            acc += PROB[n];
            if (x < acc) return n == 5 ? 100 : n * 20 + r.nextInt(20);
        }
        return 60;
    }

    public static void poner(ItemStack stack, int p, RandomSource r) {
        stack.getOrCreateTag().putInt(KEY, p);
        int n = nivel(p);
        int extras = n == 5 ? 2 + r.nextInt(2) : n == 4 ? 1 : 0;
        if (extras == 0) return;
        double escala = n == 5 ? 1.5 : 1.0;
        List<Integer> pool = new ArrayList<>(List.of(0, 1, 2, 3, 4));
        ListTag list = new ListTag();
        for (int i = 0; i < extras && !pool.isEmpty(); i++) {
            int k = pool.remove(r.nextInt(pool.size()));
            CompoundTag t = new CompoundTag();
            t.putInt("s", k);
            t.putDouble("v", EXTRA_MIN[k] + (EXTRA_MAX[k] - EXTRA_MIN[k]) * r.nextDouble() * escala);
            list.add(t);
        }
        stack.getOrCreateTag().put(EXTRA, list);
    }

    /** Si es un arma sin calidad, le pone una al azar. */
    public static void tirarSiFalta(ItemStack stack, RandomSource r) {
        if (esArma(stack) && !tiene(stack)) poner(stack, tirar(r), r);
    }

    // Stats extra: probabilidad de crítico, daño crítico, robo de vida, penetración de armadura, velocidad de ataque.
    static final double[] EXTRA_MIN = { 0.03, 0.10, 0.02, 2, 0.05 };
    static final double[] EXTRA_MAX = { 0.08, 0.25, 0.05, 6, 0.12 };
    static final String[] EXTRA_NOM = { "crit_chance", "crit_damage", "life_steal", "armor_pierce", "attack_speed" };

    static Attribute extraAttr(int k) {
        return switch (k) {
            case 0 -> ALObjects.Attributes.CRIT_CHANCE.get();
            case 1 -> ALObjects.Attributes.CRIT_DAMAGE.get();
            case 2 -> ALObjects.Attributes.LIFE_STEAL.get();
            case 3 -> ALObjects.Attributes.ARMOR_PIERCE.get();
            default -> Attributes.ATTACK_SPEED;
        };
    }

    /** Pone el daño base de la tabla en lugar del que trae el mod. Va antes que todo lo demás (calidad, afijos, gemas). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void danoBase(ItemAttributeModifierEvent e) {
        if (e.getSlotType() != EquipmentSlot.MAINHAND || e.getItemStack().isEmpty()) return;
        Item it = e.getItemStack().getItem();
        Double g = danoGolpe.get(it);
        if (g != null) {
            e.removeAttribute(Attributes.ATTACK_DAMAGE);
            // el jugador ya pega 1 sin arma: el arma suma el resto
            e.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(UUID_BASE_DANO, "Trascendencia daño base", g - 1, Operation.ADDITION));
        }
        Double f = danoFlecha.get(it);
        if (f != null) {
            Attribute flecha = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("attributeslib", "arrow_damage"));
            if (flecha != null) e.addModifier(flecha, new AttributeModifier(UUID_BASE_FLECHA, "Trascendencia daño base", f / FLECHA_VANILLA - 1, Operation.MULTIPLY_TOTAL));
        }
    }

    @SubscribeEvent
    public void atributos(ItemAttributeModifierEvent e) {
        if (e.getSlotType() != EquipmentSlot.MAINHAND || !tiene(e.getItemStack())) return;
        ItemStack s = e.getItemStack();
        double m = dano(puntos(s)) - 1;
        if (m != 0) {
            e.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(UUID_DANO, "Trascendencia calidad", m, Operation.MULTIPLY_TOTAL));
            Attribute flecha = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("attributeslib", "arrow_damage"));
            if (flecha != null) e.addModifier(flecha, new AttributeModifier(UUID_FLECHA, "Trascendencia calidad", m, Operation.MULTIPLY_TOTAL));
        }
        ListTag list = s.getTag().getList(EXTRA, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            int k = t.getInt("s");
            if (k < 0 || k > 4) continue;
            UUID id = new UUID(UUID_EXTRA.getMostSignificantBits(), UUID_EXTRA.getLeastSignificantBits() + k);
            Operation op = k == 4 ? Operation.MULTIPLY_TOTAL : Operation.ADDITION;
            e.addModifier(extraAttr(k), new AttributeModifier(id, "Trascendencia calidad extra", t.getDouble("v"), op));
        }
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent e) {
        if (!tiene(e.getItemStack())) return;
        int p = puntos(e.getItemStack()), n = nivel(p);
        Component c = Component.translatable("trascendencia.calidad", Component.translatable("trascendencia.calidad." + NOMBRES[n]), p).withStyle(COLORES[n]);
        List<Component> tip = e.getToolTip();
        tip.add(Math.min(1, tip.size()), c);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void drops(LivingDropsEvent e) {
        RandomSource r = e.getEntity().getRandom();
        for (ItemEntity ie : e.getDrops())
            tirarSiFalta(ie.getItem(), r);
    }

    @SubscribeEvent
    public void fabricada(ItemCraftedEvent e) {
        ItemStack s = e.getCrafting();
        if (esArma(s) && !tiene(s)) {
            RandomSource r = e.getEntity().getRandom();
            poner(s, 60 + r.nextInt(20), r);
        }
    }
}
