package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.handlers.CacheHandler;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

public record ShardGrid(List<Integer> columns, List<Integer> rows, Map<Integer, List<Integer>> edges, List<Integer> stars, List<Bend> bends) {
    static final int STEP = 4;
    static final int STEP_TOLERANCE = 1;
    private static final int INSET = STEP / 2;
    private static final int STRIDE = ResearchTemplate.CARD_WIDTH + 1;
    private static final int NODE_COUNT = STRIDE * (ResearchTemplate.CARD_HEIGHT + 1);
    private static final Map<GridKey, ShardGrid> GRIDS = CacheHandler.createTemplateCache();
    public static final int SIZE = STEP * ResearchTemplate.CARD_SCALE;
    public static final int WIDTH = ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE;
    public static final int HEIGHT = ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE;

    private record GridKey(List<Integer> nodes, long seed) {
    }

    public static ShardGrid get(ResearchData research, ShardResearchGame.Round round) {
        var grid = get(research.getTemplate().getStars(), round, research.getGameSeed());

        if (grid == null)
            throw new IllegalStateException("No shard route for " + round.stars());

        return grid;
    }

    static int deviation(Map<Integer, StarData> stars, ShardResearchGame.Round round, long seed) {
        var grid = get(stars, round, seed);

        return grid == null ? Integer.MAX_VALUE : new Layout(grid.columns, grid.rows).deviation();
    }

    private static ShardGrid get(Map<Integer, StarData> stars, ShardResearchGame.Round round, long seed) {
        var nodes = round.stars().stream().map(stars::get).map(star -> star.getY() * STRIDE + star.getX()).toList();

        return GRIDS.computeIfAbsent(new GridKey(nodes, seed + round.id()), ShardGrid::generate);
    }

    private static List<Layout> layouts(List<Integer> nodes) {
        var layouts = new LinkedHashSet<Layout>();
        var all = (1 << nodes.size()) - 1;

        for (var columns = 1; columns <= all; columns++) {
            for (var rows = 1; rows <= all; rows++) {
                if ((columns | rows) != all)
                    continue;

                var xs = new TreeSet<Integer>();
                var ys = new TreeSet<Integer>();

                for (var i = 0; i < nodes.size(); i++) {
                    if ((columns & (1 << i)) != 0)
                        xs.add(nodes.get(i) % STRIDE);

                    if ((rows & (1 << i)) != 0)
                        ys.add(nodes.get(i) / STRIDE);
                }

                for (var step : List.of(STEP, STEP + STEP_TOLERANCE, STEP - STEP_TOLERANCE))
                    layouts.add(new Layout(lines(xs, ResearchTemplate.CARD_WIDTH, step), lines(ys, ResearchTemplate.CARD_HEIGHT, step)));
            }
        }

        var candidates = new ArrayList<>(layouts);
        candidates.sort(Comparator.comparingInt(Layout::deviation));

        return candidates;
    }

    private static ShardGrid generate(GridKey key) {
        var random = new Random(key.seed());

        for (var layout : layouts(key.nodes())) {
            var grid = create(layout.columns, layout.rows, key.nodes());

            for (var neighbors : grid.edges.values())
                Collections.shuffle(neighbors, random);

            if (grid.plan()) {
                Collections.shuffle(grid.bends, random);
                grid.edges.replaceAll((node, neighbors) -> List.copyOf(neighbors));

                return new ShardGrid(List.copyOf(grid.columns), List.copyOf(grid.rows), Map.copyOf(grid.edges), grid.stars, List.copyOf(grid.bends));
            }
        }

        return null;
    }

    private static List<Integer> lines(TreeSet<Integer> anchors, int length, int step) {
        var lines = new ArrayList<Integer>();

        for (var x = anchors.first() - step; x >= INSET; x -= step)
            lines.addFirst(x);

        var from = anchors.first();

        for (var to : anchors) {
            var count = Math.max(1, Math.round((to - from) / (float) step));

            for (var i = 1; i < count; i++)
                lines.add(from + Math.round((to - from) * i / (float) count));

            lines.add(to);
            from = to;
        }

        for (var x = anchors.last() + step; x <= length - INSET; x += step)
            lines.add(x);

        return lines;
    }

    private static ShardGrid create(List<Integer> columns, List<Integer> rows, List<Integer> nodes) {
        var edges = new LinkedHashMap<Integer, List<Integer>>();
        var grid = new ShardGrid(columns, rows, edges, nodes, new ArrayList<>());
        var vertical = new Integer[STRIDE];
        var horizontal = new Integer[ResearchTemplate.CARD_HEIGHT + 1];

        for (var node = 0; node < NODE_COUNT; node++) {
            var x = node % STRIDE;
            var y = node / STRIDE;
            var column = columns.contains(x);
            var row = rows.contains(y);
            var border = column && (y == 0 || y == ResearchTemplate.CARD_HEIGHT) || row && (x == 0 || x == ResearchTemplate.CARD_WIDTH);

            if (!(column && row) && !border && !nodes.contains(node))
                continue;

            edges.put(node, new ArrayList<>());

            if (column) {
                grid.connect(vertical[x], node);
                vertical[x] = node;
            }

            if (row) {
                grid.connect(horizontal[y], node);
                horizontal[y] = node;
            }
        }

        return grid;
    }

    private void connect(Integer from, int to) {
        if (from == null)
            return;

        edges.get(from).add(to);
        edges.get(to).add(from);
    }

    private int[] distances(int target) {
        var distances = new int[NODE_COUNT];
        var queue = new ArrayDeque<Integer>();

        queue.add(target);

        while (!queue.isEmpty()) {
            var node = queue.remove();

            for (var next : edges.get(node)) {
                if (next == target || distances[next] > 0)
                    continue;

                distances[next] = distances[node] + 1;
                queue.add(next);
            }
        }

        return distances;
    }

    private boolean plan() {
        if (stars.size() == 2)
            return plan(stars.getFirst(), stars.getLast(), -1);

        for (var i = 0; i < stars.size(); i++)
            if (plan(stars.get(i), stars.get((i + 2) % 3), stars.get((i + 1) % 3)))
                return true;

        return false;
    }

    private boolean plan(int start, int end, int third) {
        var path = new ArrayList<Integer>();
        var distance = distances(end);

        path.add(start);

        return walk(path, end, third, distance, Math.max(10, distance[start] + 4));
    }

    private boolean walk(List<Integer> path, int end, int third, int[] distance, int budget) {
        var node = path.getLast();

        if (distance[node] > budget)
            return false;

        if (node == end)
            return path.size() >= 7 && selectBends(path) && (third < 0 || reachesBothEnds(path, third));

        for (var next : edges.get(node)) {
            if (next == third || path.contains(next))
                continue;

            path.add(next);

            if (walk(path, end, third, distance, budget - 1))
                return true;

            path.removeLast();
        }

        return false;
    }

    private boolean reachesBothEnds(List<Integer> path, int third) {
        var queue = new ArrayDeque<Integer>();
        var visited = new BitSet(NODE_COUNT);

        queue.add(third);
        visited.set(third);

        while (!queue.isEmpty()) {
            var node = queue.remove();

            for (var next : edges.get(node)) {
                if (visited.get(next))
                    continue;

                visited.set(next);

                if (!path.contains(next))
                    queue.add(next);
                else if (visited.get(path.getFirst()) && visited.get(path.getLast()))
                    return true;
            }
        }

        return false;
    }

    private boolean selectBends(List<Integer> path) {
        bends.clear();

        for (var i = 1; i + 1 < path.size(); i++) {
            var pivot = path.get(i);
            var from = path.get(i - 1);
            var to = path.get(i + 1);

            if (from % STRIDE == to % STRIDE || from / STRIDE == to / STRIDE)
                continue;

            var x = pivot % STRIDE;
            var y = pivot / STRIDE;

            if (x < STEP || x > ResearchTemplate.CARD_WIDTH - STEP || y < STEP || y > ResearchTemplate.CARD_HEIGHT - STEP)
                continue;

            if (stars.stream().anyMatch(star -> near(pivot, star)) || !bends.isEmpty() && near(pivot, bends.getFirst().node))
                continue;

            bends.add(from / STRIDE == y ? new Bend(pivot, from, to) : new Bend(pivot, to, from));

            if (bends.size() == 2)
                return true;
        }

        return false;
    }

    private static boolean near(int a, int b) {
        return Mth.square(a % STRIDE - b % STRIDE) + Mth.square(a / STRIDE - b / STRIDE) < STEP * STEP;
    }

    public Vec2 point(int node) {
        return new Vec2(node % STRIDE * ResearchTemplate.CARD_SCALE, node / STRIDE * ResearchTemplate.CARD_SCALE);
    }

    public boolean accepts(List<Integer> path) {
        if (path.size() < 2 || path.size() > edges.size() || !stars.contains(path.getFirst()) || !stars.contains(path.getLast()))
            return false;

        var visited = new BitSet(NODE_COUNT);

        visited.set(path.getFirst());

        for (var i = 1; i < path.size(); i++) {
            var node = path.get(i);

            if (!edges.get(path.get(i - 1)).contains(node) || visited.get(node))
                return false;

            visited.set(node);
        }

        for (var star : stars)
            if (!visited.get(star))
                return false;

        for (var bend : bends)
            if (!bend.coveredBy(path))
                return false;

        return true;
    }

    private record Layout(List<Integer> columns, List<Integer> rows) {
        private int deviation() {
            var min = Integer.MAX_VALUE;
            var max = 0;

            for (var lines : List.of(columns, rows)) {
                for (var i = 1; i < lines.size(); i++) {
                    var gap = lines.get(i) - lines.get(i - 1);

                    min = Math.min(min, gap);
                    max = Math.max(max, gap);
                }
            }

            return max - min + Math.max(max - STEP, STEP - min);
        }
    }

    public record Bend(int node, int horizontal, int vertical) {
        public int dx() {
            return Integer.signum(horizontal - node);
        }

        public int dy() {
            return Integer.signum(vertical - node);
        }

        public boolean connects(int from, int to) {
            return from == horizontal && to == vertical || from == vertical && to == horizontal;
        }

        public boolean coveredBy(List<Integer> path) {
            var index = path.indexOf(node);

            return index > 0 && index + 1 < path.size() && connects(path.get(index - 1), path.get(index + 1));
        }
    }
}
