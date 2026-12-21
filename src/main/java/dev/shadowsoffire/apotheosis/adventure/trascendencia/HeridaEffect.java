package dev.shadowsoffire.apotheosis.adventure.trascendencia;

import dev.shadowsoffire.attributeslib.api.ALObjects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

/**
 * Efecto de la Hematita de la herida: el objetivo recibe 10% menos curación por nivel.
 * Nivel 1 = 10%, nivel 5 = 50%, que es el tope del diseño.
 */
public class HeridaEffect extends MobEffect {

    public HeridaEffect() {
        super(MobEffectCategory.HARMFUL, 0x7A1020);
        this.addAttributeModifier(ALObjects.Attributes.HEALING_RECEIVED.get(), "6f1c2a1e-3b0d-4c58-9e7a-2d4b8f1a9c33", -0.10, Operation.ADDITION);
    }

}
