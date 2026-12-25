package net.starkfusion.attachment;

import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Four worn pieces, remembered as the very stacks they are: damage, power and paint change a stack, but another helmet
 * is another stack, even one that looks the same.
 */
public record WornSuit(List<ItemStack> pieces) {
    public static final WornSuit NONE = new WornSuit(List.of());
    private static final List<EquipmentSlot> SLOTS =
        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    public static WornSuit of(LivingEntity entity) {
        return new WornSuit(SLOTS.stream().map(entity::getItemBySlot).toList());
    }

    public boolean isWornBy(LivingEntity entity) {
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i) != entity.getItemBySlot(SLOTS.get(i))) {
                return false;
            }
        }
        return !pieces.isEmpty();
    }
}
