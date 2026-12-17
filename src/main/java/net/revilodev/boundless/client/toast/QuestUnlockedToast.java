package net.revilodev.boundless.client.toast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;

public final class QuestUnlockedToast implements Toast {
    // quest unlock toast texture
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_toast.png");
    private final Component title;
    private final Component subtitle;
    private final Item icon;

    public QuestUnlockedToast(Component title, Component subtitle, Item icon) {
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
    }

    // show the default unlock toast
    public static void show(String questName, Item icon) {
        if (!Config.enableQuestToasts()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        mc.getToasts().addToast(new QuestUnlockedToast(
                Component.translatable("toast.boundless.quest_unlocked"),
                Component.literal(questName),
                icon
        ));
    }

    public static void showCustom(String title, String description, String iconId) {
        if (!Config.enableQuestToasts()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        Item icon = null;
        try {
            if (iconId != null && !iconId.isBlank()) {
                icon = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(iconId)).orElse(null);
            }
        } catch (Exception ignored) {}
        mc.getToasts().addToast(new QuestUnlockedToast(
                Component.literal(title == null ? "" : title),
                Component.literal(description == null ? "" : description),
                icon
        ));
    }


    // draw the toast contents
    public Visibility render(GuiGraphics gg, ToastComponent component, long time) {
        Minecraft mc = Minecraft.getInstance();
        int availableWidth = Math.max(0, mc.getWindow().getGuiScaledWidth() - width());
        int availableHeight = Math.max(0, mc.getWindow().getGuiScaledHeight() - height());
        gg.pose().pushPose();
        gg.pose().translate(availableWidth * (Config.QUEST_TOAST_X.get() / 10000f - 1f),
                Math.min(availableHeight - gg.pose().last().pose().m31(), availableHeight * Config.QUEST_TOAST_Y.get() / 10000f), 0);
        gg.blit(TEXTURE, 0, 0, 0, 0, this.width(), this.height(), this.width(), this.height());
        if (icon != null) gg.renderItem(new ItemStack(icon), 6, 6);
        gg.drawString(Minecraft.getInstance().font, title, 30, 7, net.revilodev.boundless.client.GuiTextColors.color("toastTextColor", Config.guiColor(Config.QUEST_TOAST_TEXT_COLOR, 0x242424)), false);
        gg.drawString(Minecraft.getInstance().font, subtitle, 30, 18, 0x8f8f8f, false);
        gg.pose().popPose();
        return time >= 5000L ? Visibility.HIDE : Visibility.SHOW;
    }

    public int width() { return 160; }
    public int height() { return 32; }
}
