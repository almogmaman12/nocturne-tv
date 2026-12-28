package com.almog.nocturnetv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** A single continuous TV surface. The dock lifts into the first row and the library follows it. */
final class AppsDrawer extends FrameLayout {
    static final class Item {
        final String key, title;
        final View art;
        final Runnable open, options;

        Item(String key, String title, View art, Runnable open, Runnable options) {
            this.key = key;
            this.title = title;
            this.art = art;
            this.open = open;
            this.options = options;
        }
    }

    private final boolean rtl, contrast;
    private final int cadence;
    private final DrawerGrid grid;
    private final Consumer<String> focused;
    private final Consumer<List<String>> save;
    private final List<Cell> cells = new ArrayList<>();
    private final List<TextView> actions = new ArrayList<>();
    private final FrameLayout viewport, board;
    private final LinearLayout bar;
    private final TextView heading, help;
    private final View tray, continuation;
    private final String title;
    private final Runnable leave, settled;
    private int tileHeight, stride, offset, selection, headerColumn;
    private boolean ready, internalStep;
    private List<Cell> original;

    AppsDrawer(Context context, boolean rtl, int cadence, boolean contrast, String title,
               List<Item> dock, List<Item> library, List<Item> tools, Consumer<String> focused,
               Consumer<List<String>> save, Runnable leave, Runnable settled) {
        super(context);
        this.rtl = rtl;
        this.cadence = cadence;
        this.contrast = contrast;
        this.title = title;
        this.focused = focused;
        this.save = save;
        this.leave = leave;
        this.settled = settled;
        setLayoutDirection(rtl ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        setClickable(true);
        setFocusable(false);
        setAccessibilityPaneTitle(title);
        grid = new DrawerGrid(Math.max(5, dock.size()), dock.size(), dock.size() + library.size());
        addView(new Backdrop(context, rtl, contrast), new LayoutParams(-1, -1));

        viewport = new FrameLayout(context);
        LayoutParams bounds = new LayoutParams(-1, -1);
        bounds.topMargin = dp(59);
        addView(viewport, bounds);
        board = new FrameLayout(context);
        board.setClipChildren(false);
        viewport.addView(board, new LayoutParams(-1, -1, Gravity.TOP | Gravity.LEFT));

        tray = new View(context);
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x52d8ebff, 0x27bddaff, 0x34dfdcff});
        glass.setCornerRadius(dp(22));
        glass.setStroke(Math.max(1, dp(.8f)), 0x6af6fbff);
        tray.setBackground(glass);
        if (grid.dock > 0) board.addView(tray, box());
        for (Item item : dock) addCell(item);
        for (Item item : library) addCell(item);
        if (cells.isEmpty()) {
            TextView empty = label(rtl ? "אין אפליקציות להצגה" : "No apps to show", 19);
            empty.setGravity(Gravity.CENTER);
            viewport.addView(empty, new LayoutParams(-1, -1));
        }

        continuation = new View(context);
        continuation.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00060915, 0x6b060915, 0xe5060915}));
        continuation.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(continuation, new LayoutParams(-1, dp(54), Gravity.BOTTOM));
        bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPaddingRelative(dp(46), dp(6), dp(42), 0);
        heading = label(title, 27);
        heading.setLetterSpacing(-.02f);
        heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        bar.addView(heading, new LinearLayout.LayoutParams(0, -1, 1));
        help = label(rtl ? "חצים להזזה     ·     אישור לשמירה     ·     חזרה לביטול"
                : "Arrows to move     ·     OK to save     ·     Back to cancel", 15);
        help.setVisibility(GONE);
        bar.addView(help, new LinearLayout.LayoutParams(-2, -2));
        for (Item tool : tools) addAction(tool);
        addView(bar, new LayoutParams(-1, dp(59)));
    }

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private int ms(int n) { return LucentMotion.duration(n, cadence); }
    private LayoutParams box() { return new LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT); }

    private TextView label(String value, int size) {
        TextView text = new TextView(getContext());
        text.setText(value);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        text.setTextColor(Color.WHITE);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setIncludeFontPadding(false);
        return text;
    }

    private void addAction(Item item) {
        TextView action = label(item.title, 14);
        action.setFocusable(true);
        action.setTag(item.key);
        action.setGravity(Gravity.CENTER);
        action.setPaddingRelative(dp(13), 0, dp(13), 0);
        action.setMaxWidth(dp(186));
        action.setOnClickListener(v -> item.open.run());
        if (item.options != null) action.setOnLongClickListener(v -> { item.options.run(); return true; });
        GradientDrawable selected = new GradientDrawable();
        selected.setCornerRadius(dp(18));
        selected.setColor(Color.WHITE);
        StateListDrawable surface = new StateListDrawable();
        surface.addState(new int[]{android.R.attr.state_focused}, selected);
        action.setBackground(surface);
        action.setTextColor(0xffe4eaf6);
        action.setOnFocusChangeListener((v, hasFocus) -> {
            action.setTextColor(hasFocus ? 0xff102039 : 0xffe4eaf6);
            if (hasFocus) {
                focused.accept(item.key);
                scroll(0, ready);
            }
        });
        actions.add(action);
        bar.addView(action, new LinearLayout.LayoutParams(-2, dp(34)));
    }

    private void addCell(Item item) {
        Cell cell = new Cell(item);
        cells.add(cell);
        board.addView(cell, box());
    }

    private final class Cell extends FrameLayout {
        final Item item;
        final FrameLayout tile;
        final TextView caption;

        Cell(Item item) {
            super(AppsDrawer.this.getContext());
            this.item = item;
            setTag(item.key);
            setFocusable(true);
            setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            setContentDescription(item.title);
            setClipChildren(false);
            tile = new FrameLayout(getContext());
            tile.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xff384960, 0xff192639});
            surface.setCornerRadius(dp(12));
            tile.setBackground(surface);
            tile.setClipToOutline(true);
            tile.addView(item.art, new LayoutParams(-1, -1));
            addView(tile, new LayoutParams(-1, 1));
            caption = label(item.title, 16);
            caption.setGravity(Gravity.CENTER);
            caption.setShadowLayer(dp(3), 0, dp(1), 0xb0000000);
            caption.setAlpha(0f);
            caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(caption, new LayoutParams(-1, dp(24), Gravity.BOTTOM));
            setOnClickListener(v -> {
                if (original != null) finishMove(true);
                else item.open.run();
            });
            setOnLongClickListener(v -> {
                if (original == null) item.options.run();
                return true;
            });
            setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    selection = cells.indexOf(this);
                    if (!internalStep) grid.select(selection);
                    focused.accept(item.key);
                    reveal(ready);
                }
                highlight(hasFocus);
            });
            highlight(false);
        }

        void highlight(boolean on) {
            boolean moving = on && original != null;
            GradientDrawable rim = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    on ? new int[]{0x32ffffff, 0x00ffffff, 0x00ffffff} : new int[]{0x08ffffff, 0});
            rim.setCornerRadius(dp(12));
            rim.setStroke(Math.max(1, dp(on ? (contrast || moving ? 3.5f : 2.0f) : .55f)),
                    moving ? 0xff79f8d2 : on ? Color.WHITE : 0x30ffffff);
            tile.setForeground(rim);
            setTranslationZ(on ? dp(12) : 0);
            tile.setElevation(on ? dp(13) : dp(2));
            tile.animate().cancel();
            caption.animate().cancel();
            float scale = on ? (moving ? 1.105f : 1.079f) : 1f;
            if (ready && cadence > 0) {
                tile.animate().scaleX(scale).scaleY(scale).setDuration(ms(on ? 205 : 150))
                        .setInterpolator(LucentRail.SETTLE).start();
                caption.animate().alpha(on ? 1f : 0f).setDuration(ms(115)).start();
            } else {
                tile.setScaleX(scale);
                tile.setScaleY(scale);
                caption.setAlpha(on ? 1f : 0f);
            }
        }
    }

    private void place(View view, int x, int y, int width, int height) {
        LayoutParams p = (LayoutParams) view.getLayoutParams();
        p.leftMargin = x;
        p.topMargin = y;
        p.width = width;
        p.height = height;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int gap = dp(18);
        int w = Math.max(1, (width - dp(92) - gap * (grid.columns - 1)) / grid.columns);
        tileHeight = Math.round(w * 9f / 16f);
        stride = tileHeight + dp(40);
        int start = (width - grid.columns * w - (grid.columns - 1) * gap) / 2;
        if (grid.dock > 0) {
            int trayWidth = grid.dock * w + (grid.dock - 1) * gap + dp(22);
            place(tray, (width - trayWidth) / 2, dp(5), trayWidth, tileHeight + dp(22));
        }
        for (int i = 0; i < cells.size(); i++) {
            int row = grid.row(i);
            int col = i - grid.first(row);
            boolean pinned = i < grid.dock;
            int x = pinned ? (width - grid.dock * w - (grid.dock - 1) * gap) / 2 : start;
            x += col * (w + gap);
            Cell cell = cells.get(i);
            place(cell, rtl ? width - x - w : x, dp(16) + row * stride, w, tileHeight + dp(31));
            cell.tile.getLayoutParams().height = tileHeight;
        }
        board.getLayoutParams().height = Math.max(1, dp(24) + grid.rows * stride);
        super.onMeasure(widthSpec, heightSpec);
    }

    private void scroll(int target, boolean animate) {
        if (target == offset && animate) return;
        board.animate().cancel();
        offset = target;
        if (animate && cadence > 0) board.animate().translationY(-target).setDuration(ms(305))
                .setInterpolator(LucentRail.SETTLE).start();
        else board.setTranslationY(-target);
    }

    private void reveal(boolean animate) {
        if (cells.isEmpty() || stride == 0) return;
        int row = grid.row(selection);
        int top = row * stride;
        int complete = Math.max(1, (viewport.getHeight() - dp(18)) / stride);
        int end = Math.max(0, grid.rows - complete) * stride;
        int target = Math.min(top, offset);
        if (top >= target + complete * stride) target = top - (complete - 1) * stride;
        target = Math.min(target, end);
        continuation.setVisibility(target < end ? VISIBLE : INVISIBLE);
        scroll(target, animate);
    }

    void show(String preferred, int column, int dockY, boolean animate) {
        int entry = grid.enter(column);
        selection = Math.max(0, entry);
        View goal = preferred == null ? null : findViewWithTag(preferred);
        if (goal == null && entry >= 0) goal = cells.get(entry);
        if (goal == null && !actions.isEmpty()) goal = actions.get(0);
        if (goal != null) {
            internalStep = preferred == null;
            goal.requestFocus();
            internalStep = false;
        }
        if (animate && cadence > 0) setAlpha(0f);
        post(() -> {
            if (!isAttachedToWindow()) return;
            if (!bar.hasFocus()) reveal(false);
            else continuation.setVisibility(board.getHeight() > viewport.getHeight() ? VISIBLE : INVISIBLE);
            ready = true;
            if (!animate || cadence == 0) return;
            animate().alpha(1f).setDuration(ms(165)).start();
            int[] position = new int[2];
            viewport.getLocationOnScreen(position);
            float rise = dockY < 0 ? dp(40) : dockY - position[1] - dp(5);
            if (grid.dock > 0) rise(tray, rise, 0);
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                if (cell.getTop() - offset > viewport.getHeight()) break;
                int row = grid.row(i);
                rise(cell, i < grid.dock ? rise : dp(76 + 19 * row), Math.min(row, 4) * 26);
            }
        });
    }

    private void rise(View v, float y, int delay) {
        v.setTranslationY(y);
        v.animate().translationY(0f).setDuration(ms(365)).setStartDelay(ms(delay))
                .setInterpolator(LucentRail.SETTLE).start();
    }

    boolean canArrange(String key) {
        return save != null && original == null && cells.size() - grid.dock > 1 &&
                cells.indexOf(findViewWithTag(key)) >= grid.dock;
    }

    void beginMove(String key) {
        if (!canArrange(key)) return;
        Cell chosen = findViewWithTag(key);
        chosen.requestFocus();
        original = new ArrayList<>(cells);
        for (TextView action : actions) action.setVisibility(GONE);
        heading.setText(rtl ? "סידור אפליקציות" : "Arrange apps");
        help.setVisibility(VISIBLE);
        help.announceForAccessibility(help.getText());
        chosen.highlight(true);
    }

    boolean arranging() { return original != null; }

    private void move(int destination) {
        Cell active = cells.get(selection);
        Cell displaced = cells.get(destination);
        Collections.swap(cells, selection, destination);
        selection = destination;
        int x = active.getLeft() - displaced.getLeft();
        int y = active.getTop() - displaced.getTop();
        board.requestLayout();
        if (cadence > 0) {
            slide(active, x, y);
            slide(displaced, -x, -y);
        }
        reveal(true);
    }

    private void slide(Cell cell, int x, int y) {
        cell.animate().cancel();
        cell.setTranslationX(cell.getTranslationX() + x);
        cell.setTranslationY(cell.getTranslationY() + y);
        cell.animate().translationX(0).translationY(0).setStartDelay(0).setDuration(ms(200))
                .setInterpolator(LucentRail.SETTLE).start();
    }

    void finishMove(boolean keep) {
        if (original == null) return;
        Cell active = cells.get(selection);
        boolean changed = !original.equals(cells);
        if (!keep) {
            cells.clear();
            cells.addAll(original);
            for (Cell cell : cells) {
                cell.animate().cancel();
                cell.setTranslationX(0f);
                cell.setTranslationY(0f);
            }
            selection = cells.indexOf(active);
            grid.select(selection);
            board.requestLayout();
            reveal(true);
        }
        original = null;
        heading.setText(title);
        help.setVisibility(GONE);
        for (TextView action : actions) action.setVisibility(VISIBLE);
        active.highlight(true);
        if (keep && changed) {
            List<String> order = new ArrayList<>();
            for (int i = grid.dock; i < cells.size(); i++) order.add(cells.get(i).item.key);
            save.accept(order);
        } else settled.run();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key < KeyEvent.KEYCODE_DPAD_UP || key > KeyEvent.KEYCODE_DPAD_RIGHT)
            return super.dispatchKeyEvent(event);
        if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
        int dx = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        int dy = key == KeyEvent.KEYCODE_DPAD_UP ? -1 : key == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (bar.hasFocus()) {
            int next = actions.indexOf(findFocus()) + (rtl ? -dx : dx);
            if (dy > 0 && !cells.isEmpty()) {
                int destination = Math.min(grid.size(0) - 1, headerColumn);
                cells.get(destination).requestFocus();
            } else if (dy < 0 && event.getRepeatCount() == 0) leave.run();
            else if (next >= 0 && next < actions.size()) actions.get(next).requestFocus();
        } else if (!cells.isEmpty()) {
            if (dy < 0 && grid.row(selection) == 0 && original == null) {
                headerColumn = selection;
                if (!actions.isEmpty()) actions.get(0).requestFocus();
                else leave.run();
                return true;
            }
            int next = grid.step(selection, dx, dy, rtl, original != null);
            if (next != selection) {
                if (original != null) move(next);
                else {
                    internalStep = true;
                    cells.get(next).requestFocus();
                    internalStep = false;
                }
            }
        }
        return true;
    }

    /** A non-interactive continuation of the actual next row under the Home dock. */
    static View peek(Context context, List<View> images, boolean rtl, int columns, int height) {
        FrameLayout edge = new FrameLayout(context) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path chevron = new Path();
            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                float d = getResources().getDisplayMetrics().density, x = getWidth() / 2f;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeWidth(2.4f * d);
                chevron.rewind();
                chevron.moveTo(x - 8 * d, 7 * d);
                chevron.lineTo(x, 12 * d);
                chevron.lineTo(x + 8 * d, 7 * d);
                paint.setColor(0x69081221);
                canvas.save();
                canvas.translate(0f, 1.2f * d);
                canvas.drawPath(chevron, paint);
                canvas.restore();
                paint.setColor(0xeaffffff);
                canvas.drawPath(chevron, paint);
            }
        };
        edge.setLayoutDirection(rtl ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        edge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        edge.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        LinearLayout row = new LinearLayout(context);
        float density = context.getResources().getDisplayMetrics().density;
        int inset = Math.round(8 * density);
        row.setPadding(inset, 0, inset, 0);
        for (int i = 0; i < columns; i++) {
            View preview = i < images.size() ? images.get(i) : new View(context);
            if (i < images.size()) {
                GradientDrawable back = new GradientDrawable();
                back.setColor(0xff203146);
                back.setCornerRadius(12 * density);
                back.setStroke(Math.max(1, Math.round(density)), 0x40ffffff);
                preview.setBackground(back);
                preview.setClipToOutline(true);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            if (i + 1 < columns) p.setMarginEnd(Math.round(18 * density));
            row.addView(preview, p);
        }
        row.setAlpha(.83f);
        LayoutParams p = new LayoutParams(-1, height);
        p.topMargin = Math.round(20 * density);
        edge.addView(row, p);
        return edge;
    }

    private static final class Backdrop extends View {
        final Paint tint = new Paint();
        final Paint bloom = new Paint();
        final boolean rtl, contrast;
        Backdrop(Context context, boolean rtl, boolean contrast) {
            super(context);
            this.rtl = rtl;
            this.contrast = contrast;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            tint.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xd0091122, 0xc4131b32, 0xf0060915}, null, Shader.TileMode.CLAMP));
            bloom.setShader(new RadialGradient(w * (rtl ? .78f : .22f), h * .24f, Math.max(1f, w * .66f),
                    0x48335290, 0x00142b50, Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas canvas) {
            if (contrast) canvas.drawColor(0xff050912);
            else {
                canvas.drawRect(0, 0, getWidth(), getHeight(), tint);
                canvas.drawRect(0, 0, getWidth(), getHeight(), bloom);
            }
        }
    }
}
