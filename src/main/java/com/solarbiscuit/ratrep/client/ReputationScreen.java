package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ReputationScreen extends Screen {
    private FactionList list;

    public ReputationScreen() {
        super(Component.translatable("screen.ratrep.reputation"));
    }

    @Override
    protected void init() {
        super.init();
        int listWidth = Math.min(320, this.width - 40);
        int listHeight = this.height - 54;
        this.list = this.addRenderableWidget(new FactionList(this.width / 2 - listWidth / 2, 32, listWidth, listHeight));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class FactionList extends AbstractSelectionList<FactionList.Entry> {
        private FactionList(int x, int y, int width, int height) {
            super(ReputationScreen.this.minecraft, width, height, y, y + height, 52);
            this.setLeftPos(x);
            this.setRenderBackground(false);
            this.setRenderTopAndBottom(false);
            List<Faction> factions = new ArrayList<>(FactionRegistry.all());
            factions.sort(Comparator.comparing(faction -> faction.id().toString()));
            for (Faction faction : factions) {
                this.addEntry(new Entry(faction));
            }
        }

        @Override
        public int getRowWidth() {
            return this.width - 12;
        }

        @Override
        protected int getScrollbarPosition() {
            return this.x0 + this.width - 6;
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {
        }

        private final class Entry extends AbstractSelectionList.Entry<Entry> {
            private final Faction faction;

            private Entry(Faction faction) {
                this.faction = faction;
            }

            @Override
            public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                               int mouseX, int mouseY, boolean hovered, float partialTick) {
                FactionTheme theme = FactionTheme.of(this.faction.id());
                int score = ClientReputation.get(this.faction.id());
                graphics.blit(theme.icon(), left + 4, top + 4, 0.0F, 0.0F, 16, 16, 16, 16);
                graphics.drawString(ReputationScreen.this.font, this.faction.displayName(), left + 26, top + 4, 0xFFFFFF, false);
                graphics.drawString(ReputationScreen.this.font, String.valueOf(score), left + width - 40, top + 4, 0xFFFFFF, false);

                int barX = left + 26;
                int barY = top + 18;
                int barW = width - 48;
                ReputationBarRenderer.draw(graphics, theme, barX, barY, barW, 10, score,
                        this.faction.min(), this.faction.max(), 0xFF000000);

                int discount = ReputationThresholds.discountPercent(this.faction, score);
                Component line = Component.translatable("screen.ratrep.reputation.discount", discount);
                for (Faction.Benefit benefit : this.faction.benefits()) {
                    boolean active = benefit.threshold() >= 0 ? score >= benefit.threshold() : score <= benefit.threshold();
                    if (active && !benefit.label().getString().isBlank()) {
                        line = benefit.label();
                        break;
                    }
                }
                graphics.drawString(ReputationScreen.this.font, line, barX, top + 32, 0xAAAAAA, false);
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                return false;
            }
        }
    }
}
