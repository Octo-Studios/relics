package it.hurts.sskirillss.relics.client.astral;

import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.client.renderer.sky.StarColors;
import net.minecraft.client.renderer.ShaderInstance;

public record AstralPalette(OctoColor clearColor, OctoColor vignette, Nebula nebula, Grid grid, Stars stars, Rim rim) {
    public static final AstralPalette DEFAULT = new AstralPalette(
            new OctoColor(0.015F, 0.008F, 0.05F, 1F), new OctoColor(0xB9060216),
            new Nebula(
                    new OctoColor(0.012F, 0.006F, 0.04F, 1F),
                    new OctoColor(0.30F, 0.10F, 0.75F, 1F),
                    new OctoColor(0.10F, 0.35F, 0.95F, 1F),
                    new OctoColor(0.95F, 0.25F, 0.65F, 1F),
                    new OctoColor(0.90F, 0.70F, 1F, 1F),
                    new OctoColor(0.80F, 0.85F, 1F, 1F),
                    OctoColor.BLUE
            ),
            new Grid(new OctoColor(0.53F, 0.26F, 1F, 1F), new OctoColor(0.22F, 0.71F, 1F, 1F), new OctoColor(0.57F, 0.72F, 1F, 1F)),
            new Stars(
                    new StarColors(new OctoColor(0.30F, 0.58F, 1F, 1F), new OctoColor(0.69F, 0.32F, 1F, 1F)),
                    new OctoColor(0xFF4A2C9A),
                    null,
                    new StarColors(new OctoColor(0.46F, 0.59F, 1F, 1F), new OctoColor(0.69F, 0.87F, 1F, 1F))
            ),
            new Rim(new OctoColor(0.55F, 0.35F, 1F, 1F), new OctoColor(0.30F, 0.80F, 1F, 1F))
    );

    public static final AstralPalette GOLDEN = new AstralPalette(
            new OctoColor(0.035F, 0.015F, 0.004F, 1F), new OctoColor(0xB9160B02),
            new Nebula(
                    new OctoColor(0.035F, 0.015F, 0.004F, 1F),
                    new OctoColor(0.51F, 0.18F, 0.025F, 1F),
                    new OctoColor(0.96F, 0.65F, 0.13F, 1F),
                    new OctoColor(1F, 0.42F, 0.06F, 1F),
                    new OctoColor(1F, 0.93F, 0.53F, 1F),
                    new OctoColor(1F, 0.86F, 0.47F, 1F),
                    OctoColor.RED
            ),
            new Grid(new OctoColor(1F, 0.47F, 0.09F, 1F), new OctoColor(1F, 0.90F, 0.44F, 1F), new OctoColor(1F, 0.91F, 0.56F, 1F)),
            new Stars(
                    new StarColors(new OctoColor(1F, 0.66F, 0.22F, 1F), new OctoColor(1F, 0.90F, 0.52F, 1F)),
                    new OctoColor(0xFFA25E14),
                    StarColors.GOLDEN,
                    StarColors.GOLDEN
            ),
            new Rim(new OctoColor(1F, 0.56F, 0.10F, 1F), new OctoColor(1F, 0.94F, 0.50F, 1F))
    );

    public void applyDome(ShaderInstance shader) {
        setColor(shader, "BackgroundColor", nebula.background());
        setColor(shader, "NebulaPrimary", nebula.primary());
        setColor(shader, "NebulaSecondary", nebula.secondary());
        setColor(shader, "NebulaAccent", nebula.accent());
        setColor(shader, "NebulaGlow", nebula.glow());
        setColor(shader, "DustColor", nebula.dust());
        setColor(shader, "HurtWeights", nebula.hurtWeights());
        setColor(shader, "GridLower", grid.lower());
        setColor(shader, "GridUpper", grid.upper());
        setColor(shader, "GridHighlight", grid.highlight());
    }

    public void applyRim(ShaderInstance shader) {
        setColor(shader, "RimStart", rim.start());
        setColor(shader, "RimEnd", rim.end());
    }

    private static void setColor(ShaderInstance shader, String name, OctoColor color) {
        shader.safeGetUniform(name).set(color.r(), color.g(), color.b());
    }

    public record Nebula(OctoColor background, OctoColor primary, OctoColor secondary, OctoColor accent, OctoColor glow, OctoColor dust, OctoColor hurtWeights) {
    }

    public record Grid(OctoColor lower, OctoColor upper, OctoColor highlight) {
    }

    public record Stars(StarColors background, OctoColor fog, StarColors constellations, StarColors links) {
    }

    public record Rim(OctoColor start, OctoColor end) {
    }
}
