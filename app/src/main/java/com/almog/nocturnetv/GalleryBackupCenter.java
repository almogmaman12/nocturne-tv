package com.almog.nocturnetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Document access is explicit. A preview owns its temporary files until dismissal or publication. */
final class GalleryBackupCenter {
    static final int EXPORT=876, IMPORT=877;
    // Cleanup must outlive the Activity's worker, which is interrupted on recreation.
    private static final Executor IO=Executors.newSingleThreadExecutor();
    private static boolean started;
    static synchronized void start(Context context) {
        if (started) return;
        started=true;
        Context app=context.getApplicationContext();
        IO.execute(()->GalleryVault.removeInterruptedTransfers(app));
    }
    private final Activity activity;
    private final GalleryVault vault;
    private final Context data;
    private final boolean he;
    private final Consumer<AlertDialog> style;
    private final BiConsumer<Intent,Integer> pick;
    private final BooleanSupplier available;
    private boolean disposed;
    private AlertDialog dialog;

    GalleryBackupCenter(Activity activity, boolean he, Consumer<AlertDialog> style,
                        BiConsumer<Intent,Integer> pick, BooleanSupplier available) {
        this(activity,activity.getApplicationContext(),he,style,pick,available);
    }

    GalleryBackupCenter(Activity activity, Context data, boolean he, Consumer<AlertDialog> style,
                        BiConsumer<Intent,Integer> pick, BooleanSupplier available) {
        this.activity=activity;
        this.data=data;
        this.vault=new GalleryVault(data);
        this.he=he;
        this.style=style;
        this.pick=pick;
        this.available=available;
    }

    private String t(String en,String hebrew) { return he?hebrew:en; }
    private boolean ready() {
        return !disposed && !activity.isDestroyed() && !activity.isFinishing() && available.getAsBoolean() && vault.current();
    }
    void dispose() {
        disposed=true;
        if (dialog!=null) dialog.dismiss();
        dialog=null;
    }
    private void open(AlertDialog.Builder builder) {
        dialog=builder.show();
        style.accept(dialog);
    }
    private void toast(String message) {
        if (ready()) Toast.makeText(activity,message,Toast.LENGTH_LONG).show();
    }
    private void failed() {
        activity.runOnUiThread(()->toast(t("Gallery operation failed. Check the file, photos and free storage.",
                "פעולת הגיבוי או השחזור נכשלה. בדקו את הקובץ, התמונות והאחסון הפנוי.")));
    }
    private String title() { return t("Gallery backups","גיבוי גלריה"); }
    private String cancel() { return t("Cancel","ביטול"); }
    private String stamp(GalleryVault.Slot slot) {
        String time=slot.occupied()?DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,
                he?Locale.forLanguageTag("he-IL"):Locale.ENGLISH).format(new Date(slot.time)):t("Empty","ריק");
        return t("Backup ","גיבוי ")+slot.number+"   ·   "+time;
    }
    void show() {
        IO.execute(()->{
            try {
                GalleryVault.Slot[] slots=new GalleryVault.Slot[GalleryVault.SLOTS];
                for (int i=0;i<slots.length;i++) slots[i]=vault.slot(i+1);
                boolean empty=PhotoArchive.canRestore(data,vault.scope);
                activity.runOnUiThread(()->menu(slots,empty));
            } catch (Exception unavailable) { failed(); }
        });
    }
    private void menu(GalleryVault.Slot[] slots,boolean empty) {
        if (!ready()) return;
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if (!empty) {
            labels.add(t("Save on this TV","שמירה בטלוויזיה"));
            actions.add(()->{
                String[] names=new String[slots.length];
                for (int i=0;i<slots.length;i++) names[i]=stamp(slots[i]);
                open(new AlertDialog.Builder(activity).setTitle(t("Private to this profile","גיבויים פרטיים לפרופיל זה"))
                        .setItems(names,(d,i)->confirmSave(slots[i])).setNegativeButton(cancel(),null));
            });
            labels.add(t("Export gallery ZIP","ייצוא הגלריה כקובץ ZIP"));
            actions.add(()->confirmSave(null));
        }
        for (GalleryVault.Slot slot:slots) if (slot.occupied()) {
            labels.add(t("Review   ·   ","תצוגה מקדימה   ·   ")+stamp(slot));
            actions.add(()->review(slot,null));
        }
        labels.add(t("Review a ZIP file","בדיקת קובץ ZIP"));
        actions.add(()->pick.accept(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/zip"),IMPORT));
        labels.add(t("How to restore","איך משחזרים"));
        actions.add(()->open(new AlertDialog.Builder(activity).setTitle(title()).setMessage(
                t("Choose a backup in an empty Space. All photos, albums, archived items and wallpaper favorites will be restored together. If this gallery already has content, create an empty Space under the same profile and open Recovery Center there.",
                  "בחרו גיבוי במרחב ריק. התמונות, האלבומים, הפריטים שבארכיון והטפטים המועדפים ישוחזרו יחד. אם הגלריה כבר מכילה פריטים, צרו מרחב ריק באותו פרופיל ופתחו בו את מרכז השחזור."))
                .setPositiveButton(t("Close","סגירה"),null)));
        open(new AlertDialog.Builder(activity).setTitle(title()).setItems(labels.toArray(new String[0]),
                (d,i)->{if (ready()) actions.get(i).run();}).setNegativeButton(t("Close","סגירה"),null));
    }

    private void confirmSave(GalleryVault.Slot slot) {
        boolean external=slot==null;
        boolean replace=!external && slot.occupied();
        String caption=external?t("Export unencrypted ZIP","ייצוא ZIP ללא הצפנה"):stamp(slot);
        String body=t("Includes all photos and albums in this Space, including archived items, names and favorites.",
                "הגיבוי כולל את כל התמונות והאלבומים במרחב זה, כולל פריטים בארכיון, שמות ומועדפים.");
        if (external) body+="\n\n"+t("Anyone with the file can see them. Choose a private destination.",
                "כל מי שמחזיק בקובץ יוכל לצפות בתוכן. בחרו מיקום פרטי.");
        else if (replace) body+="\n\n"+t("This replaces the selected backup on the TV.","פעולה זו תחליף את הגיבוי הנבחר בטלוויזיה.");
        open(new AlertDialog.Builder(activity).setTitle(caption).setMessage(body)
                .setNegativeButton(cancel(),null).setPositiveButton(external?t("Choose file","בחירת קובץ"):
                        replace?t("Replace backup","החלפת גיבוי"):t("Save","שמירה"),(d,w)->{
                    if (!ready()) return;
                    if (external) pick.accept(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/zip").putExtra(Intent.EXTRA_TITLE,"Nocturne-gallery.zip"),EXPORT);
                    else save(slot,null);
                }));
    }

    void document(int request,Uri uri) {
        if (uri==null || !"content".equals(uri.getScheme()) || !ready()) return;
        if (request==IMPORT) review(null,uri);
        if (request==EXPORT) save(null,uri);
    }

    static boolean decode(File file) throws IOException {
        Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            if (!"image/jpeg".equals(info.getMimeType()) || w<1 || h<1 || w>1920 || h>1920) {
                throw new IllegalArgumentException("Gallery image dimensions or format");
            }
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            decoder.setOnPartialImageListener(failure->false);
        });
        if (bitmap==null) return false;
        bitmap.recycle();
        return true;
    }

    private void save(GalleryVault.Slot slot,Uri uri) {
        toast(t("Checking photos and saving…","בדיקת התמונות ושמירת הגיבוי…"));
        IO.execute(()->{
            try {
                if (slot!=null) vault.save(slot,GalleryBackupCenter::decode);
                else {
                    File staged=vault.snapshot(GalleryBackupCenter::decode);
                    try (InputStream source=new FileInputStream(staged);
                         OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")) {
                        if (out==null || !vault.current()) throw new IOException("Gallery export unavailable");
                        byte[] buffer=new byte[32768];
                        for (int n;(n=source.read(buffer))!=-1;) out.write(buffer,0,n);
                        out.flush();
                    } finally { Files.deleteIfExists(staged.toPath()); }
                }
                activity.runOnUiThread(()->toast(t("Gallery backup saved","גיבוי הגלריה נשמר")));
            } catch (Exception failure) { failed(); }
        });
    }
    private void review(GalleryVault.Slot slot,Uri uri) {
        toast(t("Checking backup…","בדיקת הגיבוי…"));
        IO.execute(()->{
            PhotoArchive.Preview preview=null;
            try {
                if (slot!=null) preview=vault.review(slot,GalleryBackupCenter::decode);
                else try (InputStream input=activity.getContentResolver().openInputStream(uri)) {
                    preview=PhotoArchive.inspect(data,input,GalleryBackupCenter::decode);
                }
                boolean empty=PhotoArchive.canRestore(data,vault.scope);
                PhotoArchive.Preview result=preview;
                activity.runOnUiThread(()->present(result,empty));
            } catch (Exception failure) { discard(preview); failed(); }
        });
    }
    private static void discard(PhotoArchive.Preview preview) {
        if (preview!=null) IO.execute(()->{try { preview.close(); } catch (IOException ignored) {}});
    }
    private void present(PhotoArchive.Preview preview,boolean empty) {
        if (!ready()) { discard(preview);return; }
        String text=t("Photos","תמונות")+"   "+preview.photoCount+"   ·   "+t("Archived","בארכיון")+"   "+preview.archivedPhotoCount+
                "\n"+t("Albums","אלבומים")+"   "+preview.albumCount+"   ·   "+t("Archived","בארכיון")+"   "+preview.archivedAlbumCount+
                "\n"+t("Wallpaper favorites","טפטים מועדפים")+"   "+preview.wallpaperFavoriteCount+"\n\n";
        boolean any=preview.photoCount+preview.albumCount+preview.wallpaperFavoriteCount>0;
        text+=!any?t("This backup is empty.","הגיבוי ריק."):empty?
                t("Restore into the current empty gallery?","לשחזר לגלריה הריקה במרחב הנוכחי?"):
                t("This Space already has gallery data. Open the backup from an empty Space in this profile to restore.",
                        "במרחב זה כבר יש נתוני גלריה. לשחזור, פתחו את הגיבוי מתוך מרחב ריק בפרופיל זה.");
        AlertDialog.Builder builder=new AlertDialog.Builder(activity).setTitle(t("Gallery preview","תצוגה מקדימה של הגלריה"))
                .setMessage(text).setNegativeButton(cancel(),null);
        if (empty && any) builder.setPositiveButton(t("Restore","שחזור"),(d,w)->{
            if (!ready()) return;
            IO.execute(()->{
                try {
                    PhotoArchive.restore(data,vault.scope,preview);
                    activity.runOnUiThread(()->toast(t("Gallery restored","הגלריה שוחזרה")));
                } catch (Exception failure) { failed(); }
            });
        });
        // A single queue orders confirmation before dismissal cleanup, even when the activity is recreated.
        builder.setOnDismissListener(d->discard(preview));
        try { open(builder); } catch (RuntimeException closed) { discard(preview); }
    }
}
