package it.hurts.sskirillss.relics.client.renderer.sky;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static it.hurts.sskirillss.relics.client.renderer.sky.StarFieldRenderer.SKY_RADIUS;

public class ConstellationRenderer {
    private static final ResourceLocation STAR_TEXTURE = AstralSprites.STARS[5];

    private static final int SLOT_COUNT = 10;
    private static final int POSITION_SAMPLES = 4;
    private static final double SWITCH_TICKS = 200D;
    private static final double FADE_TICKS = 60D;
    private static final double ERASE_TICKS = 100D;
    private static final float DRAW_TICKS = 160F;
    private static final float REVEAL_SPAN = 0.35F;
    private static final float SKY_SCALE = 0.15F;
    private static final float STAR_SPIN = 0.006F;
    private static final float STAR_DRIFT = 0.55F;
    private static final float PIXEL_SIZE = 0.24F;
    private static final float STAR_GLOW_SCALE = 3F;
    private static final float STAR_GLOW_ALPHA = 0.65F;
    private static final float LINE_GLOW_RADIUS = 16F;
    private static final float LINE_GLOW_ALPHA = 0.225F;
    private static final float LINK_GLOW_ALPHA = 0.045F;
    private static final int SHAPE_CACHE_LIMIT = 64;
    private static final float MAX_DOT = Mth.cos(32F * Mth.DEG_TO_RAD);
    private static final Vector3f[] POSITIONS = makeConstellationPositions();

    private static final Map<Long, ConstellationShape> SHAPES = new HashMap<>();
    private static final List<Constellation> CONSTELLATIONS = collectConstellations();
    private static final int STRIDE = findStride(CONSTELLATIONS.size());

    public static void render(Matrix4f matrix, double renderTime, StarColors colors, float alpha, boolean astral) {
        render(matrix, renderTime, colors, alpha, astral, null);
    }

    public static void renderPreview(double renderTime, StarColors colors, float halfWidth, float halfHeight) {
        var offset = new Vector2f(halfWidth * SKY_RADIUS * 0.5F, halfHeight * SKY_RADIUS * 0.25F);

        render(new Matrix4f(), renderTime, colors, 1F, true, offset);
    }

    private static void render(Matrix4f matrix, double renderTime, StarColors colors, float alpha, boolean astral, Vector2f previewOffset) {
        if (CONSTELLATIONS.isEmpty())
            return;

        if (astral)
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);

        var switchStep = (long) Math.floor(renderTime / SWITCH_TICKS);
        var activeSlot = (int) (switchStep % SLOT_COUNT);
        var round = switchStep / SLOT_COUNT;
        var switchProgress = renderTime - switchStep * SWITCH_TICKS;
        var fadeInStart = SWITCH_TICKS - FADE_TICKS;

        var step = previewOffset == null ? 1 : SLOT_COUNT / 2;

        for (var slotIndex = 0; slotIndex < SLOT_COUNT; slotIndex += step) {
            var generation = round + (slotIndex < activeSlot ? 1L : 0L);
            var constellationAlpha = alpha;
            var erase = 0F;
            var age = Float.MAX_VALUE;

            if (slotIndex != activeSlot) {
                var lastStep = switchStep - Math.floorMod(switchStep - slotIndex, (long) SLOT_COUNT);

                age = (float) (renderTime - (lastStep * SWITCH_TICKS + fadeInStart));
            } else if (switchProgress < ERASE_TICKS) {
                erase = (float) (switchProgress / ERASE_TICKS);
            } else if (switchProgress > fadeInStart) {
                generation++;
                age = (float) (switchProgress - fadeInStart);
                constellationAlpha = alpha * (float) ((switchProgress - fadeInStart) / FADE_TICKS);
            } else
                continue;

            if (constellationAlpha > 0.003F) {
                var shape = getConstellationShape(slotIndex, generation);

                if (previewOffset != null) {
                    var side = slotIndex == 0 ? -1F : 1F;
                    var direction = shape.direction();

                    matrix.translation(side * previewOffset.x, -side * previewOffset.y, 0F)
                            .lookAlong(direction.x, direction.y, direction.z, 0F, 1F, 0F);
                }

                renderConstellation(matrix, shape, renderTime, age, erase, colors != null ? colors : shape.color(), constellationAlpha, astral);
            }
        }
    }

    private static BufferBuilder beginLineGlow(float opacity) {
        return GlowRenderer.beginLines(2F, opacity, 1F / LINE_GLOW_RADIUS);
    }

    private static BufferBuilder beginConstellationLines() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    public static void renderLinks(List<ConstellationLine> lines, double renderTime, StarColors color) {
        if (!lines.isEmpty())
            renderLinks(new Matrix4f(), lines, renderTime, color);
    }

    public static void renderGuiLinks(Matrix4f pose, List<ConstellationLine> lines, double renderTime, StarColors color) {
        if (!lines.isEmpty())
            renderLinks(new Matrix4f(pose).scale(1F / PIXEL_SIZE), lines, renderTime, color);
    }

    private static void renderLinks(Matrix4f matrix, List<ConstellationLine> lines, double renderTime, StarColors color) {
        RenderSystem.disableCull();

        var glow = beginLineGlow(LINK_GLOW_ALPHA);

        addConstellationLines(glow, matrix, lines, lines.size(), 0F, renderTime, color.primary(), 1F, true);

        AstralSprites.end(glow);

        var core = beginConstellationLines();

        addConstellationLines(core, matrix, lines, lines.size(), 0F, renderTime, color.secondary(), 0.65F, false);

        AstralSprites.end(core);
    }

    private static void renderConstellation(Matrix4f matrix, ConstellationShape shape, double renderTime, float age, float erase, StarColors color, float alpha, boolean astral) {
        var lineCount = shape.lines().size();
        var drawProgress = Mth.clamp(age / DRAW_TICKS, 0F, 1F) * lineCount;
        var eraseProgress = erase * lineCount;
        var lineAlpha = alpha * (astral ? 0.65F : 0.95F);
        var scale = astral ? 1.8F : 1F;

        RenderSystem.disableCull();

        var frame = AstralSprites.starSize(STAR_TEXTURE);
        var starGlow = GlowRenderer.beginSpots();
        var glowColor = FastColor.ARGB32.color((int) (alpha * STAR_GLOW_ALPHA * 255F), color.primary().getARGB());

        for (var i = 0; i < shape.stars().size(); i++) {
            var star = shape.stars().get(i);
            var reveal = shape.reveal(i, drawProgress, eraseProgress);

            drift(star, renderTime);

            if (reveal > 0F)
                star.glow(starGlow, matrix, star.size() * scale * STAR_GLOW_SCALE, star.angle() + renderTime * STAR_SPIN, reveal, glowColor, frame);
        }

        if (!astral)
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);

        AstralSprites.end(starGlow);

        var lineGlow = beginLineGlow(LINE_GLOW_ALPHA);

        addConstellationLines(lineGlow, matrix, shape.lines(), drawProgress, eraseProgress, renderTime, color.primary(), alpha, true);

        AstralSprites.end(lineGlow);

        if (!astral)
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

        var lineBuffer = beginConstellationLines();

        for (var i = 0; i < shape.stars().size(); i++) {
            var reveal = shape.reveal(i, drawProgress, eraseProgress);

            if (reveal > 0F)
                addStarSpark(lineBuffer, matrix, shape.stars().get(i), scale, renderTime, color.secondary(), alpha * reveal);
        }

        addConstellationLines(lineBuffer, matrix, shape.lines(), drawProgress, eraseProgress, renderTime, color.secondary(), lineAlpha, false);

        AstralSprites.end(lineBuffer);

        RenderSystem.enableCull();

        var starBuffer = AstralSprites.begin(STAR_TEXTURE);
        var tone = astral ? color.primary() : color.secondary();

        for (var i = 0; i < shape.stars().size(); i++) {
            var reveal = shape.reveal(i, drawProgress, eraseProgress);

            if (reveal > 0F) {
                var star = shape.stars().get(i);

                star.sprite(starBuffer, matrix, star.size() * scale, star.angle() + renderTime * STAR_SPIN,
                        star.color(renderTime, tone), (int) (255F * alpha * reveal * star.alphaPulse(renderTime)));
            }
        }

        AstralSprites.end(starBuffer);
    }

    private static Vector3f[] makeConstellationPositions() {
        var random = new LegacyRandomSource(53791L);
        var positions = new Vector3f[(int) (Level.TICKS_PER_DAY / SWITCH_TICKS)];

        for (var index = 0; index < positions.length; index++) {
            var bestDot = MAX_DOT;

            for (var sample = 0; sample < POSITION_SAMPLES || positions[index] == null; sample++) {
                var y = random.nextFloat() * 2F - 1F;
                var horizontal = Mth.sqrt(1F - y * y);
                var angle = random.nextFloat() * Mth.TWO_PI;
                var position = new Vector3f(Mth.cos(angle) * horizontal, y, Mth.sin(angle) * horizontal);
                var nearestDot = -1F;

                for (var i = 0; i < index; i++) {
                    var gap = index - i;

                    if (Math.min(gap, positions.length - gap) < SLOT_COUNT)
                        nearestDot = Math.max(nearestDot, position.dot(positions[i]));
                }

                if (nearestDot < bestDot) {
                    bestDot = nearestDot;
                    positions[index] = position;
                }
            }
        }

        return positions;
    }

    private static ConstellationShape getConstellationShape(int slotIndex, long generation) {
        var key = generation * SLOT_COUNT + slotIndex;
        var shape = SHAPES.get(key);

        if (shape == null) {
            if (SHAPES.size() >= SHAPE_CACHE_LIMIT)
                SHAPES.clear();

            var constellation = CONSTELLATIONS.get(Math.floorMod(key * STRIDE, CONSTELLATIONS.size()));
            var position = POSITIONS[Math.floorMod(key, POSITIONS.length)];

            shape = buildConstellationShape(constellation, position, slotIndex, generation);

            SHAPES.put(key, shape);
        }

        return shape;
    }

    private static ConstellationShape buildConstellationShape(Constellation constellation, Vector3f position, int slotIndex, long generation) {
        var patternOffset = new LegacyRandomSource(53791L + slotIndex * 104729L + generation * 130363L).nextInt(10000);
        var random = new LegacyRandomSource(constellation.seed() * 31L + patternOffset);

        var normalX = position.x;
        var normalY = position.y;
        var normalZ = position.z;
        var tangentLength = Mth.sqrt(normalX * normalX + normalZ * normalZ);
        var tangentX = tangentLength < 0.001F ? 1F : normalZ / tangentLength;
        var tangentZ = tangentLength < 0.001F ? 0F : -normalX / tangentLength;

        var bitangentX = normalY * tangentZ;
        var bitangentY = normalZ * tangentX - normalX * tangentZ;
        var bitangentZ = -normalY * tangentX;

        var stars = new ArrayList<SkyStar>();

        for (var point : constellation.points()) {
            var pointX = normalX + (tangentX * point.x() + bitangentX * point.y()) * SKY_SCALE;
            var pointY = normalY + bitangentY * point.y() * SKY_SCALE;
            var pointZ = normalZ + (tangentZ * point.x() + bitangentZ * point.y()) * SKY_SCALE;
            var scale = SKY_RADIUS / Mth.sqrt(pointX * pointX + pointY * pointY + pointZ * pointZ);

            stars.add(SkyStar.create(new Vector3f(pointX * scale, pointY * scale, pointZ * scale),
                    1.2F + random.nextFloat() * 0.6F, random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI, 0.035F + random.nextFloat() * 0.04F));
        }

        var lines = new ArrayList<ConstellationLine>();
        var arrivals = new float[stars.size()];
        var departures = new float[stars.size()];

        Arrays.fill(arrivals, constellation.links().size());

        for (var i = 0; i < constellation.links().size(); i++) {
            var link = constellation.links().get(i);
            var from = constellation.points().get(link.from());
            var to = constellation.points().get(link.to());

            lines.add(ConstellationLine.create(stars.get(link.from()).position(), stars.get(link.to()).position(),
                    to.x() - from.x(), to.y() - from.y(), SKY_SCALE * SKY_RADIUS, random.nextFloat() * Mth.TWO_PI));

            arrivals[link.from()] = Math.min(arrivals[link.from()], i);
            arrivals[link.to()] = Math.min(arrivals[link.to()], i + 1);
            departures[link.from()] = Math.max(departures[link.from()], i + REVEAL_SPAN);
            departures[link.to()] = Math.max(departures[link.to()], i + 1);
        }

        return new ConstellationShape(position, stars, lines, arrivals, departures, constellation.color());
    }

    private static List<Constellation> collectConstellations() {
        var result = new ArrayList<Constellation>();

        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof IRelicItem relic))
                continue;

            var itemKey = BuiltInRegistries.ITEM.getKey(item).toString();

            for (var abilityEntry : relic.getDefaultRelicTemplate().getAbilities().getAbilities().entrySet()) {
                var research = abilityEntry.getValue().getResearchTemplate();

                if (research.getStars().size() < 3 || research.getLinks().size() < 2)
                    continue;

                var constellation = makeConstellation((itemKey + "/" + abilityEntry.getKey()).hashCode(), research);

                if (constellation != null)
                    result.add(constellation);
            }
        }

        return result;
    }

    private static Constellation makeConstellation(int seed, ResearchTemplate research) {
        var sourceStars = research.getStars().values().stream()
                .sorted(Comparator.comparingInt(StarData::getIndex))
                .toList();

        var minX = sourceStars.stream().mapToInt(StarData::getX).min().orElse(0);
        var maxX = sourceStars.stream().mapToInt(StarData::getX).max().orElse(0);
        var minY = sourceStars.stream().mapToInt(StarData::getY).min().orElse(0);
        var maxY = sourceStars.stream().mapToInt(StarData::getY).max().orElse(0);
        var span = Math.max(maxX - minX, maxY - minY);

        if (span <= 0)
            return null;

        var centerX = (minX + maxX) * 0.5F;
        var centerY = (minY + maxY) * 0.5F;
        var indexMap = new HashMap<Integer, Integer>();
        var points = new ArrayList<ConstellationPoint>();

        for (var i = 0; i < sourceStars.size(); i++) {
            var star = sourceStars.get(i);

            indexMap.put(star.getIndex(), i);
            points.add(new ConstellationPoint((star.getX() - centerX) / span * 2F, (centerY - star.getY()) / span * 2F));
        }

        var links = new ArrayList<ConstellationLink>();

        for (var entry : research.getLinks().entries()) {
            var from = indexMap.get(entry.getKey());
            var to = indexMap.get(entry.getValue());

            if (from != null && to != null && !from.equals(to))
                links.add(new ConstellationLink(from, to));
        }

        if (links.size() < 2)
            return null;

        var hue = new LegacyRandomSource(seed).nextFloat();
        var rgb = Mth.hsvToRgb(hue, 0.76F, 1F);
        var tone = new OctoColor(0xFF000000 | rgb);

        return new Constellation(seed, points, links, new StarColors(tone, tone.lerp(OctoColor.WHITE, 0.35F)));
    }

    private static int findStride(int size) {
        var stride = 7;

        while (size > 1 && gcd(stride, size) != 1)
            stride++;

        return stride;
    }

    private static int gcd(int first, int second) {
        return second == 0 ? first : gcd(second, first % second);
    }

    private static void drift(SkyStar star, double time) {
        var x = STAR_DRIFT * wave(time, star.pulseSpeed() * 0.7F, star.pulseOffset());
        var y = STAR_DRIFT * wave(time, star.pulseSpeed() * 0.85F, star.angle());
        var horizontal = SKY_RADIUS * star.sinPitch() - x * star.cosPitch();

        star.position().set(horizontal * star.sinYaw() - y * star.cosYaw(), SKY_RADIUS * star.cosPitch() + x * star.sinPitch(), horizontal * star.cosYaw() + y * star.sinYaw());
    }

    private static float wave(double time, float speed, float offset) {
        return (float) Math.sin(time * speed + offset);
    }

    private static void addStarSpark(BufferBuilder buffer, Matrix4f matrix, SkyStar star, float scale, double renderTime, OctoColor tone, float alpha) {
        var spark = (float) ((renderTime * star.pulseSpeed() + star.angle()) % Mth.TWO_PI);

        if (spark >= Mth.HALF_PI)
            return;

        var pixel = star.size() * scale * 2F / 16F;
        var angle = star.pulseOffset() + (float) (renderTime * 0.012D % Mth.TWO_PI);
        var distance = pixel * (5F + 5F * spark);
        var x = Mth.cos(angle) * distance;
        var y = Mth.sin(angle) * distance;
        var brightness = alpha * Mth.sin(spark * 2F);

        for (var i = 0; i < 4; i++) {
            var dx = ((i & 2) - 1) * pixel * 0.5F;
            var dy = ((i + 1 & 2) - 1) * pixel * 0.5F;

            star.vertex(buffer, matrix, x + dx, y + dy).setColor(tone.r(), tone.g(), tone.b(), brightness);
        }
    }

    private static void addConstellationLines(BufferBuilder buffer, Matrix4f matrix, List<ConstellationLine> lines, float drawProgress, float eraseProgress, double renderTime, OctoColor tone, float alpha, boolean glow) {
        for (var i = 0; i < lines.size(); i++) {
            var start = Math.max(0F, eraseProgress - i);
            var end = Math.min(1F, drawProgress - i);

            if (start >= end)
                continue;

            var line = lines.get(i);

            if (glow) {
                if (line.from().z == 0F && line.to().z == 0F)
                    line.side().set(line.from().y - line.to().y, line.to().x - line.from().x, 0F).normalize();
                else
                    line.from().cross(line.to(), line.side()).normalize();
            }

            addConstellationLine(buffer, matrix, line, start, end, renderTime, tone, alpha, glow);
        }
    }

    private static void addConstellationLine(BufferBuilder buffer, Matrix4f matrix, ConstellationLine line, float start, float end, double renderTime, OctoColor tone, float alpha, boolean glow) {
        var length = line.from().distance(line.to());
        var rise = length * line.rise();
        var pixel = Math.max(PIXEL_SIZE, Math.abs(rise) / line.steps());
        var brightness = glow ? alpha : alpha * (end - start) * (0.9F + 0.1F * wave(renderTime, 0.031F, line.pulseOffset()));

        for (var step = 0; step <= line.steps(); step++) {
            var left = Math.max(start, (step - 0.5F) / line.steps());
            var right = Math.min(end, (step + 0.5F) / line.steps());

            if (left >= right)
                continue;

            var row = step / (float) line.steps();

            for (var i = 0; i < 4; i++) {
                var progress = i == 0 || i == 3 ? left : right;
                var proximity = Math.abs(2F * progress - 1F);
                var side = i < 2 ? 1F : -1F;
                var edge = side * (glow ? LINE_GLOW_RADIUS : 0.5F + 0.35F * proximity);
                var offset = (row - progress) * rise + pixel * edge;
                var vertex = line.vertex(buffer, matrix, progress + offset * line.rise() / length, offset * line.run());

                if (glow)
                    vertex.setUv(line.pulseOffset() + progress * Mth.TWO_PI, 0F).setColor(tone.r(), tone.g(), tone.b(), brightness);
                else
                    vertex.setColor(tone.r(), tone.g(), tone.b(), brightness * Mth.lerp(proximity, 0.4F, 1F));
            }
        }
    }

    private record ConstellationPoint(float x, float y) {
    }

    private record ConstellationLink(int from, int to) {
    }

    private record Constellation(int seed, List<ConstellationPoint> points, List<ConstellationLink> links, StarColors color) {
    }

    public record ConstellationLine(Vector3f from, Vector3f to, Vector3f side, float run, float rise, int steps, float pulseOffset) {
        private static ConstellationLine create(Vector3f from, Vector3f to, float dx, float dy, float scale, float pulseOffset) {
            var horizontal = Math.abs(dx) >= Math.abs(dy);
            var length = Mth.sqrt(dx * dx + dy * dy);
            var run = horizontal ? dx : dy;
            var rise = horizontal ? dy : -dx;
            var steps = Math.max(1, Math.round(Math.abs(rise) * scale / PIXEL_SIZE));

            return new ConstellationLine(from, to, new Vector3f(), run / length, rise / length, steps, pulseOffset);
        }

        public static void addGuiLink(List<ConstellationLine> lines, float x, float y, float toX, float toY, float pulseOffset) {
            if (x == toX && y == toY)
                return;

            var from = new Vector3f(x, y, 0F).mul(PIXEL_SIZE);
            var to = new Vector3f(toX, toY, 0F).mul(PIXEL_SIZE);

            lines.add(create(from, to, to.x - from.x, to.y - from.y, 1F, pulseOffset));
        }

        public static void addLink(List<ConstellationLine> lines, Vector3f from, Vector3f to, float pulseOffset) {
            if (from.z >= 0F || to.z >= 0F)
                return;

            from.normalize(SKY_RADIUS);
            to.normalize(SKY_RADIUS);

            var dx = to.x - from.x;
            var dy = from.y - to.y;

            if (dx * dx + dy * dy >= PIXEL_SIZE * PIXEL_SIZE)
                lines.add(create(from, to, dx, dy, 1F, pulseOffset));
        }

        private VertexConsumer vertex(BufferBuilder buffer, Matrix4f matrix, float progress, float offset) {
            return buffer.addVertex(matrix,
                    Mth.lerp(progress, from.x, to.x) + side.x * offset,
                    Mth.lerp(progress, from.y, to.y) + side.y * offset,
                    Mth.lerp(progress, from.z, to.z) + side.z * offset);
        }
    }

    private record ConstellationShape(Vector3f direction, List<SkyStar> stars, List<ConstellationLine> lines, float[] arrivals, float[] departures, StarColors color) {
        private float reveal(int index, float drawProgress, float eraseProgress) {
            var appeared = Mth.clamp((drawProgress - arrivals[index]) / REVEAL_SPAN + 1F, 0F, 1F);
            var remaining = Mth.clamp((departures[index] - eraseProgress) / REVEAL_SPAN, 0F, 1F);

            return Math.min(appeared, remaining);
        }
    }
}
