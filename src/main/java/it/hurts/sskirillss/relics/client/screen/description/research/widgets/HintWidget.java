package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import com.google.common.collect.Lists;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.screen.base.ITickingWidget;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.relic.particles.ExperienceParticleData;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.ResearchTranslations;
import it.hurts.sskirillss.relics.client.screen.utils.ParticleStorage;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.data.AnimationData;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.awt.*;
import java.util.List;

public class HintWidget extends ResearchActionWidget implements ITickingWidget {
    public HintWidget(int x, int y, AbilityResearchScreen screen) {
        super(x, y, screen);
    }

    @Override
    public boolean isLocked() {
        return screen.getAvailableHintCount() == 0;
    }

    @Override
    public void onPress() {
        var all = Screen.hasShiftDown();

        if (isLocked() || !all && screen.isHintActive() || !(screen.stack.getItem() instanceof IRelicItem))
            return;

        var amount = all ? screen.getAvailableHintCount() : 1;

        if (EntityUtils.getPlayerTotalExperience(minecraft.player) >= (long) screen.getHintCost() * amount)
            screen.requestHints(all);
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        super.renderWidget(guiGraphics, pMouseX, pMouseY, pPartialTick);

        var locked = isLocked();
        var glowing = isHovered() && !locked;
        var burning = glowing && Screen.hasShiftDown();
        var texture = locked ? DescriptionTextures.BULB_BROKEN : glowing ? DescriptionTextures.BULB_GLOWING : DescriptionTextures.BULB;
        var color = glowing ? 1.025F + (float) Math.sin(minecraft.player.tickCount + pPartialTick) * 0.05F : 1F;

        var bulb = GUIRenderer.begin(burning ? DescriptionTextures.BULB_BURNING : texture, guiGraphics.pose())
                .anchor(SpriteAnchor.TOP_LEFT)
                .pos(getX() + 2, getY() - (burning ? 10 : 0))
                .color(color, color, color, 1F);

        if (burning)
            bulb.patternSize(18, 32).animation(AnimationData.construct(256, 32, 2));

        bulb.end();
    }

    @Override
    public void onTick() {
        if (!isHovered() || isLocked())
            return;

        var random = minecraft.player.getRandom();

        if (minecraft.player.tickCount % 5 == 0) {
            ParticleStorage.addParticle(screen, new ExperienceParticleData(new Color(255, 200 + random.nextInt(50), random.nextInt(50)),
                    getX() + 3 + random.nextInt(16), getY() + random.nextInt(16), 1F + (random.nextFloat() * 0.25F), 50 + random.nextInt(50)));
        }
    }

    @Override
    protected List<MutableComponent> buildDescription() {
        var research = screen.getResearch();
        var entries = Lists.<MutableComponent>newArrayList(
                Component.translatable(ResearchTranslations.sharedKey("hint.title")).withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE),
                Component.literal(" ")
        );

        if (research.isResearched())
            entries.add(screen.getCompletionText());
        else if (isLocked())
            entries.add(Component.translatable(ResearchTranslations.sharedKey("hint.exhausted")));
        else {
            var all = Screen.hasShiftDown();

            if (!all && screen.isHintActive())
                entries.add(Component.translatable(ResearchTranslations.sharedKey("hint.active")));
            else {
                var amount = all ? screen.getAvailableHintCount() : 1;
                var key = ResearchTranslations.gameKey(screen.getHintKey(), all ? "hint.reveal_all" : "hint.reveal");

                entries.add(all ? Component.translatable(key, amount) : Component.translatable(key));
                addExperienceCost(entries, ResearchTranslations.sharedKey("hint.cost"), (long) screen.getHintCost() * amount);
            }

            if (!all && (screen.isHintActive() || screen.getAvailableHintCount() > 1)) {
                entries.add(Component.literal(" "));
                entries.add(Component.literal("▶ ").append(Component.translatable(ResearchTranslations.sharedKey("hint.quick"))));
            }
        }

        return entries;
    }

    @Override
    public void playDownSound(SoundManager handler) {

    }
}
