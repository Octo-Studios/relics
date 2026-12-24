package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.misc.TextJustificator;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.ResearchScrollbarWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.ResearchTabWidget;
import it.hurts.sskirillss.relics.client.screen.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.BACKGROUND_LEFT;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.BACKGROUND_TOP;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_HEIGHT;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_WIDTH;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.INK_FADE_MS;

@OnlyIn(Dist.CLIENT)
final class ResearchScroll {
    static final int SCROLL_U = 123;
    static final int SCROLL_V = 12;
    static final int SCROLL_LEFT = BACKGROUND_LEFT + SCROLL_U;
    static final int SCROLL_TOP = BACKGROUND_TOP + SCROLL_V;
    static final int SCROLL_WIDTH = 105;
    static final int SCROLL_HEIGHT = 135;
    private static final int DIVIDER_INSET = 18;
    private static final int DIVIDER_HEIGHT = 2;
    static final int DIVIDER_GAP = 6;
    private static final int TITLE_DIVIDER_TOP = SCROLL_TOP + DIVIDER_INSET;
    private static final int COUNTERS_TOP = SCROLL_TOP + SCROLL_HEIGHT - DIVIDER_INSET - DIVIDER_HEIGHT;
    private static final int SCROLLBAR_WIDTH = 8;
    private static final int SCROLLBAR_HEIGHT = 148;
    private static final int SCROLLBAR_X = SCROLL_LEFT + SCROLL_WIDTH - SCROLLBAR_WIDTH - 1;
    private static final int SCROLLBAR_TOP = SCROLL_TOP + 22;
    static final int PAGE_CENTER = (SCROLL_LEFT + SCROLLBAR_X) / 2;
    static final int PAGE_WIDTH = 84;
    private static final int PAGE_LEFT = PAGE_CENTER - PAGE_WIDTH / 2;
    static final int PAGE_TOP = TITLE_DIVIDER_TOP + DIVIDER_HEIGHT + DIVIDER_GAP;
    private static final int PAGE_BOTTOM = SCROLL_TOP + SCROLL_HEIGHT - 1;
    private static final int GOAL_GAP = 2;
    static final int TEXT_WIDTH = PAGE_WIDTH * 2;
    static final int FONT_BASELINE = 7;
    static final float TITLE_SCALE = 0.75F;
    static final int BURN_PADDING = 5;
    private static final int GUIDE_MIN_PADDING = BURN_PADDING - 1;

    final ResearchStatus status = new ResearchStatus();

    private final Minecraft minecraft = Minecraft.getInstance();
    private final AbilityResearchScreen screen;
    private final List<Paragraph> goalParagraphs = new ArrayList<>();
    private final List<Paragraph> instructions = new ArrayList<>();
    private ResearchScrollbarWidget scrollbar;
    private long guideStart;
    private Component scrollTitle;
    private int titleOffset;
    private int scrollBottom = PAGE_BOTTOM;
    private int contentBottom = PAGE_BOTTOM;

    ResearchScroll(AbilityResearchScreen screen) {
        this.screen = screen;
    }

    ResearchTabWidget createTab(boolean instructions) {
        var tab = new ResearchTabWidget(screen, 0, 0, instructions);
        var right = screen.x + SCROLLBAR_X - 2;

        if (!instructions)
            right -= tab.getWidth() + 3;

        tab.setPosition(right - tab.getWidth(), screen.y + SCROLL_TOP - tab.getHeight());

        return tab;
    }

    ResearchScrollbarWidget init() {
        guideStart = Util.getMillis();
        scrollbar = new ResearchScrollbarWidget(screen.x + SCROLLBAR_X, screen.y + SCROLLBAR_TOP);

        return scrollbar;
    }

    void invalidateLayout() {
        scrollTitle = null;
        status.invalidateLayout();
        goalParagraphs.clear();
        instructions.clear();
    }

    void changeTab() {
        guideStart = Util.getMillis();
        scrollbar.setLimit(0);
        screen.transitions.clearScroll();
    }

    void changePage(boolean burn) {
        if (!screen.transitions.hasScroll())
            return;

        scrollbar.setLimit(0);

        if (burn)
            screen.transitions.burnScroll(minecraft.player.getRandom());
        else
            screen.transitions.startWindowFade(false, Util.getMillis(), INK_FADE_MS);
    }

    boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        var left = screen.x + SCROLL_LEFT;

        if (mouseX >= left && mouseX < scrollbar.getX() && mouseY >= screen.y + contentBottom && mouseY < screen.y + scrollBottom
                && status.scroll(scrollY))
            return true;

        if (scrollbar.visible && (scrollbar.isMouseOver(mouseX, mouseY)
                || ScreenUtils.isHovered(left, screen.y + SCROLLBAR_TOP, SCROLL_WIDTH, scrollbar.getHeight(), (int) mouseX, (int) mouseY))) {
            scrollbar.scroll(scrollY);

            return true;
        }

        return false;
    }

    ResearchCounter render(GuiGraphics graphics, int mouseX, int mouseY, long now, float partialTick) {
        var windowTop = PAGE_TOP;
        var showingInstructions = screen.isShowingInstructions();
        var activeGoal = !showingInstructions && !screen.lastResearch.isResearched();
        var counters = activeGoal ? screen.getCounters() : List.<ResearchCounter>of();

        scrollBottom = counters.isEmpty() ? PAGE_BOTTOM : COUNTERS_TOP;
        contentBottom = activeGoal ? scrollBottom - ResearchStatus.height(minecraft.font) : scrollBottom;
        scrollbar.setHeight(scrollBottom - SCROLLBAR_TOP);

        screen.transitions.beginScroll();
        renderTitle(graphics);

        if (showingInstructions)
            screen.renderInstructions(graphics, partialTick);
        else {
            windowTop = renderGoal(graphics, partialTick);

            if (activeGoal)
                status.render(graphics, screen, scrollBottom);
        }

        var hovered = counters.isEmpty() ? null : renderCounters(graphics, mouseX, mouseY, counters);

        screen.transitions.renderScroll(screen, graphics, windowTop, contentBottom, now);

        var ribbon = counters.isEmpty() ? DescriptionTextures.RESEARCH_SCROLL_BAR : DescriptionTextures.RESEARCH_SCROLL_BAR_COUNTERS;

        graphics.blit(ribbon, screen.x + SCROLLBAR_X, screen.y + SCROLL_TOP - 1, 0, 0, SCROLLBAR_WIDTH, SCROLLBAR_HEIGHT, SCROLLBAR_WIDTH, SCROLLBAR_HEIGHT);
        scrollbar.render(graphics, mouseX, mouseY, partialTick);

        return hovered;
    }

    void addGoalText(AbilityResearchScreen.GoalLayout goal, int index, Component text) {
        var lines = layoutParagraph(goalParagraphs, index, text);

        goal.row(paragraphHeight(lines), (graphics, top) -> drawParagraph(graphics, lines, top));
    }

    private void renderTitle(GuiGraphics guiGraphics) {
        var pose = guiGraphics.pose();
        var title = screen.gameText("title").withStyle(ChatFormatting.BOLD);

        if (!title.equals(scrollTitle)) {
            scrollTitle = title.copy();
            titleOffset = -minecraft.font.width(title) / 2;
        }

        pose.pushPose();
        pose.translate(screen.x + PAGE_CENTER, screen.y + TITLE_DIVIDER_TOP - DIVIDER_GAP, 0F);
        pose.scale(TITLE_SCALE, TITLE_SCALE, 1F);

        guiGraphics.drawString(minecraft.font, scrollTitle, titleOffset, -FONT_BASELINE, DescriptionUtils.TEXT_COLOR, false);

        pose.popPose();
    }

    private int beginScroll(GuiGraphics graphics, int overflow, float partialTick) {
        scrollbar.setLimit(overflow);

        if (!scrollbar.visible)
            return PAGE_TOP;

        var offset = scrollbar.getOffset(partialTick);
        var pixels = (int) Math.round(offset);

        graphics.enableScissor(screen.x + SCROLL_LEFT, screen.y + PAGE_TOP, screen.x + SCROLLBAR_X, screen.y + contentBottom);
        graphics.pose().pushPose();
        graphics.pose().translate(0D, pixels - offset, 0D);

        return PAGE_TOP - pixels;
    }

    private void endScroll(GuiGraphics graphics) {
        if (scrollbar.visible) {
            graphics.pose().popPose();
            graphics.disableScissor();
        }
    }

    private int renderGoal(GuiGraphics graphics, float partialTick) {
        var goal = screen.new GoalLayout();

        if (screen.lastResearch.isResearched())
            goal.text(screen.getCompletionText());
        else
            screen.buildGoal(goal);

        var windowTop = PAGE_TOP;
        var count = goal.rows.size();
        var minimumSpace = count * GOAL_GAP;
        var space = contentBottom - PAGE_TOP - goal.height;
        var top = beginScroll(graphics, minimumSpace - space, partialTick);

        for (var i = 0; i < count; i++) {
            var row = goal.rows.get(i);
            var rowTop = top + Math.max(minimumSpace, space) * i / count;

            if (rowTop < contentBottom && rowTop + row.height() > PAGE_TOP) {
                row.draw().accept(graphics, screen.y + rowTop);

                if (!row.sample())
                    windowTop = rowTop + row.height() + GOAL_GAP;
            }

            top += row.height();
        }

        endScroll(graphics);

        return windowTop;
    }

    private ResearchCounter renderCounters(GuiGraphics graphics, int mouseX, int mouseY, List<ResearchCounter> counters) {
        var hovered = -1;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        graphics.blit(DescriptionTextures.RESEARCH_BACKGROUND, screen.x + SCROLL_LEFT, screen.y + COUNTERS_TOP, SCROLL_U, SCROLL_V + DIVIDER_INSET, SCROLL_WIDTH, DIVIDER_HEIGHT, 246, 176);

        var textTop = screen.y + COUNTERS_TOP + DIVIDER_HEIGHT + DIVIDER_GAP;

        for (var i = 0; i < counters.size(); i++) {
            var centerX = screen.x + PAGE_CENTER + (2 * i + 1 - counters.size()) * 44 / counters.size();

            if (counters.get(i).render(graphics, minecraft.font, centerX, textTop, mouseX, mouseY))
                hovered = i;
        }

        RenderSystem.disableBlend();

        return hovered < 0 ? null : counters.get(hovered);
    }

    private List<TextJustificator.LayoutLine> layoutParagraph(List<Paragraph> page, int index, Component text) {
        if (index < page.size() && page.get(index).text.equals(text))
            return page.get(index).lines;

        var paragraph = new Paragraph(text.copy(), TextJustificator.justifyStyledText(minecraft.font, text, TEXT_WIDTH));

        if (index == page.size())
            page.add(paragraph);
        else
            page.set(index, paragraph);

        return paragraph.lines;
    }

    private int paragraphHeight(List<TextJustificator.LayoutLine> lines) {
        return (lines.size() * (minecraft.font.lineHeight + 1) - 1) / 2;
    }

    private void drawParagraph(GuiGraphics guiGraphics, List<TextJustificator.LayoutLine> lines, int top) {
        var pose = guiGraphics.pose();

        pose.pushPose();
        pose.translate(screen.x + PAGE_LEFT, top, 0F);
        pose.scale(0.5F, 0.5F, 1F);

        TextJustificator.renderJustifiedDescriptionWithStatBoxes(guiGraphics, 0, 0, minecraft.font, lines);

        pose.popPose();
    }

    void renderInstructions(GuiGraphics graphics, float partialTick, boolean constellation) {
        var steps = screen.guideScenes.size();
        var count = Math.max(1, steps);
        var gap = (minecraft.font.lineHeight + 1) / 2;
        var available = contentBottom - PAGE_TOP - steps * ResearchGuide.CONTENT_HEIGHT;
        available -= Math.max(0, steps * 2 - 1) * gap;

        for (var i = 0; i < count; i++) {
            var text = steps == 0 ? Component.translatableWithFallback(screen.getRulesKey() + ".instructions", screen.getRules().getString())
                    : screen.gameText("instruction.step_" + (i + 1));
            var lines = layoutParagraph(instructions, i, text);

            available -= paragraphHeight(lines);
        }

        var padding = Mth.clamp(available / Math.max(1, steps * 2), GUIDE_MIN_PADDING, BURN_PADDING);
        var top = beginScroll(graphics, padding * steps * 2 - available, partialTick);

        var time = (Util.getMillis() - guideStart) % ResearchGuide.LOOP_DURATION / 1000F;
        var guide = new ResearchGuide(screen, graphics, time);
        var pose = graphics.pose();
        var fog = constellation ? DescriptionTextures.RESEARCH_FOG_GARNET : DescriptionTextures.RESEARCH_FOG;

        for (var step = 0; step < count; step++) {
            var lines = instructions.get(step).lines;

            drawParagraph(graphics, lines, screen.y + top);

            if (steps == 0)
                break;

            var sceneTop = top + paragraphHeight(lines) + gap + padding;
            top = sceneTop + ResearchGuide.CONTENT_HEIGHT + padding + gap;

            if (sceneTop - padding >= contentBottom || top - gap <= PAGE_TOP)
                continue;

            var left = screen.x + PAGE_LEFT + ResearchGuide.INSET_X;
            var sceneY = screen.y + sceneTop;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);

            graphics.blit(fog, screen.x + PAGE_LEFT, sceneY, 0, ResearchGuide.INSET_Y, PAGE_WIDTH, ResearchGuide.CONTENT_HEIGHT, CARD_WIDTH, CARD_HEIGHT);
            graphics.enableScissor(left, sceneY, left + ResearchGuide.CONTENT_WIDTH, sceneY + ResearchGuide.CONTENT_HEIGHT);
            pose.pushPose();
            pose.translate(left, sceneY, 0F);

            try {
                screen.guideScenes.get(step).accept(guide);
                graphics.flush();
            } finally {
                pose.popPose();
                graphics.disableScissor();
            }

            drawBurnedWindow(pose, screen.x + PAGE_LEFT + padding, sceneY, PAGE_WIDTH - padding * 2, ResearchGuide.CONTENT_HEIGHT, padding);
        }

        endScroll(graphics);
    }

    void drawBurnedWindow(PoseStack pose, int left, int top, int width, int height, int padding) {
        screen.transitions.drawBurnedWindow(screen, pose, left, top, width, height, padding, contentBottom);
    }

    private record Paragraph(Component text, List<TextJustificator.LayoutLine> lines) {
    }
}
