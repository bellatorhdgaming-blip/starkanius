package net.starkfusion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.starkfusion.SFConfig;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.SuitGantryBlockEntity;
import net.starkfusion.logic.GantryArm;
import net.starkfusion.logic.GantryMotion;
import net.starkfusion.logic.SuitUpTimeline;
import org.jspecify.annotations.Nullable;

/** The four arms of the assembly platform and the suit it stores. The platform itself is an ordinary block model. */
public final class GantryRenderer implements BlockEntityRenderer<SuitGantryBlockEntity, GantryRenderer.State> {
    public static final Identifier MODEL = StarkFusion.id("suit_gantry_arm");
    private static final RenderType TEXTURE = RenderTypes.entityCutout(StarkFusion.id("textures/entity/suit_gantry_arm.png"));
    private static final int ARMS = 4;
    private static final float PIXEL = 1.0F / 16.0F;
    /** Enough to take the tallest suit below the top of the platform. */
    private static final float SINK_DEPTH = 2.1F;

    private final EntityRenderDispatcher entities;
    private @Nullable Parts parts;

    public GantryRenderer(BlockEntityRendererProvider.Context context) {
        entities = context.entityRenderer();
    }

    /** What one frame needs. */
    public static final class State extends BlockEntityRenderState {
        private @Nullable GantryArm arm;
        private boolean working;
        private @Nullable EntityRenderState suit;
        private float sunk;
    }

    /** Each part has its joint at the origin and points along z. */
    private record Parts(ModelPart base, ModelPart upper, ModelPart fore, ModelPart tool, ModelPart light) {
        /** Palladium adds the models of a mod after the renderers are made, so they are first looked up when drawn. */
        private static Parts bake() {
            ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(new ModelLayerLocation(MODEL, "main"));
            return new Parts(root.getChild("base"), root.getChild("upper"), root.getChild("fore"), root.getChild("tool"), root.getChild("light"));
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SuitGantryBlockEntity gantry, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(gantry, state, partialTick, camera, breaking);
        state.arm = null;
        state.suit = null;
        if (gantry.getLevel() == null) {
            return;
        }
        long now = gantry.getLevel().getGameTime();
        GantryMotion motion = gantry.motion();
        if (motion != null && motion.isMoving(now)) {
            float position = motion.platePosition(now, partialTick);
            if (SFConfig.shortSuitUp()) {
                position = SuitUpTimeline.shortened(position, motion.puttingOn());
            }
            state.arm = GantryArm.pose(motion.raised(now, partialTick), position);
            state.working = motion.isWorking(now);
        }
        GantryDisplay display = GantryDisplay.of(gantry);
        if (display != null) {
            state.sunk = display.sunk(partialTick);
            if (state.sunk < 1.0F) {
                state.suit = entities.extractEntity(display.stand(), partialTick);
                state.suit.lightCoords = state.lightCoords;
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.suit != null) {
            entities.submit(state.suit, camera, 0.5, GantryArm.PLATFORM_HEIGHT * PIXEL - state.sunk * SINK_DEPTH, 0.5, pose, collector);
        }
        if (state.arm == null) {
            return;
        }
        if (parts == null) {
            parts = Parts.bake();
        }
        for (int i = 0; i < ARMS; i++) {
            pose.pushPose();
            pose.translate(0.5F, state.arm.lift() * PIXEL, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(90.0F * i));
            pose.translate(0.0F, 0.0F, -GantryArm.SHOULDER_RADIUS * PIXEL);
            draw(parts.base(), 0.0F, pose, collector, state.lightCoords);
            draw(parts.upper(), state.arm.upper(), pose, collector, state.lightCoords);
            advance(pose, state.arm.upper(), GantryArm.UPPER_LENGTH);
            draw(parts.fore(), state.arm.fore(), pose, collector, state.lightCoords);
            advance(pose, state.arm.fore(), GantryArm.FORE_LENGTH);
            draw(parts.tool(), state.arm.tool(), pose, collector, state.lightCoords);
            draw(parts.light(), state.arm.tool(), pose, collector, state.working ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords);
            pose.popPose();
        }
    }

    private static void advance(PoseStack pose, float angle, float length) {
        pose.translate(0.0F, (float) Math.sin(angle) * length * PIXEL, (float) Math.cos(angle) * length * PIXEL);
    }

    private static void draw(ModelPart part, float angle, PoseStack pose, SubmitNodeCollector collector, int light) {
        pose.pushPose();
        pose.mulPose(Axis.XP.rotation(-angle));
        // Models are upside down, as for entities.
        pose.scale(-1.0F, -1.0F, 1.0F);
        collector.submitModelPart(part, pose, TEXTURE, light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SuitGantryBlockEntity gantry) {
        return new AABB(gantry.getBlockPos()).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 2.0, 0.0);
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(SFBlocks.SUIT_GANTRY_ENTITY.get(), GantryRenderer::new);
        }
    }
}
