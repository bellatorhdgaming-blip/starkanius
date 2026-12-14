package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/**
 * Palladium condition {@code stark_fusion:on_backup_power}.
 * True when the chest suit battery has run out of stored energy but still has its emergency reserve.
 * Suit JSON uses it to switch to a glide flight type.
 */
public class OnBackupPowerCondition implements Condition {
    public static final OnBackupPowerCondition INSTANCE = new OnBackupPowerCondition();
    public static final MapCodec<OnBackupPowerCondition> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public boolean test(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        return entity != null && SuitPowerTicker.onBackupPower(entity);
    }

    @Override
    public ConditionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.ON_BACKUP_POWER.get();
    }

    public static class Serializer extends ConditionSerializer<OnBackupPowerCondition> {
        @Override
        public MapCodec<OnBackupPowerCondition> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Condition, OnBackupPowerCondition> builder, HolderLookup.Provider provider) {
            builder.setName("On Backup Power")
                .setDescription("True when the chest suit battery has run out of stored energy but still has its emergency reserve. Use it to switch to a glide flight type.")
                .addExampleObject(INSTANCE);
        }
    }
}
