package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.research.RingBoard;
import net.minecraft.client.Minecraft;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class RingRenderer {
    public static final int EXCHANGE_TIME_MS = 250;
    private static final int POINT_SIZE = 5;
    private static final int MARKER_SIZE = 7;

    public static RingBoard.State movingView(RingBoard board, RingBoard.Placement move, int index, Vec2 from, float progress) {
        if (progress >= 1F)
            return board.inspect(move.rings());

        var rings = new ArrayList<>(move.rings());
        var target = rings.get(index);

        rings.set(index, lerp(RingBoard.clamp(from), target, progress));

        if (move.other() >= 0)
            rings.set(move.other(), lerp(target, rings.get(move.other()), progress));

        return board.inspect(rings, progress > 0F && move.other() >= 0 ? Set.of(move.other()) : Set.of());
    }

    public static Vec2 lerp(Vec2 from, Vec2 to, float progress) {
        return new Vec2(Mth.lerp(progress, from.x, to.x), Mth.lerp(progress, from.y, to.y));
    }

    public static void draw(Matrix4f matrix, RingBoard board, RingBoard.State view, int focus, int exchange, Set<Integer> moving, int hint, float alpha) {
        var points = view.points();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);

        var threads = AstralSprites.begin(DescriptionTextures.RESEARCH_LINE);
        var frame = Minecraft.getInstance().level.getGameTime() / 2 % 6;

        for (var rope : board.ropes())
            thread(threads, matrix, points.get(rope.a()), points.get(rope.b()), frame, alpha);

        AstralSprites.end(threads);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);

        var glow = GlowRenderer.beginSpots();

        for (var i = 0; i < board.stars().size(); i++) {
            var star = board.stars().get(i);

            GlowRenderer.spot(glow, matrix, star.x + 0.5F, star.y + 0.5F, 10.5F, GlowRenderer.phaseOffset(i),
                    FastColor.ARGB32.color((int) (115 * alpha), 0x62EAFF), POINT_SIZE);
        }

        for (var i = 0; i < view.marks().size(); i++) {
            var point = view.marks().get(i);

            GlowRenderer.spot(glow, matrix, point.x + 0.5F, point.y + 0.5F, 7.5F, GlowRenderer.phaseOffset(board.stars().size() + i),
                    FastColor.ARGB32.color((int) (165 * alpha), 0xFF322B), MARKER_SIZE);
        }

        AstralSprites.end(glow);
        RenderSystem.defaultBlendFunc();

        var sprites = AstralSprites.begin(DescriptionTextures.RESEARCH_RING_POINT);

        for (var star : board.stars())
            sprite(sprites, matrix, star, POINT_SIZE, alpha);

        AstralSprites.end(sprites);
        sprites = AstralSprites.begin(DescriptionTextures.RESEARCH_RING_SLOT);

        for (var star : board.stars())
            if (RingBoard.nearest(points, star, 0, -1) < 0)
                sprite(sprites, matrix, star, 11, alpha);

        AstralSprites.end(sprites);
        sprites = AstralSprites.begin(DescriptionTextures.RESEARCH_RING_ANCHOR);

        for (var fixed : board.fixed())
            sprite(sprites, matrix, fixed, 11, alpha);

        AstralSprites.end(sprites);

        var texture = DescriptionTextures.RESEARCH_RING;
        sprites = AstralSprites.begin(texture);

        for (var i = 0; i < board.stars().size(); i++) {
            if (i == hint)
                continue;

            var ring = i == focus || i == exchange || moving.contains(i) ? DescriptionTextures.RESEARCH_RING_HIGHLIGHTED : DescriptionTextures.RESEARCH_RING;

            if (ring != texture) {
                AstralSprites.end(sprites);
                texture = ring;
                sprites = AstralSprites.begin(texture);
            }

            sprite(sprites, matrix, points.get(i), 11, alpha);
        }

        AstralSprites.end(sprites);

        if (hint >= 0) {
            sprites = AstralSprites.begin(DescriptionTextures.RESEARCH_RING_HINT);
            sprite(sprites, matrix, points.get(hint), 11, alpha);
            AstralSprites.end(sprites);
        }

        sprites = AstralSprites.begin(DescriptionTextures.RESEARCH_RING_MARKER);

        for (var point : view.marks())
            sprite(sprites, matrix, point, MARKER_SIZE, alpha);

        AstralSprites.end(sprites);

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void thread(BufferBuilder builder, Matrix4f matrix, Vec2 from, Vec2 to, long frame, float alpha) {
        var length = Mth.sqrt(from.distanceToSqr(to));

        if (length <= 8F)
            return;

        var dx = (to.x - from.x) / length;
        var dy = (to.y - from.y) / length;
        var x1 = from.x + 0.5F + 4F * dx;
        var y1 = from.y + 0.5F + 4F * dy;
        var x2 = to.x + 0.5F - 4F * dx;
        var y2 = to.y + 0.5F - 4F * dy;
        var u = (length - 8F) / 6F;
        var top = frame / 6F;
        var bottom = (frame + 1) / 6F;

        builder.addVertex(matrix, x1 - dy * 2F, y1 + dx * 2F, 0F).setUv(0F, bottom).setColor(1F, 1F, 1F, alpha);
        builder.addVertex(matrix, x2 - dy * 2F, y2 + dx * 2F, 0F).setUv(u, bottom).setColor(1F, 1F, 1F, alpha);
        builder.addVertex(matrix, x2 + dy * 2F, y2 - dx * 2F, 0F).setUv(u, top).setColor(1F, 1F, 1F, alpha);
        builder.addVertex(matrix, x1 + dy * 2F, y1 - dx * 2F, 0F).setUv(0F, top).setColor(1F, 1F, 1F, alpha);
    }

    private static void sprite(BufferBuilder builder, Matrix4f matrix, Vec2 point, int size, float alpha) {
        var offset = size / 2;

        AstralSprites.sprite(builder, matrix, point.x - offset, point.y - offset, size, alpha);
    }
}
