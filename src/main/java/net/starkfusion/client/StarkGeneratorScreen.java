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
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.StarkGeneratorBlockEntity;
import net.starkfusion.block.StarkGeneratorMenu;

/** Minimal generator screen drawn with plain fills: panel, slot frames, a flame bar over the fuel slot and a vertical FE bar. */
public class StarkGeneratorScreen extends AbstractContainerScreen<StarkGeneratorMenu> {
    private static final int BAR_X = 134;
    private static final int BAR_Y = 20;
    private static final int BAR_W = 12;
    private static final int BAR_H = 52;
    private static final int FLAME_X = StarkGeneratorMenu.SLOT_X + 2;
    private static final int FLAME_Y = StarkGeneratorMenu.SLOT_Y - 20;
    private static final int FLAME_W = 12;
    private static final int FLAME_H = 14;

    public StarkGeneratorScreen(StarkGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        for (net.minecraft.world.inventory.Slot slot : menu.slots) {
            int color = slot.index == 0 ? 0xFF373737 : 0xFF8B8B8B;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, color);
        }
        graphics.fill(x + FLAME_X, y + FLAME_Y, x + FLAME_X + FLAME_W, y + FLAME_Y + FLAME_H, 0xFF373737);
        int left = menu.burnTotal() <= 0 ? 0 : (int) ((long) FLAME_H * menu.burnTime() / menu.burnTotal());
        graphics.fill(x + FLAME_X, y + FLAME_Y + FLAME_H - left, x + FLAME_X + FLAME_W, y + FLAME_Y + FLAME_H, 0xFFE8821C);
        graphics.fill(x + BAR_X - 1, y + BAR_Y - 1, x + BAR_X + BAR_W + 1, y + BAR_Y + BAR_H + 1, 0xFF373737);
        int filled = (int) ((long) BAR_H * menu.energy() / StarkGeneratorBlockEntity.BUFFER_CAPACITY);
        graphics.fill(x + BAR_X, y + BAR_Y + BAR_H - filled, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFFD12B2B);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W
            && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            graphics.setTooltipForNextFrame(Component.literal(menu.energy() + " / "
                + StarkGeneratorBlockEntity.BUFFER_CAPACITY + " FE"), mouseX, mouseY);
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(SFBlocks.STARK_GENERATOR_MENU.get(), StarkGeneratorScreen::new);
        }
    }
}
