package dev.shadowsoffire.apotheosis.adventure.loot;

import com.mojang.serialization.Codec;

import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.adventure.trascendencia.Calidad;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/** Trascendencia: toda arma que sale de una tabla de botín (cofres, mobs, pesca) recibe una calidad al azar. */
public class CalidadLootModifier extends LootModifier {

    public static final Codec<CalidadLootModifier> CODEC = Codec.unit(CalidadLootModifier::new);

    protected CalidadLootModifier() {
        super(new LootItemCondition[0]);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext ctx) {
        if (!Apotheosis.enableAdventure) return generatedLoot;
        for (ItemStack s : generatedLoot)
            Calidad.tirarSiFalta(s, ctx.getRandom());
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
