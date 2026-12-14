package com.almog.nocturnetv;

import java.util.LinkedHashMap;
import java.util.Map;

/** Logical start/end coordinates. Only the renderer mirrors columns for RTL. */
final class HomeGrid {
    static final int COLUMNS = 20, ROWS = 6;
    static final int MAX_ROWS = 24;
    static final class Cell {
        final int x, y, width, height;
        Cell(int x, int y, int width, int height) {
            this.x = x; this.y = y; this.width = width; this.height = height;
        }
        Cell at(int x, int y) { return new Cell(x, y, width, height); }
        boolean overlaps(Cell other) {
            return x < other.x + other.width && other.x < x + width &&
                    y < other.y + other.height && other.y < y + height;
        }
        boolean valid() {
            return x >= 0 && x <= COLUMNS - width && y >= 0 && y <= MAX_ROWS - height
                    && (width == 4 || width == 6 || width == 8)
                    && (height == 2 || height == 3 || height == 4);
        }
        String encode() { return x + "," + y + "," + width + "," + height; }
        static Cell parse(String input) {
            if (input == null || !input.matches("[0-9]{1,2},[0-9]{1,2},[468],[234]")) return null;
            String[] values = input.split(",");
            Cell cell = new Cell(Integer.parseInt(values[0]), Integer.parseInt(values[1]),
                    Integer.parseInt(values[2]), Integer.parseInt(values[3]));
            return cell.valid() ? cell : null;
        }
    }

    static boolean fits(Map<String,Cell> cells, String key, Cell cell) {
        if (cell == null || !cell.valid()) return false;
        for (Map.Entry<String,Cell> entry : cells.entrySet()) {
            if (!entry.getKey().equals(key) && entry.getValue().overlaps(cell)) return false;
        }
        return true;
    }

    static int rows(Map<String,Cell> cells) {
        int height = ROWS;
        for (Cell cell : cells.values()) height = Math.max(height, cell.y + cell.height);
        return height;
    }

    static Cell nearest(Map<String,Cell> cells, String key, Cell desired, int rows) {
        Cell best = null;
        int score = Integer.MAX_VALUE;
        for (int y = 0; y <= rows - desired.height; y++) {
            for (int x = 0; x <= COLUMNS - desired.width; x++) {
                int penalty = Math.abs(y - desired.y) * COLUMNS + Math.abs(x - desired.x);
                if (penalty >= score) continue;
                Cell candidate = desired.at(x, y);
                if (fits(cells, key, candidate)) { best = candidate; score = penalty; }
            }
        }
        return best;
    }

    // Keep explicitly placed items stable. Older two-lane files migrate only when next saved.
    static Map<String,Cell> resolve(HomeLayouts.Layout layout) {
        Map<String,Cell> cells = new LinkedHashMap<>();
        for (String key : layout.modules) {
            Cell requested = layout.cells.get(key);
            if (fits(cells, key, requested)) cells.put(key, requested);
        }
        for (String key : layout.modules) {
            if (cells.containsKey(key)) continue;
            Cell fallback = new Cell(0, layout.bottomModules.contains(key) ? ROWS - 2 : 0,
                    layout.wide.contains(key) ? 6 : 4, 2);
            Cell candidate = nearest(cells, key, fallback, MAX_ROWS);
            if (candidate != null) cells.put(key, candidate);
        }
        return cells;
    }
}
