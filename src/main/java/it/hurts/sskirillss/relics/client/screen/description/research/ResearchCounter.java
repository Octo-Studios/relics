package it.hurts.sskirillss.relics.client.screen.description.research;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public record ResearchCounter(Icon icon, String key, int value, Integer total) {
    public record Icon(ResourceLocation texture, int width, int height) {
        public static final Icon STARS = new Icon("stars", 9, 10);
        public static final Icon TILES = new Icon("tiles", 9, 10);
        public static final Icon BENDS = new Icon("bends", 8, 10);
        public static final Icon LINKS = new Icon("links", 9, 11);
        public static final Icon CROSSINGS = new Icon("crossings", 7, 8);
        public static final Icon RINGS = new Icon("rings", 7, 8);

        private Icon(String name, int width, int height) {
            this(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/icons/" + name + ".png"), width, height);
        }
    }

    public ResearchCounter(Icon icon, String key, int value) {
        this(icon, key, value, null);
    }

    MutableComponent tooltip(String rulesKey) {
        return DescriptionUtils.tooltipLabel(ResearchTranslations.gameKey(rulesKey, "statistic." + key)).append(formatValue(" / "));
    }

    private String formatValue(String separator) {
        return total == null ? Integer.toString(value) : value + separator + total;
    }

    boolean render(GuiGraphics graphics, Font font, int centerX, int textTop, int mouseX, int mouseY) {
        var text = formatValue("/");
        var scale = ResearchScroll.TITLE_SCALE;
        var textOffset = icon.width + 2;
        var width = textOffset + Math.round(font.width(text) * scale);
        var left = centerX - width / 2;
        var centerY = textTop + Math.round(ResearchScroll.FONT_BASELINE * scale / 2F);

        graphics.blit(icon.texture, left, centerY - icon.height / 2, 0, 0, icon.width, icon.height, icon.width, icon.height);

        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(left + textOffset, textTop, 0F);
        pose.scale(scale, scale, 1F);

        graphics.drawString(font, text, 0, 0, DescriptionUtils.TEXT_COLOR, false);

        pose.popPose();

        return mouseX >= left && mouseX < left + width && mouseY >= centerY - 8 && mouseY <= centerY + 8;
    }
}
