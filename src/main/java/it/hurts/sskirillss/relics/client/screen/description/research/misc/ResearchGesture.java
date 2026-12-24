package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import lombok.Getter;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class ResearchGesture {
    public static final float STAR_RADIUS = 8F;

    private final Map<Integer, Vec2> stars;
    private final List<ResearchLink> links;
    private final Map<ResearchLink, Section> connected;
    private final Map<Integer, Integer> groups = new HashMap<>();
    private final boolean multipleGroups;
    private final IntConsumer flash;
    private final Consumer<ResearchLink> onConnect;
    private final Consumer<List<Vec2>> onBreak;
    private final Consumer<List<Vec2>> onRetract;
    private final Runnable onInvalidPair;
    private Vec2 cursor;
    private int origin;
    private boolean finished;

    @Getter
    private final List<Vec2> trail = new ArrayList<>();
    @Getter
    private Vec2 returnPoint;

    public ResearchGesture(Map<Integer, Vec2> stars, List<ResearchLink> links, Map<ResearchLink, Section> connected,
                           int star, Vec2 cursor, IntConsumer flash, Consumer<ResearchLink> onConnect,
                           Consumer<List<Vec2>> onBreak, Consumer<List<Vec2>> onRetract, Runnable onInvalidPair) {
        this.stars = stars;
        this.links = links;
        this.connected = connected;
        this.cursor = cursor;
        this.flash = flash;
        this.onConnect = onConnect;
        this.onBreak = onBreak;
        this.onRetract = onRetract;
        this.onInvalidPair = onInvalidPair;

        for (var index : stars.keySet())
            groups.put(index, index);

        for (var link : links) {
            var from = groups.get(link.from());
            var to = groups.get(link.to());

            groups.replaceAll((index, group) -> group.equals(to) ? from : group);
        }

        multipleGroups = groups.values().stream().distinct().count() > 1;
        start(star, cursor);
    }

    public static int nearest(Map<Integer, Vec2> stars, Vec2 cursor) {
        var id = -1;
        var distance = STAR_RADIUS * STAR_RADIUS;

        for (var entry : stars.entrySet()) {
            var miss = cursor.distanceToSqr(entry.getValue());

            if (miss <= distance) {
                id = entry.getKey();
                distance = miss;
            }
        }

        return id;
    }

    public void collectPaths(List<List<Vec2>> paths) {
        if (returnPoint != null)
            updateReturnPoint(cursor);

        if (returnPoint == null && trail.size() > 1)
            paths.add(trail);
    }

    private void start(int star, Vec2 point) {
        trail.clear();
        returnPoint = null;
        origin = star;
        trail.add(point);
    }

    private void retractTrail() {
        if (returnPoint == null)
            onRetract.accept(trail);
    }

    private void breakThread() {
        onBreak.accept(trail);
        flash.accept(origin);
    }

    private void connect(int target) {
        var link = links.stream().filter(entry -> entry.connects(origin, target)).findFirst().orElse(null);

        if (link == null) {
            breakThread();
            onInvalidPair.run();
            start(target, trail.getLast());

            return;
        }

        if (!connected.containsKey(link)) {
            connected.put(link, new Section(link, origin == link.from() ? trail : trail.reversed()));
            onConnect.accept(link);
            finished = connected.size() == links.size();
        } else
            retractTrail();

        flash.accept(target);
        start(target, trail.getLast());
    }

    public void move(Vec2 point) {
        var start = cursor;
        var steps = Mth.ceil(Mth.sqrt(start.distanceToSqr(point)));

        for (var i = 1; i <= steps && !finished; i++) {
            var progress = (float) i / steps;

            cursor = i == steps ? point : new Vec2(Mth.lerp(progress, start.x, point.x), Mth.lerp(progress, start.y, point.y));
            advance(cursor);
        }
    }

    private void advance(Vec2 point) {
        var star = nearest(stars, point);

        if (star != -1 && !groups.get(star).equals(groups.get(origin))) {
            retractTrail();
            start(star, point);
            flash.accept(star);

            return;
        }

        var center = stars.get(origin);

        if (star == origin) {
            if (trail.getLast().distanceToSqr(center) > STAR_RADIUS * STAR_RADIUS) {
                retractTrail();
                start(star, point);
            } else if (point.distanceToSqr(center) < trail.getFirst().distanceToSqr(center))
                start(star, point);
            else if (trail.size() <= STAR_RADIUS)
                trail.add(point);

            return;
        }

        if (star == -1 && erase(point))
            return;

        trail.add(point);

        if (star == -1)
            updateReturnPoint(point);
        else
            connect(star);
    }

    private boolean headingToOtherGroup(Vec2 point) {
        if (!multipleGroups)
            return false;

        var start = stars.get(origin);

        for (var entry : stars.entrySet()) {
            if (groups.get(origin).equals(groups.get(entry.getKey())))
                continue;

            var other = entry.getValue();

            if ((point.x - start.x) * (other.x - start.x) + (point.y - start.y) * (other.y - start.y) > 0F)
                return true;
        }

        return false;
    }

    private boolean erase(Vec2 point) {
        var closest = trail.size() - 1;
        var distance = Math.min(STAR_RADIUS * STAR_RADIUS, point.distanceToSqr(trail.getLast()));

        for (var i = closest - 1; i >= 0 && i >= trail.size() - 1 - STAR_RADIUS; i--) {
            var miss = point.distanceToSqr(trail.get(i));

            if (miss < distance) {
                distance = miss;
                closest = i;
            }
        }

        if (closest == trail.size() - 1)
            return false;

        trail.subList(closest + 1, trail.size()).clear();
        returnPoint = null;

        return true;
    }

    private void updateReturnPoint(Vec2 point) {
        if (returnPoint == null && trail.get(trail.size() - 2).distanceToSqr(stars.get(origin)) > STAR_RADIUS * STAR_RADIUS)
            return;

        returnPoint = null;
        var closest = STAR_RADIUS * STAR_RADIUS;

        for (var link : links) {
            if (link.from() != origin && link.to() != origin)
                continue;

            var section = connected.get(link);

            if (section == null)
                continue;

            var projected = project(section.path, point);
            var distance = projected.distanceToSqr(point);

            if (distance <= closest) {
                closest = distance;
                returnPoint = projected;
            }
        }
    }

    private static Vec2 project(List<Vec2> trace, Vec2 point) {
        var distance = Float.POSITIVE_INFINITY;
        var closestX = 0F;
        var closestY = 0F;

        for (var i = 1; i < trace.size(); i++) {
            var a = trace.get(i - 1);
            var b = trace.get(i);
            var dx = b.x - a.x;
            var dy = b.y - a.y;
            var lengthSqr = dx * dx + dy * dy;
            var t = lengthSqr == 0F ? 0F : Mth.clamp(((point.x - a.x) * dx + (point.y - a.y) * dy) / lengthSqr, 0F, 1F);
            var x = a.x + dx * t;
            var y = a.y + dy * t;
            var miss = Mth.square(point.x - x) + Mth.square(point.y - y);

            if (miss <= distance) {
                distance = miss;
                closestX = x;
                closestY = y;
            }
        }

        return new Vec2(closestX, closestY);
    }

    public void release(Vec2 point) {
        move(point);

        if (finished)
            return;

        if (returnPoint == null && nearest(stars, point) == -1 && !headingToOtherGroup(point))
            breakThread();
        else
            retractTrail();
    }

    public static class Section {
        private final ResearchLink link;
        private final long connectedAt = Util.getMillis();
        private List<Vec2> stroke;
        private List<Vec2> path;

        public Section(ResearchLink link) {
            this.link = link;
            path = List.of(link.start(), link.end());
        }

        private Section(ResearchLink link, List<Vec2> trail) {
            this.link = link;
            stroke = new ArrayList<>();
            stroke.add(link.start());

            for (var i = 2; i < trail.size() - 1; i += 2) {
                var progress = (float) i / (trail.size() - 1);
                var chord = link.chord(progress);
                var point = trail.get(i);
                var weight = Math.min(1F, Math.min(progress, 1F - progress) / 0.15F);

                stroke.add(new Vec2(Mth.lerp(weight, chord.x, point.x), Mth.lerp(weight, chord.y, point.y)));
            }

            stroke.add(link.end());
            path = new ArrayList<>(stroke);
        }

        public List<Vec2> straighten(long now) {
            if (stroke == null)
                return path;

            var progress = (now - connectedAt) / 250F;

            if (progress >= 1F) {
                stroke = null;
                path = List.of(link.start(), link.end());

                return path;
            }

            progress = (float) Mth.smoothstep(progress);

            for (var i = 1; i < stroke.size() - 1; i++) {
                var point = stroke.get(i);
                var target = link.chord((float) i / (stroke.size() - 1));

                path.set(i, new Vec2(Mth.lerp(progress, point.x, target.x), Mth.lerp(progress, point.y, target.y)));
            }

            return path;
        }
    }
}
