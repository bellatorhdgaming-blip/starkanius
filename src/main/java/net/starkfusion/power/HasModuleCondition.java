package net.starkfusion.power;

import java.util.Arrays;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitModules;
import net.starkfusion.logic.SuitModule;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.documentation.SettingType;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/**
 * Palladium condition {@code stark_fusion:has_module}: the worn chestplate has {@code module} installed and the reactor
 * powering the entity is at least the module's minimum tier. The module power locks each ability behind it.
 */
public record HasModuleCondition(SuitModule module) implements Condition {
    public static final MapCodec<HasModuleCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SuitModules.MODULE_CODEC.fieldOf("module").forGetter(HasModuleCondition::module)
    ).apply(i, HasModuleCondition::new));

    @Override
    public boolean test(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        if (entity == null) {
            return false;
        }
        SuitModules installed = entity.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_MODULES.get());
        return installed != null && installed.has(module)
            && module.runsOn(ReactorResolver.resolve(entity).data().tier());
    }

    @Override
    public ConditionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.HAS_MODULE.get();
    }

    public static class Serializer extends ConditionSerializer<HasModuleCondition> {
        @Override
        public MapCodec<HasModuleCondition> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Condition, HasModuleCondition> builder, HolderLookup.Provider provider) {
            builder.setName("Has Module")
                .setDescription("True when the worn chestplate has the module installed and the reactor is strong enough to run it.")
                .add("module", SettingType.enumList(Arrays.stream(SuitModule.values()).map(SuitModule::getSerializedName).toList()),
                    "The suit module.")
                .addExampleObject(new HasModuleCondition(SuitModule.REPULSOR));
        }
    }
}
