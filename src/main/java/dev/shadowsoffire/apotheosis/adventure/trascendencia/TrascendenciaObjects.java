package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import java.util.ArrayList;
import java.util.List;

import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.Apotheosis.ModularDeferredHelper;
import dev.shadowsoffire.attributeslib.impl.PercentBasedAttribute;
import dev.shadowsoffire.placebo.registry.DeferredHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.registries.RegistryObject;

/**
 * Atributos, efectos y tipos de daño propios de Trascendencia.
 * Los elementos dan daño extra como % del golpe y cada uno tiene su resistencia.
 */
public class TrascendenciaObjects {

    static final DeferredHelper R = ModularDeferredHelper.create(() -> Apotheosis.enableAdventure);

    public static enum Element {
        FIRE("fire"),
        ICE("ice"),
        LIGHTNING("lightning"),
        POISON("poison"),
        WIND("wind"),
        DARKNESS("darkness"),
        LIGHT("light"),
        PRIMORDIAL("primordial"),
        ARCANE("arcane");

        public final String id;
        public final RegistryObject<Attribute> damage;
        public final RegistryObject<Attribute> resistance;
        public final ResourceKey<DamageType> type;

        Element(String id) {
            this.id = id;
            this.damage = percent(id + "_damage", 0, 10);
            this.resistance = percent(id + "_resistance", 0, 0.8);
            this.type = ResourceKey.create(Registries.DAMAGE_TYPE, Apotheosis.loc("element_" + id));
        }

        /** Elementos que el Diamante espejo devuelve. */
        public boolean isElemental() {
            return this != PRIMORDIAL && this != ARCANE && this != DARKNESS;
        }
    }

    public static final RegistryObject<Attribute> PHYSICAL_RESISTANCE = percent("physical_resistance", 0, 0.8);
    public static final RegistryObject<Attribute> OMNIVAMP = percent("omnivamp", 0, 1);
    public static final RegistryObject<Attribute> MARKED_DAMAGE = percent("marked_damage", 0, 10);
    public static final RegistryObject<Attribute> REFLECT_PHYSICAL = percent("reflect_physical", 0, 0.5);
    public static final RegistryObject<Attribute> REFLECT_ELEMENTAL = percent("reflect_elemental", 0, 0.5);
    public static final RegistryObject<Attribute> REFLECT_MAGIC = percent("reflect_magic", 0, 0.5);
    public static final RegistryObject<Attribute> ELEMENT_PIERCE = percent("element_pierce", 0, 1);
    public static final RegistryObject<Attribute> DAMAGE_TO_SHIELD = percent("damage_to_shield", 0, 0.5);

    /** Herida abierta: 10% menos curación por nivel, hasta 50% en el nivel 5. */
    public static final RegistryObject<HeridaEffect> HERIDA = R.effect("herida", HeridaEffect::new);

    private static RegistryObject<Attribute> percent(String name, double def, double max) {
        return R.attribute(name, () -> new PercentBasedAttribute("apotheosis:" + name, def, 0, max).setSyncable(true));
    }

    public static List<RegistryObject<Attribute>> allAttributes() {
        List<RegistryObject<Attribute>> list = new ArrayList<>();
        for (Element e : Element.values()) {
            list.add(e.damage);
            list.add(e.resistance);
        }
        list.add(PHYSICAL_RESISTANCE);
        list.add(OMNIVAMP);
        list.add(MARKED_DAMAGE);
        list.add(REFLECT_PHYSICAL);
        list.add(REFLECT_ELEMENTAL);
        list.add(REFLECT_MAGIC);
        list.add(ELEMENT_PIERCE);
        list.add(DAMAGE_TO_SHIELD);
        return list;
    }

    /** Pone los atributos nuevos en todas las criaturas, como hace Apothic Attributes. */
    public static void applyAttribs(EntityAttributeModificationEvent e) {
        for (EntityType<? extends LivingEntity> type : e.getTypes()) {
            for (RegistryObject<Attribute> a : allAttributes()) {
                if (!e.has(type, a.get())) e.add(type, a.get());
            }
        }
    }

    /** Fuerza la carga de la clase durante la construcción del mod. */
    public static void bootstrap() {
        Element.values();
    }

}
