package com.almog.nocturnetv;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Arrays;
import java.util.concurrent.Executor;

/** Noninteractive display surface. It owns no wake lock or system settings. */
final class AmbientScene {
    interface Host {
        void wallpaper(FrameLayout canvas);
        LucentWidget card(String key,int width,int height);
    }
    final FrameLayout canvas;
    final TextView clock,date;
    final LinearLayout group;
    final AmbientPlan plan;
    final AmbientSlideshow slides;
    private final Activity activity;
    private final boolean he;

    AmbientScene(Activity activity,Profile profile,Executor worker,AmbientPlan plan,boolean he,
                 boolean lucent,boolean zenith,boolean animate,Host host) {
        this.activity=activity;
        this.plan=plan;
        this.he=he;
        canvas=new FrameLayout(activity);
        canvas.setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        canvas.setFocusableInTouchMode(true);
        canvas.setBackgroundColor(Color.BLACK);
        boolean gallery="gallery".equals(plan.backdrop);
        boolean photos="photos".equals(plan.backdrop);
        boolean black="black".equals(plan.backdrop);
        boolean dashboard="dashboard".equals(plan.style);
        boolean music="music".equals(plan.style);
        boolean analog="analog".equals(plan.style);
        boolean motion=animate && !plan.low && !profile.enabled("reduceMotion",false);
        if (lucent && !black && !gallery) host.wallpaper(canvas);
        if (zenith && !black) {
            ZenithField field=new ZenithField(activity,0xff292218);
            canvas.addView(field,new FrameLayout.LayoutParams(-1,-1));
        }
        if (lucent && (gallery || photos)) {
            slides=new AmbientSlideshow(activity,profile,worker,motion,0,gallery,plan.low);
            canvas.addView(slides,new FrameLayout.LayoutParams(-1,-1));
        } else slides=null;
        if (lucent && music && !profile.enabled("lucentIslandPrivacy",false)
                && LucentNotificationAccess.isAuthorized(activity) && !plan.low) {
            canvas.addView(new AlbumBackdrop(activity),new FrameLayout.LayoutParams(-1,-1));
            if (motion) canvas.addView(new LucentLiveWallpaper(activity,"moonlight"),new FrameLayout.LayoutParams(-1,-1));
        }
        if (!black) {
            View shade=new View(activity);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x3020354b,music?0x86051020:0x33061728,0xa007101e}));
            canvas.addView(shade,new FrameLayout.LayoutParams(-1,-1));
        }
        group=column();
        group.setGravity(Gravity.CENTER);
        int screenWidth=activity.getResources().getConfiguration().screenWidthDp;
        int screenHeight=activity.getResources().getConfiguration().screenHeightDp;
        boolean minimal=dashboard && "minimal".equals(plan.density);
        boolean compact=dashboard && plan.cards.size()>2;
        int scale=dashboard?(compact?39:46):black?70:zenith?78:58;
        int text=black?0xff9bacc0:zenith?0xffdbc296:0xfff4f8ff;
        clock=line("",scale,text);
        clock.setTypeface(Typeface.create(zenith?"serif":"sans-serif-light",Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setTextDirection(View.TEXT_DIRECTION_LTR);
        clock.setShadowLayer(dp(8),0,dp(2),0x88000000);
        group.addView(clock);
        if (analog) clock.setVisibility(View.GONE);
        date=line("",compact?15:18,black?0xff76889e:0xffe2ebf6);
        date.setShadowLayer(dp(7),0,dp(1),0xcc000000);
        if (!minimal) group.addView(date);
        if (lucent && dashboard) {
            int columns=plan.columns;
            int rows=(plan.cards.size()+columns-1)/columns;
            int maxWidth=Math.max(190,screenWidth-120);
            int width=Math.min(columns==1?430:320,(maxWidth-(columns-1)*12)/columns);
            int height=Math.min(rows==1?173:136,Math.max(68,(screenHeight-191-12*(rows-1))/rows));
            for (int i=0;i<rows;i++) {
                LinearLayout strip=new LinearLayout(activity);
                strip.setGravity(Gravity.CENTER);
                for (int col=0;col<columns;col++) {
                    int n=i*columns+col;
                    if (n>=plan.cards.size()) break;
                    LucentWidget card=host.card(plan.cards.get(n),width,height);
                    card.setBackground(surface(0xe617283a,20));
                    LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(width),dp(height));
                    size.setMargins(dp(5),0,dp(5),0);
                    strip.addView(card,size);
                }
                LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);
                size.topMargin=dp(11);
                group.addView(strip,size);
            }
        } else if (lucent && Arrays.asList("playing","weather","calendar","analog","music").contains(plan.style)) {
            int width=Math.min(music?518:444,screenWidth-128);
            int height=Math.min(analog?236:music?204:174,Math.max(120,screenHeight-190));
            LucentWidget card=host.card(music?"playing":plan.style,width,height);
            card.setBackground(surface(0xe2132335,24));
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(width),dp(height));
            size.topMargin=dp(15);
            group.addView(card,size);
        } else if (lucent && ("glass".equals(plan.style) || photos || gallery)) {
            group.setBackground(surface(0xa2122131,25));
            group.setPadding(dp(28),dp(14),dp(28),dp(16));
        }
        TextView exit=line(he?"לחזרה יש ללחוץ על מקש כלשהו":"Press any key to return",13,
                black?0xff59697c:0xffbdcee3);
        exit.setShadowLayer(dp(5),0,dp(1),0xee000000);
        exit.setPadding(0,dp(11),0,0);
        group.addView(exit);
        int side=dashboard && "start".equals(plan.position)?Gravity.START:
                dashboard && "end".equals(plan.position)?Gravity.END:Gravity.CENTER_HORIZONTAL;
        FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_VERTICAL|side);
        size.leftMargin=dp(48);size.rightMargin=dp(48);
        canvas.addView(group,size);
        if (motion && AmbientPlan.duration(plan.transition)>0) {
            group.setAlpha(0f);group.animate().alpha(1).setDuration(Math.min(AmbientPlan.duration(plan.transition),650)).start();
            exit.animate().alpha(0f).setStartDelay(11000).setDuration(1200).start();
        } else exit.postDelayed(()->exit.setVisibility(View.INVISIBLE),12000);
    }

    void shift(long minute) {
        group.setTranslationX(dp(plan.shift(minute,true)));
        group.setTranslationY(dp(plan.shift(minute,false)));
    }

    private int dp(int n) {return Math.round(activity.getResources().getDisplayMetrics().density*n);}
    private TextView line(String text,int size,int color) {
        TextView v=new TextView(activity);v.setText(text);v.setTextSize(size);v.setTextColor(color);
        v.setSingleLine();v.setGravity(Gravity.CENTER);
        v.setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);return v;
    }
    private LinearLayout column() {
        LinearLayout panel=new LinearLayout(activity);panel.setOrientation(LinearLayout.VERTICAL);return panel;
    }
    private GradientDrawable surface(int color,int radius) {
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{color,(color&0xff000000)|0x10192a});
        d.setCornerRadius(dp(radius));d.setStroke(Math.max(1,dp(1)),0x4bcee9ff);return d;
    }
}
