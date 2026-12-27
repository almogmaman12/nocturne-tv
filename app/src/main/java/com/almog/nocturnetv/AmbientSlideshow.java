package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/** Displays either bundled landscapes or private photos from the selected profile. */
final class AmbientSlideshow extends ImageView {
    private static final String ALL_SPACES = "ambientPhotosAllSpaces";
    private static final String INTERVAL = "ambientPhotosInterval";
    private static final String[] DURATIONS = {"15", "30", "60", "120"};

    private final Activity host;
    private final Executor worker;
    private final boolean allSpaces;
    private final String collection;
    private static final int[] GALLERY={R.drawable.lucent_stillwater,R.drawable.lucent_tideline,
            R.drawable.lucent_obsidian,R.drawable.lucent_porcelain};
    private final int transition;
    private final boolean gallery,efficient;
    private int currentArt=-1;
    private final long duration;
    private final String initialScope;
    private final Runnable advance = this::advance;
    private boolean running;
    private volatile int generation;
    private String displayed;
    private Bitmap photo;
    private Runnable onPhotoVisible;
    void setOnPhotoVisible(Runnable listener) { onPhotoVisible=listener; }

    AmbientSlideshow(Activity activity, Profile profile, Executor worker, boolean animate) {
        this(activity,profile,worker,animate,0);
    }

    AmbientSlideshow(Activity activity, Profile profile, Executor worker, boolean animate,long customInterval) {
        this(activity,profile,worker,animate,customInterval,false,false);
    }

    AmbientSlideshow(Activity activity,Profile profile,Executor worker,boolean animate,long customInterval,
                     boolean gallery,boolean efficient) {
        super(activity);
        host = activity;
        this.worker = worker;
        this.gallery=gallery;
        this.efficient=efficient;
        transition=animate && !efficient && !profile.enabled("reduceMotion",false)
                ?AmbientPlan.duration(AmbientPlan.value(profile,3)):0;
        allSpaces = profile.enabled(ALL_SPACES,false);
        collection = profile.get("ambientPhotoAlbum","all");
        duration = customInterval>0 ? customInterval : Integer.parseInt(interval(profile)) * 1000L;
        initialScope = LocalSpaces.suffix(activity);
        setScaleType(ScaleType.CENTER_CROP);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setColorFilter(0x33081426);
    }

    private static String interval(Profile profile) {
        String seconds = profile.get(INTERVAL,"30");
        for (String supported : DURATIONS) if (supported.equals(seconds)) return seconds;
        return "30";
    }

    static void configure(Activity host, Profile profile, boolean rtl, Consumer<AlertDialog> style) {
        LinearLayout panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(rtl ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        int padding = Math.round(24 * host.getResources().getDisplayMetrics().density);
        panel.setPadding(padding,0,padding,0);

        TextView description = new TextView(host);
        description.setText(rtl
                ? "בחרו את כל התמונות במרחב או בפרופיל. שמירה כאן תבטל בחירה באלבום מסוים."
                : "Use all imported photos in this Space or profile. Saving here replaces any selected album.");
        panel.addView(description);

        RadioGroup scope = new RadioGroup(host);
        int current = option(host,scope,rtl ? "המרחב הנוכחי" : "This Space");
        int all = option(host,scope,rtl ? "כל המרחבים בפרופיל" : "All Spaces in this profile");
        scope.check(profile.enabled(ALL_SPACES,false) ? all : current);
        panel.addView(scope);

        TextView timing = new TextView(host);
        timing.setText(rtl ? "זמן הצגה לתמונה" : "Time per photo");
        panel.addView(timing);
        RadioGroup durations = new RadioGroup(host);
        durations.setOrientation(LinearLayout.HORIZONTAL);
        Map<Integer,String> secondsById = new LinkedHashMap<>();
        for (String seconds : DURATIONS) {
            int id = option(host,durations,seconds+(rtl ? " שנ׳" : " sec"));
            secondsById.put(id,seconds);
            if (seconds.equals(interval(profile))) durations.check(id);
        }
        panel.addView(durations);

        String scopeAtOpen = LocalSpaces.suffix(host);
        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(rtl ? "הגדרות מצגת" : "Slideshow settings")
                .setView(panel)
                .setNegativeButton(rtl ? "ביטול" : "Cancel",null)
                .setPositiveButton(rtl ? "שמירה" : "Save",(d,w) -> {
                    if (!scopeAtOpen.equals(LocalSpaces.suffix(host)) || profile.readOnly()) {
                        unavailable(host,rtl);
                        return;
                    }
                    try {
                        profile.importJson(new JSONObject(profile.json())
                                .put(ALL_SPACES,scope.getCheckedRadioButtonId()==all).put("ambientPhotoAlbum","all")
                                .put(INTERVAL,secondsById.get(durations.getCheckedRadioButtonId())).toString());
                        if (profile.readOnly()) unavailable(host,rtl);
                    } catch (JSONException invalid) {
                        unavailable(host,rtl);
                    }
                }).show();
        style.accept(dialog);
        scope.findViewById(scope.getCheckedRadioButtonId()).requestFocus();
    }

    private static int option(Activity activity, RadioGroup group, String label) {
        RadioButton button = new RadioButton(activity);
        button.setId(View.generateViewId());
        button.setText(label);
        button.setFocusable(true);
        group.addView(button);
        return button.getId();
    }

    private static void unavailable(Activity host, boolean rtl) {
        android.widget.Toast.makeText(host,rtl ? "לא ניתן לשמור את הגדרות המצגת"
                : "Could not save slideshow settings",android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateObservation();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        updateObservation();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        updateObservation();
    }

    private void updateObservation() {
        boolean visible = isAttachedToWindow() && isShown() && hasWindowFocus()
                && getWindowVisibility() == View.VISIBLE;
        if (visible && !running) {
            running = true;
            post(advance);
        } else if (!visible && running) {
            stop();
        }
    }

    private void stop() {
        running = false;
        generation++;
        removeCallbacks(advance);
        animate().cancel();
        setAlpha(1);
        setImageDrawable(null);
        photo = null;
        displayed = null;
    }

    private void advance() {
        if (!running || !initialScope.equals(LocalSpaces.suffix(host))) return;
        int ticket = ++generation;
        String current = displayed;
        int size = Math.max(480,Math.min(efficient?800:1280,Math.max(getWidth(),getHeight())));
        try {
            if (gallery) {
                int index=(currentArt+1)%GALLERY.length;
                worker.execute(()->loadArt(ticket,index,size));
            } else worker.execute(() -> loadNext(ticket,current,size));
        } catch (RejectedExecutionException finished) {
            stop();
        }
    }

    private void loadArt(int ticket,int index,int size) {
        if (ticket!=generation || !initialScope.equals(LocalSpaces.suffix(host))) return;
        android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
        options.inScaled=false;
        options.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeResource(getResources(),GALLERY[index],options);
        options.inSampleSize=1;
        while (options.outWidth/options.inSampleSize>size*1.5f) options.inSampleSize*=2;
        options.inPreferredConfig=Bitmap.Config.RGB_565;
        options.inJustDecodeBounds=false;
        Bitmap image=android.graphics.BitmapFactory.decodeResource(getResources(),GALLERY[index],options);
        if (image==null) return;
        host.runOnUiThread(()->{
            if (ticket==generation) currentArt=index;
            showPhoto(ticket,"art"+index,image,true);
        });
    }

    private void loadNext(int ticket, String current, int size) {
        if (ticket != generation || !initialScope.equals(LocalSpaces.suffix(host))) return;
        List<File> choices = new ArrayList<>();
        addSlides(choices, initialScope);
        if (allSpaces && "all".equals(collection)) {
            LocalSpaces spaces = new LocalSpaces(host);
            for (String name : spaces.names()) {
                LocalSpaces.Preview preview = spaces.preview(name);
                if (preview != null && !initialScope.equals(preview.suffix)) addSlides(choices,preview.suffix);
            }
        }
        int selected = -1;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).getAbsolutePath().equals(current)) selected = i;
        }
        for (int step = 1; step <= choices.size(); step++) {
            if (ticket != generation) return;
            File file = choices.get((selected + step) % choices.size());
            if (file.getAbsolutePath().equals(current)) continue;
            Bitmap image = LocalArtwork.load(file,size);
            if (image == null) continue;
            host.runOnUiThread(() -> showPhoto(ticket,file.getAbsolutePath(),image,choices.size()>1));
            return;
        }
    }

    private void addSlides(List<File> choices, String scope) {
        PhotoLibrary source=new PhotoLibrary(host,scope);
        for (PhotoLibrary.Photo item:source.photos("all".equals(collection)?PhotoLibrary.ALL:collection))
            noteSlide(choices,source.file(item.id));
        if (!"all".equals(collection)) return;
        noteSlide(choices,new File(host.getFilesDir(),"lucent-wallpaper"+scope+".jpg"));
        noteSlide(choices,new File(host.getFilesDir(),"phone-wallpaper"+scope+".jpg"));
    }

    private static void noteSlide(List<File> choices, File file) {
        if (LocalArtwork.stableFile(file).isFile()) choices.add(file);
    }

    private void showPhoto(int ticket, String id, Bitmap image, boolean canAdvance) {
        if (!running || ticket != generation || !initialScope.equals(LocalSpaces.suffix(host))) {
            image.recycle();
            return;
        }
        boolean fade=transition>0 && photo!=null;
        photo = image;
        displayed = id;
        setImageBitmap(photo);
        if (onPhotoVisible!=null) onPhotoVisible.run();
        if (fade) {
            setAlpha(.15f);
            animate().alpha(1).setDuration(transition).start();
        }
        if (canAdvance) postDelayed(advance,duration);
    }
}
