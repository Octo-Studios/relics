package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import it.hurts.sskirillss.relics.research.RingBoard.Rope;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

final class RingGenerator {
    private static final int WIDTH = ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE;
    private static final int HEIGHT = ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE;
    private static final int SEARCH_LIMIT = 200_000;

    private final int count;
    private final List<Vec2> posts;
    private final Random random;
    private final Strand[][] segments;
    private final List<Rope> ropes;
    private int searches;

    static boolean canPlace(ResearchTemplate template) {
        return canPlace(points(template.getStars().values()));
    }

    private static List<Vec2> points(Collection<StarData> stars) {
        return stars.stream().map(star -> star.getPos().scale(ResearchTemplate.CARD_SCALE)).toList();
    }

    private static boolean canPlace(List<Vec2> points) {
        if (points.size() < 3)
            return false;

        for (var i = 0; i < points.size(); i++) {
            var seat = RingBoard.clamp(points.get(i));
            var distance = seat.distanceToSqr(points.get(i));
            var other = RingBoard.nearest(points, seat, 8, i);

            if (distance > 8 * 8 || other >= 0 && seat.distanceToSqr(points.get(other)) <= distance)
                return false;
        }

        return true;
    }

    static RingBoard generate(ResearchTemplate template, long seed) {
        var stars = template.getStars().values().stream().sorted(Comparator.comparingInt(StarData::getIndex)).toList();
        var points = points(stars);

        if (!canPlace(points))
            return null;

        var posts = new ArrayList<>(points);
        var first = points.getFirst();
        var second = points.get(1);

        if (points.stream().allMatch(point -> RingBoard.cross(first, second, point) == 0F)) {
            var dx = second.x - first.x;
            var dy = second.y - first.y;

            if (Math.abs(dx) * HEIGHT >= Math.abs(dy) * WIDTH) {
                var midY = first.y + (WIDTH / 2F - first.x) * dy / dx;
                var y = midY < HEIGHT / 2F ? HEIGHT - 6 : 5;

                posts.add(new Vec2(WIDTH / 4, y));
                posts.add(new Vec2(3 * WIDTH / 4, y));
            } else {
                var midX = first.x + (HEIGHT / 2F - first.y) * dx / dy;
                var x = midX < WIDTH / 2F ? WIDTH - 7 : 6;

                posts.add(new Vec2(x, HEIGHT / 4));
                posts.add(new Vec2(x, 3 * HEIGHT / 4));
            }
        } else if (points.size() <= 4) {
            for (var y : List.of(5, HEIGHT - 6)) {
                var best = 0F;
                Vec2 anchor = null;

                for (var x : List.of(6, WIDTH / 2, WIDTH - 7)) {
                    var candidate = new Vec2(x, y);
                    var clearance = Float.MAX_VALUE;

                    for (var point : posts)
                        clearance = Math.min(clearance, candidate.distanceToSqr(point));

                    if (clearance >= best) {
                        anchor = candidate;
                        best = clearance;
                    }
                }

                if (best <= 9 * 9)
                    return null;

                posts.add(anchor);
            }
        }

        var generator = new RingGenerator(template, stars, posts, seed);

        if (generator.ropes.isEmpty())
            return null;

        var initial = generator.tangle();

        return initial == null ? null : new RingBoard(points, List.copyOf(posts.subList(points.size(), posts.size())), generator.ropes, initial);
    }

    private RingGenerator(ResearchTemplate template, List<StarData> stars, List<Vec2> posts, long seed) {
        this.count = stars.size();
        this.posts = posts;
        this.random = new Random(seed);
        this.segments = new Strand[posts.size()][posts.size()];

        var strands = new ArrayList<Strand>();

        for (var a = 1; a < posts.size(); a++) {
            for (var b = 0; b < Math.min(a, count); b++) {
                var from = posts.get(a);
                var to = posts.get(b);

                var original = a < count && ResearchData.hasLink(template.getLinks(), stars.get(b).getIndex(), stars.get(a).getIndex());
                var strand = new Strand(new Rope(a, b), Math.sqrt(from.distanceToSqr(to)), original, strands.size(), new BitSet());

                for (var other : strands) {
                    if (RingBoard.crossing(from, to, posts.get(other.rope.a()), posts.get(other.rope.b())) != null) {
                        strand.crosses.set(other.index);
                        other.crosses.set(strand.index);
                    }
                }

                strands.add(strand);
                segments[a][b] = segments[b][a] = strand;
            }
        }

        ropes = web(strands, template.getLinks().size());
    }

    private List<Rope> web(List<Strand> strands, int originalSize) {
        var size = posts.size();
        var extra = Math.max(2, (12 - count) / 2);
        var spacing = Math.sqrt((double) WIDTH * HEIGHT / size);
        var best = Double.NEGATIVE_INFINITY;
        var result = List.<Rope>of();

        for (var pass = 0; pass < 10; pass++) {
            var weights = new double[strands.size()];

            for (var strand : strands)
                weights[strand.index] = pass == 0 ? strand.length : strand.length * (0.65D + random.nextDouble()) + (strand.original ? spacing : 0D);

            var pool = new ArrayList<>(strands);

            pool.sort(Comparator.comparingDouble(strand -> weights[strand.index]));

            var blocked = new BitSet();
            var groups = IntStream.range(0, size).toArray();
            var degree = new int[size];
            var chosen = new ArrayList<Strand>();
            var available = new ArrayList<Strand>();

            for (var strand : pool) {
                if (blocked.get(strand.index))
                    continue;

                blocked.or(strand.crosses);

                var a = groups[strand.rope.a()];
                var b = groups[strand.rope.b()];

                if (a == b) {
                    available.add(strand);

                    continue;
                }

                for (var i = 0; i < size; i++)
                    if (groups[i] == b)
                        groups[i] = a;

                chosen.add(strand);
                degree[strand.rope.a()]++;
                degree[strand.rope.b()]++;
            }

            if (chosen.size() != size - 1)
                continue;

            while (!available.isEmpty() && chosen.size() < size - 1 + extra) {
                var strand = available.stream().reduce((a, b) -> a.cost(degree) < b.cost(degree) ? a : b).orElseThrow();

                available.remove(strand);
                chosen.add(strand);
                degree[strand.rope.a()]++;
                degree[strand.rope.b()]++;
            }

            if (chosen.size() == originalSize && chosen.stream().allMatch(Strand::original))
                continue;

            var score = chosen.size() * 6D;

            for (var strand : chosen)
                score -= strand.length / spacing + (strand.original ? 1 : 0);

            for (var value : degree)
                score -= Mth.square(value - 3);

            if (score > best) {
                best = score;
                result = chosen.stream().map(Strand::rope).toList();
            }
        }

        return result;
    }

    private record Strand(Rope rope, double length, boolean original, int index, BitSet crosses) {
        private int cost(int[] degree) {
            return Mth.square(degree[rope.a()]) + Mth.square(degree[rope.b()]) + (original ? 4 : 0);
        }
    }

    private List<Vec2> tangle() {
        var home = IntStream.range(0, posts.size()).boxed().toList();
        var target = Math.min(count - 1, Mth.ceil(Math.sqrt(count)));
        var passes = Math.min(2 * count * count, Math.max(1, SEARCH_LIMIT / (count * count)));

        for (var depth = target; depth > 0; depth--) {
            var orders = new LinkedHashSet<List<Integer>>();

            if (depth == 1 && count * (count - 1) / 2 <= passes) {
                for (var i = 1; i < count; i++) {
                    for (var j = 0; j < i; j++) {
                        var order = new ArrayList<>(home);

                        Collections.swap(order, i, j);
                        orders.add(order);
                    }
                }
            } else {
                for (var pass = 0; pass < passes; pass++) {
                    var order = new ArrayList<>(home);
                    var free = new ArrayList<>(home.subList(0, count));

                    for (var step = 0; step < depth; step++) {
                        var i = free.remove(random.nextInt(free.size()));
                        var j = free.get(random.nextInt(free.size()));

                        Collections.swap(order, i, j);
                    }

                    orders.add(order);
                }
            }

            var candidates = new ArrayList<Candidate>();

            for (var order : orders) {
                var points = order.stream().map(posts::get).toList();
                var marks = RingBoard.inspect(points, ropes).marks();

                if (marks.isEmpty())
                    continue;

                var crowded = 0;
                var length = 0D;

                for (var i = 0; i < marks.size(); i++)
                    if (RingBoard.nearest(posts, marks.get(i), 8, -1) >= 0 || RingBoard.nearest(marks, marks.get(i), 10, i) >= 0)
                        crowded++;

                for (var rope : ropes)
                    length += Math.sqrt(points.get(rope.a()).distanceToSqr(points.get(rope.b())));

                var cost = Math.abs(marks.size() - 2 * depth) + 2 * crowded + length / (WIDTH + HEIGHT) + random.nextDouble();

                candidates.add(new Candidate(order, cost));
            }

            candidates.sort(Comparator.comparingDouble(Candidate::cost));

            for (var i = 0; i < Math.min(candidates.size(), depth > 4 ? count : 2 * count); i++) {
                var order = candidates.get(i).order;

                searches = 0;

                if (!canUntangle(order.stream().mapToInt(Integer::intValue).toArray(), depth - 1, new int[count], new int[ropes.size()]))
                    return order.subList(0, count).stream().map(posts::get).toList();

                if (searches >= SEARCH_LIMIT)
                    break;
            }
        }

        return null;
    }

    private boolean canUntangle(int[] order, int left, int[] locked, int[] placed) {
        if (++searches > SEARCH_LIMIT)
            return true;

        int[] ends = null;

        for (var i = 0; i < ropes.size(); i++) {
            var rope = ropes.get(i);
            var segment = segments[order[rope.a()]][order[rope.b()]];

            for (var j = 0; j < i; j++) {
                if (!segment.crosses.get(placed[j]))
                    continue;

                if (left == 0)
                    return false;

                var other = ropes.get(j);

                ends = new int[]{rope.a(), rope.b(), other.a(), other.b()};

                break;
            }

            if (ends != null)
                break;

            placed[i] = segment.index;
        }

        if (ends == null)
            return true;

        for (var i : ends) {
            if (i >= count || locked[i] != 0)
                continue;

            locked[i] = left;

            for (var j = 0; j < count; j++) {
                if (locked[j] != 0)
                    continue;

                var old = order[i];

                order[i] = order[j];
                order[j] = old;

                if (canUntangle(order, left - 1, locked, placed))
                    return true;

                order[j] = order[i];
                order[i] = old;
            }
        }

        for (var i : ends)
            if (i < count && locked[i] == left)
                locked[i] = 0;

        return false;
    }

    private record Candidate(List<Integer> order, double cost) {
    }
}
