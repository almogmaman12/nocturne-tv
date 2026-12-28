package com.almog.nocturnetv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Logical columns run from the reading edge. The dock is a separate, potentially short row. */
final class DrawerGrid {
    final int columns, dock, count, rows;
    private int column;

    DrawerGrid(int columns, int dock, int count) {
        if (columns < 1 || dock < 0 || dock > columns || count < dock) throw new IllegalArgumentException();
        this.columns = columns;
        this.dock = dock;
        this.count = count;
        this.rows = (dock > 0 ? 1 : 0) + (count - dock + columns - 1) / columns;
    }

    int row(int index) { return index < dock ? 0 : (dock > 0 ? 1 : 0) + (index - dock) / columns; }
    int first(int row) { return row == 0 ? 0 : dock + (row - (dock > 0 ? 1 : 0)) * columns; }
    int size(int row) { return row == 0 && dock > 0 ? dock : Math.min(columns, count - first(row)); }
    int position(int row) { return first(row) + Math.min(column, size(row) - 1); }
    void select(int index) { column = index - first(row(index)); }

    int enter(int fromDock) {
        if (count == 0) return -1;
        column = Math.max(0, Math.min(columns - 1, fromDock));
        return position(dock > 0 && count > dock ? 1 : 0);
    }

    int step(int index, int dx, int dy, boolean rtl, boolean arranging) {
        if (index < 0 || index >= count) return index;
        int row = row(index);
        if (dy != 0) {
            int next = row + dy;
            if (next < 0 || next >= rows || (arranging && dock > 0 && next == 0)) return index;
            // Keep the intended column even when the last row is shorter.
            return position(next);
        }
        int next = index + (rtl ? -dx : dx);
        if (next < first(row) || next >= first(row) + size(row)) return index;
        select(next);
        return next;
    }

    /** Reorder only the apps represented in the lower grid, keeping hidden and unavailable ids in place. */
    static List<String> mergeOrder(List<String> stored, List<String> visible, List<String> arranged) {
        Set<String> moved = new HashSet<>(arranged);
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String id : stored) if (seen.add(id)) result.add(id);
        for (String id : visible) if (seen.add(id)) result.add(id);
        if (moved.size() != arranged.size() || !new HashSet<>(visible).containsAll(moved))
            throw new IllegalArgumentException("Stale app list");
        int position = 0;
        for (int i = 0; i < result.size(); i++)
            if (moved.contains(result.get(i))) result.set(i, arranged.get(position++));
        return result;
    }
}
