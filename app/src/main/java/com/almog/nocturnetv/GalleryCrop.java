package com.almog.nocturnetv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Remote-first crop editor for the current Space's private gallery. */
final class GalleryCrop {
    private static final int RUNNING = 0;
    private static final int CANCELLED = 1;
    private static final int COMMITTING = 2;

    private final Activity activity;
    private final boolean he;
    private final Executor worker;
    private final PhotoLibrary library;
    private final PhotoLibrary.Photo photo;
    private final BooleanSupplier available;
    private final Consumer<String> closed;
    private final Dialog dialog;
    private final EnumMap<CropBounds.Aspect, TextView> presets = new EnumMap<>(CropBounds.Aspect.class);

    private Bitmap bitmap;
    private CropBounds crop;
    private Preview preview;
    private TextView status;
    private TextView move;
    private TextView zoomOut;
    private TextView zoomIn;
    private TextView save;
    private TextView cancel;
    private boolean moving;
    private AtomicInteger saveAttempt;
    private String savedId;

    /** On return to a live gallery, closed receives the new photo ID or null on cancellation. */
    static GalleryCrop show(Activity activity, boolean he, Executor worker, PhotoLibrary library,
                     PhotoLibrary.Photo photo, BooleanSupplier available, Consumer<String> closed) {
        GalleryCrop editor = new GalleryCrop(activity, he, worker, library, photo, available, closed);
        if (editor.live()) editor.open();
        return editor;
    }

    private GalleryCrop(Activity activity, boolean he, Executor worker, PhotoLibrary library,
                        PhotoLibrary.Photo photo, BooleanSupplier available, Consumer<String> closed) {
        this.activity = activity;
        this.he = he;
        this.worker = worker;
        this.library = library;
        this.photo = photo;
        this.available = available;
        this.closed = closed;
        dialog = new Dialog(activity);
    }

    private void open() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setOnKeyListener((d, key, event) -> {
            if (key != KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) {
                if (moving) toggleMove(); else cancel();
            }
            return true;
        });
        dialog.setOnDismissListener(d -> {
            if (saveAttempt != null) saveAttempt.compareAndSet(RUNNING, CANCELLED);
            bitmap = null;
            if (live()) closed.accept(savedId);
        });

        LinearLayout panel = row();
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(12), dp(16), dp(12));
        panel.setBackground(surface(0xff111b2a, 0, 16));

        TextView title = label(t("Crop photo", "חיתוך תמונה") + " · " + photo.title, 22);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);

        LinearLayout formats = row();
        panel.addView(formats);
        preset(formats, CropBounds.Aspect.TV, t("TV 16:9", "טלוויזיה 16:9"));
        preset(formats, CropBounds.Aspect.SQUARE, t("Square 1:1", "ריבוע 1:1"));
        preset(formats, CropBounds.Aspect.PORTRAIT, t("Portrait 9:16", "לאורך 9:16"));

        LinearLayout captions = row();
        panel.addView(captions);
        caption(captions, t("Crop area", "אזור החיתוך"));
        caption(captions, t("New photo preview", "תצוגת התמונה החדשה"));
        preview = new Preview();
        panel.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));

        status = label(t("Loading photo…", "התמונה נטענת…"), 15);
        status.setGravity(Gravity.CENTER);
        status.setMinHeight(dp(42));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(status);

        LinearLayout controls = row();
        panel.addView(controls);
        move = button(controls, t("Move", "הזזה"), this::toggleMove);
        move.setOnKeyListener((v, key, event) -> moveWithRemote(key, event));
        move.setOnFocusChangeListener((v, focused) -> {
            if (!focused && moving) toggleMove();
        });
        zoomOut = button(controls, t("Zoom out", "הקטנה"), () -> zoom(false));
        zoomIn = button(controls, t("Zoom in", "הגדלה"), () -> zoom(true));
        cancel = button(controls, t("Cancel", "ביטול"), this::cancel);
        save = button(controls, t("Save as new photo", "שמירה כתמונה חדשה"), this::save, 1.6f);

        setEditing(false);
        dialog.setContentView(panel);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            android.util.DisplayMetrics display = activity.getResources().getDisplayMetrics();
            window.setLayout(Math.min(dp(900), display.widthPixels - dp(32)),
                    Math.min(dp(510), display.heightPixels - dp(26)));
        }
        cancel.requestFocus();
        try {
            worker.execute(() -> {
                Bitmap decoded = decode();
                activity.runOnUiThread(() -> loaded(decoded));
            });
        } catch (RejectedExecutionException unavailable) {
            loaded(null);
        }
    }

    private Bitmap decode() {
        try {
            File file = library.file(photo.id);
            if (currentPhoto() == null || !PhotoLibrary.validFile(file)) return null;
            // Match the gallery's orientation and bound work to its import size.
            return LocalArtwork.load(file, 1920);
        } catch (RuntimeException | OutOfMemoryError unavailable) {
            return null;
        }
    }

    private void loaded(Bitmap decoded) {
        if (!dialog.isShowing() || !live()) {
            if (decoded != null) decoded.recycle();
            if (dialog.isShowing()) dialog.dismiss();
            return;
        }
        if (decoded == null) {
            status.setText(t("This photo could not be opened.", "לא ניתן לפתוח את התמונה הזו."));
            return;
        }
        bitmap = decoded;
        crop = new CropBounds(bitmap.getWidth(), bitmap.getHeight());
        setEditing(true);
        presets.get(crop.aspect()).requestFocus();
        announce();
    }

    private void preset(LinearLayout row, CropBounds.Aspect aspect, String name) {
        presets.put(aspect, button(row, name, () -> {
            crop.select(aspect);
            announce();
        }));
    }

    private void setEditing(boolean enabled) {
        for (CropBounds.Aspect aspect : CropBounds.Aspect.values()) {
            setControlEnabled(presets.get(aspect), enabled && crop.supports(aspect));
        }
        setControlEnabled(move, enabled);
        setControlEnabled(zoomOut, enabled);
        setControlEnabled(zoomIn, enabled);
        setControlEnabled(save, enabled);
    }

    private static void setControlEnabled(TextView control, boolean enabled) {
        control.setEnabled(enabled);
        control.setFocusable(enabled);
    }

    private void toggleMove() {
        moving = !moving;
        move.setText(moving ? t("Done moving", "סיום הזזה") : t("Move", "הזזה"));
        announce();
    }

    private boolean moveWithRemote(int key, KeyEvent event) {
        if (!moving) return false;
        int x = 0;
        int y = 0;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: x = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: x = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: y = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: y = 1; break;
            default: return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            crop.move(x, y);
            preview.invalidate();
        }
        return true;
    }

    private void zoom(boolean in) {
        crop.zoom(in);
        announce();
    }

    private void announce() {
        for (CropBounds.Aspect aspect : CropBounds.Aspect.values()) {
            presets.get(aspect).setSelected(crop.aspect() == aspect);
        }
        CropBounds.Box box = crop.box();
        String hint = moving
                ? t("Use arrows to move · Press OK when done", "הזיזו בעזרת החצים · לחצו אישור לסיום")
                : t("Press OK on Move to position the crop", "לחצו אישור על הזזה כדי למקם את החיתוך");
        status.setText(hint + "\n" + box.width + " × " + box.height);
        preview.invalidate();
    }

    private void cancel() {
        if (saveAttempt != null && !saveAttempt.compareAndSet(RUNNING, CANCELLED)) return;
        dialog.dismiss();
    }

    private void save() {
        if (saveAttempt != null || !live()) return;
        AtomicInteger attempt = new AtomicInteger(RUNNING);
        Bitmap image = bitmap;
        CropBounds.Box box = crop.box();
        saveAttempt = attempt;
        setEditing(false);
        cancel.requestFocus();
        status.setText(t("Saving a new photo…", "נשמרת תמונה חדשה…"));
        try {
            worker.execute(() -> {
                String result = writeCopy(image, box, attempt);
                boolean full = result == null && attempt.get() != CANCELLED
                        && library.readable() && library.count() >= PhotoLibrary.MAX_PHOTOS;
                activity.runOnUiThread(() -> finishSave(attempt, result, full));
            });
        } catch (RejectedExecutionException unavailable) {
            finishSave(attempt, null, false);
        }
    }

    private String writeCopy(Bitmap image, CropBounds.Box box, AtomicInteger attempt) {
        File staged = null;
        File installed = null;
        boolean published = false;
        Bitmap output = null;
        try {
            if (attempt.get() == CANCELLED || !sameScope() || currentPhoto() == null
                    || library.count() >= PhotoLibrary.MAX_PHOTOS) return null;
            staged = File.createTempFile("gallery-crop-", ".jpg", activity.getCacheDir());
            output = Bitmap.createBitmap(image, box.left, box.top, box.width, box.height);
            try (FileOutputStream stream = new FileOutputStream(staged)) {
                if (!output.compress(Bitmap.CompressFormat.JPEG, 92, stream)) return null;
                stream.getFD().sync();
            }
            if (!PhotoLibrary.validFile(staged) || !sameScope()
                    || !attempt.compareAndSet(RUNNING, COMMITTING)) return null;
            PhotoLibrary.Photo source = currentPhoto();
            if (source == null || !PhotoLibrary.validFile(library.file(source.id))) return null;
            String id = library.newPhotoId();
            if (id == null) return null;
            File target = library.file(id);
            Files.move(staged.toPath(), target.toPath());
            installed = target;
            published = sameScope() && library.addPhoto(id, copyTitle(source.title), source.albumId);
            return published ? id : null;
        } catch (IOException | RuntimeException | OutOfMemoryError unavailable) {
            return null;
        } finally {
            if (output != null && output != image) output.recycle();
            if (staged != null) staged.delete();
            if (!published && installed != null && library.readable()) {
                String name = installed.getName();
                if (library.photos(PhotoLibrary.ALL).stream().noneMatch(item -> (item.id + ".jpg").equals(name))) installed.delete();
            }
        }
    }

    private PhotoLibrary.Photo currentPhoto() {
        for (PhotoLibrary.Photo candidate : library.photos(PhotoLibrary.ALL)) {
            if (photo.id.equals(candidate.id)) return candidate;
        }
        return null;
    }

    private String copyTitle(String title) {
        String suffix = t(" · Crop", " · חיתוך");
        int end = Math.min(title.length(), PhotoLibrary.MAX_TITLE - suffix.length());
        if (end < title.length() && Character.isHighSurrogate(title.charAt(end - 1))) end--;
        return title.substring(0, end).trim() + suffix;
    }

    private void finishSave(AtomicInteger attempt, String id, boolean full) {
        if (saveAttempt != attempt || !dialog.isShowing()) return;
        saveAttempt = null;
        if (!live()) {
            dialog.dismiss();
            return;
        }
        if (id != null) {
            savedId = id;
            Toast.makeText(activity, t("Saved as a new photo", "נשמר כתמונה חדשה"), Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            return;
        }
        setEditing(true);
        save.requestFocus();
        status.setText(full ? t("The library is full (32 photos).", "הספרייה מלאה (32 תמונות).")
                : t("The crop could not be saved.", "לא ניתן לשמור את החיתוך."));
    }

    private boolean sameScope() {
        return !activity.isDestroyed() && !activity.isFinishing()
                && library.scope.equals(LocalSpaces.suffix(activity));
    }

    private boolean live() { return sameScope() && available.getAsBoolean(); }

    private TextView label(String text, int size) {
        TextView label = new TextView(activity);
        label.setText(text);
        label.setTextColor(0xfff5f9ff);
        label.setTextSize(size);
        return label;
    }

    private void caption(LinearLayout row, String name) {
        TextView caption = label(name, 15);
        caption.setGravity(Gravity.CENTER);
        row.addView(caption, new LinearLayout.LayoutParams(0, dp(27), 1));
    }

    private TextView button(LinearLayout row, String name, Runnable click) {
        return button(row, name, click, 1);
    }

    private TextView button(LinearLayout row, String name, Runnable click, float weight) {
        TextView button = label(name, 15);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(5), dp(3), dp(5), dp(3));
        button.setMaxLines(2);
        button.setFocusable(true);
        button.setOnClickListener(v -> { if (live()) click.run(); else cancel(); });

        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{-android.R.attr.state_enabled}, surface(0xff192332, 0, 9));
        background.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected},
                surface(0xff276074, 0xffffffff, 9));
        background.addState(new int[]{android.R.attr.state_focused}, surface(0xff36567a, 0xffffffff, 9));
        background.addState(new int[]{android.R.attr.state_selected}, surface(0xff255368, 0xff87e5f5, 9));
        background.addState(new int[]{}, surface(0xff25354a, 0, 9));
        button.setBackground(background);
        button.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{0xffaab8c8, 0xfff5f9ff}));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(47), weight);
        size.setMargins(dp(3), dp(4), dp(3), dp(4));
        row.addView(button, size);
        return button;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(activity);
        row.setLayoutDirection(he ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        return row;
    }

    private GradientDrawable surface(int fill, int stroke, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(radius));
        if (stroke != 0) background.setStroke(dp(2), stroke);
        return background;
    }

    private String t(String en, String hebrew) { return he ? hebrew : en; }

    private int dp(int units) { return Math.round(units * activity.getResources().getDisplayMetrics().density); }

    private final class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Rect pixels = new Rect();
        private final RectF image = new RectF();
        private final RectF area = new RectF();
        private final RectF result = new RectF();

        Preview() {
            super(activity);
            setBackgroundColor(0xff090e17);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (bitmap == null || getWidth() <= dp(32) || getHeight() <= dp(16)) return;
            float half = getWidth() / 2f;
            float sceneCenterX = he ? half * 1.5f : half * .5f;
            float resultCenterX = getWidth() - sceneCenterX;
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            float scale = fit(image, width, height, sceneCenterX);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawBitmap(bitmap, null, image, paint);

            CropBounds.Box box = crop.box();
            area.set(image.left + box.left * scale, image.top + box.top * scale,
                    image.left + (box.left + box.width) * scale,
                    image.top + (box.top + box.height) * scale);
            canvas.save();
            canvas.clipOutRect(area);
            paint.setColor(0xab000000);
            canvas.drawRect(image, paint);
            canvas.restore();

            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Color.BLACK);
            paint.setStrokeWidth(dp(5));
            canvas.drawRect(area, paint);
            paint.setColor(moving ? 0xff94ecff : Color.WHITE);
            paint.setStrokeWidth(dp(2));
            canvas.drawRect(area, paint);
            paint.setStyle(Paint.Style.FILL);

            pixels.set(box.left, box.top, box.left + box.width, box.top + box.height);
            fit(result, box.width, box.height, resultCenterX);
            canvas.drawBitmap(bitmap, pixels, result, paint);
        }

        private float fit(RectF out, int width, int height, float centerX) {
            float scale = Math.min((getWidth() / 2f - dp(16)) / width,
                    (getHeight() - dp(16)) / (float) height);
            float x = width * scale / 2f;
            float y = height * scale / 2f;
            out.set(centerX - x, getHeight() / 2f - y, centerX + x, getHeight() / 2f + y);
            return scale;
        }
    }
}
