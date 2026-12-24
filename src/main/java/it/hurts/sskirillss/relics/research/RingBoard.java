package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.handlers.CacheHandler;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record RingBoard(List<Vec2> stars, List<Vec2> fixed, List<Rope> ropes, List<Vec2> initial) {
    private static final Map<Long, Optional<RingBoard>> BOARDS = CacheHandler.createTemplateCache();

    static boolean isAvailable(ResearchTemplate pattern) {
        var cached = BOARDS.get(pattern.getLayoutId());

        return cached == null ? RingGenerator.canPlace(pattern) : cached.isPresent();
    }

    public static RingBoard get(ResearchTemplate pattern) {
        return BOARDS.computeIfAbsent(pattern.getLayoutId(), id ->
                Optional.ofNullable(RingGenerator.generate(pattern, Objects.hash(pattern.getStars(), pattern.getLinks())))).orElse(null);
    }

    static float cross(Vec2 a, Vec2 b, Vec2 p) {
        return (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
    }

    static Vec2 crossing(Vec2 a, Vec2 b, Vec2 c, Vec2 d) {
        var h = cross(c, d, a);
        var k = cross(c, d, b);

        if (h * k >= 0F || cross(a, b, c) * cross(a, b, d) >= 0F)
            return null;

        var t = h / (h - k);

        return new Vec2(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y));
    }

    static State inspect(List<Vec2> points, List<Rope> ropes) {
        return inspect(points, ropes, Set.of());
    }

    private static State inspect(List<Vec2> points, List<Rope> ropes, Set<Integer> moving) {
        var marks = new ArrayList<Vec2>();

        for (var i = 0; i < ropes.size(); i++) {
            var rope = ropes.get(i);

            if (rope.touches(moving))
                continue;

            var a = points.get(rope.a);
            var b = points.get(rope.b);

            for (var j = 0; j < i; j++) {
                var other = ropes.get(j);

                if (other.touches(moving))
                    continue;

                var point = crossing(a, b, points.get(other.a), points.get(other.b));

                if (point != null)
                    marks.add(point);
            }
        }

        return new State(points, marks);
    }

    public State inspect(List<Vec2> rings) {
        return inspect(rings, Set.of());
    }

    public State inspect(List<Vec2> rings, Set<Integer> moving) {
        var points = new ArrayList<>(rings);

        points.addAll(fixed);

        return inspect(points, ropes, moving);
    }

    public int mounted(List<Vec2> rings) {
        var mounted = 0;

        for (var star : stars)
            if (nearest(rings, star, 0, -1) >= 0)
                mounted++;

        return mounted;
    }

    public int remaining(List<Vec2> rings) {
        return inspect(rings).marks.size() + stars.size() - mounted(rings);
    }

    public boolean solved(List<Vec2> rings) {
        return remaining(rings) == 0;
    }

    public static int nearest(List<Vec2> points, Vec2 point, int radius, int skip) {
        var best = -1;
        var distance = (float) Mth.square(radius);

        for (var i = 0; i < points.size(); i++) {
            if (i == skip)
                continue;

            var next = points.get(i).distanceToSqr(point);

            if (next <= distance) {
                distance = next;
                best = i;
            }
        }

        return best;
    }

    public static Vec2 clamp(Vec2 point) {
        var x = Mth.clamp(point.x, 5, ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE - 6);
        var y = Mth.clamp(point.y, 5, ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE - 6);

        return new Vec2(x, y);
    }

    private int exchangeTarget(List<Vec2> rings, int index, Vec2 seat, int pin) {
        var other = nearest(rings, seat, 8, index);

        return other >= 0 && (pin < 0 || seat.distanceToSqr(rings.get(other)) <= seat.distanceToSqr(stars.get(pin))) ? other : -1;
    }

    public Vec2 dropTarget(List<Vec2> rings, List<Vec2> displayed, int index, Vec2 point) {
        var cursor = clamp(point);
        var seat = new Vec2(Math.round(cursor.x), Math.round(cursor.y));
        var other = exchangeTarget(displayed, index, seat, nearest(stars, seat, 8, -1));

        return other < 0 ? seat : rings.get(other);
    }

    public Placement place(List<Vec2> rings, int index, Vec2 point) {
        var cursor = clamp(point);
        var seat = new Vec2(Math.round(cursor.x), Math.round(cursor.y));
        var pin = nearest(stars, seat, 8, -1);
        var other = exchangeTarget(rings, index, seat, pin);
        var next = new ArrayList<>(rings);

        if (other >= 0) {
            seat = rings.get(other);
            next.set(other, rings.get(index));
        } else if (pin >= 0)
            seat = stars.get(pin);

        next.set(index, pin < 0 && other < 0 ? cursor : seat);

        return new Placement(next, other, nearest(fixed, seat, 9, -1) >= 0);
    }

    public int hintRing(int hint) {
        return hint < 0 ? -1 : hint / stars.size();
    }

    public Vec2 hintTarget(int hint) {
        return stars.get(hint % stars.size());
    }

    public List<Vec2> applyHint(List<Vec2> rings, int hint) {
        return place(rings, hintRing(hint), hintTarget(hint)).rings();
    }

    public int suggest(List<Vec2> rings) {
        return suggest(rings, -1);
    }

    public int updateHint(List<Vec2> rings, int hint, boolean guided) {
        if (guided)
            return suggest(rings);

        return hint >= 0 && suggest(rings, hint) == hint ? hint : -1;
    }

    private int countAtHome(List<Vec2> rings) {
        var count = 0;

        for (var i = 0; i < rings.size(); i++)
            if (rings.get(i).equals(stars.get(i)))
                count++;

        return count;
    }

    private int suggest(List<Vec2> rings, int preferred) {
        var current = remaining(rings);

        if (current == 0)
            return -1;

        var placed = countAtHome(rings);
        var best = Integer.MAX_VALUE;
        var bestPlaced = 0;
        var choice = -1;

        for (var i = 0; i < rings.size(); i++) {
            for (var j = 0; j < stars.size(); j++) {
                var star = stars.get(j);

                if (rings.get(i).equals(star))
                    continue;

                var move = place(rings, i, star);

                if (move.blocked() || !move.rings.get(i).equals(star))
                    continue;

                var score = remaining(move.rings);
                var hint = i * stars.size() + j;

                if (score == 0 && (preferred < 0 || hint == preferred))
                    return hint;

                var nextPlaced = countAtHome(move.rings);

                if (score > 0 && (nextPlaced < placed || nextPlaced == placed && score >= current))
                    continue;

                if (score < best || score == best && (hint == preferred || choice != preferred && nextPlaced > bestPlaced)) {
                    best = score;
                    bestPlaced = nextPlaced;
                    choice = hint;
                }
            }
        }

        return choice;
    }

    public record Rope(int a, int b) {
        private boolean touches(Set<Integer> moving) {
            return moving.contains(a) || moving.contains(b);
        }
    }

    public record State(List<Vec2> points, List<Vec2> marks) {
    }

    public record Placement(List<Vec2> rings, int other, boolean blocked) {
    }
}
