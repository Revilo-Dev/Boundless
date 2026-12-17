package net.revilodev.boundless.client;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.compat.JeiCompat;
import net.revilodev.boundless.compat.LevelUpCompat;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.screen.QuestEditorScreen;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestTracker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@OnlyIn(Dist.CLIENT)
public final class QuestDetailsPanel extends AbstractWidget {

    // quest detail layout values
    private static final int LINE_ITEM_ROW = 22;
    private static final int BOTTOM_PADDING = 12;
    private static final int CONTENT_BOTTOM_MARGIN = 6;
    private static final int HEADER_HEIGHT = 19;
    private static final int DESC_CHAR_LIMIT = 180;
    private static final Pattern ITEM_ID_PATTERN = Pattern.compile("\\b[a-z0-9_.-]+:[a-z0-9_./-]+\\b");

    private static final ResourceLocation TEX_PIN =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/pin.png");
    private static final ResourceLocation TEX_PIN_HOVER =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/pin-hovered.png");
    private static final ResourceLocation TEX_UNPIN =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/unpin.png");
    private static final ResourceLocation TEX_UNPIN_HOVER =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/unpin-hovered.png");
    private static final ResourceLocation TEX_SCROLL =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/scroll-icon.png");
    private static final ResourceLocation TEX_EDIT =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/edit.png");
    private static final ResourceLocation TEX_EDIT_HOVER =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/edit-hover.png");
    private static final ResourceLocation TEX_COMPLETE =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/complete.png");
    private static final ResourceLocation TEX_REVERT =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/revert.png");
    private static final ResourceLocation TEX_REJECT =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject.png");
    private static final ResourceLocation TEX_REJECT_HOVER =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject_highlighted.png");
    private static final ResourceLocation TEX_REJECT_DISABLED =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject_disabled.png");
    private static final Map<ResourceLocation, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();
    // tag items reused by reward previews
    private static final Map<ResourceLocation, List<Item>> TAG_ITEM_CACHE = new HashMap<>();

    // active quest and panel widgets
    private final Minecraft mc = Minecraft.getInstance();
    private QuestData.Quest quest;

    private final BackButton back;
    private final CompleteButton complete;
    private final RejectButton reject;
    private final PinButton pin;
    private final EditButton edit;
    private final ScrollButton scroll;
    private final Runnable onBack;

    private float scrollY = 0f;
    private int measuredContentHeight = 0;

    private boolean descExpanded = false;
    private boolean hideBackButton = false;
    private LayoutCache layoutCache = LayoutCache.empty();
    private QuestMediaRenderer.RenderResult mediaRender = new QuestMediaRenderer.RenderResult(0, 0, 0, 0, 0, null);

    private static final Pattern DESCRIPTION_LINK = Pattern.compile("\\[([^\\]\\r\\n]+)]\\((https?://[^)\\s]+)\\)");
    private final List<DepClickRegion> depRegions = new ArrayList<>();
    private final List<DepClickRegion> descriptionLinks = new ArrayList<>();
    private final List<ItemClickRegion> itemRegions = new ArrayList<>();
    private final Map<String, EditBox> inputBoxes = new HashMap<>();

    // parse ids without throwing into callers
    private static ResourceLocation safeParse(String id) {
        return id == null || id.isBlank() ? null : ResourceLocation.tryParse(id);
    }

    // resolve item ids used by quest icons and tooltips
    private static Item resolveItem(String id) {
        ResourceLocation rl = safeParse(id);
        return rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
    }

    // cycle through accepted target ids for mixed targets
    private String cycledAcceptedId(QuestData.Target target) {
        if (target == null) return "";
        List<String> accepted = target.acceptedIdsOrLegacy();
        if (accepted.isEmpty()) return "";
        int index = accepted.size() == 1 ? 0 : (int) ((Util.getMillis() / 1200L) % accepted.size());
        return accepted.get(index);
    }

    // cycle through accepted reward ids for mixed rewards
    private String cycledAcceptedRewardId(QuestData.RewardEntry reward) {
        if (reward == null) return "";
        List<String> accepted = reward.acceptedItemsOrLegacy();
        if (accepted.isEmpty()) return "";
        int index = accepted.size() == 1 ? 0 : (int) ((Util.getMillis() / 1200L) % accepted.size());
        return accepted.get(index);
    }

    // build the accepted target tooltip lines
    private List<Component> acceptedEntriesTooltip(QuestData.Target target) {
        List<Component> lines = new ArrayList<>();
        if (target == null) return lines;
        List<String> accepted = target.acceptedIdsOrLegacy();
        if (accepted.isEmpty()) return lines;
        Component label = target.isSubmit()
                ? Component.translatable("ui.boundless.questbook.submit")
                : target.isEntity()
                ? Component.translatable("ui.boundless.questbook.kill")
                : Component.translatable("ui.boundless.questbook.collect");
        lines.add(label);
        for (String acceptedId : accepted) {
            lines.add(Component.literal(acceptedEntryName(target, acceptedId)));
        }
        return lines;
    }

    // turn accepted ids into readable names
    private String acceptedEntryName(QuestData.Target target, String acceptedId) {
        if (target != null && target.isEntity()) {
            ResourceLocation rl = safeParse(acceptedId);
            EntityType<?> type = rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
            return type == null ? acceptedId : type.getDescription().getString();
        }
        QuestItemSpec spec = QuestItemSpec.parse(acceptedId);
        if (spec.tag) return acceptedId;
        Item item = spec.item();
        return item == null ? acceptedId : new ItemStack(item).getHoverName().getString();
    }

    // build the accepted reward tooltip lines
    private List<Component> acceptedRewardEntriesTooltip(QuestData.RewardEntry reward) {
        List<Component> lines = new ArrayList<>();
        if (reward == null) return lines;
        List<String> accepted = reward.acceptedItemsOrLegacy();
        if (accepted.isEmpty()) return lines;
        lines.add(Component.translatable("ui.boundless.questbook.reward"));
        for (String acceptedId : accepted) {
            QuestItemSpec spec = QuestItemSpec.parse(acceptedId);
            if (spec.tag) {
                lines.add(Component.literal(acceptedId));
                continue;
            }
            Item item = spec.item();
            lines.add(Component.literal(item == null ? acceptedId : new ItemStack(item).getHoverName().getString()));
        }
        return lines;
    }

    // choose a readable objective label for special targets
    private String objectiveDisplayName(QuestData.Target target) {
        if (target == null) return "";
        if (target.isObserve()) {
            ResourceLocation rl = safeParse(target.id);
            if (rl != null) {
                Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
                if (item != null && item != Items.AIR) {
                    return new ItemStack(item).getHoverName().getString();
                }
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
                if (type != null) return type.getDescription().getString();
                var block = BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
                if (block != null && block.asItem() != Items.AIR) {
                    return new ItemStack(block.asItem()).getHoverName().getString();
                }
            }
        }
        if (target.isBiome() || target.isDimension()) {
            ResourceLocation rl = safeParse(target.id);
            if (rl != null) return rl.getPath();
        }
        return target.id == null ? "" : target.id;
    }

    // find the current check objective label
    private String pendingCheckLabel() {
        if (quest == null || quest.completion == null || quest.completion.targets == null) return Component.translatable("ui.boundless.questbook.understand").getString();
        for (QuestData.Target target : quest.completion.targets) {
            if (target == null || !target.isCheck()) continue;
            String label = target.id == null ? "" : target.id.trim();
            return label.isBlank() || "Understand".equals(label)
                    ? Component.translatable("ui.boundless.questbook.understand").getString()
                    : label;
        }
        return Component.translatable("ui.boundless.questbook.understand").getString();
    }

    // clickable quest dependency text regions
    private static final class DepClickRegion {
        final int x, y, w, h;
        final String questId;

        DepClickRegion(int x, int y, int w, int h, String questId) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.questId = questId;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    // create the quest details panel and action buttons
    public QuestDetailsPanel(int x, int y, int w, int h, Runnable onBack) {
        super(x, y, w, h, Component.empty());
        this.onBack = onBack;

        this.back = new BackButton(getX(), getY(), () -> {
            if (this.onBack != null) this.onBack.run();
        });
        this.back.visible = false;
        this.back.active = false;

        this.complete = new CompleteButton(getX(), getY(), () -> {
            if (quest != null && mc.player != null) {
                QuestTracker.Status status = QuestTracker.getStatus(quest, mc.player);
                if (status == QuestTracker.Status.REJECTED && quest.optional) {
                    PacketDistributor.sendToServer(new BoundlessNetwork.UndoReject(quest.id));
                    if (this.onBack != null) this.onBack.run();
                } else if (QuestTracker.canAcknowledge(quest, mc.player)) {
                    PacketDistributor.sendToServer(new BoundlessNetwork.Redeem(quest.id));
                } else if (QuestTracker.canRestartRepeatable(quest, mc.player)) {
                    PacketDistributor.sendToServer(new BoundlessNetwork.RestartRepeatable(quest.id));
                    if (this.onBack != null) this.onBack.run();
                } else {
                    PacketDistributor.sendToServer(new BoundlessNetwork.Redeem(quest.id));
                    if (this.onBack != null) this.onBack.run();
                }
            }
        });
        this.complete.visible = false;
        this.complete.active = false;

        this.reject = new RejectButton(getX(), getY(), () -> {
            if (quest != null && mc.player != null && quest.optional) {
                PacketDistributor.sendToServer(new BoundlessNetwork.Reject(quest.id));
                if (this.onBack != null) this.onBack.run();
            }
        });
        this.reject.visible = false;
        this.reject.active = false;

        this.pin = new PinButton(getX(), getY());
        this.pin.visible = false;
        this.pin.active = false;

        this.edit = new EditButton(getX(), getY(), () -> {
            if (quest != null && canQuickEdit()) {
                QuestPanelClient.rememberQuickEditReturn(mc.screen, quest.id);
                mc.setScreen(new QuestEditorScreen(mc.screen, quest));
            }
        });
        this.edit.visible = false;
        this.edit.active = false;

        this.scroll = new ScrollButton(getX(), getY(), () -> {
            if (quest != null && mc.player != null) {
                PacketDistributor.sendToServer(new BoundlessNetwork.CreateScroll(quest.id));
            }
        });
        this.scroll.visible = false;
        this.scroll.active = false;

        setBounds(x, y, w, h);
    }

    // clickable item and tooltip regions inside the panel
    private static final class ItemClickRegion {
        final int x;
        final int y;
        final int w;
        final int h;
        final ItemStack stack;
        final boolean jeiEnabled;
        final boolean customTooltip;

        ItemClickRegion(int x, int y, int w, int h, ItemStack stack) {
            this(x, y, w, h, stack, true, false);
        }

        ItemClickRegion(int x, int y, int w, int h, ItemStack stack, boolean jeiEnabled) {
            this(x, y, w, h, stack, jeiEnabled, false);
        }

        ItemClickRegion(int x, int y, int w, int h, ItemStack stack, boolean jeiEnabled, boolean customTooltip) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.stack = stack;
            this.jeiEnabled = jeiEnabled;
            this.customTooltip = customTooltip;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    // parsed description character with final style state
    private static final class StyledDescriptionChar {
        final char value;
        final int color;
        final boolean bold;
        final boolean italic;
        final boolean encrypted;
        final boolean underlined;
        final boolean strikethrough;
        final boolean highlight;
        final String emoji;
        final String link;

        StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight) {
            this(value, color, bold, italic, encrypted, false, false, highlight, null);
        }

        StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight, String emoji) {
            this(value, color, bold, italic, encrypted, false, false, highlight, emoji);
        }

        StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted,
                              boolean underlined, boolean strikethrough, boolean highlight, String emoji) {
            this(value, color, bold, italic, encrypted, underlined, strikethrough, highlight, emoji, null);
        }

        StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted,
                              boolean underlined, boolean strikethrough, boolean highlight, String emoji, String link) {
            this.link = link;
            this.value = value;
            this.color = color;
            this.bold = bold;
            this.italic = italic;
            this.encrypted = encrypted;
            this.underlined = underlined;
            this.strikethrough = strikethrough;
            this.highlight = highlight;
            this.emoji = emoji;
        }
    }

    // wrapped description line with layout metadata
    private static final class DescriptionLine {
        final List<StyledDescriptionChar> chars;
        final int width;
        final boolean justify;
        final boolean continuation;

        DescriptionLine(List<StyledDescriptionChar> chars, int width, boolean justify, boolean continuation) {
            this.chars = chars;
            this.width = width;
            this.justify = justify;
            this.continuation = continuation;
        }

        int spaceCount() {
            int count = 0;
            for (StyledDescriptionChar ch : chars) {
                if (ch.value == ' ') count++;
            }
            return count;
        }

        String plainText() {
            StringBuilder out = new StringBuilder(chars.size());
            for (StyledDescriptionChar ch : chars) {
                out.append(ch.value);
            }
            return out.toString();
        }
    }

    // result of splitting one description line
    private static final class DescriptionWordWrapResult {
        final List<StyledDescriptionChar> line;
        final List<StyledDescriptionChar> remainder;

        DescriptionWordWrapResult(List<StyledDescriptionChar> line, List<StyledDescriptionChar> remainder) {
            this.line = line;
            this.remainder = remainder;
        }
    }

    // cache key for expensive panel layout work
    private record LayoutCacheKey(
            int questIdentity,
            int panelWidth,
            boolean descExpanded,
            int textScaleBits,
            boolean enableDescriptionReadMore,
            int descriptionTextColor,
            boolean enableDescriptionColors,
            boolean enableDescriptionTextWrapping,
            String descriptionTextAlignment
    ) {}

    // cached layout data for one quest and panel width
    private static final class LayoutCache {
        private static final LayoutCache EMPTY = new LayoutCache(null, "", List.of(), 0, List.of(), 0, 0);

        final LayoutCacheKey key;
        final String shownDescription;
        final List<DescriptionLine> descriptionLines;
        final int descriptionHeight;
        final List<QuestData.Category> unlockedCategories;
        final int lootCommandCount;
        final int measuredContentHeight;

        private LayoutCache(
                LayoutCacheKey key,
                String shownDescription,
                List<DescriptionLine> descriptionLines,
                int descriptionHeight,
                List<QuestData.Category> unlockedCategories,
                int lootCommandCount,
                int measuredContentHeight
        ) {
            this.key = key;
            this.shownDescription = shownDescription;
            this.descriptionLines = descriptionLines;
            this.descriptionHeight = descriptionHeight;
            this.unlockedCategories = unlockedCategories;
            this.lootCommandCount = lootCommandCount;
            this.measuredContentHeight = measuredContentHeight;
        }

        private static LayoutCache empty() {
            return EMPTY;
        }
    }

    // expose panel buttons to the parent screen
    public AbstractButton backButton() { return back; }
    public AbstractButton completeButton() { return complete; }
    public AbstractButton rejectButton() { return reject; }
    public AbstractButton pinButton() { return pin; }
    public AbstractButton editButton() { return edit; }
    public AbstractButton scrollButton() { return scroll; }

    // hide the back button in standalone views
    public void setHideBackButton(boolean v) { this.hideBackButton = v; }

    // lay out panel buttons for the current bounds
    public void setBounds(int x, int y, int w, int h) {
        // bounds changes invalidate wrapped text sizes
        this.setX(x);
        this.setY(y);
        this.width = w;
        this.height = h;

        layoutBottomButtons();

        int actionX = x + w - pin.getWidth() - 5;
        int actionY = y + 4;
        pin.setPosition(actionX, actionY);
        scroll.setPosition(actionX, actionY);
        edit.setPosition(actionX - edit.getWidth() - 2, actionY);
    }

    // load a new quest into the details panel
    public void setQuest(QuestData.Quest q) {
        // quest changes reset scroll and clickable regions
        this.quest = q;
        this.scrollY = 0f;
        this.descExpanded = false;
        this.reject.resetConfirmState();
        inputBoxes.clear();
        invalidateLayoutCache();
        if (q != null) PinnedQuestHud.setCurrentQuestId(q.id);
    }

    // current header title for parent screens
    public String currentQuestTitle() {
        return quest == null ? "" : quest.name;
    }

    // render the active quest details page
    @Override
    protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        // detail content shares one cached layout per panel width
        edit.visible = false;
        edit.active = false;
        if (!this.visible || quest == null) return;

        depRegions.clear();
        descriptionLinks.clear();
        itemRegions.clear();
        List<Component> hoveredTooltips = new ArrayList<>();
        for (EditBox box : inputBoxes.values()) {
            box.visible = false;
            box.active = false;
        }

        int x = this.getX();
        int y = this.getY();
        int w = this.width;

        boolean stickyHeader = Config.stickyDescriptionHeaders();
        int contentTop = stickyHeader ? y + HEADER_HEIGHT : y;
        int contentBottom = complete.getY() - CONTENT_BOTTOM_MARGIN;
        int viewportH = Math.max(0, contentBottom - contentTop);

        LayoutCache cache = getLayoutCache(w);
        measuredContentHeight = cache.measuredContentHeight + (stickyHeader ? 0 : HEADER_HEIGHT);
        int maxScroll = Math.max(0, measuredContentHeight + BOTTOM_PADDING - viewportH);
        scrollY = Mth.clamp(scrollY, 0f, maxScroll);

        if (stickyHeader) renderDescriptionHeader(gg, x, y, w, mouseX, mouseY, partialTick, hoveredTooltips);

        gg.enableScissor(x, contentTop, x + w, contentBottom);

        if (!stickyHeader) renderDescriptionHeader(gg, x, y - Mth.floor(scrollY), w, mouseX, mouseY, partialTick, hoveredTooltips);
        int[] curY = {contentTop + 3 + (stickyHeader ? 0 : HEADER_HEIGHT) - Mth.floor(scrollY)};

        if (!cache.shownDescription.isBlank()) {
            String full = quest.description;
            boolean needsMore = Config.enableDescriptionReadMore() && full.length() > DESC_CHAR_LIMIT;

            int wrapHeight = drawFormattedDescription(gg, cache.descriptionLines, x + 4, curY[0], w - 8, contentTop, contentBottom);
            addDescriptionItemRegions(cache.descriptionLines, x + 4, curY[0], w - 8);

            if (needsMore) {
                int toggleY = curY[0] + wrapHeight + 2;
                String toggleText = descExpanded
                        ? Component.translatable("ui.boundless.questbook.read_less").getString()
                        : Component.translatable("ui.boundless.questbook.read_more").getString();
                int toggleW = scaledTextWidth(toggleText);
                int toggleX = x + (w - toggleW) / 2;

                drawScaledString(gg, toggleText, toggleX, toggleY, GuiTextColors.color("readMoreTextColor", Config.guiColor(Config.READ_MORE_TEXT_COLOR, 0x55AAFF)));

                depRegions.add(new DepClickRegion(
                        toggleX,
                        toggleY,
                        toggleW,
                        scaledLineHeight(),
                        "__desc_toggle__"
                ));

                curY[0] += wrapHeight + scaledLineHeight() + 6;
            } else {
                curY[0] += wrapHeight + 8;
            }
        }

        if (quest.media != null && !quest.media.isBlank()) {
            mediaRender = QuestMediaRenderer.render(gg, quest.media, x + 4, curY[0], w - 8);
            curY[0] += mediaRender.height() + (mediaRender.height() > 0 ? 8 : 0);
        } else {
            mediaRender = new QuestMediaRenderer.RenderResult(0, 0, 0, 0, 0, null);
        }

        if (!quest.dependencies.isEmpty()) {
            Component requiresLabel = Component.translatable("ui.boundless.questbook.requires");
            drawScaledWordWrap(gg, requiresLabel, x + 4, curY[0], w - 8, GuiTextColors.color("requiresTextColor", Config.requiresTextColor()));
            curY[0] += scaledWrappedHeight(requiresLabel, w - 8) + 2;

            for (String depId : quest.dependencies) {
                QuestData.Quest depQuest = QuestData.byId(depId).orElse(null);
                String depName = depQuest != null ? depQuest.name : depId;

                int lineY = curY[0];
                int textX = x + 24;
                int textW = scaledTextWidth(depName);
                int color = GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor());

                if (depQuest != null && mc.player != null) {
                    var status = QuestTracker.getStatus(depQuest, mc.player);
                    if (status == QuestTracker.Status.REDEEMED) color = GuiTextColors.color("completedTextColor", Config.completedTextColor());
                }

                if (depQuest != null) {
                    QuestEditorItemIcons.renderIcon(gg, depQuest.icon, x + 4, lineY);
                }

                drawScaledString(gg, depName, textX, lineY + 4, color);
                int underlineY = lineY + 4 + scaledLineHeight();
                gg.fill(textX, underlineY, textX + textW, underlineY + 1, color);

                DepClickRegion region = new DepClickRegion(textX, lineY, textW, scaledLineHeight() + 6, depId);
                depRegions.add(region);
                if (region.contains(mouseX, mouseY)) hoveredTooltips.add(Component.translatable("ui.boundless.questbook.view"));

                curY[0] += scaledRowHeight();
            }
            curY[0] += 2;
        }

        if (quest.completion != null && !quest.completion.targets.isEmpty() && mc.player != null) {

            boolean printedCollectHeader = false;
            boolean printedSubmitHeader = false;
            boolean printedKillHeader = false;

            for (QuestData.Target t : quest.completion.targets) {
                boolean isSubmitTarget = t.isSubmit();
                boolean isItemLike = t.isItem() || t.isSubmit();

                if (t.isXp()) {
                    if (!printedSubmitHeader) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], GuiTextColors.color("submitTextColor", Config.submitTextColor()));
                        curY[0] += scaledLineHeight() + 2;
                        printedSubmitHeader = true;
                    }
                    int have = Math.min(QuestTracker.getXpAmount(mc.player, t.id), t.count);
                    int color = progressTextColor(have >= t.count);
                    String label = "levels".equals(QuestTracker.normalizeXpType(t.id))
                            ? Component.translatable("ui.boundless.questbook.levels").getString()
                            : Component.translatable("ui.boundless.questbook.xp").getString();
                    renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, curY[0]);
                    drawScaledString(gg, label + ": " + have + "/" + t.count, x + 24, curY[0] + 4, color);
                    curY[0] += scaledRowHeight();
                    continue;
                }

                if (t.isLevelUpLevel()) {
                    if (!printedSubmitHeader) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], GuiTextColors.color("submitTextColor", Config.submitTextColor()));
                        curY[0] += scaledLineHeight() + 2;
                        printedSubmitHeader = true;
                    }
                    int have = Math.min(LevelUpCompat.getLevel(mc.player), t.count);
                    int color = progressTextColor(have >= t.count);
                    renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, curY[0]);
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.levelup_level_progress", have, t.count), x + 24, curY[0] + 4, color);
                    curY[0] += scaledRowHeight();
                    continue;
                }

                if (t.isFieldInput()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.input"), x + 4, curY[0], GuiTextColors.color("submitTextColor", Config.submitTextColor()));
                    curY[0] += scaledLineHeight() + 2;
                    String key = quest.id + ":field:" + t.id;
                    EditBox box = inputBoxes.computeIfAbsent(key, ignored -> createInputBox());
                    if (!box.isFocused()) {
                        box.setValue(QuestTracker.getFieldInputProgress(mc.player, key));
                    }
                    box.setHint(Component.literal(t.hint == null ? "" : t.hint));
                    box.setPosition(x + 4, curY[0]);
                    box.setWidth(w - 8);
                    box.visible = true;
                    box.active = true;
                    boolean ready = QuestTracker.isReady(quest, mc.player);
                    int borderColor = ready ? 0xFF55AA55 : 0xFF8E8E8E;
                    gg.fill(box.getX() - 1, box.getY() - 1, box.getX() + box.getWidth() + 1, box.getY(), borderColor);
                    gg.fill(box.getX() - 1, box.getY() + box.getHeight(), box.getX() + box.getWidth() + 1, box.getY() + box.getHeight() + 1, borderColor);
                    gg.fill(box.getX() - 1, box.getY() - 1, box.getX(), box.getY() + box.getHeight() + 1, borderColor);
                    gg.fill(box.getX() + box.getWidth(), box.getY() - 1, box.getX() + box.getWidth() + 1, box.getY() + box.getHeight() + 1, borderColor);
                    box.render(gg, mouseX, mouseY, partialTick);
                    curY[0] += box.getHeight() + 4;
                    continue;
                }

                if (isItemLike) {

                    if (isSubmitTarget) {
                        if (!printedSubmitHeader) {
                            drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], GuiTextColors.color("submitTextColor", Config.submitTextColor()));
                            curY[0] += scaledLineHeight() + 2;
                            printedSubmitHeader = true;
                        }
                    } else {
                        if (!printedCollectHeader) {
                            drawScaledString(gg, Component.translatable("ui.boundless.questbook.collect"), x + 4, curY[0], GuiTextColors.color("collectTextColor", Config.collectTextColor()));
                            curY[0] += scaledLineHeight() + 2;
                            printedCollectHeader = true;
                        }
                    }

                    String raw = cycledAcceptedId(t);
                    QuestItemSpec spec = QuestItemSpec.parse(raw);
                    boolean isTagSyntax = spec.tag;
                    String key = spec.id;
                    ResourceLocation rl = safeParse(key);
                    if (rl == null) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.invalid_item_target"), x + 4, curY[0] + 4, GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor()));
                        curY[0] += scaledRowHeight();
                        continue;
                    }
                    Item direct = spec.item();
                    boolean treatAsTag = isTagSyntax || direct == null;

                    int need = t.count;
                    int found = QuestTracker.getAcceptedItemCountInInventory(t, mc.player);

                    int permFound = QuestTracker.getTrackedItemProgress(quest, t, mc.player);

                    int shownCount = Math.min(permFound, need);
                    boolean ready = shownCount >= need;
                    int color = progressTextColor(ready);

                    int px = x + 4;

                    Item iconItem;
                    if (treatAsTag) {
                        List<Item> tagItems = resolveTagItems(rl);
                        iconItem = tagItems.isEmpty() ? null :
                                tagItems.get((int) ((mc.level != null ? mc.level.getGameTime() : 0) / 20 % tagItems.size()));
                    } else {
                        iconItem = direct;
                    }

                    if (iconItem != null) {
                        ItemStack st = new ItemStack(iconItem);
                        renderScaledItem(gg, st, px, curY[0]);
                        itemRegions.add(new ItemClickRegion(px, curY[0], 16, 16, st.copy(), true, true));
                        if (mouseX >= px && mouseX <= px + 16 && mouseY >= curY[0] && mouseY <= curY[0] + 16) {
                            hoveredTooltips.addAll(acceptedEntriesTooltip(t));
                        }
                        px += 20;
                    }

                    drawScaledString(gg, shownCount + "/" + need, px, curY[0] + 4, color);
                    curY[0] += scaledRowHeight();
                    continue;
                } else if (t.isEntity()) {
                    if (!printedKillHeader) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.kill"), x + 4, curY[0], GuiTextColors.color("killTextColor", Config.killTextColor()));
                        curY[0] += scaledLineHeight() + 2;
                        printedKillHeader = true;
                    }

                    ResourceLocation rl = safeParse(cycledAcceptedId(t));
                    if (rl == null) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.invalid_entity_target"), x + 4, curY[0] + 4, GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor()));
                        curY[0] += scaledRowHeight();
                        continue;
                    }
                    EntityType<?> et = BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
                    String eName = et == null ? rl.toString() : et.getDescription().getString();

                    int rawKills = QuestTracker.getAcceptedKillCount(t, mc.player);
                    int have = Math.min(rawKills, t.count);
                    int color = progressTextColor(have >= t.count);

                    Item iconItem;
                    if (et != null) {
                        ResourceLocation eggRl = ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), rl.getPath() + "_spawn_egg");
                        iconItem = BuiltInRegistries.ITEM.getOptional(eggRl).orElse(Items.DIAMOND_SWORD);
                    } else {
                        iconItem = Items.DIAMOND_SWORD;
                    }

                    ItemStack icon = new ItemStack(iconItem);
                    renderScaledItem(gg, icon, x + 4, curY[0]);

                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.addAll(acceptedEntriesTooltip(t));
                    }

                    drawScaledString(gg, have + "/" + t.count, x + 24, curY[0] + 4, color);
                    curY[0] += scaledRowHeight();
                } else if (t.isEffect()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.have_effect"), x + 4, curY[0], GuiTextColors.color("effectTextColor", Config.effectTextColor()));
                    curY[0] += scaledLineHeight() + 2;

                    ResourceLocation rl = safeParse(t.id);
                    if (rl == null) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.invalid_effect_target"), x + 4, curY[0] + 4, GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor()));
                        curY[0] += scaledRowHeight();
                        continue;
                    }
                    MobEffect eff = BuiltInRegistries.MOB_EFFECT.getOptional(rl).orElse(null);
                    String eName = eff == null ? rl.toString() : Component.translatable(eff.getDescriptionId()).getString();
                    boolean has = QuestTracker.hasEffect(mc.player, t.id);
                    int color = progressTextColor(has);

                    QuestEditorItemIcons.renderEffectPickerIcon(gg, QuestEditorItemIcons.effectIconStack(t.id), x + 4, curY[0]);
                    drawScaledString(gg, eName, x + 26, curY[0] + 6, color);

                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(eName));
                    }

                    curY[0] += scaledRowHeight();
                } else if (t.isAdvancement()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.achieve"), x + 4, curY[0], GuiTextColors.color("achieveTextColor", Config.achieveTextColor()));
                    curY[0] += scaledLineHeight() + 2;

                    ResourceLocation rl = safeParse(t.id);
                    if (rl == null) {
                        drawScaledString(gg, Component.translatable("ui.boundless.questbook.invalid_advancement_target"), x + 4, curY[0] + 4, GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor()));
                        curY[0] += scaledRowHeight();
                        continue;
                    }
                    ItemStack icon = new ItemStack(Items.MOJANG_BANNER_PATTERN);
                    String advName = rl.toString();

                    AdvancementHolder holder = null;

                    if (mc.getConnection() != null) {
                        holder = mc.getConnection().getAdvancements().get(rl);
                    }

                    if (holder == null && mc.hasSingleplayerServer()) {
                        var server = mc.getSingleplayerServer();
                        if (server != null) holder = server.getAdvancements().get(rl);
                    }

                    if (holder != null) {
                        var displayOpt = holder.value().display();
                        if (displayOpt.isPresent()) {
                            DisplayInfo di = displayOpt.get();
                            advName = di.getTitle().getString();
                            icon = di.getIcon();
                        }
                    }

                    boolean done = QuestTracker.hasAdvancement(mc.player, t.id);
                    int color = progressTextColor(done);

                    renderScaledItem(gg, icon, x + 4, curY[0]);
                    drawScaledString(gg, advName, x + 26, curY[0] + 6, color);

                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(advName));
                    }

                    curY[0] += scaledRowHeight();
                } else if (t.isObserve()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.observe"), x + 4, curY[0], GuiTextColors.color("observeTextColor", Config.observeTextColor()));
                    curY[0] += scaledLineHeight() + 2;
                    boolean done = QuestTracker.isTargetSatisfied(quest, t, mc.player);
                    int color = progressTextColor(done);
                    renderScaledItem(gg, new ItemStack(Items.SPYGLASS), x + 4, curY[0]);
                    String name = objectiveDisplayName(t);
                    drawScaledString(gg, name, x + 24, curY[0] + 4, color);
                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(name));
                    }
                    curY[0] += scaledRowHeight();
                } else if (t.isBiome()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.biome"), x + 4, curY[0], GuiTextColors.color("biomeTextColor", Config.biomeTextColor()));
                    curY[0] += scaledLineHeight() + 2;
                    boolean done = QuestTracker.isTargetSatisfied(quest, t, mc.player);
                    int color = progressTextColor(done);
                    renderScaledItem(gg, new ItemStack(Items.GRASS_BLOCK), x + 4, curY[0]);
                    String biomeName = objectiveDisplayName(t);
                    drawScaledString(gg, biomeName, x + 24, curY[0] + 4, color);
                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(t.id));
                    }
                    curY[0] += scaledRowHeight();
                } else if (t.isDimension()) {
                    drawScaledString(gg, Component.translatable("ui.boundless.questbook.dimension"), x + 4, curY[0], GuiTextColors.color("dimensionTextColor", Config.dimensionTextColor()));
                    curY[0] += scaledLineHeight() + 2;
                    boolean done = QuestTracker.isTargetSatisfied(quest, t, mc.player);
                    int color = progressTextColor(done);
                    renderScaledItem(gg, new ItemStack(Items.ENDER_PEARL), x + 4, curY[0]);
                    String dimensionName = objectiveDisplayName(t);
                    drawScaledString(gg, dimensionName, x + 24, curY[0] + 4, color);
                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(t.id));
                    }
                    curY[0] += scaledRowHeight();
                }
            }

            curY[0] += 2;
        }

        int lootCommandCount = cache.lootCommandCount;
        boolean hasItemRewards = quest.rewards != null && quest.rewards.items != null && !quest.rewards.items.isEmpty();
        boolean hasCommandRewards = quest.rewards != null && quest.rewards.hasCommands() && quest.rewards.commands.size() > lootCommandCount;
        boolean hasFunctionRewards = quest.rewards != null && quest.rewards.hasFunctions();
        boolean hasLootTableRewards = (quest.rewards != null && quest.rewards.hasLootTables()) || lootCommandCount > 0;
        boolean hasAdvancementRewards = quest.rewards != null && quest.rewards.hasAdvancements();
        boolean hasToastRewards = quest.rewards != null && quest.rewards.hasToasts();
        boolean hasExpReward = quest.rewards != null && quest.rewards.hasExp();

        List<QuestData.Category> unlockedCategories = cache.unlockedCategories;
        boolean hasCategoryUnlocks = !unlockedCategories.isEmpty();
        boolean hasAnyReward = hasItemRewards || hasCommandRewards || hasFunctionRewards || hasLootTableRewards
                || hasAdvancementRewards || hasToastRewards || hasExpReward || hasCategoryUnlocks;
        for (ItemClickRegion region : itemRegions) {
            if (!region.customTooltip && region.contains(mouseX, mouseY) && region.stack != null && !region.stack.isEmpty()) {
                hoveredTooltips.add(region.stack.getHoverName());
                break;
            }
        }
        if (!hasAnyReward) {
            gg.disableScissor();
            if (!hoveredTooltips.isEmpty()) {
                gg.renderComponentTooltip(mc.font, hoveredTooltips, mouseX, mouseY);
            }
            updateBottomButtons();
            return;
        }

            Component rewardLabel = Component.translatable("ui.boundless.questbook.reward");
            drawScaledWordWrap(gg, rewardLabel, x + 4, curY[0], w - 8, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
            curY[0] += scaledWrappedHeight(rewardLabel, w - 8) + 4;

        if (hasItemRewards) {
            for (QuestData.RewardEntry re : quest.rewards.items) {
                String rewardId = cycledAcceptedRewardId(re);
                if (rewardId.isBlank()) rewardId = re.item;
                QuestItemSpec rewardSpec = QuestItemSpec.parse(rewardId);
                Item item = resolveItem(rewardSpec.id);
                int lineY = curY[0];
                if (item != null) {
                    ItemStack st = new ItemStack(item, Math.max(1, re.count));
                    renderScaledItem(gg, st, x + 4, lineY);
                    itemRegions.add(new ItemClickRegion(x + 4, lineY, 16, 16, st.copy(), false));
                    drawScaledString(gg, "x" + st.getCount(), x + 24, lineY + 6, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        if (re.acceptedItemsOrLegacy().size() > 1) {
                            hoveredTooltips.addAll(acceptedRewardEntriesTooltip(re));
                        } else {
                            hoveredTooltips.add(st.getHoverName());
                        }
                    }
                } else {
                    drawScaledWordWrap(gg,
                            Component.literal("- " + rewardId + " x" + Math.max(1, re.count)),
                            x + 4, lineY, w - 8, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
                }
                curY[0] += scaledRowHeight();
            }
        }

        if (hasCommandRewards) {
            for (QuestData.CommandReward cr : quest.rewards.commands) {
                String lootTableId = lootTableIdFromCommand(cr.command);
                if (!lootTableId.isBlank()) continue;
                int lineY = curY[0];

                ItemStack icon = new ItemStack(Items.COMMAND_BLOCK);
                if (cr.icon != null && !cr.icon.isBlank()) {
                    Item it = resolveItem(cr.icon);
                    if (it != null) icon = new ItemStack(it);
                }

                String display = (cr.title != null && !cr.title.isBlank()) ? cr.title : cr.command;
                Component displayComponent = Component.literal(display);

                renderScaledItem(gg, icon, x + 4, lineY);
                drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));

                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(Component.literal(cr.command));
                }

                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
            }
        }

        if (hasFunctionRewards) {
            for (QuestData.FunctionReward fr : quest.rewards.functions) {
                int lineY = curY[0];

                ItemStack icon = new ItemStack(Items.KNOWLEDGE_BOOK);
                if (fr.icon != null && !fr.icon.isBlank()) {
                    Item it = resolveItem(fr.icon);
                    if (it != null) icon = new ItemStack(it);
                }

                String display = (fr.title != null && !fr.title.isBlank()) ? fr.title : fr.function;
                Component displayComponent = Component.literal(display);

                renderScaledItem(gg, icon, x + 4, lineY);
                drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));

                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(Component.literal(fr.function));
                }

                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
            }
        }

        if (hasLootTableRewards) {
            if (quest.rewards != null && quest.rewards.commands != null) {
                for (QuestData.CommandReward cr : quest.rewards.commands) {
                    String lootTableId = lootTableIdFromCommand(cr.command);
                    if (lootTableId.isBlank()) continue;
                    int lineY = curY[0];
                    ItemStack icon = lootTableIcon(lootTableId);
                    String pretty = prettyLootTableName(lootTableId);
                    String display = Component.translatable("ui.boundless.questbook.loot_table", pretty).getString();
                    Component displayComponent = Component.literal(display);

                    renderScaledItem(gg, icon, x + 4, lineY);
                    drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));

                    if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        hoveredTooltips.add(Component.literal(pretty));
                    }

                    curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
                }
            }
            for (QuestData.LootTableReward lr : quest.rewards.lootTables) {
                int lineY = curY[0];

                ItemStack icon = lootTableIcon(lr.lootTable);
                if (lr.icon != null && !lr.icon.isBlank()) {
                    Item it = resolveItem(lr.icon);
                    if (it != null) icon = new ItemStack(it);
                }

                String pretty = (lr.title != null && !lr.title.isBlank()) ? lr.title : prettyLootTableName(lr.lootTable);
                String display = Component.translatable("ui.boundless.questbook.loot_table", pretty).getString();
                Component displayComponent = Component.literal(display);

                renderScaledItem(gg, icon, x + 4, lineY);
                drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));

                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(Component.literal(pretty));
                }

                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
            }
        }

        if (hasAdvancementRewards) {
            for (QuestData.AdvancementReward ar : quest.rewards.advancements) {
                if (ar == null || ar.advancement == null || ar.advancement.isBlank()) continue;
                int lineY = curY[0];
                Component displayComponent = Component.literal(ar.advancement);
                renderScaledItem(gg, new ItemStack(Items.MOJANG_BANNER_PATTERN), x + 4, lineY);
                drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(displayComponent);
                }
                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
            }
        }

        if (hasToastRewards) {
            for (QuestData.ToastReward tr : quest.rewards.toasts) {
                if (tr == null) continue;
                int lineY = curY[0];
                Item iconItem = (tr.icon == null || tr.icon.isBlank()) ? Items.PAPER : resolveItem(tr.icon);
                if (iconItem == null) iconItem = Items.PAPER;
                String display = (tr.title == null ? "" : tr.title) + ((tr.description == null || tr.description.isBlank()) ? "" : " - " + tr.description);
                Component displayComponent = Component.literal(display.trim());
                renderScaledItem(gg, new ItemStack(iconItem), x + 4, lineY);
                drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(displayComponent);
                }
                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(displayComponent, w - 30) + 8);
            }
        }

        if (hasExpReward) {
            int lineY = curY[0];
            renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, lineY);
            String txt = switch (quest.rewards.expType) {
                case "levels" -> Component.translatable("ui.boundless.questbook.levels_amount", quest.rewards.expAmount).getString();
                case "levelup" -> Component.translatable("ui.boundless.questbook.levelup_xp_amount", quest.rewards.expAmount).getString();
                case "levelup_levels" -> Component.translatable("ui.boundless.questbook.levelup_levels_amount", quest.rewards.expAmount).getString();
                default -> Component.translatable("ui.boundless.questbook.xp_amount", quest.rewards.expAmount).getString();
            };
            drawScaledString(gg, txt, x + 24, lineY + 6, GuiTextColors.color("rewardTextColor", Config.rewardTextColor()));
            if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                hoveredTooltips.add(Component.literal(txt));
            }
            curY[0] += scaledRowHeight();
        }

        if (hasCategoryUnlocks) {
            for (QuestData.Category category : unlockedCategories) {
                int lineY = curY[0];
                String categoryName = category.name == null || category.name.isBlank() ? category.id : category.name;
                Component unlocksLabel = Component.translatable("ui.boundless.questbook.unlocks_category", categoryName);
                renderCategoryIcon(gg, category, x + 4, lineY);
                drawScaledWordWrap(gg, unlocksLabel, x + 24, lineY + 4, w - 30, GuiTextColors.color("unlockTextColor", Config.unlockTextColor()));
                if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                    hoveredTooltips.add(Component.literal(categoryName));
                }
                curY[0] += Math.max(scaledRowHeight(), scaledWrappedHeight(unlocksLabel, w - 30) + 8);
            }
        }

        curY[0] += 2;

        gg.disableScissor();

        if (!hoveredTooltips.isEmpty()) {
            gg.renderComponentTooltip(mc.font, hoveredTooltips, mouseX, mouseY);
        }

        updateBottomButtons();
    }

    private void renderDescriptionHeader(GuiGraphics gg, int x, int y, int w, int mouseX, int mouseY, float partialTick, List<Component> hoveredTooltips) {
            QuestEditorItemIcons.renderIcon(gg, quest.icon, x + 4, y + 2);

        String title = quest.name;
        int nameWidth = w - 32 - 18;
        drawEmojiAwareHeaderTitle(gg, title, x + 26, y + 6, nameWidth);

        boolean showScrollButton = Config.enableQuestScrolls() && QuestTracker.canCreateScroll(quest, mc.player);
        boolean pinningEnabled = !Config.disableQuestPinning() && !showScrollButton;
        boolean quickEditEnabled = canQuickEdit();
        int actionX = x + w - pin.getWidth() - 5;
        pin.setPosition(actionX, y + 4);
        scroll.setPosition(actionX, y + 4);
        edit.setPosition(actionX - edit.getWidth() - 2, y + 4);
        pin.visible = pinningEnabled;
        pin.active = pinningEnabled;
        if (pinningEnabled) {
            pin.render(gg, mouseX, mouseY, partialTick);
        }
        scroll.visible = showScrollButton;
        scroll.active = showScrollButton;
        if (showScrollButton) {
            scroll.render(gg, mouseX, mouseY, partialTick);
        }
        edit.visible = quickEditEnabled;
        edit.active = quickEditEnabled;
        if (quickEditEnabled) {
            edit.render(gg, mouseX, mouseY, partialTick);
            if (edit.isMouseOver(mouseX, mouseY)) {
                hoveredTooltips.add(Component.translatable("ui.boundless.questbook.edit_quest"));
            }
        }
    }

    private void updateBottomButtons() {
        // actions depend on quest state and player permissions
        if (quest == null || mc.player == null) return;

        boolean depsMet = QuestTracker.dependenciesMet(quest, mc.player);
        QuestTracker.Status status = QuestTracker.getStatus(quest, mc.player);
        boolean canRepeat = QuestTracker.canRestartRepeatable(quest, mc.player);

        boolean red = status == QuestTracker.Status.REDEEMED;
        boolean rej = status == QuestTracker.Status.REJECTED;
        boolean done = red || rej;
        boolean canAcknowledge = depsMet && !done && QuestTracker.canAcknowledge(quest, mc.player);
        boolean ready = !done && QuestTracker.isRedeemable(quest, mc.player);
        boolean canUndoReject = rej && quest.optional;

        complete.setUndoReject(canUndoReject);
        complete.setMessage(canUndoReject
                ? Component.translatable("ui.boundless.questbook.undo_reject")
                : canAcknowledge
                ? Component.literal(pendingCheckLabel())
                : Component.translatable(canRepeat ? "ui.boundless.questbook.repeat" : "quest.boundless.complete"));
        complete.active = canUndoReject || canRepeat || canAcknowledge || ready;
        complete.visible = canUndoReject || (!rej && (canRepeat || !red));

        reject.setOptionalAllowed(quest.optional);
        reject.active = Config.enableQuestRejecting() && !done && !canRepeat && quest.optional;
        reject.visible = reject.active;
        if (!reject.active || !reject.visible) reject.resetConfirmState();

        back.visible = !hideBackButton;
        back.active = !hideBackButton;
        layoutBottomButtons();
    }

    private void layoutBottomButtons() {
        int buttonY = getY() + height - complete.getHeight() - 2;
        int left = getX() + 2;
        int right = getX() + width - 2;
        back.setPosition(left, buttonY);
        if (back.visible) left += back.getWidth() + 2;

        int available = Math.max(1, right - left);
        if (reject.visible) {
            int gap = 2;
            int rejectWidth = 24;
            int completeWidth = Math.max(1, available - gap - rejectWidth);
            complete.setWidth(completeWidth);
            reject.setWidth(rejectWidth);
            complete.setPosition(left, buttonY);
            reject.setPosition(left + completeWidth + gap, buttonY);
        } else {
            complete.setWidth(available);
            complete.setPosition(left, buttonY);
            reject.setPosition(right - reject.getWidth(), buttonY);
        }
    }

    private int measureContentHeight(int panelWidth) {
        if (quest == null) return 0;
        LayoutCache cache = getLayoutCache(panelWidth);
        return cache.measuredContentHeight;
    }

    private LayoutCache getLayoutCache(int panelWidth) {
        // rebuilding wraps and reward rows only when inputs change
        if (quest == null) return LayoutCache.empty();
        LayoutCacheKey key = new LayoutCacheKey(
                System.identityHashCode(quest),
                panelWidth,
                descExpanded,
                Float.floatToIntBits(textScale()),
                Config.enableDescriptionReadMore(),
                GuiTextColors.color("descriptionTextColor", Config.descriptionTextColor()),
                Config.enableDescriptionColors(),
                Config.enableDescriptionTextWrapping(),
                Config.descriptionTextAlignment()
        );
        if (key.equals(layoutCache.key)) {
            return layoutCache;
        }

        String shownDescription = shownDescriptionText();
        List<DescriptionLine> descriptionLines = shownDescription.isBlank()
                ? List.of()
                : Collections.unmodifiableList(buildDescriptionLines(shownDescription, panelWidth - 8, GuiTextColors.color("descriptionTextColor", Config.descriptionTextColor()), Config.enableDescriptionColors()));
        int descriptionHeight = descriptionLines.isEmpty()
                ? 0
                : Math.max(1, Math.round(descriptionLines.size() * mc.font.lineHeight * textScale()));
        List<QuestData.Category> unlockedCategories = Collections.unmodifiableList(computeUnlockedCategoriesForQuest());
        int lootCommandCount = computeCommandLootRewardCount();

        int w = panelWidth;
        int y = 0;

        if (!shownDescription.isBlank()) {
            boolean needsMore = Config.enableDescriptionReadMore() && quest.description.length() > DESC_CHAR_LIMIT;
            int wrapH = descriptionHeight;
            if (needsMore) y += wrapH + scaledLineHeight() + 6;
            else y += wrapH + 8;
        }

        if (quest.media != null && !quest.media.isBlank()) {
            int mediaHeight = QuestMediaRenderer.preferredHeight(quest.media, w - 8);
            y += mediaHeight + (mediaHeight > 0 ? 8 : 0);
        }

        if (!quest.dependencies.isEmpty()) {
            y += scaledWrappedHeight(Component.translatable("ui.boundless.questbook.requires"), w - 8) + 2;
            y += quest.dependencies.size() * scaledRowHeight() + 2;
        }

        if (quest.completion != null && !quest.completion.targets.isEmpty()) {
            boolean printedCollectHeader = false;
            boolean printedSubmitHeader = false;
            boolean printedKillHeader = false;
            for (QuestData.Target target : quest.completion.targets) {
                if (target == null) continue;
                if (target.isXp() || target.isLevelUpLevel() || target.isSubmit() || target.isFieldInput()) {
                    if (!printedSubmitHeader) {
                        y += scaledLineHeight() + 2;
                        printedSubmitHeader = true;
                    }
                } else if (target.isItem()) {
                    if (!printedCollectHeader) {
                        y += scaledLineHeight() + 2;
                        printedCollectHeader = true;
                    }
                } else if (target.isEntity()) {
                    if (!printedKillHeader) {
                        y += scaledLineHeight() + 2;
                        printedKillHeader = true;
                    }
                } else if (target.isEffect() || target.isAdvancement()
                        || target.isObserve() || target.isBiome() || target.isDimension()) {
                    y += scaledLineHeight() + 2;
                }

                if (target.isCheck()) {
                    continue;
                }

                if (target.isFieldInput()) {
                    y += 20 + 4;
                } else {
                    y += scaledRowHeight();
                }
            }
            y += 2;
        }

        boolean hasItemRewards = quest.rewards != null && quest.rewards.items != null && !quest.rewards.items.isEmpty();
        boolean hasCommandRewards = quest.rewards != null && quest.rewards.hasCommands() && quest.rewards.commands.size() > lootCommandCount;
        boolean hasFunctionRewards = quest.rewards != null && quest.rewards.hasFunctions();
        boolean hasLootTableRewards = (quest.rewards != null && quest.rewards.hasLootTables()) || lootCommandCount > 0;
        boolean hasAdvancementRewards = quest.rewards != null && quest.rewards.hasAdvancements();
        boolean hasToastRewards = quest.rewards != null && quest.rewards.hasToasts();
        boolean hasExpReward = quest.rewards != null && quest.rewards.hasExp();

        if (hasItemRewards || hasCommandRewards || hasFunctionRewards || hasLootTableRewards
                || hasAdvancementRewards || hasToastRewards || hasExpReward || !unlockedCategories.isEmpty()) {
            y += scaledWrappedHeight(Component.translatable("ui.boundless.questbook.reward"), w - 8) + 4;
            if (hasItemRewards) y += quest.rewards.items.size() * scaledRowHeight();
            if (hasCommandRewards) {
                for (QuestData.CommandReward cr : quest.rewards.commands) {
                    if (!lootTableIdFromCommand(cr.command).isBlank()) continue;
                    String display = (cr.title != null && !cr.title.isBlank()) ? cr.title : cr.command;
                    y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(display), w - 30) + 8);
                }
            }
            if (hasFunctionRewards) {
                for (QuestData.FunctionReward fr : quest.rewards.functions) {
                    String display = (fr.title != null && !fr.title.isBlank()) ? fr.title : fr.function;
                    y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(display), w - 30) + 8);
                }
            }
            if (hasLootTableRewards) {
                if (quest.rewards.commands != null) {
                    for (QuestData.CommandReward cr : quest.rewards.commands) {
                        String lootTableId = lootTableIdFromCommand(cr.command);
                        if (lootTableId.isBlank()) continue;
                        String pretty = prettyLootTableName(lootTableId);
                        String display = Component.translatable("ui.boundless.questbook.loot_table", pretty).getString();
                        y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(display), w - 30) + 8);
                    }
                }
                for (QuestData.LootTableReward lr : quest.rewards.lootTables) {
                    String pretty = (lr.title != null && !lr.title.isBlank()) ? lr.title : prettyLootTableName(lr.lootTable);
                    String display = Component.translatable("ui.boundless.questbook.loot_table", pretty).getString();
                    y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(display), w - 30) + 8);
                }
            }
            if (hasAdvancementRewards) {
                for (QuestData.AdvancementReward ar : quest.rewards.advancements) {
                    y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(ar.advancement), w - 30) + 8);
                }
            }
            if (hasToastRewards) {
                for (QuestData.ToastReward tr : quest.rewards.toasts) {
                    String display = (tr.title == null ? "" : tr.title) + ((tr.description == null || tr.description.isBlank()) ? "" : " - " + tr.description);
                    y += Math.max(scaledRowHeight(), scaledWrappedHeight(Component.literal(display.trim()), w - 30) + 8);
                }
            }
            if (hasExpReward) y += scaledRowHeight();
            for (QuestData.Category category : unlockedCategories) {
                String categoryName = category.name == null || category.name.isBlank() ? category.id : category.name;
                Component unlocksLabel = Component.translatable("ui.boundless.questbook.unlocks_category", categoryName);
                y += Math.max(scaledRowHeight(), scaledWrappedHeight(unlocksLabel, w - 30) + 8);
            }
            y += 2;
        }

        layoutCache = new LayoutCache(key, shownDescription, descriptionLines, descriptionHeight, unlockedCategories, lootCommandCount, y);
        return layoutCache;
    }

    private void invalidateLayoutCache() {
        layoutCache = LayoutCache.empty();
    }

    private String shownDescriptionText() {
        if (quest == null || quest.description.isBlank()) return "";
        String full = quest.description;
        boolean needsMore = Config.enableDescriptionReadMore() && full.length() > DESC_CHAR_LIMIT;
        if (!needsMore || descExpanded) return full;
        int cut = full.lastIndexOf(" ", DESC_CHAR_LIMIT);
        if (cut < 0) cut = DESC_CHAR_LIMIT;
        Matcher links = DESCRIPTION_LINK.matcher(full);
        while (links.find() && links.start() < cut) {
            if (links.end() > cut) {
                cut = links.start();
                break;
            }
        }
        return full.substring(0, cut) + "...";
    }

    private List<QuestData.Category> computeUnlockedCategoriesForQuest() {
        List<QuestData.Category> unlocked = new ArrayList<>();
        if (quest == null || quest.id == null || quest.id.isBlank()) return unlocked;
        for (QuestData.Category category : QuestData.categoriesOrdered()) {
            if (category == null || category.id == null || category.id.isBlank()) continue;
            if ("all".equalsIgnoreCase(category.id)) continue;
            if (!quest.id.equals(category.dependency)) continue;
            unlocked.add(category);
        }
        return unlocked;
    }

    private int wrappedHeight(Component component, int maxWidth) {
        if (component == null || maxWidth <= 0) return 0;
        return mc.font.split(component, maxWidth).size() * mc.font.lineHeight;
    }

    private float textScale() {
        return Config.questTextScale();
    }

    private int scaledLineHeight() {
        return Math.max(1, Math.round(mc.font.lineHeight * textScale()));
    }

    private int scaledRowHeight() {
        return Math.max(LINE_ITEM_ROW, scaledLineHeight() + 10);
    }

    private int scaledWrapWidth(int physicalWidth) {
        float scale = textScale();
        return Math.max(1, (int) Math.floor(physicalWidth / scale));
    }

    private int scaledWrappedHeight(Component component, int physicalWidth) {
        if (component == null || physicalWidth <= 0) return 0;
        int wrapWidth = scaledWrapWidth(physicalWidth);
        return Math.max(1, Math.round(mc.font.split(component, wrapWidth).size() * mc.font.lineHeight * textScale()));
    }

    private int scaledTextWidth(String text) {
        if (text == null || text.isEmpty()) return 0;
        return Math.round(mc.font.width(text) * textScale());
    }

    private void drawScaledString(GuiGraphics gg, Component text, int x, int y, int color) {
        if (text == null) return;
        float scale = textScale();
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        gg.drawString(mc.font, text, (int) (x * inv), (int) (y * inv), color, false);
        gg.pose().popPose();
    }

    private void drawScaledString(GuiGraphics gg, String text, int x, int y, int color) {
        if (text == null || text.isEmpty()) return;
        float scale = textScale();
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        gg.drawString(mc.font, text, (int) (x * inv), (int) (y * inv), color, false);
        gg.pose().popPose();
    }

    private void drawScaledWordWrap(GuiGraphics gg, Component text, int x, int y, int physicalWidth, int color) {
        if (text == null || physicalWidth <= 0) return;
        float scale = textScale();
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        gg.drawWordWrap(mc.font, text, (int) (x * inv), (int) (y * inv), scaledWrapWidth(physicalWidth), color);
        gg.pose().popPose();
    }

    private void drawEmojiAwareHeaderTitle(GuiGraphics gg, String title, int x, int y, int physicalWidth) {
        List<StyledDescriptionChar> chars = parseDescriptionChars(title, GuiTextColors.color("descriptionTitleColor", Config.descriptionTitleColor()));
        int titleWidth = descriptionLineWidth(chars);
        float scale = textScale();
        if (titleWidth > 0) scale = Math.max(0.5f, Math.min(scale, (float) physicalWidth / (float) titleWidth));

        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        int drawX = (int) (x * inv);
        int drawY = (int) (y * inv);
        int maxX = drawX + (int) (physicalWidth * inv);
        for (StyledDescriptionChar ch : chars) {
            int charWidth = descriptionCharWidth(ch);
            if (drawX + charWidth > maxX) break;
            if (ch.emoji != null) {
                int emojiSize = QuestEditorEmojis.glyphSize();
                QuestEditorEmojis.render(gg, ch.emoji, drawX, drawY, emojiSize);
            } else {
                gg.drawString(mc.font, Component.literal(String.valueOf(ch.value)).withStyle(Style.EMPTY
                                .withColor(ch.color)
                                .withBold(ch.bold)
                                .withItalic(ch.italic)
                                .withObfuscated(ch.encrypted)
                                .withUnderlined(ch.underlined)
                                .withStrikethrough(ch.strikethrough)),
                        drawX, drawY, ch.color, false);
            }
            drawX += charWidth;
        }
        gg.pose().popPose();
    }

    private int drawFormattedDescription(GuiGraphics gg, List<DescriptionLine> lines, int x, int y, int physicalWidth, int clipTop, int clipBottom) {
        if (physicalWidth <= 0) return 0;
        if (lines.isEmpty()) return scaledLineHeight();

        float scale = textScale();
        float inv = 1.0f / scale;
        int baseX = (int) (x * inv);
        int baseY = (int) (y * inv);
        int wrapWidth = scaledWrapWidth(physicalWidth);
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        int globalIndex = 0;
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            DescriptionLine line = lines.get(lineIndex);
            int drawX = baseX + descriptionAlignmentOffset(line, wrapWidth);
            int drawY = baseY + lineIndex * mc.font.lineHeight;
            int extraSpace = descriptionExtraSpacePerGap(line, wrapWidth);
            int remainder = descriptionExtraSpaceRemainder(line, wrapWidth);
            int spacesSeen = 0;
            for (StyledDescriptionChar ch : line.chars) {
                int glyphX = drawX;
                int color = ch.highlight ? highlightColor(ch.color, globalIndex) : ch.color;
                if (ch.emoji != null) {
                    int emojiSize = QuestEditorEmojis.glyphSize();
                    QuestEditorEmojis.render(gg, ch.emoji, drawX, drawY, emojiSize);
                    drawX += emojiSize;
                } else {
                    drawX = gg.drawString(mc.font,
                            Component.literal(String.valueOf(ch.value)).withStyle(Style.EMPTY
                                    .withColor(color)
                                    .withBold(ch.bold)
                                    .withItalic(ch.italic)
                                    .withObfuscated(ch.encrypted)
                                    .withUnderlined(ch.underlined)
                                    .withStrikethrough(ch.strikethrough)),
                            drawX,
                            drawY,
                            color,
                            false);
                }
                if (ch.value == ' ' && extraSpace > 0) {
                    drawX += extraSpace;
                    if (spacesSeen < remainder) drawX += 1;
                    spacesSeen++;
                }
                if (ch.link != null) {
                    int top = Math.max(clipTop, Math.round(drawY * scale));
                    int bottom = Math.min(clipBottom, Math.round((drawY + mc.font.lineHeight) * scale));
                    int left = Math.round(glyphX * scale);
                    if (bottom > top) {
                        descriptionLinks.add(new DepClickRegion(left, top, Math.round(drawX * scale) - left, bottom - top, ch.link));
                    }
                }
                globalIndex++;
            }
        }
        gg.pose().popPose();
        return Math.max(1, Math.round(lines.size() * mc.font.lineHeight * scale));
    }

    private List<DescriptionLine> buildDescriptionLines(String raw, int physicalWidth, int defaultColor, boolean allowFormatting) {
        // descriptions keep color tokens while still wrapping at words
        List<StyledDescriptionChar> chars = allowFormatting
                ? parseDescriptionChars(raw, defaultColor)
                : parsePlainDescriptionChars(stripColorTokens(raw), defaultColor);
        int wrapWidth = scaledWrapWidth(physicalWidth);
        boolean wrap = Config.enableDescriptionTextWrapping();
        List<DescriptionLine> lines = new ArrayList<>();
        List<StyledDescriptionChar> line = new ArrayList<>();
        int lineWidth = 0;
        for (StyledDescriptionChar ch : chars) {
            if (ch.value == '\n') {
                lines.add(new DescriptionLine(new ArrayList<>(line), lineWidth, false, false));
                line = new ArrayList<>();
                lineWidth = 0;
                continue;
            }
            int charWidth = descriptionCharWidth(ch);
            if (wrap && !line.isEmpty() && lineWidth + charWidth > wrapWidth) {
                DescriptionWordWrapResult result = wrapDescriptionLineAtWord(line, wrapWidth);
                lines.add(new DescriptionLine(result.line, descriptionLineWidth(result.line), !result.remainder.isEmpty(), false));
                line = new ArrayList<>(result.remainder);
                lineWidth = descriptionLineWidth(line);
                if (ch.value == ' ' && line.isEmpty()) continue;
            } else if (!wrap && !line.isEmpty() && lineWidth + charWidth > wrapWidth) {
                List<StyledDescriptionChar> clipped = clipDescriptionLineWithHyphen(line, wrapWidth);
                lines.add(new DescriptionLine(clipped, descriptionLineWidth(clipped), false, true));
                line = new ArrayList<>();
                lineWidth = 0;
            }
            line.add(ch);
            lineWidth += charWidth;
        }
        if (!line.isEmpty() || lines.isEmpty()) lines.add(new DescriptionLine(new ArrayList<>(line), lineWidth, false, false));
        return lines;
    }

    private DescriptionWordWrapResult wrapDescriptionLineAtWord(List<StyledDescriptionChar> line, int wrapWidth) {
        int split = -1;
        for (int i = line.size() - 1; i >= 0; i--) {
            if (line.get(i).value == ' ') {
                split = i;
                break;
            }
        }
        if (split < 0) {
            return new DescriptionWordWrapResult(new ArrayList<>(line), List.of());
        }
        List<StyledDescriptionChar> head = new ArrayList<>(line.subList(0, split));
        while (!head.isEmpty() && head.get(head.size() - 1).value == ' ') {
            head.remove(head.size() - 1);
        }
        List<StyledDescriptionChar> tail = new ArrayList<>(line.subList(split + 1, line.size()));
        while (!tail.isEmpty() && tail.get(0).value == ' ') {
            tail.remove(0);
        }
        if (head.isEmpty() || tail.isEmpty()) {
            return new DescriptionWordWrapResult(new ArrayList<>(line), List.of());
        }
        return new DescriptionWordWrapResult(head, tail);
    }

    private List<StyledDescriptionChar> clipDescriptionLineWithHyphen(List<StyledDescriptionChar> line, int wrapWidth) {
        if (line.isEmpty()) return line;
        int hyphenWidth = mc.font.width("-");
        List<StyledDescriptionChar> clipped = new ArrayList<>(line);
        while (!clipped.isEmpty() && descriptionLineWidth(clipped) + hyphenWidth > wrapWidth) {
            clipped.remove(clipped.size() - 1);
        }
        while (!clipped.isEmpty() && clipped.get(clipped.size() - 1).value == ' ') {
            clipped.remove(clipped.size() - 1);
        }
        if (clipped.isEmpty()) {
            StyledDescriptionChar first = line.get(0);
            return List.of(new StyledDescriptionChar('-', first.color, first.bold, first.italic, first.encrypted, first.highlight));
        }
        StyledDescriptionChar style = clipped.get(clipped.size() - 1);
        clipped.add(new StyledDescriptionChar('-', style.color, style.bold, style.italic, style.encrypted, style.highlight));
        return clipped;
    }

    private int descriptionLineWidth(List<StyledDescriptionChar> chars) {
        int width = 0;
        for (StyledDescriptionChar ch : chars) {
            width += descriptionCharWidth(ch);
        }
        return width;
    }

    private int appendDescriptionLink(String text, int start, List<StyledDescriptionChar> chars) {
        if (text.charAt(start) != '[') return start;
        Matcher match = DESCRIPTION_LINK.matcher(text).region(start, text.length());
        if (!match.lookingAt()) return start;
        String address = match.group(2);
        try {
            if (java.net.URI.create(address).getHost() == null) return start;
        } catch (IllegalArgumentException ignored) {
            return start;
        }
        for (char letter : match.group(1).toCharArray()) {
            chars.add(new StyledDescriptionChar(letter, 0x55AAFF, false, false, false, true, false, false, null, address));
        }
        return match.end();
    }

    private List<StyledDescriptionChar> parsePlainDescriptionChars(String raw, int defaultColor) {
        List<StyledDescriptionChar> chars = new ArrayList<>();
        String text = raw == null ? "" : raw;
        for (int i = 0; i < text.length(); i++) {
            int linkEnd = appendDescriptionLink(text, i, chars);
            if (linkEnd > i) {
                i = linkEnd - 1;
                continue;
            }
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd >= 0) {
                chars.add(new StyledDescriptionChar('\0', defaultColor, false, false, false, false, text.substring(i + 1, emojiEnd)));
                i = emojiEnd;
                continue;
            }
            chars.add(new StyledDescriptionChar(text.charAt(i), defaultColor, false, false, false, false));
        }
        return chars;
    }

    private List<StyledDescriptionChar> parseDescriptionChars(String raw, int defaultColor) {
        List<StyledDescriptionChar> chars = new ArrayList<>();
        String text = raw == null ? "" : raw;
        int color = defaultColor;
        boolean bold = false;
        boolean italic = false;
        boolean encrypted = false;
        boolean underlined = false;
        boolean strikethrough = false;
        boolean highlight = false;
        for (int i = 0; i < text.length(); i++) {
            int linkEnd = appendDescriptionLink(text, i, chars);
            if (linkEnd > i) {
                i = linkEnd - 1;
                continue;
            }
            if (QuestTextFormatting.isEscapedSlash(text, i)) {
                chars.add(new StyledDescriptionChar('/', color, bold, italic, encrypted, underlined, strikethrough, highlight, null));
                i++;
                continue;
            }
            if (startsWithColorToken(text, i)) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'l') {
                    bold = !bold;
                } else if (code == 'i') {
                    italic = !italic;
                } else if (code == 'e') {
                    encrypted = !encrypted;
                } else if (code == 'h') {
                    highlight = !highlight;
                } else if (code == 'x') {
                    color = defaultColor;
                    bold = false;
                    italic = false;
                    encrypted = false;
                    underlined = false;
                    strikethrough = false;
                    highlight = false;
                } else {
                    color = GuiTextColors.token(code, defaultColor);
                }
                i += 1;
                continue;
            }
            if (startsWithVanillaFormat(text, i)) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'x') {
                    Integer hex = parseVanillaHexColor(text, i);
                    if (hex != null) {
                        color = hex;
                        bold = italic = encrypted = underlined = strikethrough = false;
                        i += 13;
                        continue;
                    }
                }
                Integer vanillaColor = vanillaColor(code);
                if (vanillaColor != null) {
                    color = vanillaColor;
                    bold = italic = encrypted = underlined = strikethrough = false;
                } else if (code == 'k') encrypted = true;
                else if (code == 'l') bold = true;
                else if (code == 'm') strikethrough = true;
                else if (code == 'n') underlined = true;
                else if (code == 'o') italic = true;
                else if (code == 'r') {
                    color = defaultColor;
                    bold = italic = encrypted = underlined = strikethrough = highlight = false;
                }
                i += 1;
                continue;
            }
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd >= 0) {
                chars.add(new StyledDescriptionChar('\0', color, bold, italic, encrypted, underlined,
                        strikethrough, highlight, text.substring(i + 1, emojiEnd)));
                i = emojiEnd;
                continue;
            }
            chars.add(new StyledDescriptionChar(text.charAt(i), color, bold, italic, encrypted, underlined,
                    strikethrough, highlight, null));
        }

        return chars;
    }

    private int progressTextColor(boolean completed) {
        return completed ? GuiTextColors.color("completedTextColor", Config.completedTextColor()) : GuiTextColors.color("incompleteTextColor", Config.incompleteTextColor());
    }

    private int descriptionCharWidth(StyledDescriptionChar ch) {
        return ch.emoji != null ? QuestEditorEmojis.glyphSize() : mc.font.width(String.valueOf(ch.value)) + (ch.bold ? 1 : 0);
    }

    private int highlightColor(int baseColor, int index) {
        float phase = (Util.getMillis() % 1800L) / 1800.0f;
        float position = (index % 36) / 36.0f;
        float distance = Math.abs(position - phase);
        distance = Math.min(distance, 1.0f - distance);
        float shine = Mth.clamp(1.0f - distance / 0.22f, 0.0f, 1.0f);
        return lightenColor(baseColor, 44 + Math.round(110.0f * shine));
    }

    private int lightenColor(int color, int amount) {
        int r = Math.min(255, ((color >>> 16) & 0xFF) + amount);
        int g = Math.min(255, ((color >>> 8) & 0xFF) + amount);
        int b = Math.min(255, (color & 0xFF) + amount);
        return (r << 16) | (g << 8) | b;
    }

    private void renderCategoryIcon(GuiGraphics graphics, QuestData.Category category, int x, int y) {
        if (category == null) return;
        String emoji = QuestEditorEmojis.nameFromIconId(category.icon);
        if (emoji != null) {
            renderScaledTextureIcon(graphics, QuestEditorEmojis.texture(emoji), x, y);
            return;
        }
        ResourceLocation customTexture = QuestEditorCustomIcons.texture(category.icon);
        if (customTexture != null) {
            renderScaledTextureIcon(graphics, customTexture, x, y);
            return;
        }
        try {
            ResourceLocation texture = ResourceLocation.parse(category.icon);
            if (texture.getPath().startsWith("textures/") && textureExists(texture)) {
                renderScaledTextureIcon(graphics, texture, x, y);
                return;
            }
        } catch (RuntimeException ignored) {
        }
        category.iconItem().ifPresent(item -> renderScaledItem(graphics, new ItemStack(item), x, y));
    }

    private void renderScaledItem(GuiGraphics gg, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty()) return;
        float scale = Config.questIconScale();
        int size = Math.max(1, Math.round(16 * scale));
        int dx = x + (16 - size) / 2;
        int dy = y + (16 - size) / 2;
        gg.pose().pushPose();
        gg.pose().translate(dx, dy, 0);
        gg.pose().scale(scale, scale, 1f);
        gg.renderItem(stack, 0, 0);
        gg.pose().popPose();
    }

    private void renderScaledTextureIcon(GuiGraphics gg, ResourceLocation texture, int x, int y) {
        if (texture == null) return;
        float scale = Config.questIconScale();
        int size = Math.max(1, Math.round(16 * scale));
        int dx = x + (16 - size) / 2;
        int dy = y + (16 - size) / 2;
        gg.pose().pushPose();
        gg.pose().translate(dx, dy, 0);
        gg.pose().scale(scale, scale, 1f);
        gg.blit(texture, 0, 0, 0, 0, 16, 16, 16, 16);
        gg.pose().popPose();
    }

    private boolean textureExists(ResourceLocation texture) {
        if (texture == null) return false;
        Boolean cached = TEXTURE_EXISTS_CACHE.get(texture);
        if (cached != null) return cached;
        boolean exists = false;
        try {
            exists = mc.getResourceManager().getResource(texture).isPresent();
        } catch (Exception ignored) {
        }
        TEXTURE_EXISTS_CACHE.put(texture, exists);
        return exists;
    }

    private void addDescriptionItemRegions(List<DescriptionLine> lines, int x, int y, int maxWidth) {
        // item ids inside descriptions become hoverable targets
        if (lines == null || lines.isEmpty() || maxWidth <= 0) return;
        float scale = textScale();
        int wrapWidth = scaledWrapWidth(maxWidth);
        int lineY = y;
        for (DescriptionLine line : lines) {
            String plain = line.plainText();
            Matcher matcher = ITEM_ID_PATTERN.matcher(plain);
            int offset = descriptionAlignmentOffset(line, wrapWidth);
            int extraSpace = descriptionExtraSpacePerGap(line, wrapWidth);
            int remainder = descriptionExtraSpaceRemainder(line, wrapWidth);
            while (matcher.find()) {
                String token = matcher.group();
                Item item = resolveItem(token);
                if (item == null) continue;
                int prefixWidth = mc.font.width(plain.substring(0, matcher.start()));
                int spacesBefore = countSpaces(plain, matcher.start());
                int justifyOffset = spacesBefore * extraSpace + Math.min(spacesBefore, remainder);
                int startX = x + Math.round((offset + prefixWidth + justifyOffset) * scale);
                int width = Math.round(mc.font.width(token) * scale);
                itemRegions.add(new ItemClickRegion(startX, lineY, width, scaledLineHeight(), new ItemStack(item)));
            }
            lineY += scaledLineHeight();
        }
    }

    private int descriptionAlignmentOffset(DescriptionLine line, int wrapWidth) {
        String alignment = Config.descriptionTextAlignment();
        if ("center".equals(alignment)) {
            return Math.max(0, (wrapWidth - line.width) / 2);
        }
        if ("right".equals(alignment)) {
            return Math.max(0, wrapWidth - line.width);
        }
        return 0;
    }

    private int descriptionExtraSpacePerGap(DescriptionLine line, int wrapWidth) {
        if (!"adjust".equals(Config.descriptionTextAlignment()) || !Config.enableDescriptionTextWrapping() || !line.justify) return 0;
        int gaps = line.spaceCount();
        if (gaps <= 0) return 0;
        return Math.max(0, (wrapWidth - line.width) / gaps);
    }

    private int descriptionExtraSpaceRemainder(DescriptionLine line, int wrapWidth) {
        if (!"adjust".equals(Config.descriptionTextAlignment()) || !Config.enableDescriptionTextWrapping() || !line.justify) return 0;
        int gaps = line.spaceCount();
        if (gaps <= 0) return 0;
        return Math.max(0, (wrapWidth - line.width) % gaps);
    }

    private int countSpaces(String text, int endExclusive) {
        int count = 0;
        int end = Math.max(0, Math.min(text.length(), endExclusive));
        for (int i = 0; i < end; i++) {
            if (text.charAt(i) == ' ') count++;
        }
        return count;
    }

    private Component formatColorCodes(String raw, int defaultColor) {
        if (!Config.enableDescriptionColors()) {
            return Component.literal(stripColorTokens(raw)).withStyle(Style.EMPTY.withColor(defaultColor));
        }
        MutableComponent out = Component.empty();
        String text = raw == null ? "" : raw;
        int current = defaultColor;
        boolean bold = false;
        boolean italic = false;
        boolean encrypted = false;
        int segStart = 0;
        for (int i = 0; i < text.length(); i++) {
            if (startsWithColorToken(text, i)) {
                if (i > segStart) {
                    out.append(Component.literal(text.substring(segStart, i))
                            .withStyle(Style.EMPTY.withColor(current).withBold(bold).withItalic(italic).withObfuscated(encrypted)));
                }
                char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'l') {
                    bold = !bold;
                } else if (code == 'i') {
                    italic = !italic;
                } else if (code == 'e') {
                    encrypted = !encrypted;
                } else if (code == 'h') {
                    // highlight animation is rendered by drawFormattedDescription
                } else if (code == 'x') {
                    current = defaultColor;
                    bold = false;
                    italic = false;
                    encrypted = false;
                } else {
                    current = GuiTextColors.token(code, defaultColor);
                }
                i += 1;
                segStart = i + 1;
            }
        }
        if (segStart < text.length()) {
            out.append(Component.literal(text.substring(segStart))
                    .withStyle(Style.EMPTY.withColor(current).withBold(bold).withItalic(italic).withObfuscated(encrypted)));
        }
        return out;
    }

    // strip color tokens from raw description text
    private String stripColorTokens(String raw) {
        String text = raw == null ? "" : raw;
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            if (startsWithColorToken(text, i)) {
                i += 1;
                continue;
            }
            if (startsWithVanillaFormat(text, i)) {
                if (Character.toLowerCase(text.charAt(i + 1)) == 'x' && parseVanillaHexColor(text, i) != null) i += 13;
                else i += 1;
                continue;
            }
            out.append(text.charAt(i));
        }
        return out.toString();
    }

    // detect inline color tokens
    private boolean startsWithColorToken(String text, int index) {
        return index + 1 < text.length()
                && text.charAt(index) == '/'
                && isColorTokenCode(text.charAt(index + 1));
    }

    // validate supported inline color token codes
    private boolean isColorTokenCode(char code) {
        return switch (Character.toLowerCase(code)) {
            case 'w', 'r', 'g', 'b', 'y', 'o', 'a', 'p', 'x', 'l', 'i', 'e', 'h' -> true;
            default -> false;
        };
    }

    // map inline color tokens to final colors
    // extract loot table ids from reward commands
    private String lootTableIdFromCommand(String command) {
        if (command == null) return "";
        String trimmed = command.trim();
        if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();
        String prefix = "loot give @s loot ";
        if (!trimmed.regionMatches(true, 0, prefix, 0, prefix.length())) return "";
        return trimmed.substring(prefix.length()).trim();
    }

    // count reward commands that spawn loot tables
    private int computeCommandLootRewardCount() {
        if (quest == null || quest.rewards == null || quest.rewards.commands == null) return 0;
        int total = 0;
        for (QuestData.CommandReward cr : quest.rewards.commands) {
            if (cr != null && !lootTableIdFromCommand(cr.command).isBlank()) total++;
        }
        return total;
    }

    // turn loot table ids into readable labels
    private String prettyLootTableName(String lootTableId) {
        if (lootTableId == null || lootTableId.isBlank()) return Component.translatable("ui.boundless.questbook.unknown").getString();
        String cleaned = lootTableId;
        int colon = cleaned.indexOf(':');
        if (colon >= 0 && colon + 1 < cleaned.length()) cleaned = cleaned.substring(colon + 1);
        if (cleaned.startsWith("chests/")) cleaned = cleaned.substring("chests/".length());
        else if (cleaned.startsWith("entities/")) cleaned = cleaned.substring("entities/".length());
        cleaned = cleaned.replace('/', ' ').replace('_', ' ').trim();
        if (cleaned.isBlank()) return Component.translatable("ui.boundless.questbook.unknown").getString();
        String[] parts = cleaned.split("\\s+");
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) out.append(part.substring(1));
        }
        return out.toString();
    }

    // choose an icon for loot table rewards
    private ItemStack lootTableIcon(String lootTableId) {
        if (lootTableId == null || lootTableId.isBlank()) return new ItemStack(Items.CHEST);
        String namespace = "minecraft";
        String path = lootTableId;
        int colon = lootTableId.indexOf(':');
        if (colon >= 0) {
            namespace = lootTableId.substring(0, colon);
            if (colon + 1 < lootTableId.length()) path = lootTableId.substring(colon + 1);
        }
        if (path.startsWith("entities/")) {
            String entityPath = path.substring("entities/".length());
            Item egg = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(namespace, entityPath + "_spawn_egg")).orElse(null);
            if (egg == null) {
                egg = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("minecraft", "zombie_spawn_egg")).orElse(Items.ZOMBIE_SPAWN_EGG);
            }
            return new ItemStack(egg);
        }
        return new ItemStack(Items.CHEST);
    }

    // resolve item and block tags into item stacks
    private List<Item> resolveTagItems(ResourceLocation tagId) {
        // tag resolution is cached for repeated detail rendering
        List<Item> cached = TAG_ITEM_CACHE.get(tagId);
        if (cached != null) return cached;

        List<Item> out = new ArrayList<>();
        var itemTag = net.minecraft.tags.TagKey.create(Registries.ITEM, tagId);
        for (Item it : BuiltInRegistries.ITEM) {
            if (it.builtInRegistryHolder().is(itemTag)) out.add(it);
        }
        if (out.isEmpty()) {
            var blockTag = net.minecraft.tags.TagKey.create(Registries.BLOCK, tagId);
            for (Item it : BuiltInRegistries.ITEM) {
                if (it instanceof BlockItem bi && bi.getBlock().builtInRegistryHolder().is(blockTag)) {
                    out.add(it);
                }
            }
        }
        List<Item> resolved = out.isEmpty() ? List.of() : List.copyOf(out);
        TAG_ITEM_CACHE.put(tagId, resolved);
        return resolved;
    }

    // create synced text input fields for field targets
    private EditBox createInputBox() {
        // field targets use a small input box beside progress text
        EditBox box = new EditBox(mc.font, 0, 0, 40, 16, Component.empty());
        box.setMaxLength(128);
        box.setResponder(value -> {
            if (quest == null || quest.completion == null || quest.completion.targets == null || mc.player == null) return;
            for (QuestData.Target target : quest.completion.targets) {
                if (target == null || !target.isFieldInput()) continue;
                String key = quest.id + ":field:" + target.id;
                EditBox targetBox = inputBoxes.get(key);
                if (targetBox != box) continue;
                String normalized = value == null ? "" : value.trim();
                QuestTracker.setFieldInputProgress(mc.player, key, normalized);
                PacketDistributor.sendToServer(new BoundlessNetwork.UpdateFieldInput(quest.id, target.id, normalized));
                break;
            }
        });
        return box;
    }

    // open jei for clicked items when available
    private boolean openJeiForStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !JeiCompat.isJeiInstalled()) return false;
        return JeiCompat.showItem(stack, true) || JeiCompat.showItem(stack, false);
    }

    // scroll quest details inside the viewport
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!this.visible || !this.active) return false;

        int contentTop = this.getY() + (Config.stickyDescriptionHeaders() ? HEADER_HEIGHT : 0);
        int contentBottom = complete.getY() - CONTENT_BOTTOM_MARGIN;

        if (mouseX < this.getX() || mouseX > this.getX() + this.width) return false;
        if (mouseY < contentTop || mouseY > contentBottom) return false;

        int viewportH = Math.max(0, contentBottom - contentTop);
        int maxScroll = Math.max(0, measuredContentHeight + BOTTOM_PADDING - viewportH);
        if (maxScroll <= 0) return false;

        scrollY = Mth.clamp(scrollY - (float) (delta * 12), 0f, maxScroll);
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return mouseScrolled(mouseX, mouseY, deltaY);
    }

    // handle button clicks links and item clicks
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // clicks first check buttons then text and item regions
        if (!this.visible || !this.active) return false;
        if (button == 0 && mediaRender.restartContains(mouseX, mouseY)) {
            QuestMediaRenderer.restart(mediaRender.path());
            return true;
        }

        if (button == 0) {
            EditBox clicked = null;
            for (EditBox box : inputBoxes.values()) {
                if (!box.visible || !box.active) continue;
                boolean inside = mouseX >= box.getX() && mouseX <= box.getX() + box.getWidth()
                        && mouseY >= box.getY() && mouseY <= box.getY() + box.getHeight();
                if (inside) {
                    clicked = box;
                    break;
                }
            }
            if (clicked != null) {
                for (EditBox box : inputBoxes.values()) {
                    box.setFocused(box == clicked);
                }
                clicked.mouseClicked(mouseX, mouseY, button);
                return true;
            }
            for (EditBox box : inputBoxes.values()) {
                box.setFocused(false);
            }
        }

        for (EditBox box : inputBoxes.values()) {
            if (!box.visible || !box.active) continue;
            if (box.mouseClicked(mouseX, mouseY, button)) return true;
        }

        if (pin.visible && pin.active && pin.isMouseOver(mouseX, mouseY)) {
            pin.onPress();
            return true;
        }

        if (edit.visible && edit.active && edit.isMouseOver(mouseX, mouseY)) {
            edit.onPress();
            return true;
        }

        if (scroll.visible && scroll.active && scroll.isMouseOver(mouseX, mouseY)) {
            scroll.onPress();
            return true;
        }

        if (button == 0) {
            for (DepClickRegion region : descriptionLinks) {
                if (region.contains(mouseX, mouseY) && mc.screen != null) {
                    ConfirmLinkScreen.confirmLinkNow(mc.screen, region.questId, false);
                    return true;
                }
            }
        }

        for (DepClickRegion r : depRegions) {
            if (r.contains(mouseX, mouseY)) {
                if ("__desc_toggle__".equals(r.questId)) {
                    descExpanded = !descExpanded;
                    invalidateLayoutCache();
                    return true;
                }

                QuestData.Quest depQuest = QuestData.byId(r.questId).orElse(null);
                if (depQuest != null) {
                    setQuest(depQuest);
                    return true;
                }
            }
        }

        if (button == 0) {
            for (ItemClickRegion region : itemRegions) {
                if (region.jeiEnabled && region.contains(mouseX, mouseY) && openJeiForStack(region.stack)) {
                    return true;
                }
            }
        }

        return false;
    }

    // forward key input into active field boxes
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (EditBox box : inputBoxes.values()) {
            if (!box.visible || !box.active) continue;
            if (box.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // forward typed text into active field boxes
    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        for (EditBox box : inputBoxes.values()) {
            if (!box.visible || !box.active) continue;
            if (box.charTyped(codePoint, modifiers)) return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}

    // pin and unpin the active quest
    private static final class PinButton extends AbstractButton {

        public PinButton(int x, int y) {
            super(x, y, 10, 10, Component.empty());
        }

        @Override
        public void onPress() {
            PinnedQuestHud.toggleCurrentQuest();
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            boolean pinned = PinnedQuestHud.isPinnedCurrentQuest();
            boolean hovered = this.isMouseOver(mouseX, mouseY);
            ResourceLocation tex = pinned
                    ? (hovered ? TEX_UNPIN_HOVER : TEX_UNPIN)
                    : (hovered ? TEX_PIN_HOVER : TEX_PIN);

            gg.pose().pushPose();
            gg.pose().translate(getX(), getY(), 0);
            gg.pose().scale(0.5f, 0.5f, 1.0f);
            gg.blit(tex, 0, 0, 0, 0, 20, 20, 20, 20);
            gg.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private boolean startsWithVanillaFormat(String text, int index) {
        if (index + 1 >= text.length()) return false;
        char prefix = text.charAt(index);
        char code = Character.toLowerCase(text.charAt(index + 1));
        return (prefix == '\u00a7' || prefix == '&') && "0123456789abcdefklmnorx".indexOf(code) >= 0;
    }

    private Integer parseVanillaHexColor(String text, int index) {
        if (index + 13 >= text.length()) return null;
        char prefix = text.charAt(index);
        StringBuilder hex = new StringBuilder(6);
        for (int pair = 0; pair < 6; pair++) {
            int marker = index + 2 + pair * 2;
            if (text.charAt(marker) != prefix) return null;
            char digit = text.charAt(marker + 1);
            if (Character.digit(digit, 16) < 0) return null;
            hex.append(digit);
        }
        try {
            return Integer.parseInt(hex.toString(), 16);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer vanillaColor(char code) {
        return switch (Character.toLowerCase(code)) {
            case '0' -> 0x000000;
            case '1' -> 0x0000AA;
            case '2' -> 0x00AA00;
            case '3' -> 0x00AAAA;
            case '4' -> 0xAA0000;
            case '5' -> 0xAA00AA;
            case '6' -> 0xFFAA00;
            case '7' -> 0xAAAAAA;
            case '8' -> 0x555555;
            case '9' -> 0x5555FF;
            case 'a' -> 0x55FF55;
            case 'b' -> 0x55FFFF;
            case 'c' -> 0xFF5555;
            case 'd' -> 0xFF55FF;
            case 'e' -> 0xFFFF55;
            case 'f' -> 0xFFFFFF;
            default -> null;
        };
    }

    private boolean canQuickEdit() {
        return Config.quickEdit() && BoundlessPermissions.canManageQuests();
    }

    private static final class EditButton extends AbstractButton {
        private final Runnable onPress;

        private EditButton(int x, int y, Runnable onPress) {
            super(x, y, 10, 10, Component.empty());
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            if (onPress != null) onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            ResourceLocation texture = isMouseOver(mouseX, mouseY) ? TEX_EDIT_HOVER : TEX_EDIT;
            graphics.pose().pushPose();
            graphics.pose().translate(getX(), getY(), 0);
            graphics.pose().scale(0.5f, 0.5f, 1.0f);
            graphics.blit(texture, 0, 0, 0, 0, 20, 20, 20, 20);
            graphics.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
        }
    }

    // create quest completion scrolls from the details panel
    private static final class ScrollButton extends AbstractButton {
        private final Runnable onPress;

        private ScrollButton(int x, int y, Runnable onPress) {
            super(x, y, 10, 10, Component.empty());
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            if (onPress != null) onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            gg.pose().pushPose();
            gg.pose().translate(getX(), getY(), 0);
            gg.pose().scale(0.5f, 0.5f, 1.0f);
            gg.blit(TEX_SCROLL, 0, 0, 0, 0, 20, 20, 20, 20);
            gg.pose().popPose();
            if (this.isMouseOver(mouseX, mouseY)) {
                gg.renderTooltip(Minecraft.getInstance().font, Component.translatable("ui.boundless.questbook.create_scroll"), mouseX, mouseY);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    // return from quest details to the quest list
    private static final class BackButton extends AbstractButton {
        private static final ResourceLocation TEX_NORMAL =
                ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_back.png");
        private static final ResourceLocation TEX_HOVER =
                ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_back_hovered.png");

        private final Runnable onPress;

        public BackButton(int x, int y, Runnable onPress) {
            super(x, y, 24, 20, Component.empty());
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            if (onPress != null) onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.isMouseOver(mouseX, mouseY);
            ResourceLocation tex = hovered ? TEX_HOVER : TEX_NORMAL;
            gg.blit(tex, getX(), getY(), 0, 0, this.width, this.height, this.width, this.height);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    // claim complete restart or acknowledge the quest
    private static final class CompleteButton extends AbstractButton {
        private final Runnable onPress;
        private boolean undoReject;

        public CompleteButton(int x, int y, Runnable onPress) {
            super(x, y, 68, 20, Component.translatable("quest.boundless.complete"));
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            if (onPress != null) onPress.run();
        }

        public void setUndoReject(boolean undoReject) {
            this.undoReject = undoReject;
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(gg, mouseX, mouseY, partialTick);
        }

        @Override
        public void renderString(GuiGraphics gg, net.minecraft.client.gui.Font font, int color) {
            ResourceLocation icon = undoReject ? TEX_REVERT : TEX_COMPLETE;
            int iconX = getX() + 6;
            int iconY = getY() + (getHeight() - 9) / 2;
            gg.blit(icon, iconX, iconY, 0, 0, 9, 9, 9, 9);
            int textX = iconX + 13;
            int textY = getY() + (this.height - font.lineHeight) / 2 + 1;
            String text = font.plainSubstrByWidth(getMessage().getString(), Math.max(0, getX() + getWidth() - textX - 3));
            gg.drawString(font, text, textX, textY, color, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    // reject optional quests with a confirmation step
    private static final class RejectButton extends AbstractButton {
        private final Runnable onPress;
        private boolean optionalAllowed;
        private boolean confirmArmed;

        public RejectButton(int x, int y, Runnable onPress) {
            super(x, y, 24, 20, Component.translatable("ui.boundless.questbook.reject"));
            this.onPress = onPress;
        }

        public void setOptionalAllowed(boolean v) {
            this.optionalAllowed = v;
        }

        public void resetConfirmState() {
            this.confirmArmed = false;
            setMessage(Component.translatable("ui.boundless.questbook.reject"));
        }

        @Override
        public void onPress() {
            if (!this.active) return;
            if (!this.confirmArmed) {
                this.confirmArmed = true;
                setMessage(Component.translatable("ui.boundless.questbook.confirm_reject"));
                return;
            }
            this.confirmArmed = false;
            if (onPress != null) onPress.run();
            this.active = false;
            this.visible = false;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!this.visible || button != 0) return false;
            boolean over = this.isMouseOver(mouseX, mouseY);
            if (this.confirmArmed && !over) {
                resetConfirmState();
                return false;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            if (!this.active && this.confirmArmed) resetConfirmState();
            ResourceLocation texture = !this.active ? TEX_REJECT_DISABLED
                    : (this.confirmArmed || this.isMouseOver(mouseX, mouseY) ? TEX_REJECT_HOVER : TEX_REJECT);
            gg.blit(texture, getX(), getY(), 0, 0, 24, 20, 24, 20);

            if (this.isMouseOver(mouseX, mouseY)) {
                Component tooltip = !this.active && !optionalAllowed
                        ? Component.translatable("ui.boundless.questbook.not_optional")
                        : getMessage();
                gg.renderTooltip(Minecraft.getInstance().font, tooltip, mouseX, mouseY);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }
}
