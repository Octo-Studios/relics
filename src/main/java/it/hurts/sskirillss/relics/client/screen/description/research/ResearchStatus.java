package it.hurts.sskirillss.relics.client.screen.description.research;

import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.DIVIDER_GAP;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.FONT_BASELINE;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.PAGE_CENTER;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.TEXT_WIDTH;

@OnlyIn(Dist.CLIENT)
final class ResearchStatus {
    private static final int RESERVED_STATUS_LINES = 2;
    private static final int STATUS_DURATION_MS = 2000;

    private Component mistake;
    private Component lastMessage;
    private long visibleUntil;
    private List<CenteredLine> lines = List.of();
    private int offset;

    static int height(Font font) {
        return DIVIDER_GAP + RESERVED_STATUS_LINES * (font.lineHeight + 1) / 2;
    }

    void show(Component message) {
        clear();
        mistake = message;
    }

    void clear() {
        mistake = null;
        lastMessage = null;
        invalidateLayout();
    }

    void invalidateLayout() {
        lines = List.of();
    }

    boolean scroll(double scrollY) {
        var limit = lines.size() - RESERVED_STATUS_LINES;

        if (limit <= 0)
            return false;

        offset = Mth.clamp(offset - (int) Math.signum(scrollY), 0, limit);

        return true;
    }

    void render(GuiGraphics graphics, AbilityResearchScreen screen, int scrollBottom) {
        var message = mistake == null ? screen.getStatusMessage() : mistake;

        if (message == null) {
            clear();
            return;
        }

        var now = Util.getMillis();

        if (!message.equals(lastMessage)) {
            lastMessage = message.copy();
            visibleUntil = now + STATUS_DURATION_MS;
            offset = 0;
            invalidateLayout();
        } else if (now >= visibleUntil) {
            mistake = null;
            invalidateLayout();
            return;
        }

        var font = Minecraft.getInstance().font;

        if (lines.isEmpty())
            lines = font.split(message, TEXT_WIDTH).stream()
                    .map(line -> new CenteredLine(line, -font.width(line) / 2)).toList();

        var count = Math.min(lines.size(), RESERVED_STATUS_LINES);
        offset = Math.min(offset, lines.size() - count);

        var lineHeight = font.lineHeight + 1;
        var color = DescriptionUtils.NEGATIVE_COLOR(false);
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(screen.x + PAGE_CENTER, screen.y + scrollBottom - DIVIDER_GAP, 0F);
        pose.scale(0.5F, 0.5F, 1F);

        for (var i = 0; i < count; i++) {
            var line = lines.get(offset + i);

            graphics.drawString(font, line.text, line.x, (i + 1 - count) * lineHeight - FONT_BASELINE, color, false);
        }

        pose.popPose();
    }

    private record CenteredLine(FormattedCharSequence text, int x) {
    }
}
