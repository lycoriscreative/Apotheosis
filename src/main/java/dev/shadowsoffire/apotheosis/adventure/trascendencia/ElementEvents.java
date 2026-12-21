package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import java.util.List;

import dev.shadowsoffire.apotheosis.adventure.trascendencia.TrascendenciaObjects.Element;
import dev.shadowsoffire.attributeslib.AttributesLib;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Daño por elemento, resistencias, reflejo, omnivampirismo, marcas y escudo.
 * Los efectos al golpear de cada elemento son provisorios hasta que existan los 21 estados.
 */
public class ElementEvents {

    /** Evita que los golpes extra disparen más golpes extra. */
    private static boolean noRecurse = false;

    public static boolean isElement(DamageSource src) {
        for (Element el : Element.values()) {
            if (src.is(el.type)) return true;
        }
        return false;
    }

    private static Element elementOf(DamageSource src) {
        for (Element el : Element.values()) {
            if (src.is(el.type)) return el;
        }
        return null;
    }

    private static boolean isPhysical(DamageSource src) {
        return !isElement(src) && !src.is(DamageTypes.MAGIC) && !src.is(DamageTypes.INDIRECT_MAGIC) && !src.is(DamageTypes.WITHER)
            && !src.is(DamageTypeTags.IS_FIRE) && !src.is(DamageTypeTags.IS_EXPLOSION) && !src.is(DamageTypeTags.IS_FREEZING)
            && !src.is(DamageTypeTags.IS_LIGHTNING) && !src.is(DamageTypes.THORNS) && !isFromAttributesLib(src);
    }

    /** Los golpes extra de Apothic Attributes (fuego, frío, sangrado) no cuentan como físicos. */
    private static boolean isFromAttributesLib(DamageSource src) {
        return src.typeHolder().unwrapKey().map(k -> "attributeslib".equals(k.location().getNamespace())).orElse(false);
    }

    private static boolean isVanillaElemental(DamageSource src) {
        return src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypeTags.IS_FREEZING) || src.is(DamageTypeTags.IS_LIGHTNING);
    }

    private static boolean isMagic(DamageSource src) {
        return src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
    }

    private static double attr(LivingEntity e, Attribute a) {
        return e.getAttributes().hasAttribute(a) ? e.getAttributeValue(a) : 0;
    }

    private static DamageSource src(LivingEntity attacker, Element el) {
        Holder<DamageType> type = attacker.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(el.type);
        // Sin entidad directa: así Apothic no le suma sus golpes de fuego, frío ni robo de vida
        return new DamageSource(type, null, attacker);
    }

    /** Golpes extra de cada elemento, como % del golpe original. Melee y proyectiles. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void elementalHits(LivingAttackEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide || target.isDeadOrDying() || noRecurse) return;
        DamageSource source = e.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == target || !isPhysical(source)) return;
        boolean melee = source.getDirectEntity() == attacker;
        float strength = melee && attacker instanceof Player ? AttributesLib.localAtkStrength : 1F;
        if (strength < 0.55F) return;
        float base = e.getAmount() * strength;
        noRecurse = true;
        try {
            int time = target.invulnerableTime;
            for (Element el : Element.values()) {
                double pct = attr(attacker, el.damage.get());
                if (pct <= 0.001) continue;
                float dmg = (float) (base * pct);
                target.invulnerableTime = 0;
                target.hurt(src(attacker, el), dmg);
                onElementHit(el, attacker, target, dmg);
            }
            target.invulnerableTime = time;
        }
        finally {
            noRecurse = false;
        }
    }

    /** Efecto provisorio de cada elemento al golpear. */
    private static void onElementHit(Element el, LivingEntity attacker, LivingEntity target, float dmg) {
        switch (el) {
            case FIRE -> target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), 60));
            case ICE -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), attacker);
            case POISON -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), attacker);
            case WIND -> target.knockback(0.4, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
            case DARKNESS -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0), attacker);
            case LIGHT -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0), attacker);
            case LIGHTNING -> {
                // Salta a 2 enemigos cercanos con la mitad del daño
                List<LivingEntity> near = target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4),
                    o -> o != target && o != attacker && o.isAlive() && o instanceof Enemy);
                int n = 0;
                for (LivingEntity o : near) {
                    if (n++ >= 2) break;
                    int t = o.invulnerableTime;
                    o.invulnerableTime = 0;
                    o.hurt(src(attacker, el), dmg * 0.5F);
                    o.invulnerableTime = t;
                }
            }
            default -> {}
        }
    }

    /** Resistencias, daño a marcados y reflejo. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void resistAndReflect(LivingHurtEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide) return;
        DamageSource source = e.getSource();
        float amount = e.getAmount();
        LivingEntity attacker = source.getEntity() instanceof LivingEntity l && l != target ? l : null;

        // Daño a marcados (Selenita): golpe directo contra un objetivo que brilla
        if (attacker != null && source.getDirectEntity() == attacker && !isElement(source)) {
            double marked = attr(attacker, TrascendenciaObjects.MARKED_DAMAGE.get());
            if (marked > 0) {
                if (target.hasEffect(MobEffects.GLOWING)) amount *= 1 + marked;
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), attacker);
            }
        }

        // Resistencias
        double pierce = attacker == null ? 0 : attr(attacker, TrascendenciaObjects.ELEMENT_PIERCE.get());
        Element el = elementOf(source);
        double res = 0;
        if (el != null) res = attr(target, el.resistance.get());
        else if (isPhysical(source)) res = attr(target, TrascendenciaObjects.PHYSICAL_RESISTANCE.get());
        res = Math.min(0.8, Math.max(0, res - pierce));
        amount *= (float) (1 - res);
        e.setAmount(amount);

        // Reflejo: nunca devuelve espinas, para que no rebote para siempre
        if (attacker == null || source.is(DamageTypes.THORNS) || amount <= 0) return;
        double pct = 0;
        if (el == null && isPhysical(source)) pct = attr(target, TrascendenciaObjects.REFLECT_PHYSICAL.get());
        else if ((el != null && el.isElemental()) || isVanillaElemental(source)) pct = attr(target, TrascendenciaObjects.REFLECT_ELEMENTAL.get());
        if ((el == Element.ARCANE || (el == null && isMagic(source))) && el != Element.DARKNESS) {
            pct = Math.max(pct, attr(target, TrascendenciaObjects.REFLECT_MAGIC.get()));
        }
        if (pct > 0.001) {
            attacker.hurt(target.damageSources().thorns(target), (float) (amount * Math.min(0.5, pct)));
        }
    }

    /** Omnivampirismo del atacante y daño convertido en escudo del que recibe. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void afterDamage(LivingDamageEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide || e.getAmount() <= 0) return;
        Entity src = e.getSource().getEntity();
        if (src instanceof LivingEntity attacker && attacker != target) {
            double vamp = attr(attacker, TrascendenciaObjects.OMNIVAMP.get());
            if (vamp > 0) attacker.heal((float) (e.getAmount() * vamp));
        }
        double shield = attr(target, TrascendenciaObjects.DAMAGE_TO_SHIELD.get());
        if (shield > 0) {
            float cap = target.getMaxHealth() * 0.5F;
            target.setAbsorptionAmount(Math.min(cap, target.getAbsorptionAmount() + (float) (e.getAmount() * shield)));
        }
    }

}
