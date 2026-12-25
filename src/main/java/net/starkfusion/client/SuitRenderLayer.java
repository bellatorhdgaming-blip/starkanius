package net.starkfusion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.threetag.palladium.client.animation.ModelAnimationDefinition;
import net.threetag.palladium.client.event.RegisterRenderLayerTypesEvent;
import net.threetag.palladium.client.model.DynamicModelLayer;
import net.threetag.palladium.client.renderer.RenderTypeFunction;
import net.threetag.palladium.client.renderer.RenderTypeRegistry;
import net.threetag.palladium.client.renderer.entity.layer.pack.DefaultPackRenderLayer;
import net.threetag.palladium.client.renderer.entity.layer.pack.PackRenderLayer;
import net.threetag.palladium.client.renderer.entity.layer.pack.PackRenderLayerProperties;
import net.threetag.palladium.client.renderer.entity.layer.pack.PackRenderLayerSerializer;
import net.threetag.palladium.client.texture.ClientTextureSources;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.entity.SkinTypedValue;
import net.threetag.palladium.logic.value.StaticValue;
import net.threetag.palladium.logic.value.Value;
import net.threetag.palladium.logic.value.holder.ColorValueHolder;
import net.threetag.palladium.texture.TextureSource;

/**
 * Palladium render layer {@code stark_fusion:suit}: {@code palladium:render_layer} with two sets of overrides.
 * {@code overrides} moves every plate and is only used while a suit-up is going on. The rest of the time the layer uses
 * {@code resting_overrides}, which has the mask alone. A suit has hundreds of expressions, too many to work out each frame
 * for every suit in sight when all they say is that nothing moves. {@code tools/textures/gen_suits.py} writes both.
 */
public final class SuitRenderLayer extends DefaultPackRenderLayer {
    private record Settings(SkinTypedValue<DynamicModelLayer> modelLayers, SkinTypedValue<TextureSource> textures,
                            RenderTypeFunction renderType, Value lightEmission, ColorValueHolder tint,
                            Optional<ModelAnimationDefinition> overrides, Optional<ModelAnimationDefinition> restingOverrides,
                            PackRenderLayerProperties properties) {
        DefaultPackRenderLayer moving() {
            return new DefaultPackRenderLayer(modelLayers, textures, renderType, lightEmission, tint, overrides.orElse(null), properties);
        }
    }

    public static final MapCodec<SuitRenderLayer> CODEC = RecordCodecBuilder.<Settings>mapCodec(i -> i.group(
        SkinTypedValue.codec(DynamicModelLayer.CODEC).fieldOf("model_layer").forGetter(Settings::modelLayers),
        SkinTypedValue.codec(ClientTextureSources.CODEC).fieldOf("texture").forGetter(Settings::textures),
        RenderTypeRegistry.CODEC.optionalFieldOf("render_type", RenderTypeRegistry.ENTITY_TRANSLUCENT).forGetter(Settings::renderType),
        Value.NUMBER_CODEC.optionalFieldOf("light_emission", new StaticValue(0)).forGetter(Settings::lightEmission),
        ColorValueHolder.CODEC.optionalFieldOf("tint", ColorValueHolder.WHITE).forGetter(Settings::tint),
        ModelAnimationDefinition.CODEC.optionalFieldOf("overrides").forGetter(Settings::overrides),
        ModelAnimationDefinition.CODEC.optionalFieldOf("resting_overrides").forGetter(Settings::restingOverrides),
        PackRenderLayerProperties.CODEC.forGetter(Settings::properties)
    ).apply(i, Settings::new)).xmap(SuitRenderLayer::new, layer -> layer.settings);

    private static final PackRenderLayerSerializer<SuitRenderLayer> SERIALIZER = new Serializer();

    private final Settings settings;
    /** The same layer with every plate moving. It has a model of its own, which is not made before it is needed. */
    private final DefaultPackRenderLayer moving;

    private SuitRenderLayer(Settings settings) {
        super(settings.modelLayers, settings.textures, settings.renderType, settings.lightEmission, settings.tint,
            settings.restingOverrides.orElse(null), settings.properties);
        this.settings = settings;
        this.moving = settings.moving();
    }

    /** The same question as {@code stark_fusion.suit_up} asks: without this data it is 1, and every plate is in place. */
    private static boolean isMoving(LayerState state) {
        Entity entity = state.getContext().getEntity();
        return entity != null && entity.getExistingDataOrNull(SFAttachments.SUIT_UP) != null;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, EntityModel<LivingEntityRenderState> parentModel,
                       LivingEntityRenderState state, LayerState layerState, int packedLight, float partialTick, float xRot, float yRot) {
        if (isMoving(layerState)) {
            moving.submit(poseStack, collector, parentModel, state, layerState, packedLight, partialTick, xRot, yRot);
        } else {
            super.submit(poseStack, collector, parentModel, state, layerState, packedLight, partialTick, xRot, yRot);
        }
    }

    @Override
    public void submitArm(PoseStack poseStack, SubmitNodeCollector collector, HumanoidArm arm, ModelPart armPart,
                          AvatarRenderer<?> playerRenderer, LayerState layerState, int packedLight) {
        if (isMoving(layerState)) {
            moving.submitArm(poseStack, collector, arm, armPart, playerRenderer, layerState, packedLight);
        } else {
            super.submitArm(poseStack, collector, arm, armPart, playerRenderer, layerState, packedLight);
        }
    }

    @Override
    public PackRenderLayerSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterRenderLayerTypesEvent event) {
            event.register(StarkFusion.id("suit"), SERIALIZER);
        }
    }

    private static final class Serializer extends PackRenderLayerSerializer<SuitRenderLayer> {
        @Override
        public MapCodec<SuitRenderLayer> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<PackRenderLayer<? extends PackRenderLayer.State>, SuitRenderLayer> builder,
                                     HolderLookup.Provider provider) {
            builder.setName("Suit Render Layer")
                .setDescription("palladium:render_layer for suits. \"overrides\" is only used while a suit goes on or comes off, "
                    + "\"resting_overrides\" the rest of the time.");
        }
    }
}
