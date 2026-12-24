package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import it.hurts.sskirillss.relics.research.PuzzleResearchGame;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

public class PuzzleGrid {
    private final Cell[] cells = new Cell[PuzzleResearchGame.TILE_COUNT];

    public PuzzleGrid(int pixelSize) {
        var width = PuzzleResearchGame.TILE_WIDTH * pixelSize;

        for (var i = 0; i < cells.length; i++) {
            var top = PuzzleResearchGame.rowTop(i / 2) * pixelSize;
            var bottom = PuzzleResearchGame.rowTop(i / 2 + 1) * pixelSize;

            cells[i] = new Cell(i % 2 * width, top, width, bottom - top);
        }
    }

    public Cell cell(int index) {
        return cells[index];
    }

    public int index(Vec2 point) {
        for (var i = 0; i < cells.length; i++) {
            var cell = cells[i];

            if (point.x >= cell.x && point.x < cell.x + cell.width && point.y >= cell.y && point.y < cell.y + cell.height)
                return i;
        }

        return -1;
    }

    public record Cell(float x, float y, float width, float height) {
        public Vec2 center() {
            return new Vec2(x + width / 2F, y + height / 2F);
        }

        public Cell lerp(Cell target, float progress) {
            return new Cell(Mth.lerp(progress, x, target.x), Mth.lerp(progress, y, target.y),
                    Mth.lerp(progress, width, target.width), Mth.lerp(progress, height, target.height));
        }

        public Cell exchange(Cell target, float travel, float lift) {
            var cell = lerp(target, travel);
            var dx = Math.signum(target.x - x);
            var dy = Math.signum(target.y - y);
            var insetX = cell.width * lift / 4F;
            var insetY = cell.height * lift / 4F;

            return new Cell(cell.x + insetX * (1 - dy), cell.y + insetY * (1 + dx),
                    cell.width - insetX * 2F, cell.height - insetY * 2F);
        }
    }
}
