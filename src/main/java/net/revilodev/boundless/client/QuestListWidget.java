package net.revilodev.boundless.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestTracker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public final class QuestListWidget extends AbstractWidget {

    // quest row textures for each quest state
    private static final ResourceLocation ROW_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget.png");
    private static final ResourceLocation ROW_TEX_DISABLED =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_disabled.png");
    private static final ResourceLocation ROW_TEX_REDEEMABLE =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_redeemable.png");
    private static final ResourceLocation ROW_TEX_COMPLETED =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_completed.png");
    private static final ResourceLocation ROW_TEX_DISCARDED =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_discarded.png");
    private static final ResourceLocation ATTENTION =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/attention.png");
    private static final Map<ResourceLocation, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();
    private static final Map<String, Boolean> SUBCATEGORY_OPEN_STATES = new HashMap<>();

    private final Minecraft mc = Minecraft.getInstance();
    private final List<QuestData.Quest> quests = new ArrayList<>();
    private final Consumer<QuestData.Quest> onClick;

    // scrolling and row sizing
    private float scrollY = 0;
    private double scrollbarGrab = -1;
    private boolean showScrollbar = true;

    public void setShowScrollbar(boolean showScrollbar) {
        this.showScrollbar = showScrollbar;
        scrollbarGrab = -1;
    }
    private final int rowH = 27;
    private final int pad = 1;
    private final int subHeaderH = 12;

    // cached visible rows
    private String category = "all";
    private String background = "";
    private float backgroundTileScale = 0.5f;
    private boolean backgroundDarkening;
    private float backgroundDarkeningOpacity = 0.45f;
    private int backgroundX;
    private int backgroundY;
    private int backgroundWidth;
    private int backgroundHeight;
    private boolean customBackgroundBounds;
    private boolean bypassFilters = false;
    private List<RowEntry> cachedRows = List.of();
    private int cachedContentHeight = 0;
    private long cachedTick = Long.MIN_VALUE;
    private String cachedCategory = null;
    private boolean cachedBypassFilters = false;
    private boolean cachedAllowCompleted = false;
    private boolean cachedAllowRejected = false;
    private boolean cachedAllowLocked = true;
    private final Map<String, QuestRenderState> cachedQuestStates = new HashMap<>();
    private long cachedQuestStateTick = Long.MIN_VALUE;
    private String searchQuery = "";
    private int topInset = 0;
    private boolean useConfigScaling = true;

    public QuestListWidget(int x, int y, int w, int h, Consumer<QuestData.Quest> onClick) {
        super(x, y, w, h, Component.empty());
        this.onClick = onClick;
    }

    // replace the quest source with the current sorted list
    public void setQuests(Iterable<QuestData.Quest> qs) {
        quests.clear();
        for (QuestData.Quest q : qs) quests.add(q);
        quests.sort(Comparator.comparing(QuestData.Quest::sourceSortKey));
        scrollY = 0;
        invalidateRowsCache();
    }

    public void beginQuestLoad() {
        quests.clear();
        scrollY = 0;
        invalidateRowsCache();
    }

    public void appendQuests(List<QuestData.Quest> loadedQuests) {
        if (loadedQuests == null || loadedQuests.isEmpty()) return;
        quests.addAll(loadedQuests);
        invalidateRowsCache();
    }

    // filter the list to one category or all
    public void setCategory(String cat) {
        category = cat == null ? "all" : cat;
        QuestData.Category categoryData = QuestData.categoryById(category).orElse(null);
        background = categoryData == null ? "" : categoryData.background;
        backgroundTileScale = categoryData == null ? 0.5f : categoryData.backgroundTileScale;
        backgroundDarkening = categoryData != null && categoryData.backgroundDarkening;
        backgroundDarkeningOpacity = categoryData == null ? 0.45f : categoryData.backgroundDarkeningOpacity;
        scrollY = 0;
        invalidateRowsCache();
    }

    // bypass category and visibility filters
    public void setBypassFilters(boolean bypass) {
        this.bypassFilters = bypass;
        invalidateRowsCache();
    }

    // sync list bounds with the parent panel
    public void setBounds(int x, int y, int w, int h) {
        this.setX(x);
        this.setY(y);
        this.width = w;
        this.height = h;
    }

    public void setBackgroundBounds(int x, int y, int width, int height) {
        backgroundX = x;
        backgroundY = y;
        backgroundWidth = width;
        backgroundHeight = height;
        customBackgroundBounds = true;
    }

    // apply the live quest search text
    public void setSearchQuery(String searchQuery) {
        String next = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        if (Objects.equals(this.searchQuery, next)) return;
        this.searchQuery = next;
        scrollY = 0;
        invalidateRowsCache();
    }

    // reserve space for the search box above the list
    public void setTopInset(int topInset) {
        this.topInset = Math.max(0, topInset);
    }

    // disable config scaling for reused list variants
    public void setUseConfigScaling(boolean useConfigScaling) {
        this.useConfigScaling = useConfigScaling;
    }

    private float configuredTextScale() {
        return useConfigScaling ? Config.questTextScale() : 1.0f;
    }

    private float configuredIconScale() {
        return useConfigScaling ? Config.questIconScale() : 1.0f;
    }

    private int configuredWidgetTextColor() {
        return useConfigScaling ? GuiTextColors.color("questWidgetTextColor", Config.questWidgetTextColor()) : 0xFFFFFF;
    }

    // row model for headers and quests
    private static final class RowEntry {
        final QuestData.SubCategory subCategory;
        final QuestData.Quest quest;

        RowEntry(QuestData.SubCategory subCategory) {
            this.subCategory = subCategory;
            this.quest = null;
        }

        RowEntry(QuestData.Quest quest) {
            this.quest = quest;
            this.subCategory = null;
        }

        boolean isHeader() {
            return subCategory != null;
        }
    }

    private static final class QuestRenderState {
        final QuestTracker.Status status;
        final boolean dependenciesMet;
        Boolean ready;

        QuestRenderState(QuestTracker.Status status, boolean dependenciesMet) {
            this.status = status;
            this.dependenciesMet = dependenciesMet;
        }
    }

    // build a stable key for sub category open state
    private String subKey(String cat, String subId) {
        String c = cat == null ? "" : cat;
        String s = subId == null ? "" : subId;
        return c + "::" + s;
    }

    // remember whether a sub category is expanded
    private boolean isSubOpen(QuestData.SubCategory sc) {
        if (sc == null) return true;
        String key = subKey(sc.category, sc.id);
        return SUBCATEGORY_OPEN_STATES.getOrDefault(key, sc.defaultOpen);
    }

    // collapse or expand one sub category group
    private void toggleSubOpen(QuestData.SubCategory sc) {
        if (sc == null) return;
        String key = subKey(sc.category, sc.id);
        boolean next = !isSubOpen(sc);
        SUBCATEGORY_OPEN_STATES.put(key, next);
        invalidateRowsCache();
    }

    // turn raw ids into readable labels
    private String prettifyId(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String clean = raw.replace('_', ' ').replace('-', ' ').trim();
        String[] parts = clean.split("\\s+");
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) out.append(part.substring(1));
        }
        return out.toString();
    }

    // draw scaled text without changing callers
    private void drawScaledString(GuiGraphics gg, String text, float scale, int x, int y, int color) {
        if (text == null || text.isEmpty()) return;
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        gg.drawString(mc.font, text, Mth.floor(x * inv), Mth.floor(y * inv), color, false);
        gg.pose().popPose();
    }

    private void drawScaledString(GuiGraphics gg, Component text, float scale, int x, int y, int color) {
        if (text == null || text.getString().isEmpty()) return;
        gg.pose().pushPose();
        gg.pose().scale(scale, scale, 1f);
        float inv = 1f / scale;
        gg.drawString(mc.font, text.getVisualOrderText(), Mth.floor(x * inv), Mth.floor(y * inv), color, false);
        gg.pose().popPose();
    }

    // check whether the selected category is unlocked
    private boolean categoryUnlocked(String catId) {
        var c = QuestData.categoryById(catId).orElse(null);
        if (mc.player == null) return true;
        return QuestData.isCategoryUnlocked(c, mc.player);
    }

    // decide if a quest belongs in the all tab
    private boolean includeInAll(QuestData.Quest q) {
        if (mc.player == null) return true;
        return QuestData.includeQuestInAll(q, mc.player);
    }

    // filter quests by the active category
    private boolean matchesCategory(QuestData.Quest q) {
        if (bypassFilters) return true;
        if (Config.isCategoryDisabled(q.category)) return false;
        if ("all".equalsIgnoreCase(category)) return includeInAll(q);
        if (!q.category.equalsIgnoreCase(category)) return false;
        return categoryUnlocked(q.category);
    }

    // hide quests that should not appear yet
    private boolean isActuallyVisible(QuestData.Quest q) {
        if (bypassFilters) return true;
        if (mc.player == null) return true;
        QuestRenderState state = questState(q);
        if (state.status != QuestTracker.Status.INCOMPLETE) return true;
        if (q.hiddenUnderDependency && !q.dependencies.isEmpty() && !state.dependenciesMet) return false;
        return true;
    }

    // apply redeemed rejected and locked filters
    private boolean passesFilters(QuestData.Quest q) {
        if (bypassFilters) return true;
        if (mc.player == null) return true;

        QuestRenderState state = questState(q);

        if (!QuestFilterBar.allowCompleted() && state.status == QuestTracker.Status.REDEEMED) {
            return false;
        }

        if (!QuestFilterBar.allowRejected() && state.status == QuestTracker.Status.REJECTED) {
            return false;
        }

        if (!QuestFilterBar.allowLocked() && !state.dependenciesMet) {
            return false;
        }

        return true;
    }

    // match quests against the current search text
    private boolean matchesSearch(QuestData.Quest q) {
        if (q == null) return false;
        if (searchQuery == null || searchQuery.isBlank()) return true;
        return q.name != null && q.name.toLowerCase(java.util.Locale.ROOT).contains(searchQuery);
    }

    // build the visible list rows from quests and sub categories
    private List<RowEntry> buildRows() {
        List<RowEntry> rows = new ArrayList<>();
        if (mc.player == null) return rows;

        List<QuestData.Quest> ungrouped = new ArrayList<>();
        Map<String, List<QuestData.Quest>> grouped = new HashMap<>();

        for (QuestData.Quest q : quests) {
            if (!matchesCategory(q)) continue;
            if (!isActuallyVisible(q)) continue;
            if (!passesFilters(q)) continue;
            if (!matchesSearch(q)) continue;

            if (q.subCategory == null || q.subCategory.isBlank()) {
                ungrouped.add(q);
            } else {
                String key = subKey(q.category, q.subCategory);
                grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(q);
            }
        }

        for (QuestData.Quest q : ungrouped) {
            rows.add(new RowEntry(q));
        }

        Set<String> seen = new HashSet<>();
        List<QuestData.SubCategory> subCats = "all".equalsIgnoreCase(category)
                ? QuestData.subCategoriesAllOrdered()
                : QuestData.subCategoriesForCategory(category);

        for (QuestData.SubCategory sc : subCats) {
            String key = subKey(sc.category, sc.id);
            List<QuestData.Quest> qs = grouped.get(key);
            if (qs == null || qs.isEmpty()) continue;

            rows.add(new RowEntry(sc));
            if (isSubOpen(sc)) {
                for (QuestData.Quest q : qs) rows.add(new RowEntry(q));
            }
            seen.add(key);
        }

        for (var entry : grouped.entrySet()) {
            if (seen.contains(entry.getKey())) continue;
            List<QuestData.Quest> qs = entry.getValue();
            if (qs == null || qs.isEmpty()) continue;

            QuestData.Quest first = qs.get(0);
            QuestData.SubCategory sc = new QuestData.SubCategory(
                    first.subCategory,
                    first.category,
                    first.icon,
                    prettifyId(first.subCategory),
                    0,
                    true,
                    List.of(),
                    ""
            );

            rows.add(new RowEntry(sc));
            if (isSubOpen(sc)) {
                for (QuestData.Quest q : qs) rows.add(new RowEntry(q));
            }
        }

        return rows;
    }

    // drop cached rows when visible state changes
    private void invalidateRowsCache() {
        cachedRows = List.of();
        cachedContentHeight = 0;
        cachedTick = Long.MIN_VALUE;
        cachedQuestStates.clear();
        cachedQuestStateTick = Long.MIN_VALUE;
    }

    private QuestRenderState questState(QuestData.Quest quest) {
        long tick = mc.level == null ? Long.MIN_VALUE : mc.level.getGameTime();
        if (cachedQuestStateTick != tick) {
            cachedQuestStates.clear();
            cachedQuestStateTick = tick;
        }
        return cachedQuestStates.computeIfAbsent(quest.id, ignored -> new QuestRenderState(
                QuestTracker.getStatus(quest, mc.player),
                QuestTracker.dependenciesMet(quest, mc.player)
        ));
    }

    private boolean isReady(QuestData.Quest quest, QuestRenderState state) {
        if (!state.dependenciesMet) return false;
        if (state.ready == null) state.ready = QuestTracker.isReady(quest, mc.player);
        return state.ready;
    }

    // rebuild rows only when list state changes
    private List<RowEntry> rowsForCurrentState() {
        if (mc.player == null) return List.of();

        long tick = mc.level != null ? mc.level.getGameTime() : Long.MIN_VALUE;
        boolean allowCompleted = QuestFilterBar.allowCompleted();
        boolean allowRejected = QuestFilterBar.allowRejected();
        boolean allowLocked = QuestFilterBar.allowLocked();

        boolean stale = cachedTick != tick
                || !Objects.equals(cachedCategory, category)
                || cachedBypassFilters != bypassFilters
                || cachedAllowCompleted != allowCompleted
                || cachedAllowRejected != allowRejected
                || cachedAllowLocked != allowLocked;

        if (stale) {
            cachedRows = buildRows();
            cachedContentHeight = contentHeight(cachedRows);
            cachedTick = tick;
            cachedCategory = category;
            cachedBypassFilters = bypassFilters;
            cachedAllowCompleted = allowCompleted;
            cachedAllowRejected = allowRejected;
            cachedAllowLocked = allowLocked;
        }

        return cachedRows;
    }

    // pick the rendered height for each row type
    private int rowHeight(RowEntry row) {
        if (row == null) return 0;
        return (row.isHeader() ? subHeaderH : rowH) + pad;
    }

    // measure total scrollable list height
    private int contentHeight(List<RowEntry> rows) {
        int total = 0;
        for (RowEntry row : rows) {
            total += rowHeight(row);
        }
        return total;
    }

    private int contentHeight() {
        rowsForCurrentState();
        return cachedContentHeight;
    }

    // render the current quest rows inside the scissor area
    @Override
    protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float pt) {
        if (!visible || mc.player == null) return;

        RenderSystem.enableBlend();
        QuestCategoryBackgroundRenderer.render(gg, background, backgroundDarkening, backgroundDarkeningOpacity,
                backgroundTileScale,
                customBackgroundBounds ? backgroundX : getX(),
                customBackgroundBounds ? backgroundY : getY(),
                customBackgroundBounds ? backgroundWidth : width,
                customBackgroundBounds ? backgroundHeight : height);
        int contentTop = getY() + topInset;
        int viewportHeight = Math.max(0, height - topInset);
        gg.enableScissor(getX(), contentTop, getX() + width, contentTop + viewportHeight);

        int yOff = contentTop - Mth.floor(scrollY);
        int yCursor = yOff;

        List<RowEntry> rows = rowsForCurrentState();
        List<HeaderRender> visibleHeaders = new ArrayList<>();
        boolean hideIcons = Config.hideQuestWidgetIcons();
        int widgetTextColor = configuredWidgetTextColor();
        for (RowEntry row : rows) {
            int h = row.isHeader() ? subHeaderH : rowH;
            int top = yCursor;

            if (top > contentTop + viewportHeight) break;
            if (top + h < contentTop) {
                yCursor += rowHeight(row);
                continue;
            }

            if (row.isHeader()) {
                visibleHeaders.add(new HeaderRender(row.subCategory, top));
            } else {
                QuestData.Quest q = row.quest;
                QuestRenderState state = questState(q);
                QuestTracker.Status st = state.status;
                boolean deps = state.dependenciesMet;
                boolean ready = isReady(q, state);

                ResourceLocation tex;
                if (!deps) {
                    tex = ROW_TEX_DISABLED;
                } else if (st == QuestTracker.Status.REJECTED) {
                    tex = ROW_TEX_DISCARDED;
                } else if (st == QuestTracker.Status.REDEEMED) {
                    tex = ROW_TEX_COMPLETED;
                } else if (ready) {
                    tex = ROW_TEX_REDEEMABLE;
                } else {
                    tex = ROW_TEX;
                }

                boolean hovered = this.active
                        && mouseX >= getX() && mouseX <= getX() + width
                        && mouseY >= top && mouseY <= top + h;
                blitQuestWidget(gg, tex, getX(), top, 127, 27, hovered);

                int textX = getX() + 23;
                if (!hideIcons) {
                    renderQuestIcon(gg, q, getX() + 6, top + 5);
                } else {
                    textX = getX() + 6;
                }

                float textScale = configuredTextScale();
                String name = q.name == null ? "" : q.name;
                boolean attention = deps && QuestTracker.canAcknowledge(q, mc.player);
                int maxW = getX() + width - textX - (attention ? 10 : 4);
                int maxWUnscaled = maxW > 0 ? (int) (maxW / textScale) : 0;
                int textColor = deps ? widgetTextColor : 0xA0A0A0;
                Component formattedName = QuestTextFormatting.componentByWidth(
                        name, textColor, mc.font, maxWUnscaled);
                int textH = Math.round(mc.font.lineHeight * textScale);
                int textY = top + (h - textH) / 2 + 1;
                drawScaledString(gg, formattedName, textScale, textX, textY, textColor);
                if (attention) {
                    gg.blit(ATTENTION, getX() + width - 8, top + 7, 0, 0, 6, 13, 6, 13);
                }
            }

            yCursor += rowHeight(row);
        }

        gg.pose().pushPose();
        gg.pose().translate(0, 0, 400);
        for (HeaderRender header : visibleHeaders) {
            renderSubCategoryHeader(gg, header.subCategory, header.y, hideIcons, widgetTextColor);
        }
        gg.pose().popPose();

        gg.disableScissor();

        int content = contentHeight(rows);
        if (showScrollbar && viewportHeight > 0 && content > viewportHeight) {
            int thumb = scrollbarHeight(viewportHeight, content);
            int thumbY = scrollbarY(viewportHeight, content, thumb);
            QuestPanelSlider.render(gg, getX() + width + 4, contentTop, viewportHeight, thumbY, thumb);
        }
    }

    private void renderSubCategoryHeader(GuiGraphics gg, QuestData.SubCategory activeHeader, int contentTop,
                                         boolean hideIcons, int widgetTextColor) {
        int h = subHeaderH;
        float iconScale = 0.45f * configuredIconScale();
        int iconSize = (int) (16 * iconScale);
        int iconX = getX() + 2;
        int iconY = contentTop + (h - iconSize) / 2;
        if (!hideIcons) {
            activeHeader.iconItem().ifPresent(item -> {
                gg.pose().pushPose();
                gg.pose().translate(iconX, iconY, 0);
                gg.pose().scale(iconScale, iconScale, 1f);
                gg.renderItem(new ItemStack(item), 0, 0);
                gg.pose().popPose();
            });
        }
        float textScale = 0.66f * configuredTextScale();
        int textX = iconX + (hideIcons ? 0 : iconSize) + 2;
        String name = activeHeader.name == null ? "" : activeHeader.name;
        String symbol = isSubOpen(activeHeader) ? "-" : "+";
        int symbolWidth = (int) (mc.font.width(symbol) * textScale);
        int symbolX = getX() + width - symbolWidth - 2;
        int maxWidth = (int) ((symbolX - textX - 2) / textScale);
        int color = GuiTextColors.color("subCategoryTextColor", Config.guiColor(Config.SUBCATEGORY_TEXT_COLOR, widgetTextColor));
        Component formattedName = QuestTextFormatting.componentByWidth(name, color, mc.font, maxWidth);
        int textY = contentTop + (h - (int) (mc.font.lineHeight * textScale)) / 2 + 1;
        QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, mc.font, formattedName, textScale, textX, textY, color);
        QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, mc.font, symbol, textScale, symbolX, textY, color);
    }

    private record HeaderRender(QuestData.SubCategory subCategory, int y) {
    }

    // draw one quest row texture with hover brightening
    private void blitQuestWidget(GuiGraphics gg, ResourceLocation texture, int x, int y, int w, int h, boolean hovered) {
        if (hovered) RenderSystem.setShaderColor(1.1f, 1.1f, 1.1f, 1.0f);
        gg.blit(texture, x, y, 0, 0, w, h, w, h);
        if (hovered) RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    // draw a scaled item icon in the quest row slot
    private void renderScaledItem(GuiGraphics gg, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty()) return;
        float scale = configuredIconScale();
        int size = Math.max(1, Math.round(16 * scale));
        int dx = x + (16 - size) / 2;
        int dy = y + (16 - size) / 2;
        gg.pose().pushPose();
        gg.pose().translate(dx, dy, 0);
        gg.pose().scale(scale, scale, 1f);
        gg.renderItem(stack, 0, 0);
        gg.pose().popPose();
    }

    // resolve and draw the quest icon
    private void renderQuestIcon(GuiGraphics gg, QuestData.Quest quest, int x, int y) {
        if (quest == null) return;
        if (quest.icon != null && quest.icon.startsWith("boundless:effect/")) {
            String effectId = quest.icon.substring("boundless:effect/".length()).replaceFirst("/", ":");
            QuestEditorItemIcons.renderEffectPickerIcon(gg, QuestEditorItemIcons.effectIconStack(effectId), x, y);
            return;
        }
        String emoji = QuestEditorEmojis.nameFromIconId(quest.icon);
        if (emoji != null) {
            renderScaledTextureIcon(gg, QuestEditorEmojis.texture(emoji), x, y);
            return;
        }
        ResourceLocation customTexture = QuestEditorCustomIcons.texture(quest.icon);
        if (customTexture != null) {
            renderScaledTextureIcon(gg, customTexture, x, y);
            return;
        }
        ResourceLocation texture = textureIcon(quest.icon);
        if (texture != null) {
            renderScaledTextureIcon(gg, texture, x, y);
            return;
        }
        renderScaledItem(gg, QuestEditorItemIcons.iconStackFromId(quest.icon), x, y);
    }

    // treat texture paths as direct icon sources
    private ResourceLocation textureIcon(String icon) {
        if (icon == null || icon.isBlank()) return null;
        try {
            ResourceLocation rl = ResourceLocation.parse(icon);
            if (!rl.getPath().startsWith("textures/")) return null;
            return textureExists(rl) ? rl : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    // cache texture existence checks for icon paths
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

    // draw a scaled texture icon in the quest row slot
    private void renderScaledTextureIcon(GuiGraphics gg, ResourceLocation texture, int x, int y) {
        float scale = configuredIconScale();
        int size = Math.max(1, Math.round(16 * scale));
        int dx = x + (16 - size) / 2;
        int dy = y + (16 - size) / 2;
        gg.pose().pushPose();
        gg.pose().translate(dx, dy, 0);
        gg.pose().scale(scale, scale, 1f);
        gg.blit(texture, 0, 0, 0, 0, 16, 16, 16, 16);
        gg.pose().popPose();
    }

    // open quests or toggle sub category headers on click
    @Override
    public boolean mouseClicked(double mxD, double myD, int button) {
        if (!visible || !active || button != 0) return false;

        int mx = (int) mxD;
        int my = (int) myD;

        if (scrollbarContains(mxD, myD)) {
            int viewport = height - topInset;
            int content = contentHeight();
            scrollbarGrab = myD - scrollbarY(viewport, content, scrollbarHeight(viewport, content));
            return true;
        }
        if (!super.isMouseOver(mx, my)) return false;
        if (mc.player == null) return false;
        if (my < getY() + topInset) return false;

        int localY = (int) (my - (getY() + topInset) + scrollY);
        int yCursor = 0;

        List<RowEntry> rows = rowsForCurrentState();
        for (RowEntry row : rows) {
            int h = rowHeight(row);
            if (localY >= yCursor && localY < yCursor + h) {
                if (row.isHeader()) {
                    toggleSubOpen(row.subCategory);
                    return true;
                }
                if (row.quest != null && onClick != null) {
                    onClick.accept(row.quest);
                    return true;
                }
                return false;
            }
            yCursor += h;
        }

        return false;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return super.isMouseOver(mouseX, mouseY) || scrollbarContains(mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || scrollbarGrab < 0 || !visible || !active) return false;
        int viewport = height - topInset;
        int content = contentHeight();
        int travel = Math.max(1, viewport - scrollbarHeight(viewport, content));
        float fraction = (float) ((mouseY - scrollbarGrab - getY() - topInset) / travel);
        scrollY = Mth.clamp(fraction, 0f, 1f) * Math.max(0, content - viewport);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || scrollbarGrab < 0) return false;
        scrollbarGrab = -1;
        return true;
    }

    private boolean scrollbarContains(double mouseX, double mouseY) {
        int right = getX() + width;
        if (!showScrollbar || !visible || !active || mouseX < right + 2 || mouseX >= right + 8) return false;
        int viewport = height - topInset;
        int content = contentHeight();
        if (viewport <= 0 || content <= viewport) return false;
        int thumb = scrollbarHeight(viewport, content);
        int top = scrollbarY(viewport, content, thumb);
        return mouseY >= top && mouseY < top + thumb;
    }

    private int scrollbarHeight(int viewport, int content) {
        return Math.min(viewport, Math.max(12, (int) ((float) viewport * viewport / Math.max(1, content))));
    }

    private int scrollbarY(int viewport, int content, int thumb) {
        return getY() + topInset + (int) ((viewport - thumb) * scrollY / Math.max(1, content - viewport));
    }

    // scroll the quest list inside the viewport
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!visible || !active) return false;
        int content = contentHeight();
        int viewportHeight = Math.max(0, height - topInset);
        if (content <= viewportHeight) return false;

        float max = content - viewportHeight;
        scrollY = Mth.clamp(scrollY - (float) (delta * 12), 0f, max);
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return mouseScrolled(mouseX, mouseY, deltaY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput n) {
    }
}
