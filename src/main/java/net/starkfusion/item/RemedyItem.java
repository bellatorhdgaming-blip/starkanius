package net.starkfusion.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.starkfusion.effect.ToxicityEffects;

/** A drink or tablet that relieves palladium poisoning. It never cures while a palladium reactor is implanted. */
public class RemedyItem extends Item {
    private final double amount;
    private final int chlorophyllTicks;

    public RemedyItem(Properties properties, double amount, int chlorophyllTicks) {
        super(properties);
        this.amount = amount;
        this.chlorophyllTicks = chlorophyllTicks;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel) {
            ToxicityEffects.applyRemedy(player, amount, chlorophyllTicks);
            player.getItemInHand(hand).consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
