package it.hurts.sskirillss.relics.client.screen.description.general.widgets;

import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.renderer.items.RelicAuraRenderer;
import it.hurts.sskirillss.relics.client.screen.description.base.DescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractPlateWidget;
import it.hurts.sskirillss.relics.utils.MathUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class RelicProgressPlateWidget extends AbstractPlateWidget {
    private static final List<OctoColor> GLOW = List.of(new OctoColor(0xB0FDCD23));
    private static final OctoColor RAY_START = new OctoColor(0xFFFFFF00);
    private static final OctoColor RAY_END = new OctoColor(0x00FF0000);

    public RelicProgressPlateWidget(int x, int y, DescriptionScreen provider) {
        super(x, y, provider, "progress");
    }

    @Override
    protected void renderIconAura(GuiGraphics graphics) {
        var stack = getScreen().getStack();
        var flawless = ((IRelicItem) stack.getItem()).getRelicData(minecraft.player, stack).isFlawless();

        RelicAuraRenderer.renderIconAura(graphics, minecraft.player, getIcon(), 10.5F, 10F, GLOW, flawless ? RAY_START : null, flawless ? RAY_END : null);
    }

    @Override
    public List<MutableComponent> getHoverTooltip() {
        var entries = new ArrayList<MutableComponent>();

        var stack = this.getScreen().getStack();

        if (!(stack.getItem() instanceof IRelicItem relic))
            return entries;

        entries.add(Component.literal("").append(Component.translatable("relics.description.researching.general.relic_progress.title").withStyle(ChatFormatting.BOLD).withStyle(ChatFormatting.UNDERLINE)).append(" " + MathUtils.round(relic.getRelicData(minecraft.player, stack).calculateProgress() * 100D, 1) + "%"));

        entries.add(Component.literal(" "));

        if (Screen.hasShiftDown())
            entries.add(Component.translatable("relics.description.researching.general.relic_progress.extra_info").withStyle(ChatFormatting.ITALIC));
        else
            entries.add(Component.translatable("relics.description.researching.general.extra_info"));

        return entries;
    }

    @Override
    public String getValue(ItemStack stack) {
        return stack.getItem() instanceof IRelicItem relic ? (MathUtils.round(relic.getRelicData(minecraft.player, stack).calculateProgress() * 100, 1) + "%").replace(".0", "") : "";
    }
}