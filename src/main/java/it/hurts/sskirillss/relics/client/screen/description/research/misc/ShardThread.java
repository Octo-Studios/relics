package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import it.hurts.sskirillss.relics.research.ShardGrid;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.List;

public class ShardThread {
    private static final float GRAB_RADIUS = 10F;
    private static final float TURN_RADIUS = ShardGrid.SIZE * 0.4F;
    private static final float SNAP_RADIUS = 5F;
    private static final float BEND_PROGRESS = 0.5F;

    private final ShardGrid grid;
    private final List<Integer> path = new ArrayList<>();
    private int end = -1;
    private Vec2 finish;
    private float snapRadiusSqr;
    private Vec2 cursor;
    private Vec2 tip;
    private int next;
    private long releasedAt;
    private float releasedLength;
    private float anchorLength;

    public ShardThread(ShardGrid grid) {
        this.grid = grid;
    }

    private void updateFinish() {
        var remaining = -1;

        for (var star : grid.stars()) {
            if (path.contains(star))
                continue;

            if (remaining >= 0) {
                end = -1;
                finish = null;

                return;
            }

            remaining = star;
        }

        end = remaining < 0 ? path.getLast() : remaining;
        finish = grid.point(end);
        snapRadiusSqr = SNAP_RADIUS * SNAP_RADIUS;

        for (var neighbor : grid.edges().get(end))
            snapRadiusSqr = Math.min(snapRadiusSqr, finish.distanceToSqr(grid.point(neighbor)) / 4F);
    }

    public List<Integer> path() {
        return path;
    }

    public Vec2 tip() {
        return tip;
    }

    public boolean complete() {
        return !path.isEmpty() && path.getLast() == end;
    }

    public boolean anchored() {
        return releasedAt == 0L && anchorLength > 0F;
    }

    public boolean covers(ShardGrid.Bend bend) {
        if (bend.coveredBy(path))
            return true;

        if (path.size() < 2 || path.getLast() != bend.node() || !bend.connects(path.get(path.size() - 2), next))
            return false;

        var point = grid.point(bend.node());

        return tip.distanceToSqr(point) >= point.distanceToSqr(grid.point(next)) * Mth.square(BEND_PROGRESS);
    }

    private static Vec2 project(Vec2 mouse, Vec2 a, Vec2 b) {
        return new Vec2(Mth.clamp(mouse.x, Math.min(a.x, b.x), Math.max(a.x, b.x)),
                Mth.clamp(mouse.y, Math.min(a.y, b.y), Math.max(a.y, b.y)));
    }

    public boolean start(Vec2 mouse) {
        if (mouse.x < 0 || mouse.y < 0 || mouse.x > ShardGrid.WIDTH || mouse.y > ShardGrid.HEIGHT)
            return false;

        if (anchored() && mouse.distanceToSqr(tip) <= GRAB_RADIUS * GRAB_RADIUS) {
            cursor = mouse;
            anchorLength = 0F;
            updateFinish();

            return true;
        }

        var port = grid.stars().getFirst();

        for (var star : grid.stars())
            if (mouse.distanceToSqr(grid.point(star)) < mouse.distanceToSqr(grid.point(port)))
                port = star;

        var closest = grid.point(port);
        var distance = mouse.distanceToSqr(closest);
        var index = -1;

        if (releasedAt != 0L || anchored()) {
            for (var i = 0; i < path.size(); i++) {
                var point = project(mouse, grid.point(path.get(i)), i + 1 < path.size() ? grid.point(path.get(i + 1)) : tip);
                var miss = mouse.distanceToSqr(point);

                if (miss <= distance) {
                    index = i;
                    closest = point;
                    distance = miss;
                }
            }
        }

        if (distance > GRAB_RADIUS * GRAB_RADIUS)
            return false;

        if (index < 0) {
            path.clear();
            path.add(port);
            next = port;
        } else if (index + 1 < path.size()) {
            next = path.get(index + 1);
            path.subList(index + 1, path.size()).clear();
        }

        tip = closest;
        cursor = mouse;
        releasedAt = 0L;
        anchorLength = 0F;
        updateFinish();

        return true;
    }

    public void release() {
        var from = grid.point(path.getLast());

        releasedLength = path.size() - 1;

        if (!tip.equals(from))
            releasedLength += Mth.sqrt(tip.distanceToSqr(from) / from.distanceToSqr(grid.point(next)));

        for (var bend : grid.bends())
            if (covers(bend))
                anchorLength = Math.max(anchorLength, path.indexOf(bend.node()) + BEND_PROGRESS);

        releasedAt = Util.getMillis();
    }

    public boolean retract() {
        if (releasedAt == 0L)
            return false;

        var seconds = (Util.getMillis() - releasedAt) / 1000F;
        var remaining = releasedLength - seconds * seconds;

        if (remaining <= anchorLength) {
            remaining = anchorLength;
            releasedAt = 0L;
        }

        if (remaining == 0F) {
            path.clear();
            tip = null;

            return true;
        }

        while (path.size() - 1 >= remaining)
            next = path.removeLast();

        var from = grid.point(path.getLast());
        var to = grid.point(next);
        var progress = remaining - (path.size() - 1);

        tip = new Vec2(Mth.lerp(progress, from.x, to.x), Mth.lerp(progress, from.y, to.y));

        return true;
    }

    public void drag(Vec2 mouse) {
        var start = cursor;
        cursor = new Vec2(Mth.clamp(mouse.x, 0F, ShardGrid.WIDTH), Mth.clamp(mouse.y, 0F, ShardGrid.HEIGHT));

        var nearFinish = finish != null && start.distanceToSqr(finish) <= snapRadiusSqr;
        var steps = Mth.ceil(Mth.sqrt(start.distanceToSqr(cursor)));

        for (var i = 1; i <= steps; i++) {
            var progress = (float) i / steps;
            var point = i == steps ? cursor : new Vec2(Mth.lerp(progress, start.x, cursor.x), Mth.lerp(progress, start.y, cursor.y));
            var inside = finish != null && point.distanceToSqr(finish) <= snapRadiusSqr;
            var atEnd = complete();
            var count = path.size();

            if (!atEnd || !inside)
                advance(inside && !nearFinish ? finish : point);

            if (path.size() != count)
                updateFinish();

            if (!atEnd && complete())
                break;

            nearFinish = inside;
        }
    }

    private void advance(Vec2 mouse) {
        var last = path.getLast();
        var a = grid.point(last);
        var b = grid.point(next);

        tip = project(mouse, a, b);

        var pivot = tip.distanceToSqr(a) <= tip.distanceToSqr(b) ? last : next;
        var center = pivot == last ? a : b;

        if (tip.distanceToSqr(center) > TURN_RADIUS * TURN_RADIUS)
            return;

        var previous = pivot != last ? last : path.size() > 1 ? path.get(path.size() - 2) : -1;
        var target = pivot;
        tip = center;

        for (var node : grid.edges().get(pivot)) {
            if (node != previous && (pivot == end || path.contains(node)))
                continue;

            var point = project(mouse, center, grid.point(node));

            if (point.distanceToSqr(mouse) < tip.distanceToSqr(mouse)) {
                target = node;
                tip = point;
            }
        }

        if (pivot != last) {
            if (target == last)
                return;

            path.add(pivot);
        }

        next = target;

        if (target == previous)
            next = path.removeLast();
        else if (target != pivot && tip.equals(grid.point(target)))
            path.add(target);
    }
}
