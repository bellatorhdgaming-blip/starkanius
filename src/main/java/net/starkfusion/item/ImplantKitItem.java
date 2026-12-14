package net.starkfusion.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.starkfusion.power.ReactorResolver;

/** Surgical kit. Use with a reactor in the other hand to implant it; sneak-use with no reactor to remove the implant. */
public class ImplantKitItem extends Item {
    /** Damage dealt by the operation. */
    public static final float OPERATION_DAMAGE = 4.0F;

    public ImplantKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        boolean hasImplant = !player.getData(net.starkfusion.attachment.SFAttachments.IMPLANT.get()).isEmpty();
        if (other.getItem() instanceof ArcReactorItem && !hasImplant) {
            if (level instanceof ServerLevel serverLevel) {
                ReactorResolver.setImplant(player, other);
                other.shrink(1);
                player.hurtServer(serverLevel, level.damageSources().generic(), OPERATION_DAMAGE);
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && other.isEmpty() && hasImplant) {
            if (level instanceof ServerLevel serverLevel) {
                ItemStack removed = ReactorResolver.removeImplant(player);
                if (!player.getInventory().add(removed)) {
                    player.drop(removed, false);
                }
                player.hurtServer(serverLevel, level.damageSources().generic(), OPERATION_DAMAGE);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
