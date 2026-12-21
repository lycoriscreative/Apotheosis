package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.trascendencia.TrascendenciaObjects.Element;
import dev.shadowsoffire.attributeslib.api.ALObjects;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Subestadísticas de las gemas, al estilo de los artefactos: de 0 a 4 por gema según su calidad,
 * cada una plana o en %, nunca la misma que la principal. Se tiran cuando se crea la gema
 * y se guardan en la gema misma. El rango R todavía no existe en los ítems, así que vale 1.
 */
public final class Substats {

    private Substats() {}

    public static final String TAG = "trascendencia_subs";

    /** Una subestadística posible: sus atributos en plano y en %, y el valor máximo de una tirada. */
    public static record Def(String id, List<Supplier<Attribute>> flatAttrs, double flatMax, Operation flatOp,
        List<Supplier<Attribute>> pctAttrs, double pctMax, Operation pctOp) {

        boolean hasFlat() {
            return !this.flatAttrs.isEmpty() && this.flatMax > 0;
        }

        boolean hasPct() {
            return !this.pctAttrs.isEmpty() && this.pctMax > 0;
        }
    }

    @SafeVarargs
    private static List<Supplier<Attribute>> of(Supplier<Attribute>... a) {
        return List.of(a);
    }

    private static List<Supplier<Attribute>> elements(boolean resistance) {
        List<Supplier<Attribute>> list = new ArrayList<>();
        for (Element el : Element.values()) {
            if (el == Element.PRIMORDIAL) continue;
            list.add(resistance ? el.resistance::get : el.damage::get);
        }
        return list;
    }

    // Mana y reducción de enfriamiento se suman cuando exista el sistema de mana.
    public static final List<Def> DEFS = List.of(
        new Def("health", of(() -> Attributes.MAX_HEALTH), 10, Operation.ADDITION, of(() -> Attributes.MAX_HEALTH), 0.04, Operation.MULTIPLY_TOTAL),
        new Def("defense", of(() -> Attributes.ARMOR), 2, Operation.ADDITION, of(() -> Attributes.ARMOR), 0.05, Operation.MULTIPLY_TOTAL),
        new Def("damage", of(() -> Attributes.ATTACK_DAMAGE), 1.5, Operation.ADDITION, of(() -> Attributes.ATTACK_DAMAGE), 0.04, Operation.MULTIPLY_TOTAL),
        new Def("armor_pierce", of(ALObjects.Attributes.ARMOR_PIERCE::get), 1, Operation.ADDITION, of(ALObjects.Attributes.ARMOR_SHRED::get), 0.03, Operation.ADDITION),
        new Def("crit_chance", List.of(), 0, Operation.ADDITION, of(ALObjects.Attributes.CRIT_CHANCE::get), 0.025, Operation.ADDITION),
        new Def("crit_damage", List.of(), 0, Operation.ADDITION, of(ALObjects.Attributes.CRIT_DAMAGE::get), 0.05, Operation.ADDITION),
        new Def("elemental_damage", List.of(), 0, Operation.ADDITION, elements(false), 0.04, Operation.ADDITION),
        new Def("elemental_resistance", List.of(), 0, Operation.ADDITION, elements(true), 0.03, Operation.ADDITION),
        new Def("attack_speed", List.of(), 0, Operation.ADDITION, of(() -> Attributes.ATTACK_SPEED), 0.03, Operation.MULTIPLY_TOTAL),
        new Def("life_steal", List.of(), 0, Operation.ADDITION, of(ALObjects.Attributes.LIFE_STEAL::get), 0.01, Operation.ADDITION),
        new Def("dodge", List.of(), 0, Operation.ADDITION, of(ALObjects.Attributes.DODGE_CHANCE::get), 0.015, Operation.ADDITION),
        new Def("healing", List.of(), 0, Operation.ADDITION, of(ALObjects.Attributes.HEALING_RECEIVED::get), 0.03, Operation.ADDITION));

    /** Subestadísticas que no salen en cada gema porque repiten su principal. */
    private static final Map<String, Set<String>> EXCLUDED = Map.ofEntries(
        Map.entry("granate_de_hierro", Set.of("damage")),
        Map.entry("rubi_igneo", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("zafiro_glacial", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("topacio_de_tormenta", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("jade_venenoso", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("cuarzo_cefiro", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("onix_del_abismo", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("ambar_solar", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("iolita_arcana", Set.of("elemental_damage", "elemental_resistance")),
        Map.entry("opalo_del_acecho", Set.of("crit_chance", "dodge")),
        Map.entry("agata_del_eco", Set.of("crit_damage")),
        Map.entry("heliotropo_sangriento", Set.of("life_steal", "healing")),
        Map.entry("espinela_de_la_sed_eterna", Set.of("life_steal")),
        Map.entry("cuarzo_del_pulso", Set.of("attack_speed")),
        Map.entry("granate_vital", Set.of("health")));

    /** Las exóticas no llevan subestadísticas. */
    private static final Set<String> NONE = Set.of("corazon_de_exomateria", "ojo_del_vacio", "semilla_de_estrella");

    public static Def byId(String id) {
        for (Def d : DEFS)
            if (d.id().equals(id)) return d;
        return null;
    }

    /** Cuántas salen al crear la gema y desde qué % del máximo tira cada una, por calidad. */
    private static int count(int ord, RandomSource rand) {
        return switch (ord) {
            case 0 -> 0;
            case 1 -> 1;
            case 2 -> 1 + rand.nextInt(2);
            case 3 -> 2;
            case 4 -> 3;
            default -> 3 + rand.nextInt(2);
        };
    }

    private static double minRoll(int ord) {
        return ord >= 5 ? 0.9 : ord == 4 ? 0.8 : 0.7;
    }

    /** Tira las subestadísticas de una gema recién creada. No hace nada si ya tiene. */
    public static void roll(ItemStack gemStack, Gem gem, LootRarity rarity, RandomSource rand) {
        if (!gem.getId().getNamespace().equals("apotheosis") || !gem.getId().getPath().startsWith("trascendencia/")) return;
        CompoundTag tag = gemStack.getOrCreateTag();
        if (tag.contains(TAG)) return;
        String gid = gem.getId().getPath().substring("trascendencia/".length());
        ListTag list = new ListTag();
        if (!NONE.contains(gid)) {
            Set<String> excluded = EXCLUDED.getOrDefault(gid, Set.of());
            List<Def> pool = new ArrayList<>();
            for (Def d : DEFS)
                if (!excluded.contains(d.id())) pool.add(d);
            int n = Math.min(count(rarity.ordinal(), rand), pool.size());
            for (int i = 0; i < n; i++) {
                Def d = pool.remove(rand.nextInt(pool.size()));
                boolean flat = d.hasFlat() && (!d.hasPct() || rand.nextBoolean());
                double max = flat ? d.flatMax() : d.pctMax();
                double min = minRoll(rarity.ordinal());
                double value = max * (min + rand.nextDouble() * (1 - min));
                CompoundTag s = new CompoundTag();
                s.putString("id", d.id());
                s.putBoolean("flat", flat);
                s.putDouble("value", value);
                s.putUUID("uuid", UUID.randomUUID());
                list.add(s);
            }
        }
        tag.put(TAG, list);
    }

    public static record Rolled(Def def, boolean flat, double value, UUID uuid) {}

    public static List<Rolled> read(ItemStack gemStack) {
        List<Rolled> out = new ArrayList<>();
        CompoundTag tag = gemStack.getTag();
        if (tag == null || !tag.contains(TAG)) return out;
        for (Tag t : tag.getList(TAG, Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) t;
            Def d = byId(s.getString("id"));
            if (d == null || !s.hasUUID("uuid")) continue;
            out.add(new Rolled(d, s.getBoolean("flat"), s.getDouble("value"), s.getUUID("uuid")));
        }
        return out;
    }

    /** Suma las subestadísticas de una gema engastada a los atributos del ítem. */
    public static void addModifiers(ItemStack gemStack, BiConsumer<Attribute, AttributeModifier> map) {
        for (Rolled r : read(gemStack)) {
            List<Supplier<Attribute>> attrs = r.flat() ? r.def().flatAttrs() : r.def().pctAttrs();
            Operation op = r.flat() ? r.def().flatOp() : r.def().pctOp();
            for (int i = 0; i < attrs.size(); i++) {
                // un UUID distinto por atributo, estable a partir del guardado
                UUID id = i == 0 ? r.uuid() : new UUID(r.uuid().getMostSignificantBits(), r.uuid().getLeastSignificantBits() + i);
                map.accept(attrs.get(i).get(), new AttributeModifier(id, "Gema: " + r.def().id(), r.value(), op));
            }
        }
    }

    public static List<UUID> uuids(ItemStack gemStack) {
        List<UUID> ids = new ArrayList<>();
        for (Rolled r : read(gemStack)) {
            int n = (r.flat() ? r.def().flatAttrs() : r.def().pctAttrs()).size();
            for (int i = 0; i < n; i++)
                ids.add(i == 0 ? r.uuid() : new UUID(r.uuid().getMostSignificantBits(), r.uuid().getLeastSignificantBits() + i));
        }
        return ids;
    }

    /** Texto de cada subestadística, por ejemplo "+3.2% vida" o "+8 de vida". */
    public static List<Component> describe(ItemStack gemStack) {
        List<Component> out = new ArrayList<>();
        for (Rolled r : read(gemStack)) {
            String v = r.flat() ? fmt(r.value()) : fmt(r.value() * 100);
            out.add(Component.translatable("substat.trascendencia." + r.def().id() + (r.flat() ? ".flat" : ".pct"), v).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    private static String fmt(double d) {
        return Math.abs(d - Math.rint(d)) < 0.05 ? String.valueOf((long) Math.rint(d)) : String.format("%.1f", d);
    }
}
