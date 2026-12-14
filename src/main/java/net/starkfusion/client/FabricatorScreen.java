package net.starkfusion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.FabricatorMenu;
import net.starkfusion.block.SFBlocks;

/** Fabricator screen drawn with plain fills: panel, slot frames, a progress arrow towards the output and a vertical FE bar. */
public class FabricatorScreen extends AbstractContainerScreen<FabricatorMenu> {
    private static final int BAR_X = 152;
    private static final int BAR_Y = 17;
    private static final int BAR_W = 12;
    private static final int BAR_H = 52;
    private static final int ARROW_X = 90;
    private static final int ARROW_Y = 39;
    private static final int ARROW_W = 28;
    private static final int ARROW_H = 8;

    public FabricatorScreen(FabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            int color = slot.index == FabricatorBlockEntity.OUTPUT_SLOT ? 0xFF373737 : 0xFF8B8B8B;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, color);
        }
        graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + ARROW_W, y + ARROW_Y + ARROW_H, 0xFF373737);
        int done = menu.total() <= 0 ? 0 : (int) ((long) ARROW_W * menu.progress() / menu.total());
        graphics.fill(x + ARROW_X, y + ARROW_Y, x + ARROW_X + done, y + ARROW_Y + ARROW_H, 0xFF2B9ED1);
        graphics.fill(x + BAR_X - 1, y + BAR_Y - 1, x + BAR_X + BAR_W + 1, y + BAR_Y + BAR_H + 1, 0xFF373737);
        int filled = (int) ((long) BAR_H * menu.energy() / FabricatorBlockEntity.BUFFER_CAPACITY);
        graphics.fill(x + BAR_X, y + BAR_Y + BAR_H - filled, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFFD12B2B);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W
            && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            graphics.setTooltipForNextFrame(Component.literal(menu.energy() + " / "
                + FabricatorBlockEntity.BUFFER_CAPACITY + " FE"), mouseX, mouseY);
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(SFBlocks.FABRICATOR_MENU.get(), FabricatorScreen::new);
        }
    }
}
