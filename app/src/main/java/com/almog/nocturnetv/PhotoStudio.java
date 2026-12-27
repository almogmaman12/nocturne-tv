package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.json.JSONObject;

/** A remote-first gallery. Never requests broad media access or enumerates the user's files. */
final class PhotoStudio {
    interface Host {
        void style(AlertDialog dialog);
        boolean editable();
        void prompt(String label,String before,Consumer<String> save);
        void pick(String album);
        void export(String id);
        void applied();
    }
    private final Activity activity;
    private final PhotoLibrary library;
    private final boolean he;
    private final Profile profile;
    private final Executor worker;
    private final Host host;
    private final String[] keys={"aurora","dusk","porcelain","obsidian","tideline","solid"};
    private final String[] names;
    private final int[] resources={R.drawable.lucent_stillwater,R.drawable.lucent_stillwater,
            R.drawable.lucent_porcelain,R.drawable.lucent_obsidian,R.drawable.lucent_tideline,0};
    private String filter=PhotoLibrary.ALL;
    private boolean builtins;
    private String selected;
    PhotoStudio(Activity activity,boolean he,Profile profile,Executor worker,Host host) {
        this.activity=activity;
        this.he=he;
        this.profile=profile;
        this.worker=worker;
        this.host=host;
        library=new PhotoLibrary(activity);
        names=new String[]{t("Stillwater","אגם שקט"),t("Stillwater at dusk","אגם בדמדומים"),t("Porcelain","חרסינה"),
                t("Obsidian","אובסידיאן"),t("Tideline","קו גאות"),t("Solid","אחיד")};
    }
    private int dp(int v) { return Math.round(v*activity.getResources().getDisplayMetrics().density); }
    private String t(String en,String hebrew) { return he?hebrew:en; }
    private void toast(String title) { Toast.makeText(activity,title,Toast.LENGTH_LONG).show(); }
    private boolean live() {
        return !activity.isDestroyed() && !activity.isFinishing() && !profile.readOnly() && host.editable()
                && library.scope.equals(LocalSpaces.suffix(activity));
    }
    private void unavailable() { toast(t("Cannot update this library. Check the name, storage and 32-photo limit.",
            "לא ניתן לעדכן את הספרייה. בדקו את השם, האחסון ומגבלת 32 התמונות.")); }
    private void change(boolean ok) { if (!ok) unavailable(); else show(); }
    private String title() {
        if (builtins) return t("Nocturne wallpapers","טפטים של Nocturne");
        if (filter==null) return t("All photos","כל התמונות");
        if (filter.isEmpty()) return t("Unsorted","ללא אלבום");
        if (PhotoLibrary.FAVORITES.equals(filter)) return t("Favorites","מועדפים");
        for (PhotoLibrary.Album album:library.albums()) if (filter.equals(album.id)) return album.name;
        return t("Album","אלבום");
    }
    private TextView label(String text,int size,boolean strong) {
        TextView view=new TextView(activity);
        view.setText(text); view.setTextColor(strong?0xfff5f9ff:0xffb9cadc);
        view.setTextSize(size);
        view.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        view.setTypeface(Typeface.create(strong?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return view;
    }
    private LinearLayout column() {
        LinearLayout panel=new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(he?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        return panel;
    }
    private GradientDrawable surface(int color,int stroke) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(13));
        if (stroke!=0) shape.setStroke(dp(2),stroke);
        return shape;
    }
    private TextView button(LinearLayout parent,String text,Runnable click) {
        TextView button=label(text,15,true);
        button.setFocusable(true); button.setOnClickListener(v->{ if (live()) click.run(); });
        button.setGravity(Gravity.CENTER_VERTICAL|Gravity.START); button.setMaxLines(2);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setPaddingRelative(dp(14),dp(10),dp(14),dp(10));
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},surface(0xff385978,0xffc3e6ff));
        states.addState(new int[0],surface(0x9626384b,0));
        button.setBackground(states);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);
        size.bottomMargin=dp(5);
        parent.addView(button,size);
        return button;
    }
    void show() {
        if (!live() || !library.readable()) { unavailable(); return; }
        LinearLayout panel=column();
        panel.setPadding(dp(22),dp(19),dp(22),dp(19));
        panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff162b3d,0xff101825,0xff171d30}));
        LinearLayout top=new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPaddingRelative(0,0,0,dp(12));
        TextView heading=label(title(),24,true);
        heading.setSingleLine(); heading.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(label(library.count()+" / "+PhotoLibrary.MAX_PHOTOS+"  ·  "+new LocalSpaces(activity).current(),13,false));
        panel.addView(top);
        LinearLayout content=new LinearLayout(activity);
        panel.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView scroll=new ScrollView(activity);
        LinearLayout rows=column();
        scroll.addView(rows);
        content.addView(scroll,new LinearLayout.LayoutParams(0,-1,.43f));
        LinearLayout preview=column();
        preview.setPaddingRelative(dp(16),0,0,0);
        content.addView(preview,new LinearLayout.LayoutParams(0,-1,.57f));
        ImageView image=new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(surface(0xff142437,0)); image.setClipToOutline(true);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        preview.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        TextView caption=label("",17,true);
        caption.setPaddingRelative(0,dp(10),0,dp(4)); caption.setMaxLines(2);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        TextView hint=label(t("Select a photo for Home, export or favorites.","בחרו תמונה להגדרת טפט, לייצוא או להוספה למועדפים."),13,false);
        hint.setMaxLines(3);
        preview.addView(caption);
        preview.addView(hint);
        AlertDialog dialog=new AlertDialog.Builder(activity).setView(panel).create();
        TextView albums=button(rows,t("Albums and favorites","אלבומים ומועדפים"),()->{dialog.dismiss();collections();});
        if (!builtins) {
            button(rows,t("Import photos","ייבוא תמונות"),()->{
                dialog.dismiss();
                if (library.count()>=PhotoLibrary.MAX_PHOTOS) { unavailable(); return; }
                host.pick(filter==null || PhotoLibrary.FAVORITES.equals(filter) ? "" : filter);
            });
            if (filter!=null && !filter.isEmpty() && !PhotoLibrary.FAVORITES.equals(filter)) {
                button(rows,t("Edit album","עריכת אלבום"),()->{dialog.dismiss();albumOptions();});
            }
        }
        List<PhotoLibrary.Photo> photos=builtins?new ArrayList<>():library.photos(filter);
        List<String> starred=library.wallpaperFavorites();
        List<String> supplied=new ArrayList<>();
        if (builtins) supplied.addAll(Arrays.asList(keys));
        else if (PhotoLibrary.FAVORITES.equals(filter)) supplied.addAll(starred);
        if (!photos.isEmpty() || !supplied.isEmpty())
            button(rows,t("Rotation and slideshow","החלפה ומצגת"),()->{dialog.dismiss();rotation(!photos.isEmpty());});
        TextView initial=null;
        for (String key:supplied) {
            int pos=Arrays.asList(keys).indexOf(key);
            if (pos<0) continue;
            TextView row=button(rows,(starred.contains(key)?"★  ":"")+names[pos],()->{
                dialog.dismiss(); builtInOptions(key,pos);
            });
            row.setOnFocusChangeListener((v,focused)->{
                if (!focused) return;
                selected=key;
                image.setTag(key);
                image.setImageResource(resources[pos]);
                image.setColorFilter("dusk".equals(key)?0x55352442:0x00000000);
                caption.setText(names[pos]);
                hint.setText(t("Select to use this wallpaper or change favorites.","לחצו לבחירת הטפט או לשינוי המועדפים."));
            });
            if (initial==null || key.equals(selected)) initial=row;
        }
        for (PhotoLibrary.Photo photo:photos) {
            TextView row=button(rows,(photo.favorite?"★  ":"")+photo.title,()->{dialog.dismiss();photoOptions(photo);});
            row.setOnFocusChangeListener((v,focused)->{
                if (!focused) return;
                selected=photo.id;
                image.setTag(photo.id); image.setImageDrawable(null); image.clearColorFilter();
                caption.setText(photo.title);
                hint.setText(t("Select to use, crop, move or export.","לחצו לבחירה, לחיתוך, להעברה או לייצוא."));
                worker.execute(()->{
                    Bitmap bitmap=LocalArtwork.load(library.file(photo.id),960);
                    activity.runOnUiThread(()->{
                        if (!live() || !dialog.isShowing() || !photo.id.equals(image.getTag())) return;
                        image.setImageBitmap(bitmap);
                        if (bitmap==null) hint.setText(t("Image unavailable","התמונה אינה זמינה"));
                    });
                });
            });
            if (initial==null || photo.id.equals(selected)) initial=row;
        }
        if (initial==null) {
            image.setImageResource(R.drawable.lucent_tideline);
            caption.setText(t("Add your own photos","הוסיפו תמונות משלכם"));
            hint.setText(t("Import JPEG or PNG files. Copies stay in this Space. Originals are unchanged.",
                    "ייבאו תמונות JPEG או PNG. העותקים נשמרים במרחב הזה. הקבצים המקוריים נשארים ללא שינוי."));
        }
        dialog.show();
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        android.content.res.Configuration config=activity.getResources().getConfiguration();
        dialog.getWindow().setLayout(dp(Math.min(config.screenWidthDp-48,790)),dp(Math.min(config.screenHeightDp-40,432)));
        (initial==null?albums:initial).requestFocus();
    }

    private final class Menu {
        final List<String> labels=new ArrayList<>();
        final List<Runnable> actions=new ArrayList<>();
        void add(String text,Runnable action) { labels.add(text); actions.add(action); }
        void open(String title) {
            AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(title).setItems(labels.toArray(new String[0]),
                    (d,i)->{ if (live()) actions.get(i).run(); }).setNegativeButton(t("Back","חזרה"),(d,w)->show()).create();
            dialog.setOnCancelListener(d->{ if (live()) show(); });
            dialog.show(); host.style(dialog);
        }
    }
    private void choose(String id,boolean builtin) { filter=id; builtins=builtin; selected=null; show(); }
    private void collections() {
        Menu m=new Menu();
        m.add(t("All photos","כל התמונות"),()->choose(null,false));
        m.add(t("Favorites","מועדפים"),()->choose("*",false));
        m.add(t("Nocturne wallpapers","טפטים של Nocturne"),()->choose(null,true));
        m.add(t("Unsorted","ללא אלבום"),()->choose("",false));
        for (PhotoLibrary.Album album:library.albums()) m.add(album.name+"  ·  "+library.photos(album.id).size(),()->choose(album.id,false));
        m.add(t("New album","אלבום חדש"),()->host.prompt(t("Album name","שם האלבום"),"",name->{
            String id=library.createAlbum(name);
            if (id!=null) choose(id,false); else unavailable();
        }));
        if (!library.archivedAlbums().isEmpty() || !library.archivedPhotos().isEmpty())
            m.add(t("Restore from archive","שחזור מהארכיון"),this::restore);
        m.open(t("Albums and favorites","אלבומים ומועדפים"));
    }
    private void restore() {
        Menu m=new Menu();
        for (PhotoLibrary.Album a:library.archivedAlbums()) m.add(t("Album","אלבום")+" · "+a.name,()->{
            if (library.archiveAlbum(a.id,false)) choose(a.id,false); else unavailable();
        });
        for (PhotoLibrary.Photo p:library.archivedPhotos()) m.add(t("Photo","תמונה")+" · "+p.title,()->{
            if (library.archivePhoto(p.id,false)) choose(null,false); else unavailable();
        });
        m.open(t("Restore from archive","שחזור מהארכיון"));
    }
    private void confirmArchive(String label,Runnable archive) {
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(label).setMessage(
                t("Hide this item from the library and rotation? Archived files stay on this TV and count toward the limit.",
                        "להסתיר מהספרייה ומההחלפה? הקבצים יישמרו בטלוויזיה וייספרו במכסה."))
                .setNegativeButton(t("Cancel","ביטול"),(d,w)->show())
                .setPositiveButton(t("Archive","העברה לארכיון"),(d,w)->{ if (live()) archive.run(); }).show();
        host.style(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }
    private void albumOptions() {
        Menu m=new Menu();
        String album=filter;
        m.add(t("Rename album","שינוי שם האלבום"),()->host.prompt(t("Album name","שם האלבום"),title(),v->change(library.renameAlbum(album,v))));
        m.add(t("Archive album","העברת האלבום לארכיון"),()->confirmArchive(title(),()->{
            if (library.archiveAlbum(album,true)) choose(null,false); else unavailable();
        }));
        m.open(title());
    }
    private void builtInOptions(String key,int pos) {
        Menu m=new Menu();
        boolean star=library.wallpaperFavorites().contains(key);
        m.add(t("Use on Home · stop rotation","בחירה לבית · הפסקת החלפה"),()->use(key,"off",""));
        m.add(star?t("Remove from favorites","הסרה מהמועדפים"):t("Add to favorites","הוספה למועדפים"),
                ()->change(library.favoriteWallpaper(key,!star)));
        m.open(names[pos]);
    }
    private void photoOptions(PhotoLibrary.Photo photo) {
        Menu m=new Menu();
        m.add(t("Use on Home · stop rotation","בחירה לבית · הפסקת החלפה"),()->use("photo-"+photo.id,"off",""));
        m.add(photo.favorite?t("Remove from favorites","הסרה מהמועדפים"):t("Add to favorites","הוספה למועדפים"),
                ()->change(library.favoritePhoto(photo.id,!photo.favorite)));
        m.add(t("Crop and save a copy","חיתוך ושמירת עותק"),()->{
            if (library.count()>=PhotoLibrary.MAX_PHOTOS) { unavailable();return; }
            GalleryCrop.show(activity,he,worker,library,photo,this::live,id->{
                if (id!=null) {
                    selected=id;
                    if (PhotoLibrary.FAVORITES.equals(filter)) filter=PhotoLibrary.ALL;
                }
                show();
            });
        });
        m.add(t("Rename photo","שינוי שם התמונה"),()->host.prompt(t("Photo name","שם התמונה"),photo.title,v->change(library.renamePhoto(photo.id,v))));
        m.add(t("Move to album","העברה לאלבום"),()->{
            Menu albums=new Menu();
            albums.add(t("Unsorted","ללא אלבום"),()->change(library.movePhoto(photo.id,"")));
            for (PhotoLibrary.Album a:library.albums()) albums.add(a.name,()->change(library.movePhoto(photo.id,a.id)));
            albums.open(t("Move to album","העברה לאלבום"));
        });
        m.add(t("Export JPEG copy","ייצוא עותק JPEG"),()->host.export(photo.id));
        m.add(t("Archive photo","העברה לארכיון"),()->confirmArchive(photo.title,()->change(library.archivePhoto(photo.id,true))));
        m.open(photo.title);
    }
    private void rotation(boolean personal) {
        Menu m=new Menu();
        String group=builtins?"presets":filter==null?"all":filter;
        m.add(t("Change every 15 minutes","החלפה כל 15 דקות"),()->use("aurora","library15",group));
        m.add(t("Change hourly","החלפה בכל שעה"),()->use("aurora","library60",group));
        m.add(t("Change daily","החלפה בכל יום"),()->use("aurora","libraryDay",group));
        if (personal) m.add(t("Use photos for Ambient slideshow","שימוש בתמונות במצגת האווירה"),()->{
            if (!live()) return;
            try {
                profile.importJson(new JSONObject(profile.json()).put("ambientPhotoAlbum",group)
                        .put("ambientPhotosAllSpaces",false).put("lucentAmbientStyle","photos").toString());
                host.applied();
            } catch (Exception error) { unavailable(); }
        });
        m.open(t("Rotation replaces the active schedule","ההחלפה תחליף את התזמון הפעיל"));
    }
    private void use(String key,String rotation,String group) {
        if (!live()) return;
        try {
            String id=WallpaperCycle.photo(key);
            profile.importJson(new JSONObject(profile.json()).put("wallpaper",id==null?key:"gallery")
                    .put("wallSelected",id==null?"":id).put("wallMotion","off")
                    .put("lucentRotation",rotation).put("wallCollection",group).put("lucentNightWallpaper",false).toString());
            host.applied();
        } catch (Exception error) { unavailable(); }
    }
}
