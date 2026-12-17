package net.revilodev.boundless.client.screen;

import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class GuiPositioningScreen extends Screen {
    enum Target {
        BOOK("quest_button", 20, 20), PINNED("pinned_quest_toast", 106, 22), TOAST("quest_toast", 160, 32);

        final ResourceLocation texture;
        final int width;
        final int height;

        Target(String texture, int width, int height) {
            this.texture = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/" + texture + ".png");
            this.width = width;
            this.height = height;
        }
    }

    private final Screen parent;
    private final Target target;
    private final BiConsumer<Integer, Integer> save;
    private int x;
    private int y;
    private boolean dragging;
    private int dragX;
    private int dragY;

    GuiPositioningScreen(Screen parent, Target target, int x, int y, BiConsumer<Integer, Integer> save) {
        super(Component.translatable("ui.boundless.settings.position.title"));
        this.parent = parent;
        this.target = target;
        this.x = x;
        this.y = y;
        this.save = save;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("ui.boundless.settings.position.done"), button -> {
            save.accept(x, y);
            onClose();
        }).bounds(width / 2 - 30, height - 28, 60, 20).build());
    }

    private int left() { return (width - 176) / 2; }
    private int top() { return (height - 166) / 2; }
    private int nodeX() { return target == Target.BOOK ? left() + x : Math.round((width - target.width) * x / 10000f); }
    private int nodeY() { return target == Target.BOOK ? top() + y : Math.round((height - target.height) * y / 10000f); }

    @Override
    public void renderBackground(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fill(0, 0, width, height, 0xA0000000);
        if (target == Target.BOOK) {
            gg.blit(ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png"), left(), top(), 0, 0, 176, 166);
        }
        gg.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        gg.drawCenteredString(font, Component.translatable("ui.boundless.settings.position.subtitle"), width / 2, 24, 0xFFFFFF);
        gg.blit(target.texture, nodeX(), nodeY(), 0, 0, target.width, target.height, target.width, target.height);
        super.render(gg, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int left = nodeX();
        int top = nodeY();
        if (button != 0 || mouseX < left || mouseX >= left + target.width || mouseY < top || mouseY >= top + target.height) return false;
        dragging = true;
        dragX = (int) mouseX - left;
        dragY = (int) mouseY - top;
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!dragging || button != 0) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        int px = (int) mouseX - dragX;
        int py = (int) mouseY - dragY;
        x = target == Target.BOOK ? Mth.clamp(px - left(), 0, 156) : percent(px, width - target.width);
        y = target == Target.BOOK ? Mth.clamp(py - top(), 0, 146) : percent(py, height - target.height);
        return true;
    }

    private static int percent(int position, int available) {
        return Mth.clamp(Math.round(position * 10000f / Math.max(1, available)), 0, 10000);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
