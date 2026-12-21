package dev.shadowsoffire.apotheosis.adventure.client;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public class GemModel implements BakedModel {
    private final BakedModel original;
    private final ItemOverrides overrides;

    @SuppressWarnings("deprecation")
    public GemModel(BakedModel original, ModelBakery loader) {
        this.original = original;
        this.overrides = new ItemOverrides(){
            @Override
            public BakedModel resolve(BakedModel original, ItemStack stack, @Nullable ClientLevel world, @Nullable LivingEntity entity, int seed) {
                BakedModel specific = GemModel.this.resolve(original, stack, world, entity, seed);
                return specific == original ? specific : specific.getOverrides().resolve(specific, stack, world, entity, seed);
            }
        };
    }

    public BakedModel resolve(BakedModel original, ItemStack stack, @Nullable ClientLevel world, @Nullable LivingEntity entity, int seed) {
        DynamicHolder<Gem> gem = GemItem.getGem(stack);
        if (gem.isBound()) {
            ModelManager models = Minecraft.getInstance().getModelManager();
            // Trascendencia: un modelo por calidad (gems/<gema>/<rareza>), si existe
            DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
            if (rarity.isBound()) {
                BakedModel byQuality = models.getModel(new ResourceLocation(Apotheosis.MODID, "item/gems/" + gem.getId().getPath() + "/" + rarity.getId().getPath()));
                if (byQuality != models.getMissingModel()) return byQuality;
            }
            BakedModel plain = models.getModel(new ResourceLocation(Apotheosis.MODID, "item/gems/" + gem.getId().getPath()));
            // una gema sin modelo propio usa el modelo base en vez de la textura que falta
            return plain != models.getMissingModel() ? plain : original;
        }
        return original;
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.overrides;
    }

    @Override
    @Deprecated
    public List<BakedQuad> getQuads(BlockState pState, Direction pDirection, RandomSource pRandom) {
        return this.original.getQuads(pState, pDirection, pRandom);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return this.original.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return this.original.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return this.original.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return this.original.isCustomRenderer();
    }

    @Override
    @Deprecated
    public TextureAtlasSprite getParticleIcon() {
        return this.original.getParticleIcon();
    }

    @Override
    @Deprecated
    public ItemTransforms getTransforms() {
        return this.original.getTransforms();
    }
}
