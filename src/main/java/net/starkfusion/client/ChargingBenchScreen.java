package net.starkfusion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.ChargingBenchBlockEntity;
import net.starkfusion.block.ChargingBenchMenu;
import net.starkfusion.block.SFBlocks;

/** Minimal bench screen drawn with plain fills (no texture): panel, slot frames and a vertical FE bar. */
public class ChargingBenchScreen extends AbstractContainerScreen<ChargingBenchMenu> {
    private static final int BAR_X = 134;
    private static final int BAR_Y = 20;
    private static final int BAR_W = 12;
    private static final int BAR_H = 52;

    public ChargingBenchScreen(ChargingBenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        graphics.fill(x + ChargingBenchMenu.SLOT_X - 1, y + ChargingBenchMenu.SLOT_Y - 1,
            x + ChargingBenchMenu.SLOT_X + 17, y + ChargingBenchMenu.SLOT_Y + 17, 0xFF373737);
        for (net.minecraft.world.inventory.Slot slot : menu.slots.subList(1, menu.slots.size())) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF8B8B8B);
        }
        graphics.fill(x + BAR_X - 1, y + BAR_Y - 1, x + BAR_X + BAR_W + 1, y + BAR_Y + BAR_H + 1, 0xFF373737);
        int filled = (int) ((long) BAR_H * menu.energy() / ChargingBenchBlockEntity.BUFFER_CAPACITY);
        graphics.fill(x + BAR_X, y + BAR_Y + BAR_H - filled, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFFD12B2B);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W
            && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            graphics.setTooltipForNextFrame(Component.literal(menu.energy() + " / "
                + ChargingBenchBlockEntity.BUFFER_CAPACITY + " FE"), mouseX, mouseY);
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(SFBlocks.CHARGING_BENCH_MENU.get(), ChargingBenchScreen::new);
        }
    }
}
