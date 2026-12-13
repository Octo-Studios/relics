package it.hurts.sskirillss.relics.client.renderer.sky;

import it.hurts.octostudios.octolib.util.OctoColor;

public record StarColors(OctoColor primary, OctoColor secondary) {
    public static final StarColors GOLDEN = new StarColors(new OctoColor(1F, 0.70F, 0.14F, 1F), new OctoColor(1F, 0.93F, 0.56F, 1F));
}
