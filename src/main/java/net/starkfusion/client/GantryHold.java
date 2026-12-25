package net.starkfusion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.SuitGantryBlock;
import net.starkfusion.block.SuitGantryBlockEntity;

/**
 * Holds the player's feet still while the arms of an assembly platform work on them. The keys still reach the server, which
 * lets go when they mean it, and the camera is always free.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
public final class GantryHold {
    private GantryHold() {
    }

    /** The player's own input, except that the keys do not move them. */
    private static final class StandingStill extends ClientInput {
        private final ClientInput own;

        private StandingStill(ClientInput own) {
            this.own = own;
            keyPresses = own.keyPresses;
        }

        @Override
        public void tick() {
            own.tick();
            keyPresses = own.keyPresses;
            moveVector = Vec2.ZERO;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        boolean held = isHeld(player);
        if (player.input instanceof StandingStill still) {
            if (!held) {
                player.input = still.own;
            }
        } else if (held) {
            player.input = new StandingStill(player.input);
        }
    }

    private static boolean isHeld(LocalPlayer player) {
        SuitGantryBlockEntity gantry = SuitGantryBlock.controller(player.level(), player.blockPosition());
        return gantry != null && gantry.isHolding(player) && gantry.motion() != null
            && gantry.motion().isWorking(player.level().getGameTime());
    }
}
