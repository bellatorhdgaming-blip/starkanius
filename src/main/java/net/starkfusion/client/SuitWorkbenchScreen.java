package net.starkfusion.client;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.SuitWorkbenchBlockEntity;
import net.starkfusion.block.SuitWorkbenchMenu;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ModuleBudget;
import net.starkfusion.logic.SuitModule;

/**
 * Suit workbench screen, drawn with plain fills. Left: the four suit slots, each with a next-style button and the
 * style's name. Right: the module slot with an install button, the budget «used/capacity» and the chestplate's modules
 * as icons with a remove button each. Bottom left: one paint button per channel with a swatch of the current colour.
 * Every button only sends its id; the server does the work.
 */
public class SuitWorkbenchScreen extends AbstractContainerScreen<SuitWorkbenchMenu> {
    private static final String KEY = "gui.stark_fusion.suit_workbench.";
    private static final int STYLE_BUTTON_X = 28;
    private static final int STYLE_NAME_X = 44;
    private static final int INSTALL_X = 118;
    private static final int BUDGET_Y = 40;
    private static final int LIST_X = 98;
    private static final int LIST_Y = 52;
    private static final int LIST_COLUMN = 36;
    private static final int LIST_ROW = 20;
    private static final int PAINT_X = 8;
    private static final int PAINT_Y = 100;
    private static final int PAINT_W = 26;
    private static final int PAINT_STEP = 28;
    private static final int SWATCH_H = 5;
    private static final String[] CHANNEL_KEYS = {"primary", "secondary", "glow"};
    private static final SuitPaint.Channel[] CHANNELS = {SuitPaint.Channel.PRIMARY, SuitPaint.Channel.SECONDARY, SuitPaint.Channel.GLOW};

    private final List<Button> removeButtons = new ArrayList<>();
    private final List<Button> styleButtons = new ArrayList<>();
    private final List<Button> paintButtons = new ArrayList<>();
    private Button installButton;

    public SuitWorkbenchScreen(SuitWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 222);
    }

    private void press(int id) {
        if (minecraft != null && minecraft.player != null && minecraft.gameMode != null
            && menu.clickMenuButton(minecraft.player, id)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private static int listX(int index) {
        return LIST_X + (index % 2) * LIST_COLUMN;
    }

    private static int listY(int index) {
        return LIST_Y + (index / 2) * LIST_ROW;
    }

    @Override
    protected void init() {
        super.init();
        removeButtons.clear();
        styleButtons.clear();
        paintButtons.clear();
        installButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "install"), b -> press(SuitWorkbenchMenu.INSTALL))
            .bounds(leftPos + INSTALL_X, topPos + SuitWorkbenchMenu.MODULE_Y - 1, 50, 18).build());
        for (int i = 0; i < SuitWorkbenchMenu.MAX_LISTED; i++) {
            int id = SuitWorkbenchMenu.REMOVE + i;
            removeButtons.add(addRenderableWidget(Button.builder(Component.literal("x"), b -> press(id))
                .bounds(leftPos + listX(i) + 18, topPos + listY(i) + 3, 10, 10).build()));
        }
        for (int i = 0; i < SuitWorkbenchBlockEntity.PIECE_SLOTS; i++) {
            int id = SuitWorkbenchMenu.STYLE + i;
            styleButtons.add(addRenderableWidget(Button.builder(Component.literal(">"), b -> press(id))
                .bounds(leftPos + STYLE_BUTTON_X, topPos + SuitWorkbenchMenu.PIECE_Y + i * SuitWorkbenchMenu.PIECE_STEP - 1, 12, 18)
                .tooltip(Tooltip.create(Component.translatable(KEY + "style.next"))).build()));
        }
        for (int i = 0; i < CHANNEL_KEYS.length; i++) {
            int id = SuitWorkbenchMenu.PAINT + i;
            paintButtons.add(addRenderableWidget(Button.builder(Component.translatable(KEY + "paint." + CHANNEL_KEYS[i] + ".short"), b -> press(id))
                .bounds(leftPos + PAINT_X + i * PAINT_STEP, topPos + PAINT_Y, PAINT_W, 14)
                .tooltip(Tooltip.create(Component.translatable(KEY + "paint." + CHANNEL_KEYS[i]))).build()));
        }
        updateButtons();
    }

    private void updateButtons() {
        if (installButton == null) {
            return;
        }
        List<SuitModule> modules = menu.modules();
        installButton.active = !menu.chest().isEmpty() && !menu.piece(SuitWorkbenchBlockEntity.MODULE).isEmpty();
        for (int i = 0; i < removeButtons.size(); i++) {
            Button button = removeButtons.get(i);
            button.visible = i < modules.size();
            if (button.visible) {
                button.setTooltip(Tooltip.create(Component.translatable(KEY + "remove", moduleStack(modules.get(i)).getHoverName())));
            }
        }
        for (int i = 0; i < styleButtons.size(); i++) {
            styleButtons.get(i).active = !menu.piece(i).isEmpty();
        }
        boolean anyPiece = !menu.paintReference().isEmpty();
        paintButtons.forEach(button -> button.active = anyPiece);
    }

    private static ItemStack moduleStack(SuitModule module) {
        return new ItemStack(SFItems.MODULES.get(module).get());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            int color = slot.index == SuitWorkbenchBlockEntity.MODULE ? 0xFF373737 : 0xFF8B8B8B;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, color);
        }
        List<SuitModule> modules = menu.modules();
        for (int i = 0; i < Math.min(modules.size(), SuitWorkbenchMenu.MAX_LISTED); i++) {
            graphics.fill(x + listX(i) - 1, y + listY(i) - 1, x + listX(i) + 17, y + listY(i) + 17, 0xFF8B8B8B);
        }
        for (int i = 0; i < CHANNELS.length; i++) {
            int left = x + PAINT_X + i * PAINT_STEP;
            int top = y + PAINT_Y + 15;
            graphics.fill(left, top, left + PAINT_W, top + SWATCH_H, 0xFF373737);
            OptionalInt paint = menu.paint(CHANNELS[i]);
            if (paint.isPresent()) {
                graphics.fill(left + 1, top + 1, left + PAINT_W - 1, top + SWATCH_H - 1, 0xFF000000 | paint.getAsInt());
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        super.extractLabels(graphics, xm, ym);
        for (int i = 0; i < SuitWorkbenchBlockEntity.PIECE_SLOTS; i++) {
            ItemStack piece = menu.piece(i);
            if (piece.isEmpty()) {
                continue;
            }
            Component name = SuitWorkbenchMenu.style(i, piece)
                .<Component>map(mark -> Component.translatableWithFallback(KEY + "style." + mark, mark))
                .orElseGet(() -> Component.translatable(KEY + "style.other"));
            graphics.text(font, name, STYLE_NAME_X, SuitWorkbenchMenu.PIECE_Y + i * SuitWorkbenchMenu.PIECE_STEP + 5, 0xFF404040, false);
        }
        if (!menu.chest().isEmpty()) {
            Component budget = Component.translatable(KEY + "budget",
                ModuleBudget.used(menu.modules()), menu.capacity());
            graphics.text(font, budget, LIST_X, BUDGET_Y, 0xFF404040, false);
        }
        List<SuitModule> modules = menu.modules();
        for (int i = 0; i < Math.min(modules.size(), SuitWorkbenchMenu.MAX_LISTED); i++) {
            graphics.item(moduleStack(modules.get(i)), listX(i), listY(i));
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        List<SuitModule> modules = menu.modules();
        for (int i = 0; i < Math.min(modules.size(), SuitWorkbenchMenu.MAX_LISTED); i++) {
            int left = leftPos + listX(i);
            int top = topPos + listY(i);
            if (mouseX >= left && mouseX < left + 16 && mouseY >= top && mouseY < top + 16) {
                graphics.setTooltipForNextFrame(moduleStack(modules.get(i)).getHoverName(), mouseX, mouseY);
            }
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(SFBlocks.SUIT_WORKBENCH_MENU.get(), SuitWorkbenchScreen::new);
        }
    }
}
