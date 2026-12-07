package com.solarbiscuit.ratrep.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.faction.Factions;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReputationScreen extends Screen {
    private static final int ANIM_MS = 200;
    private static final int ICON = 24;
    private static final int COLLAPSED = 56;
    private static final int ROW_GAP = 6;
    private static final int LINE = 12;
    private static final int SCROLLBAR_W = 4;
    /** Horizontal space the dropdown text loses to the row/dropdown insets and the scrollbar gutter. */
    private static final int DROPDOWN_INSET = 38;
    private static final int MIN_PANEL = 32;

    /** Bumped when themes, language-dependent text or config change; cached layouts are then rebuilt. */
    private static int layoutGeneration;

    private final Object2BooleanOpenHashMap<ResourceLocation> open = new Object2BooleanOpenHashMap<>();
    private final Object2FloatOpenHashMap<ResourceLocation> expand = new Object2FloatOpenHashMap<>();
    private final Map<ResourceLocation, RowLayout> layouts = new HashMap<>();
    private List<Faction> sorted = List.of();
    private Map<ResourceLocation, Faction> sortedFrom;
    private double scroll;
    private boolean draggingScroll;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private long lastNs;
    private float screenAlpha;
    private boolean closing;

    /**
     * Everything about a row that only changes with the standing, the wrap width or the faction
     * table. Built once instead of every frame (text wrapping and translation lookups are costly).
     */
    private record RowLayout(int score, int wrapWidth, int generation, Map<ResourceLocation, Faction> registry,
                             String scoreText, Component discountLine, boolean neutral,
                             List<FormattedCharSequence> standing, List<BenefitLine> benefits, int dropdownHeight) {}

    private record BenefitLine(String text, boolean positive) {}

    public ReputationScreen() {
        super(Component.translatable("screen.ratrep.reputation"));
    }

    /** Drops cached row layouts in any open screen (theme reload, language or config change). */
    public static void invalidateLayouts() {
        layoutGeneration++;
    }

    @Override
    protected void init() {
        super.init();
        // Clamp so tiny windows never produce a negative scissor box or an inverted thumb clamp.
        this.panelW = Math.max(MIN_PANEL, Math.min(400, this.width - 48));
        this.panelH = Math.max(MIN_PANEL, this.height - 54);
        this.panelX = this.width / 2 - this.panelW / 2;
        this.panelY = 32;
        this.lastNs = 0L;
        this.layouts.clear();
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        graphics.fillGradient(0, 0, this.width, this.height,
                withAlpha(0xC0101010), withAlpha(0xD0101010));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        advanceAnimations();
        this.renderBackground(graphics);
        drawCenteredText(graphics, this.title, this.width / 2, 12, 0xFFFFFF);

        List<Faction> factions = sortedFactions();
        int contentH = contentHeight(factions);
        clampScroll(contentH);

        graphics.enableScissor(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH);
        int y = this.panelY - (int) this.scroll;
        int rowW = this.panelW - scrollbarReserve(contentH);
        for (Faction faction : factions) {
            int height = rowHeight(faction);
            if (y + height >= this.panelY && y <= this.panelY + this.panelH) {
                renderRow(graphics, faction, this.panelX, y, rowW, height);
            }
            y += height + ROW_GAP;
        }
        graphics.disableScissor();

        if (contentH > this.panelH) {
            drawScrollbar(graphics, contentH);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.closing && this.screenAlpha <= 0.0F && this.minecraft != null) {
            super.onClose();
        }
    }

    private void renderRow(GuiGraphics graphics, Faction faction, int left, int top, int width, int height) {
        GuiTheme.fillRounded(graphics, left, top, left + width, top + height, 6, withAlpha(GuiTheme.rowPanel()));
        FactionTheme theme = FactionTheme.of(faction.id());
        RowLayout layout = layout(faction);
        int score = layout.score();
        int barX = left + 8 + ICON + 8;
        int barY = top + 22;
        int barH = 10;
        int barW = width - (barX - left) - 12;
        int iconY = barY + (barH - ICON) / 2;

        blitTinted(graphics, theme.icon(), left + 8, iconY, ICON);
        drawText(graphics, faction.displayName(), barX, top + 6, FactionPalette.nameColor(faction.id(), theme));
        String scoreText = layout.scoreText();
        drawText(graphics, scoreText, left + width - 14 - this.font.width(scoreText), top + 6, GuiTheme.text());

        // The renderer applies the fade alpha once, to fills and textures alike.
        ReputationBarRenderer.draw(graphics, theme, faction.id(), barX, barY, barW, barH, score,
                faction.min(), faction.max(), alphaBits());

        int statusY = barY + barH + 8;
        drawText(graphics, layout.discountLine(), barX, statusY, GuiTheme.muted());
        String marker = isOpen(faction.id()) ? "-" : "+";
        drawText(graphics, marker, left + width - 14 - this.font.width(marker), statusY, GuiTheme.muted());

        float t = easeOut(expandProgress(faction.id()));
        if (t <= 0.01F) {
            return;
        }
        int dropTop = top + COLLAPSED;
        int dropH = Math.round(layout.dropdownHeight() * t);
        if (dropH <= 0) {
            return;
        }
        int sx0 = left + 6;
        int sy0 = Math.max(dropTop, this.panelY);
        int sx1 = left + width - 6;
        int sy1 = Math.min(dropTop + dropH, this.panelY + this.panelH);
        if (sx1 > sx0 && sy1 > sy0) {
            graphics.enableScissor(sx0, sy0, sx1, sy1);
            GuiTheme.fillRounded(graphics, left + 8, dropTop + 2, left + width - 8, dropTop + dropH - 2, 4,
                    withAlpha(GuiTheme.dropdownFill()));
            renderDropdown(graphics, layout, left + 14, dropTop + 8);
            graphics.disableScissor();
        }
    }

    private void renderDropdown(GuiGraphics graphics, RowLayout layout, int x, int y) {
        int standingColor = layout.neutral() ? GuiTheme.muted()
                : layout.score() > 0 ? GuiTheme.positiveHeader() : GuiTheme.negativeHeader();
        int lineY = y;
        for (FormattedCharSequence line : layout.standing()) {
            drawText(graphics, line, x, lineY, standingColor);
            lineY += LINE;
        }
        if (layout.neutral()) {
            return;
        }
        lineY += 4;
        for (BenefitLine benefit : layout.benefits()) {
            drawText(graphics, benefit.text(), x, lineY,
                    benefit.positive() ? GuiTheme.positiveHeader() : GuiTheme.negativeHeader());
            lineY += LINE;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.closing) {
            return true;
        }
        List<Faction> factions = sortedFactions();
        int contentH = contentHeight(factions);
        if (contentH > this.panelH && inScrollbar(mouseX, mouseY, contentH)) {
            this.draggingScroll = true;
            jumpScroll(mouseY, contentH);
            return true;
        }
        if (mouseX < this.panelX || mouseX >= this.panelX + this.panelW - scrollbarReserve(contentH)
                || mouseY < this.panelY || mouseY >= this.panelY + this.panelH) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int y = this.panelY - (int) this.scroll;
        for (Faction faction : factions) {
            int height = rowHeight(faction);
            if (mouseY >= y && mouseY < y + COLLAPSED && mouseY >= this.panelY && mouseY < this.panelY + this.panelH) {
                this.open.put(faction.id(), !isOpen(faction.id()));
                return true;
            }
            y += height + ROW_GAP;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.closing) {
            return true;
        }
        if (this.draggingScroll) {
            jumpScroll(mouseY, contentHeight(sortedFactions()));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.closing) {
            return true;
        }
        if (mouseX >= this.panelX && mouseX < this.panelX + this.panelW
                && mouseY >= this.panelY && mouseY < this.panelY + this.panelH) {
            this.scroll -= delta * 18.0;
            clampScroll(contentHeight(sortedFactions()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // The open key toggles the screen shut, like the inventory key does.
        if (!RatRepClient.OPEN_REPUTATION.isUnbound() && RatRepClient.OPEN_REPUTATION.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        RenderSystem.disableScissor();
        super.removed();
    }

    @Override
    public void onClose() {
        if (!this.closing) {
            this.closing = true;
            return;
        }
        RenderSystem.disableScissor();
        super.onClose();
    }

    private void advanceAnimations() {
        long now = System.nanoTime();
        if (this.lastNs == 0L) {
            this.lastNs = now;
        }
        float dt = (now - this.lastNs) / 1_000_000_000.0F;
        this.lastNs = now;
        float speed = 1.0F / (ANIM_MS / 1000.0F);
        float fadeTarget = this.closing ? 0.0F : 1.0F;
        if (this.screenAlpha < fadeTarget) {
            this.screenAlpha = Math.min(fadeTarget, this.screenAlpha + dt * speed);
        } else if (this.screenAlpha > fadeTarget) {
            this.screenAlpha = Math.max(fadeTarget, this.screenAlpha - dt * speed);
        }
        for (Faction faction : sortedFactions()) {
            float target = isOpen(faction.id()) ? 1.0F : 0.0F;
            float current = expandProgress(faction.id());
            if (current < target) {
                current = Math.min(target, current + dt * speed);
            } else if (current > target) {
                current = Math.max(target, current - dt * speed);
            }
            this.expand.put(faction.id(), current);
        }
    }

    /** Factions in display order; re-sorted only when the faction table is replaced. */
    private List<Faction> sortedFactions() {
        Map<ResourceLocation, Faction> registry = FactionRegistry.snapshot();
        if (registry != this.sortedFrom) {
            List<Faction> factions = new ArrayList<>(registry.values());
            factions.sort(Factions.displayComparator());
            this.sorted = List.copyOf(factions);
            this.sortedFrom = registry;
            this.layouts.clear();
        }
        return this.sorted;
    }

    private int contentHeight(List<Faction> factions) {
        if (factions.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Faction faction : factions) {
            total += rowHeight(faction) + ROW_GAP;
        }
        return Math.max(0, total - ROW_GAP);
    }

    private int rowHeight(Faction faction) {
        float t = expandProgress(faction.id());
        if (t <= 0.0F) {
            // Collapsed rows don't need their dropdown text wrapped at all.
            return COLLAPSED;
        }
        return COLLAPSED + Math.round(layout(faction).dropdownHeight() * easeOut(t));
    }

    private RowLayout layout(Faction faction) {
        int score = ClientReputation.get(faction.id());
        // One wrap width for both height and drawing, so the reserved space always fits the text.
        int wrap = Math.max(40, this.panelW - DROPDOWN_INSET);
        Map<ResourceLocation, Faction> registry = FactionRegistry.snapshot();
        RowLayout cached = this.layouts.get(faction.id());
        if (cached != null && cached.score() == score && cached.wrapWidth() == wrap
                && cached.generation() == layoutGeneration && cached.registry() == registry) {
            return cached;
        }
        boolean neutral = isNeutralStanding(score);
        List<FormattedCharSequence> standing = List.copyOf(
                this.font.split(ReputationThresholds.standing(faction, score), wrap));
        List<BenefitLine> benefits = new ArrayList<>();
        if (!neutral) {
            for (Faction.Benefit benefit : visibleBenefits(faction, score)) {
                benefits.add(new BenefitLine(this.font.plainSubstrByWidth(benefit.label().getString(), wrap),
                        benefit.threshold() >= 0));
            }
        }
        int lines = Math.max(1, standing.size());
        int dropdown = neutral
                ? 12 + lines * LINE + 8
                : 12 + lines * LINE + (benefits.isEmpty() ? 0 : 4 + benefits.size() * LINE) + 8;
        Component discount = Component.translatable("screen.ratrep.reputation.discount",
                ReputationThresholds.formatPercent(ReputationThresholds.discount(faction, score)));
        RowLayout layout = new RowLayout(score, wrap, layoutGeneration, registry, String.valueOf(score), discount,
                neutral, standing, List.copyOf(benefits), dropdown);
        this.layouts.put(faction.id(), layout);
        return layout;
    }

    private static boolean isNeutralStanding(int score) {
        return Math.abs(score) <= ReputationThresholds.MILESTONE;
    }

    private static List<Faction.Benefit> visibleBenefits(Faction faction, int score) {
        List<Faction.Benefit> visible = new ArrayList<>();
        for (Faction.Benefit benefit : faction.benefits()) {
            if (benefit.label().getString().isBlank() || "trade_discount".equals(benefit.type())) {
                continue;
            }
            if (score > 0 && benefit.threshold() >= 0 && score >= benefit.threshold()) {
                visible.add(benefit);
            } else if (score < 0 && benefit.threshold() < 0 && score <= benefit.threshold()) {
                visible.add(benefit);
            }
        }
        return visible;
    }

    private boolean isOpen(ResourceLocation id) {
        return this.open.getBoolean(id);
    }

    private float expandProgress(ResourceLocation id) {
        return this.expand.getFloat(id);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    private int withAlpha(int color) {
        int srcA = (color >>> 24) & 0xFF;
        if (srcA == 0) {
            srcA = 0xFF;
        }
        int outA = Mth.clamp(Math.round(srcA * this.screenAlpha), 0, 255);
        return (outA << 24) | (color & 0x00FFFFFF);
    }

    private int alphaBits() {
        return Mth.clamp(Math.round(this.screenAlpha * 255.0F), 0, 255) << 24;
    }

    // Text helpers: Font draws alpha 0..3 as fully opaque, so nearly transparent text is skipped
    // (otherwise every label flashes at full strength on the first and last frame of the fade).

    private void drawText(GuiGraphics graphics, Component text, int x, int y, int color) {
        int argb = withAlpha(color);
        if (GuiTheme.visibleText(argb)) {
            graphics.drawString(this.font, text, x, y, argb, false);
        }
    }

    private void drawText(GuiGraphics graphics, String text, int x, int y, int color) {
        int argb = withAlpha(color);
        if (GuiTheme.visibleText(argb)) {
            graphics.drawString(this.font, text, x, y, argb, false);
        }
    }

    private void drawText(GuiGraphics graphics, FormattedCharSequence text, int x, int y, int color) {
        int argb = withAlpha(color);
        if (GuiTheme.visibleText(argb)) {
            graphics.drawString(this.font, text, x, y, argb, false);
        }
    }

    private void drawCenteredText(GuiGraphics graphics, Component text, int x, int y, int color) {
        int argb = withAlpha(color);
        if (GuiTheme.visibleText(argb)) {
            graphics.drawCenteredString(this.font, text, x, y, argb);
        }
    }

    private void blitTinted(GuiGraphics graphics, ResourceLocation texture, int x, int y, int size) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, this.screenAlpha);
        graphics.blit(texture, x, y, 0.0F, 0.0F, size, size, size, size);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private int scrollbarReserve(int contentH) {
        return contentH > this.panelH ? 10 : 0;
    }

    private void clampScroll(int contentH) {
        int max = Math.max(0, contentH - this.panelH);
        this.scroll = Mth.clamp(this.scroll, 0.0, max);
    }

    private boolean inScrollbar(double mouseX, double mouseY, int contentH) {
        int x = this.panelX + this.panelW - 8;
        return mouseX >= x && mouseX < x + SCROLLBAR_W + 4
                && mouseY >= this.panelY && mouseY < this.panelY + this.panelH;
    }

    private void jumpScroll(double mouseY, int contentH) {
        int max = Math.max(0, contentH - this.panelH);
        if (max <= 0) {
            this.scroll = 0;
            return;
        }
        int thumbH = thumbHeight(contentH);
        double range = this.panelH - thumbH;
        double t = range <= 0 ? 0 : (mouseY - this.panelY - thumbH / 2.0) / range;
        this.scroll = Mth.clamp(t, 0.0, 1.0) * max;
    }

    private int thumbHeight(int contentH) {
        return Mth.clamp(this.panelH * this.panelH / Math.max(1, contentH), 16, Math.max(16, this.panelH));
    }

    private void drawScrollbar(GuiGraphics graphics, int contentH) {
        int x0 = this.panelX + this.panelW - 8;
        int x1 = x0 + SCROLLBAR_W;
        GuiTheme.fillRounded(graphics, x0, this.panelY, x1, this.panelY + this.panelH, 2,
                withAlpha(GuiTheme.scrollTrack()));
        int max = Math.max(0, contentH - this.panelH);
        int thumbH = thumbHeight(contentH);
        int thumbY = this.panelY;
        if (max > 0) {
            thumbY = this.panelY + (int) Math.round((this.panelH - thumbH) * (this.scroll / max));
        }
        GuiTheme.fillRounded(graphics, x0, thumbY, x1, thumbY + thumbH, 2, withAlpha(GuiTheme.scrollThumb()));
    }
}
