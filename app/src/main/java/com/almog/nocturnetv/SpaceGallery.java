package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Read-only Space previews. Never changes active scope while navigating. */
final class SpaceGallery {
    private final Activity host;
    private final boolean rtl,light;
    private final Executor worker;
    private final LocalSpaces spaces;
    private final Function<String,String> widget;
    private final ToIntFunction<String> art;
    private final Consumer<AlertDialog> style;
    private final FrameLayout stage;
    private final TextView heading, detail;
    private int generation;

    SpaceGallery(Activity host, boolean rtl, boolean light, Executor worker, LocalSpaces spaces,
                 Function<String,String> widget, ToIntFunction<String> art, Consumer<AlertDialog> style) {
        this.host=host; this.rtl=rtl; this.light=light; this.worker=worker;
        this.spaces=spaces; this.widget=widget; this.art=art; this.style=style;
        stage=new FrameLayout(host);
        heading=label("",20);
        detail=label("",14);
        detail.setMaxLines(3);
    }

    void show(List<String> names,String current,List<String> labels,List<Runnable> actions) {
        LinearLayout panel=new LinearLayout(host);
        panel.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.setPadding(dp(18),dp(14),dp(18),dp(16));
        ScrollView scroller=new ScrollView(host);
        LinearLayout menu=column();
        scroller.addView(menu);
        panel.addView(scroller,new LinearLayout.LayoutParams(dp(287),-1));
        LinearLayout preview=column();
        preview.setPadding(rtl?0:dp(20),0,rtl?dp(20):0,0);
        scroller.setVerticalScrollBarEnabled(false);
        panel.addView(preview,new LinearLayout.LayoutParams(0,-1,1));
        preview.addView(heading,new LinearLayout.LayoutParams(-1,dp(36)));
        stage.setBackground(shape(0xff172538,17));
        stage.setClipToOutline(true);
        preview.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        detail.setPadding(0,dp(9),0,0);
        preview.addView(detail,new LinearLayout.LayoutParams(-1,dp(76)));
        TextView title=label((rtl?"מרחבים":"Spaces")+"   ·   "+LocalProfiles.current(host),21);
        title.setPadding(dp(25),dp(18),dp(25),0);
        AlertDialog dialog=new AlertDialog.Builder(host).setView(panel)
                .setCustomTitle(title)
                .setNegativeButton(rtl ? "סגירה" : "Close",null).create();
        dialog.setOnDismissListener(d -> generation++);
        View initial=null;
        for (int i=0;i<labels.size();i++) {
            final int index=i;
            if (i==names.size()) {
                TextView section=label(rtl ? "ניהול" : "Manage",13);
                section.setAlpha(.75f);
                menu.addView(section,new LinearLayout.LayoutParams(-1,dp(36)));
            }
            TextView item=label(labels.get(i),16);
            item.setFocusable(true);
            item.setPaddingRelative(dp(12),0,dp(12),0);
            StateListDrawable plate=new StateListDrawable();
            plate.addState(new int[]{android.R.attr.state_focused},shape(light?0xffbccfda:0xff395677,14));
            plate.addState(new int[]{},shape(0x00000000,14));
            item.setBackground(plate);
            item.setOnFocusChangeListener((v,focused) -> {
                if (focused) select(index<names.size()?names.get(index):current);
            });
            item.setOnClickListener(v -> { dialog.dismiss(); actions.get(index).run(); });
            menu.addView(item,new LinearLayout.LayoutParams(-1,dp(45)));
            if (i==names.indexOf(current)) initial=item;
        }
        dialog.show();
        style.accept(dialog);
        if (!light && dialog.getWindow()!=null)
            dialog.getWindow().setBackgroundDrawable(shape(0xf21a2739,24));
        if (dialog.getWindow()!=null) dialog.getWindow().setLayout(
                Math.min(dp(820),host.getResources().getDisplayMetrics().widthPixels-dp(36)),
                Math.min(dp(470),host.getResources().getDisplayMetrics().heightPixels-dp(30)));
        if (initial!=null) initial.requestFocus();
        select(current);
    }

    private void select(String name) {
        int version=++generation;
        heading.setText("Home".equals(name)?(rtl?"הבית המקורי":"Original Home"):name);
        stage.removeAllViews();
        detail.setText("");
        stage.postDelayed(() -> {
            if (version!=generation || !stage.isAttachedToWindow()) return;
            worker.execute(() -> {
                LocalSpaces.Preview data=spaces.preview(name);
                Bitmap photo=null;
                if (data!=null) {
                    String key=data.wallpaper;
                    if ("phone".equals(key)||"local".equals(key)) {
                        String prefix="phone".equals(key)?"phone-wallpaper":"lucent-wallpaper";
                        photo=LocalArtwork.load(new File(host.getFilesDir(),prefix+data.suffix+".jpg"),540);
                    } else if (!"solid".equals(key)) {
                        BitmapFactory.Options opts=new BitmapFactory.Options();
                        opts.inSampleSize=2;
                        opts.inScaled=false;
                        photo=BitmapFactory.decodeResource(host.getResources(),art.applyAsInt(key),opts);
                    }
                }
                Bitmap image=photo;
                host.runOnUiThread(() -> {
                    if (version==generation && stage.isAttachedToWindow()) render(data,image);
                });
            });
        },90);
    }

    private void render(LocalSpaces.Preview data,Bitmap image) {
        if (data==null) { detail.setText(rtl?"התצוגה אינה זמינה":"Preview unavailable"); return; }
        if (image!=null) {
            ImageView photo=new ImageView(host);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageBitmap(image);
            photo.setColorFilter("dusk".equals(data.wallpaper)?0x704f2940:0x33081832);
            stage.addView(photo,new FrameLayout.LayoutParams(-1,-1));
        }
        HomeLayouts.Layout layout=data.layout;
        int accent="violet".equals(data.theme)?0xffc9afff:"mint".equals(data.theme)?0xff98efd2:
                "amber".equals(data.theme)?0xffffcc81:0xffb4d9ff;
        List<String> captions=new ArrayList<>();
        int w=stage.getWidth()-dp(22), h=stage.getHeight()-dp(58);
        int rows=6;
        if (layout!=null) for (HomeGrid.Cell cell:layout.cells.values()) rows=Math.max(rows,cell.y+cell.height);
        if (layout!=null) for (String key:layout.modules) {
            HomeGrid.Cell cell=layout.cells.get(key);
            if (cell==null) continue;
            String caption=layout.titles.getOrDefault(key,widget.apply(key));
            captions.add(caption);
            TextView block=label(caption,12);
            block.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            block.setGravity(Gravity.CENTER);
            block.setTextColor(0xfff6faff);
            block.setPadding(dp(4),0,dp(4),0);
            block.setBackground(shape(0xd11b2d42,9));
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(Math.max(1,w*cell.width/20-dp(4)),
                    Math.max(1,h*cell.height/rows-dp(4)),Gravity.START|Gravity.TOP);
            p.setMarginStart(dp(12)+w*cell.x/20);
            p.topMargin=dp(layout.dockTop?46:12)+h*cell.y/rows;
            stage.addView(block,p);
        }
        if (layout==null || !layout.customDock || !layout.apps.isEmpty()) {
            View dock=new View(host);
            dock.setBackground(shape(accent,12));
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(w*(layout==null?90:layout.dockScale)/100,
                    dp(15),Gravity.CENTER_HORIZONTAL|(layout!=null && layout.dockTop?Gravity.TOP:Gravity.BOTTOM));
            p.topMargin=p.bottomMargin=dp(14);
            stage.addView(dock,p);
        }
        String title=layout==null?(rtl?"פריסת ברירת מחדל":"Default layout"):data.layoutName;
        detail.setText(title+(captions.isEmpty()?"":"  ·  "+TextUtils.join("  ·  ",captions)));
    }

    private LinearLayout column() {
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        return list;
    }
    private TextView label(String text,int size) {
        TextView v=new TextView(host);
        v.setText(text); v.setTextSize(size); v.setTextColor(light?0xff132136:0xfff3f7fc);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        v.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL); v.setMaxLines(1);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    private GradientDrawable shape(int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(radius));
        return shape;
    }
    private int dp(int value) { return Math.round(value*host.getResources().getDisplayMetrics().density); }
}
