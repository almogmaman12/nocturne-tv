package com.almog.nocturnetv;

import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.time.ZonedDateTime;
import java.util.Arrays;

/** Runs in the test package's UID. No Android Home component or production preferences. */
public final class DeviceLab extends Instrumentation {
    private int count;
    private String language, screen;
    @Override public void onCreate(Bundle args) {
        language = args == null ? "en" : args.getString("lang","en");
        screen = args == null ? "" : args.getString("screen","");
        start();
    }
    private void check(boolean ok, String step) {
        if (!ok) throw new AssertionError(step);
        count++;
    }
    private void writePhoto(Context c, java.io.File image, int id) throws Exception {
        android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
        opts.inScaled=false;
        opts.inSampleSize=4;
        android.graphics.Bitmap sample=android.graphics.BitmapFactory.decodeResource(c.getResources(),id,opts);
        try (java.io.FileOutputStream out=new java.io.FileOutputStream(image)) {
            check(sample.compress(android.graphics.Bitmap.CompressFormat.JPEG,88,out),"encode");
        } finally { sample.recycle(); }
    }

    /** Every run has its own isolated store, so no existing extension list is rewritten. */
    private final class ExtensionTrial {
        private final ExtensionManager manager;
        private final ExtensionRegistry registry;
        private final android.content.SharedPreferences store;
        private final java.util.concurrent.atomic.AtomicReference<android.app.AlertDialog> current=
                new java.util.concurrent.atomic.AtomicReference<>();
        ExtensionTrial(Context c,MainActivity activity) throws Exception {
            String id="lab_extension_"+java.util.UUID.randomUUID().toString();
            store=c.getSharedPreferences(id,0);
            Context isolated=new android.content.ContextWrapper(c) {
                @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                    return name.startsWith("horizon_extensions")?store:super.getSharedPreferences(name,mode);
                }
            };
            registry=new ExtensionRegistry(isolated);
            java.lang.reflect.Method style=MainActivity.class.getDeclaredMethod("styleLucentDialog",android.app.AlertDialog.class);
            style.setAccessible(true);
            manager=new ExtensionManager(activity,"he".equals(language),()->{},item->{},dialog->{
                current.set(dialog);
                try {style.invoke(activity,dialog);} catch(Exception failed){throw new AssertionError(failed);}
            },isolated);
        }
        private void select(int index) {
            android.app.AlertDialog dialog=current.get();
            check(dialog!=null && dialog.isShowing() && dialog.getListView()!=null,"extension menu visible");
            android.widget.ListView list=dialog.getListView();
            check(index>=0 && index<list.getCount(),"extension list position "+index);
            runOnMainSync(()->list.performItemClick(null,index,list.getItemIdAtPosition(index)));
            waitForIdleSync();
        }
        private void press(int button) {
            android.app.AlertDialog dialog=current.get();
            check(dialog!=null && dialog.isShowing() && dialog.getButton(button)!=null
                    && dialog.getButton(button).getVisibility()==android.view.View.VISIBLE,"extension action "+button);
            runOnMainSync(()->dialog.getButton(button).performClick());
            waitForIdleSync();
        }
        void run(boolean repair) throws Exception {
            int yes=android.app.AlertDialog.BUTTON_POSITIVE,more=android.app.AlertDialog.BUTTON_NEUTRAL;
            if (repair) {
                ExtensionRegistry.Package item=ExtensionExamples.all().get(0);
                check(registry.install(item) && registry.enable(item.id,true),"prepare private registry");
                String intact=store.getString("registry","");
                String damaged=intact.substring(0,intact.length()-1)+",{\"unknown\":true}]";
                check(store.edit().putString("registry",damaged).commit(),"seed isolated unreadable row");
                runOnMainSync(()->manager.showInstalled(""));
                waitForIdleSync();press(yes);
                android.os.SystemClock.sleep(4300);
                press(yes);
                check(registry.list().size()==1 && registry.list().get(0).enabled,"preserve valid entry and activation");
                check(damaged.equals(store.getString("unreadable_registry","")),"retain exact damaged input");
                check(!registry.diagnostics().damaged,"readable repaired registry");
            } else {
                runOnMainSync(()->manager.showInstalled(""));
                waitForIdleSync();select(0);
                if ("extart".equals(screen)) {
                    int index=2;
                    for (ExtensionRegistry.Package item:ExtensionExamples.all()) {
                        if ("artwork".equals(item.type)) break;
                        index++;
                    }
                    select(index);
                    android.os.SystemClock.sleep(4400);
                    press(yes);
                    check(registry.list().size()==1 && !registry.list().get(0).enabled
                            && "artwork".equals(registry.list().get(0).type),"artwork package installed disabled");
                    runOnMainSync(()->current.get().dismiss());waitForIdleSync();
                    return;
                }
                android.os.SystemClock.sleep(4200);
                select(2);press(yes);
                check(registry.list().size()==1 && !registry.list().get(0).enabled,"manager installed disabled");
                press(android.app.AlertDialog.BUTTON_NEGATIVE);
                select(5);press(yes);
                check(registry.list().get(0).enabled,"manager activation");
                select(4);select(0);press(yes);
                check(registry.list().get(0).version==2,"manager update");
                press(android.app.AlertDialog.BUTTON_NEGATIVE);
                select(5);press(more);select(2);press(yes);
                check(registry.list().get(0).version==1,"manager rollback");
                select(5);press(more);select(1);
                check(!registry.list().get(0).enabled,"manager disable");
                select(5);press(more);select(current.get().getListView().getCount()-1);press(yes);
                check(registry.list().isEmpty(),"manager removal");
            }
            runOnMainSync(()->current.get().dismiss());
            waitForIdleSync();
        }
    }

    /** Exercise ZIP creation, a canceled review and actual restoration in a private on-device sandbox. */
    private void galleryBackupTrial(Context c,MainActivity activity) throws Exception {
        java.io.File root=java.nio.file.Files.createTempDirectory(c.getCacheDir().toPath(),"galleryTrial-").toFile();
        String prefix=root.getName()+"-";
        java.util.Set<String> preferenceNames=java.util.Collections.synchronizedSet(new java.util.HashSet<>());
        Context trial=new android.content.ContextWrapper(c) {
            @Override public java.io.File getFilesDir() {return root;}
            @Override public boolean deleteSharedPreferences(String name) {return super.deleteSharedPreferences(prefix+name);}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                preferenceNames.add(prefix+name);
                return super.getSharedPreferences(prefix+name,mode);
            }
        };
        java.util.concurrent.BlockingQueue<android.app.AlertDialog> shown=new java.util.concurrent.LinkedBlockingQueue<>();
        java.lang.reflect.Method style=MainActivity.class.getDeclaredMethod("styleLucentDialog",android.app.AlertDialog.class);
        style.setAccessible(true);
        LocalSpaces spaces=new LocalSpaces(trial);
        check(spaces.create("Gallery Target",SpacePreset.MINIMAL) && spaces.select(0),"separate target gallery");
        PhotoLibrary source=new PhotoLibrary(trial);
        String album=source.createAlbum("Coast");
        String id=source.newPhotoId();
        check(album!=null && id!=null,"private gallery ready");
        writePhoto(c,source.file(id),R.drawable.lucent_tideline);
        check(source.addPhoto(id,"Tideline",album) && source.favoritePhoto(id,true)
                && source.favoriteWallpaper("porcelain",true),"populate sample gallery");
        GalleryVault sender=new GalleryVault(trial);
        sender.save(sender.slot(1),GalleryBackupCenter::decode);
        check(sender.slot(1).occupied() && spaces.select("Gallery Target"),"open empty target");
        check(!sender.current(),"stale gallery is unavailable");
        GalleryBackupCenter center=new GalleryBackupCenter(activity,trial,"he".equals(language),d->{
            try {style.invoke(activity,d);shown.add(d);}catch(Exception error){throw new AssertionError(error);}
        },(i,n)->{throw new AssertionError("unexpected external document request");},()->true);
        try {
            PhotoLibrary destination=new PhotoLibrary(trial);
            check(destination.count()==0 && PhotoArchive.canRestore(trial,destination.scope),"empty destination");
            for (int round=0;round<2;round++) {
                runOnMainSync(center::show);
                android.app.AlertDialog menu=shown.poll(4,java.util.concurrent.TimeUnit.SECONDS);
                check(menu!=null && menu.isShowing() && menu.getListView()!=null,"gallery recovery list");
                android.widget.ListView list=menu.getListView();
                runOnMainSync(()->list.performItemClick(null,0,list.getItemIdAtPosition(0)));
                android.app.AlertDialog preview=shown.poll(5,java.util.concurrent.TimeUnit.SECONDS);
                check(preview!=null && preview.isShowing(),"review ZIP");
                waitForIdleSync();
                android.widget.Button restore=preview.getButton(android.app.AlertDialog.BUTTON_POSITIVE);
                check(restore!=null && restore.getVisibility()==android.view.View.VISIBLE,"restore available");
                if (round==0) {
                    runOnMainSync(preview::cancel);
                    waitForIdleSync();
                    check(destination.count()==0,"cancelled review did not publish");
                } else {
                    android.os.SystemClock.sleep(5100);
                    runOnMainSync(restore::performClick);
                    waitForIdleSync();
                }
            }
            for (int i=0;i<40 && destination.count()==0;i++) android.os.SystemClock.sleep(100);
            check(destination.count()==1 && destination.favorites().get(0).id.equals(id)
                    && destination.albums().get(0).name.equals("Coast")
                    && destination.wallpaperFavorites().contains("porcelain"),"restored library and favorites");
            check(GalleryBackupCenter.decode(destination.file(id)) && !PhotoArchive.canRestore(trial,destination.scope),
                    "restored JPEG valid and overwriting refused");
            check(source.count()==1 && source.file(id).isFile(),"source still readable");
        } finally {
            runOnMainSync(center::dispose);
            waitForIdleSync();
            java.lang.reflect.Field queue=GalleryBackupCenter.class.getDeclaredField("IO");
            queue.setAccessible(true);
            java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
            ((java.util.concurrent.Executor)queue.get(null)).execute(done::countDown);
            check(done.await(5,java.util.concurrent.TimeUnit.SECONDS),"gallery worker complete");
            java.io.File[] stages=root.listFiles(f->f.getName().startsWith("photo-archive-"));
            check(stages!=null && stages.length==0,"preview files released");
            for (String name:preferenceNames) c.deleteSharedPreferences(name);
            try (java.util.stream.Stream<java.nio.file.Path> files=java.nio.file.Files.walk(root.toPath())) {
                for (java.nio.file.Path item:files.sorted(java.util.Comparator.reverseOrder()).toArray(java.nio.file.Path[]::new))
                    java.nio.file.Files.deleteIfExists(item);
            }
        }
    }

    private static Object cropField(GalleryCrop editor,String name) {
        try {
            java.lang.reflect.Field field=GalleryCrop.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(editor);
        } catch(Exception error) {throw new AssertionError(error);}
    }

    private void cropTrial(Context c,MainActivity activity) throws Exception {
        java.io.File root=java.nio.file.Files.createTempDirectory(c.getCacheDir().toPath(),"cropTrial-").toFile();
        String scratch="lab-crop-"+root.getName();
        Context isolated=new android.content.ContextWrapper(c) {
            @Override public java.io.File getFilesDir() {return root;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                return super.getSharedPreferences(name.startsWith("lucent_photo_library")?scratch:name,mode);
            }
        };
        java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
        boolean he="he".equals(language);
        PhotoLibrary library=new PhotoLibrary(isolated);
        String album=library.createAlbum("Sample");
        String id=library.newPhotoId();
        writePhoto(c,library.file(id),R.drawable.lucent_tideline);
        check(library.addPhoto(id,he?"קו גאות":"Tideline",album),"populate crop trial");
        byte[] before=java.nio.file.Files.readAllBytes(library.file(id).toPath());
        PhotoLibrary.Photo original=library.photos(null).get(0);
        java.util.concurrent.BlockingQueue<String> closed=new java.util.concurrent.LinkedBlockingQueue<>();
        java.util.concurrent.atomic.AtomicReference<GalleryCrop> session=new java.util.concurrent.atomic.AtomicReference<>();
        try {
            for (int round=0;round<2;round++) {
                runOnMainSync(()->session.set(GalleryCrop.show(activity,he,worker,library,original,()->true,
                        result->closed.add(result==null?"":result))));
                worker.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
                waitForIdleSync();
                GalleryCrop editor=session.get();
                android.app.Dialog dialog=(android.app.Dialog)cropField(editor,"dialog");
                CropBounds crop=(CropBounds)cropField(editor,"crop");
                check(dialog.isShowing() && crop!=null && crop.aspect()==CropBounds.Aspect.TV,"TV crop ready");
                android.os.SystemClock.sleep(350);
                if (round==0) {
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                    check("".equals(closed.poll(3,java.util.concurrent.TimeUnit.SECONDS))
                            && library.count()==1,"Back left original alone");
                    continue;
                }
                int next=he?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
                sendKeyDownUpSync(next);
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                waitForIdleSync();
                check(crop.aspect()==CropBounds.Aspect.SQUARE,"directional aspect choice");
                android.view.View zoom=(android.view.View)cropField(editor,"zoomIn");
                android.view.View move=(android.view.View)cropField(editor,"move");
                android.view.View save=(android.view.View)cropField(editor,"save");
                runOnMainSync(zoom::requestFocus);
                int width=crop.box().width;
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                waitForIdleSync();
                check(crop.box().width<width,"zoom in");
                runOnMainSync(move::requestFocus);
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                int left=crop.box().left;
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_RIGHT);
                waitForIdleSync();
                check(crop.box().left>left,"move right in both languages");
                android.os.SystemClock.sleep(4100);
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                waitForIdleSync();
                check(dialog.isShowing() && !((Boolean)cropField(editor,"moving")),"leave move mode");
                for (int i=0;i<4;i++) sendKeyDownUpSync(next);
                waitForIdleSync();
                check(save.isFocused(),"D-pad reaches save");
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                String copy=closed.poll(6,java.util.concurrent.TimeUnit.SECONDS);
                check(copy!=null && !copy.isEmpty() && !copy.equals(id),"saved new JPEG");
                check(library.count()==2 && library.photos(album).size()==2,"album preserved");
                check(java.util.Arrays.equals(before,java.nio.file.Files.readAllBytes(library.file(id).toPath())),"original preserved");
                android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeFile(library.file(copy).getPath());
                check(image!=null && image.getWidth()==crop.box().width && image.getHeight()==crop.box().height,
                        "saved image matches preview");
                image.recycle();
            }
        } finally {
            if (session.get()!=null) runOnMainSync(()->((android.app.Dialog)cropField(session.get(),"dialog")).dismiss());
            worker.shutdown();
            check(worker.awaitTermination(8,java.util.concurrent.TimeUnit.SECONDS),"crop worker finished");
            c.deleteSharedPreferences(scratch);
            try (java.util.stream.Stream<java.nio.file.Path> files=java.nio.file.Files.walk(root.toPath())) {
                for (java.nio.file.Path item:files.sorted(java.util.Comparator.reverseOrder()).toArray(java.nio.file.Path[]::new))
                    java.nio.file.Files.deleteIfExists(item);
            }
        }
    }

    private void repairTrial(Context c,MainActivity activity,boolean apps) throws Exception {
        String prefix="repair-"+java.util.UUID.randomUUID()+"-";
        java.util.Set<String> stores=java.util.Collections.synchronizedSet(new java.util.HashSet<>());
        Context isolated=new android.content.ContextWrapper(c) {
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                stores.add(prefix+name);
                return super.getSharedPreferences(prefix+name,mode);
            }
            @Override public boolean deleteSharedPreferences(String name) {return super.deleteSharedPreferences(prefix+name);}
        };
        java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors.newSingleThreadExecutor();
        java.util.concurrent.BlockingQueue<android.app.AlertDialog> shown=new java.util.concurrent.LinkedBlockingQueue<>();
        java.lang.reflect.Method style=MainActivity.class.getDeclaredMethod("styleLucentDialog",android.app.AlertDialog.class);
        style.setAccessible(true);
        Profile sample=new Profile(isolated);
        sample.set("glassOpacity","deep");
        sample.set("ambientCard1","calendar");
        sample.set("lucentSound","soft");
        sample.set("lucentIslandPrivacy",true);
        String missing="sample.unavailable",replacement="sample.replacement";
        sample.setList("favorites",Arrays.asList(missing));
        sample.setList("recents",Arrays.asList(missing));
        String before=new Profile(isolated).json();
        java.util.concurrent.CountDownLatch changed=new java.util.concurrent.CountDownLatch(1);
        boolean he="he".equals(language);
        RepairCenter controller=new RepairCenter(activity,isolated,he,executor,dialog->{
            try {style.invoke(activity,dialog); shown.add(dialog);}catch(Exception error){throw new AssertionError(error);}
        },()->java.util.Collections.singleton(replacement),
                ()->java.util.Collections.singletonMap(replacement,he?"אפליקציית בדיקה":"Test app"),()->true,changed::countDown);
        try {
            for (int round=0;round<2;round++) {
                runOnMainSync(()->{if (apps) controller.applications();else controller.modules();});
                for (int i=0;i<(apps?2:1);i++) {
                    android.app.AlertDialog list=shown.poll(3,java.util.concurrent.TimeUnit.SECONDS);
                    check(list!=null && list.isShowing() && list.getListView()!=null,"repair choices");
                    android.widget.ListView rows=list.getListView();
                    check(rows.getCount()>0,"has choices");
                    runOnMainSync(()->rows.performItemClick(null,0,rows.getItemIdAtPosition(0)));
                    waitForIdleSync();
                }
                android.app.AlertDialog confirmation=shown.poll(3,java.util.concurrent.TimeUnit.SECONDS);
                check(confirmation!=null && confirmation.isShowing(),"review changes");
                android.os.SystemClock.sleep(350);
                android.widget.Button cancel=confirmation.getButton(android.app.AlertDialog.BUTTON_NEGATIVE);
                check(cancel!=null && cancel.isFocused(),"initial focus on Cancel");
                if (round==0) {
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                    waitForIdleSync();
                    check(before.equals(new Profile(isolated).json()) && new RecoveryStore(isolated).list().isEmpty(),
                            "cancel retains original without checkpoint");
                } else {
                    android.os.SystemClock.sleep(4800);
                    runOnMainSync(()->confirmation.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick());
                    check(changed.await(6,java.util.concurrent.TimeUnit.SECONDS),"repair committed");
                }
            }
            Profile result=new Profile(isolated);
            check(result.enabled("lucentIslandPrivacy",false) && result.list("recents").contains(missing),"preserved privacy and history");
            if (apps) check(result.list("favorites").equals(java.util.Collections.singletonList(replacement)),"reassigned link");
            else check(!new org.json.JSONObject(result.json()).has("glassOpacity") && "soft".equals(result.get("lucentSound","")),
                    "reset only one module");
            RecoveryStore recovery=new RecoveryStore(isolated);
            check(recovery.list().size()==1 && "before".equals(recovery.list().get(0).reason),"automatic checkpoint");
            check(recovery.restore(recovery.list().get(0),0) && before.equals(new Profile(isolated).json()),"undo to original");
        } finally {
            executor.shutdown();
            check(executor.awaitTermination(8,java.util.concurrent.TimeUnit.SECONDS),"recovery worker finished");
            for (String name:stores) c.deleteSharedPreferences(name);
        }
    }

    private static java.lang.reflect.Field homeField(String name) throws Exception {
        java.lang.reflect.Field field = MainActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private void drawerKey(MainActivity activity, int key) {
        check(activity.hasWindowFocus() && !activity.isFinishing(), "input limited to foreground lab");
        sendKeyDownUpSync(key);
        waitForIdleSync();
    }

    private String focusedKey(MainActivity activity) {
        android.view.View view = activity.getCurrentFocus();
        return view == null ? "" : String.valueOf(view.getTag());
    }

    private boolean containsLabel(android.view.View view, String text) {
        if (view instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView)view).getText())) return true;
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for (int i=0; i<group.getChildCount(); i++) if (containsLabel(group.getChildAt(i),text)) return true;
        }
        return false;
    }

    private void drawerTrial(Context c, MainActivity activity, String sourceSettings) throws Exception {
        String scratch="lab-wall-"+java.util.UUID.randomUUID();
        Context isolated = new android.content.ContextWrapper(c) {
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                return super.getSharedPreferences(name.startsWith("nocturne_ui") ? scratch : name,mode);
            }
        };
        java.lang.reflect.Field settings=homeField("profile"), layout=homeField("composition"),
                schedule=homeField("scheduledComposition"), feed=homeField("feed"), overlay=homeField("appsDrawer");
        java.lang.reflect.Method render=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
        render.setAccessible(true);
        Object previous=settings.get(activity), prior=layout.get(activity), scheduled=schedule.get(activity);
        Object oldFeed=feed.get(activity);
        boolean he="he".equals(language), movie="moviecycle".equals(screen);
        int down=android.view.KeyEvent.KEYCODE_DPAD_DOWN, up=android.view.KeyEvent.KEYCODE_DPAD_UP;
        int next=he?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
        int back=android.view.KeyEvent.KEYCODE_BACK, ok=android.view.KeyEvent.KEYCODE_DPAD_CENTER;
        try {
            for(int i=0;i<40 && !homeField("appsLoaded").getBoolean(activity);i++) android.os.SystemClock.sleep(100);
            waitForIdleSync();
            check(homeField("appsLoaded").getBoolean(activity),"package discovery");
            Profile sample=new Profile(isolated);
            sample.importJson(sourceSettings);
            sample.setList("hiddenRows",java.util.Collections.emptyList());
            sample.setList("hidden",java.util.Collections.emptyList());
            sample.set("smartDock",false);
            sample.set("lucentLibraryOrder","manual");
            sample.set("reduceMotion","draweredit".equals(screen) && he);
            HomeLayouts.Layout scene=new HomeLayouts.Layout();
            scene.customDock=true;
            scene.navigationBottom="drawerbottom".equals(screen);
            scene.dockTop="drawertop".equals(screen);
            java.util.Map<?,?> discovered=(java.util.Map<?,?>)homeField("apps").get(activity);
            for(String pkg:Arrays.asList("il.co.partnertv.atv","org.jellyfin.androidtv","com.netflix.ninja",
                    "com.spotify.tv.android","com.almog.spotv")) if(discovered.containsKey(pkg)) scene.apps.add(pkg);
            for(Object id:discovered.keySet()) if(scene.apps.size()<5 && !scene.apps.contains(id)) scene.apps.add((String)id);
            check(scene.apps.size()==5 && discovered.size()>11,"installed app rows");
            if ("drawertall".equals(screen)) {
                for(Object id:discovered.keySet()) if(scene.apps.size()<6 && !scene.apps.contains(id)) scene.apps.add((String)id);
            }
            scene.modules.add("clock");
            scene.cells.put("clock",new HomeGrid.Cell(1,0,3,3));
            if(movie) {
                scene.modules.add("latest");
                scene.cells.put("latest",new HomeGrid.Cell(5,0,5,3));
            }
            org.json.JSONArray movies=new org.json.JSONArray();
            for(int id:new int[]{1,1,2,3}) movies.put(new org.json.JSONObject()
                    .put("id",String.format(java.util.Locale.ROOT,"%032d",id)).put("title","Film "+id));
            Jellyfin.Feed demo=new Jellyfin.Feed(new org.json.JSONObject().put("movies",movies),false,"lab-local");
            runOnMainSync(()->{
                try {
                    settings.set(activity,sample);
                    layout.set(activity,scene);
                    schedule.set(activity,null);
                    if(movie) feed.set(activity,demo);
                    render.invoke(activity,"home","app:lucent:"+scene.apps.get(1));
                } catch(Exception failure){throw new AssertionError(failure);}
            });
            waitForIdleSync();
            android.os.SystemClock.sleep(480);
            String origin=focusedKey(activity);
            check(origin.equals("app:lucent:"+scene.apps.get(1)),"focus second dock item");
            if (movie) {
                android.view.View card=activity.getWindow().getDecorView().findViewWithTag("widget:latest");
                check(card!=null && containsLabel(card,"Film 1"),"first title");
                android.os.SystemClock.sleep(9800);
                check(containsLabel(card,"Film 2"),"distinct title, duplicate skipped");
                runOnMainSync(card::requestFocus);
                waitForIdleSync();
                check(card.isFocused(),"movie focus");
                android.os.SystemClock.sleep(9550);
                check(containsLabel(card,"Film 2"),"focused movie paused");
                return;
            }
            if ("drawerhome".equals(screen)) android.os.SystemClock.sleep(4500);
            if (scene.navigationBottom || scene.dockTop) {
                drawerKey(activity,down);
                android.os.SystemClock.sleep(350);
                String intermediary = focusedKey(activity);
                check(overlay.get(activity)==null && intermediary.startsWith(scene.navigationBottom ? "nav:" : "widget:"),
                        "intervening content remains reachable");
                android.os.SystemClock.sleep(3100);
                origin=intermediary;
            }
            drawerKey(activity,down);
            android.os.SystemClock.sleep(480);
            AppsDrawer drawer=(AppsDrawer)overlay.get(activity);
            check(drawer!=null && drawer.isShown() && drawer.hasFocus(),"single Down opens the grid");
            String first=focusedKey(activity);
            check(first.startsWith("app:apps:") && !scene.apps.contains(first.substring(9)),"next row excludes dock");
            if ("draweredit".equals(screen)) {
                check(drawer.canArrange(first),"movable app");
                String before=sample.json();
                int beforeX=activity.getCurrentFocus().getLeft();
                runOnMainSync(()->drawer.beginMove(first));
                drawerKey(activity,next);
                android.os.SystemClock.sleep(370);
                int afterX=activity.getCurrentFocus().getLeft();
                check(he ? afterX<beforeX : afterX>beforeX,"artwork moved before commit");
                check(drawer.arranging() && first.equals(focusedKey(activity)),"move follows selected artwork");
                android.os.SystemClock.sleep(4400);
                drawerKey(activity,back);
                android.os.SystemClock.sleep(310);
                check(!drawer.arranging() && before.equals(sample.json()),"rollback with Back");
                check(beforeX==activity.getCurrentFocus().getLeft(),"rollback restores physical tile");
                runOnMainSync(()->drawer.beginMove(first));
                drawerKey(activity,next);
                runOnMainSync(()->{
                    try {render.invoke(activity,"home",first);}
                    catch(Exception failure) {throw new AssertionError(failure);}
                });
                waitForIdleSync();
                check(overlay.get(activity)==drawer && drawer.arranging(),"feed update cannot turn OK into launch");
                drawerKey(activity,ok);
                android.os.SystemClock.sleep(450);
                Profile result=new Profile(isolated);
                check(!before.equals(result.json()) && result.list("appOrder").contains(first.substring(9))
                        && first.equals(focusedKey(activity)),"OK commits and restores focus");
                drawerKey(activity,back);
                android.os.SystemClock.sleep(340);
                drawerKey(activity,down);
                check(!first.equals(focusedKey(activity)),"new order on reentry");
                drawerKey(activity,next);
                check(first.equals(focusedKey(activity)),"moved app saved in adjacent position");
            } else if ("drawertools".equals(screen)) {
                drawerKey(activity,up);
                check(focusedKey(activity).equals("app:apps:"+scene.apps.get(1)),"column aligned with pinned app");
                drawerKey(activity,up);
                check(focusedKey(activity).startsWith("library:"),"toolbar reachable");
                if ("library:folders".equals(focusedKey(activity))) {
                    drawerKey(activity,ok);
                    android.os.SystemClock.sleep(4200);
                    check(focusedKey(activity).startsWith("library:folder:"),"folder grid");
                    drawerKey(activity,back);
                    drawerKey(activity,next);
                }
                check("library:sort".equals(focusedKey(activity)),"sort control");
                drawerKey(activity,next);
                check("library:search".equals(focusedKey(activity)),"search control");
                drawerKey(activity,ok);
                android.os.SystemClock.sleep(360);
                check("search".equals(homeField("page").get(activity)),"opened search");
                drawerKey(activity,back);
                android.os.SystemClock.sleep(480);
                check(overlay.get(activity)!=null && "library:search".equals(focusedKey(activity)),"return from search");
            } else {
                if ("drawer".equals(screen)) android.os.SystemClock.sleep(4300);
                drawerKey(activity,next);
                String across=focusedKey(activity);
                check(!first.equals(across),"horizontal move follows reading direction");
                drawerKey(activity,down);
                check(!across.equals(focusedKey(activity)),"next row");
                drawerKey(activity,up);
                check(across.equals(focusedKey(activity)),"restore intended column");
                for(int i=0;i<10;i++) drawerKey(activity,down);
                String last=focusedKey(activity);
                drawerKey(activity,down);
                check(last.equals(focusedKey(activity)),"edge stays inside grid");
                if ("drawerpage".equals(screen) || "drawertall".equals(screen)) android.os.SystemClock.sleep(4600);
            }
            drawerKey(activity,back);
            android.os.SystemClock.sleep(370);
            check(overlay.get(activity)==null && origin.equals(focusedKey(activity)),"Back returns to original dock item");
        } finally {
            runOnMainSync(()->{
                try {
                    settings.set(activity,previous);
                    layout.set(activity,prior);
                    schedule.set(activity,scheduled);
                    feed.set(activity,oldFeed);
                } catch(Exception failure){throw new AssertionError(failure);}
                activity.finish();
            });
            waitForIdleSync();
            c.deleteSharedPreferences(scratch);
        }
    }

    private void showGallery(Context c) throws Exception {
        boolean found = false;
        java.util.List<String> profiles = LocalProfiles.names(c);
        for (int i=profiles.size()-1;i>0;i--) {
            if (!LocalProfiles.select(c,profiles.get(i),false)) continue;
            LocalSpaces spaces=new LocalSpaces(c);
            if (spaces.select(0) && language.equals(new Profile(c).get("language",""))
                    && spaces.names().contains("Library")) { found = true; break; }
        }
        check(found,"run the matching profile test first");
        if ("folders".equals(screen)) {
            Profile profile=new Profile(c);
            AppFolders folders=new AppFolders(profile.json());
            if (!profile.categoriesList().contains("Library")) folders.create("Library");
            if (!profile.categoriesList().contains("Music")) folders.create("Music");
            folders.moveInto("Music","Library");
            profile.importJson(folders.json());
            check(new AppFolders(new Profile(c).json()).children("Library").contains("Music"),"nested folder");
        }
        if ("slideshow".equals(screen)) {
            String scope=LocalSpaces.suffix(c);
            writePhoto(c,new java.io.File(c.getFilesDir(),"phone-wallpaper"+scope+".jpg"),R.drawable.lucent_porcelain);
            writePhoto(c,new java.io.File(c.getFilesDir(),"lucent-wallpaper"+scope+".jpg"),R.drawable.lucent_tideline);
            Profile p=new Profile(c);
            p.set("lucentAmbientStyle","photos");
            p.set("ambientPhotosInterval","15");
        }
        String sourceLayout = new HomeLayouts(c).activeName();
        String sourceSettings = new Profile(c).json();
        android.content.Intent intent = new android.content.Intent(c,MainActivity.class)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        if ("guest".equals(screen) || "private".equals(screen)) {
            String key="mode"+LocalProfiles.suffix(c);
            android.content.SharedPreferences modes=c.getSharedPreferences("lucent_privacy",0);
            check(!modes.contains(key),"clean lab curtain");
            check(!LocalProfiles.suffix(c).isEmpty(),"disposable profile");
            String locale="he"+LocalProfiles.suffix(c);
            Object prior=modes.getAll().get(locale);
            check(prior==null || prior instanceof Boolean,"language marker");
            check(modes.edit().putString(key,screen).putBoolean(locale,"he".equals(language)).commit(),"set lab curtain");
            try {
                check(!ProfileShield.phoneSelectable(c,LocalProfiles.current(c)),"no phone shortcut");
                MainActivity masked=(MainActivity)startActivitySync(intent);
                waitForIdleSync();
                java.lang.reflect.Field curtain=MainActivity.class.getDeclaredField("curtain");
                curtain.setAccessible(true);
                check(curtain.getBoolean(masked),"curtain at cold start");
                java.lang.reflect.Field engine=MainActivity.class.getDeclaredField("routines");
                engine.setAccessible(true);
                check(engine.get(masked)==null,"no routine engine");
                android.os.SystemClock.sleep(1200);
                java.util.concurrent.atomic.AtomicReference<android.view.View> initial=new java.util.concurrent.atomic.AtomicReference<>();
                runOnMainSync(()->{
                    if (masked.hasWindowFocus()) initial.set(masked.getCurrentFocus());
                });
                check(initial.get()!=null,"lab owns focused window");
                int keyCode="guest".equals(screen)?android.view.KeyEvent.KEYCODE_DPAD_DOWN:
                        "he".equals(language)?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
                // Activity.dispatchKeyEvent alone omits the root window's directional focus handling.
                sendKeyDownUpSync(keyCode);
                waitForIdleSync();
                java.util.concurrent.atomic.AtomicBoolean focused=new java.util.concurrent.atomic.AtomicBoolean();
                runOnMainSync(()->{
                    android.view.View next=masked.getCurrentFocus();
                    focused.set(next!=null && next!=initial.get());
                });
                android.os.SystemClock.sleep(5000);
                runOnMainSync(masked::onBackPressed);
                waitForIdleSync();
                runOnMainSync(masked::finish);
                check(focused.get(),"curtain D-pad focus");
                check(sourceSettings.equals(new Profile(c).json()),"preserve profile");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"preserve layout");
            } finally {
                android.content.SharedPreferences.Editor restore=modes.edit().remove(key);
                if (prior==null) restore.remove(locale); else restore.putBoolean(locale,(Boolean)prior);
                check(restore.commit(),"clear lab-only test marker");
            }
            return;
        }
        MainActivity activity=(MainActivity)startActivitySync(intent);
        waitForIdleSync();
        if (screen.startsWith("drawer") || "moviecycle".equals(screen)) {
            drawerTrial(c,activity,sourceSettings);
            check(sourceSettings.equals(new Profile(c).json()),"existing settings unchanged");
            check(sourceLayout.equals(new HomeLayouts(c).activeName()),"existing layout unchanged");
            return;
        }
        if ("modulefix".equals(screen) || "linkfix".equals(screen)) {
            try {
                repairTrial(c,activity,"linkfix".equals(screen));
                check(sourceSettings.equals(new Profile(c).json()),"settings unchanged");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"layout unchanged");
            } finally {runOnMainSync(activity::finish);waitForIdleSync();}
            return;
        }
        if ("crop".equals(screen)) {
            try {
                cropTrial(c,activity);
                check(sourceSettings.equals(new Profile(c).json()),"settings unchanged");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"layout unchanged");
            } finally {runOnMainSync(activity::finish);waitForIdleSync();}
            return;
        }
        if ("foldericons".equals(screen)) {
            String scratch="lab-folder-icons-"+java.util.UUID.randomUUID();
            Context isolated=new android.content.ContextWrapper(c) {
                @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode) {
                    return super.getSharedPreferences(name.startsWith("nocturne_ui")?scratch:name,mode);
                }
            };
            java.lang.reflect.Field field=MainActivity.class.getDeclaredField("profile");
            field.setAccessible(true);
            Profile original=(Profile)field.get(activity);
            try {
                android.os.SystemClock.sleep(900);
                Profile experiment=new Profile(isolated);
                experiment.importJson(sourceSettings);
                experiment.setList("hiddenRows",java.util.Collections.emptyList());
                experiment.setList("favorites",java.util.Collections.emptyList());
                java.lang.reflect.Method resolve=MainActivity.class.getDeclaredMethod("resolvedDock",HomeLayouts.Layout.class,boolean.class);
                java.lang.reflect.Method open=MainActivity.class.getDeclaredMethod("openFolder",String.class);
                resolve.setAccessible(true);open.setAccessible(true);
                boolean he="he".equals(language);
                String root=he?"האוסף שלי":"My collection";
                String[] titles=he?new String[]{"קולנוע","שמע","משחקים","משפחה"}:
                        new String[]{"Cinema","Audio","Games","Family"};
                runOnMainSync(()->{
                    try {
                        field.set(activity,experiment);
                        HomeLayouts.Layout dock=(HomeLayouts.Layout)resolve.invoke(activity,null,true);
                        check(dock.customDock && !dock.apps.isEmpty() && dock.apps.size()<=6,"resolve installed default dock");
                        experiment.setList("favorites",java.util.Collections.singletonList(dock.apps.get(0)));
                        HomeLayouts.Layout pinned=(HomeLayouts.Layout)resolve.invoke(activity,null,true);
                        check(pinned.apps.size()==1 && pinned.apps.get(0).equals(dock.apps.get(0)),"favorite wins");
                        experiment.setList("hiddenRows",Arrays.asList("apps","favorites"));
                        check(((HomeLayouts.Layout)resolve.invoke(activity,null,true)).apps.isEmpty(),"hidden rows stay empty");
                        AppFolders folders=new AppFolders(experiment.json());
                        folders.create(root);
                        String[] badges={"▶","♫","app:"+dock.apps.get(0),he?"שי":"AB"};
                        for (int i=0;i<titles.length;i++) {
                            String title=titles[i];
                            folders.create(title);
                            folders.moveInto(title,root);
                            folders.style(title,"icon",badges[i]);
                            folders.style(title,"color",""+(i+1));
                            folders.setMembers(title,java.util.Collections.singletonList(dock.apps.get(i%dock.apps.size())));
                        }
                        experiment.importJson(folders.json());
                        check(new Profile(isolated).folderDetail(titles[1],"icon").equals("♫"),"saved icon persists");
                        open.invoke(activity,root);
                    } catch(Exception error){throw new AssertionError(error);}
                });
                waitForIdleSync();
                android.os.SystemClock.sleep(4800);
                sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                waitForIdleSync();
                check(sourceSettings.equals(new Profile(c).json()),"settings unchanged");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"layout unchanged");
            } finally {
                runOnMainSync(()->{
                    try {field.set(activity,original);}catch(Exception error){throw new AssertionError(error);}
                    activity.finish();
                });
                waitForIdleSync();
                c.deleteSharedPreferences(scratch);
            }
            return;
        }
        if ("photoarchive".equals(screen)) {
            try {
                galleryBackupTrial(c,activity);
                check(sourceSettings.equals(new Profile(c).json()),"unchanged original settings");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"unchanged original layout");
            } finally {runOnMainSync(activity::finish);waitForIdleSync();}
            return;
        }
        if (Arrays.asList("ambientgrid","ambientcolumn","ambientgallery","ambientmusic","ambienttools").contains(screen)) {
            try {
                android.os.SystemClock.sleep(700);
                java.lang.reflect.Field field=MainActivity.class.getDeclaredField("profile");
                java.lang.reflect.Field sceneField=MainActivity.class.getDeclaredField("ambientScene");
                java.lang.reflect.Method launch=MainActivity.class.getDeclaredMethod(
                        "ambienttools".equals(screen)?"ambientStudio":"showAmbient");
                field.setAccessible(true);sceneField.setAccessible(true);launch.setAccessible(true);
                Profile profile=(Profile)field.get(activity);
                String style="ambientgallery".equals(screen)?"gallery":"ambientmusic".equals(screen)?"music":"dashboard";
                boolean column="ambientcolumn".equals(screen);
                org.json.JSONObject draft=new org.json.JSONObject().put("lucentAmbientStyle",style)
                        .put("ambientTimedStyle","off").put("ambientDensity","full").put("ambientCard1","analog")
                        .put("ambientCard2","ram").put("ambientCard3","storage").put("ambientCard4","calendar")
                        .put("ambientLayout",column?"column":"grid").put("ambientPosition",column?"end":"center")
                        .put("ambientBackdrop",column?"black":"wall").put("ambientPhotosInterval","15")
                        .put("ambientTransition","slow").put("lucentIslandPrivacy","ambientmusic".equals(screen));
                runOnMainSync(()->{
                    profile.preview(draft);
                    try {launch.invoke(activity);}catch(Exception error){throw new AssertionError(error);}
                });
                waitForIdleSync();
                android.os.SystemClock.sleep(4250);
                if (!"ambienttools".equals(screen)) {
                    AmbientScene scene=(AmbientScene)sceneField.get(activity);
                    check(scene!=null && scene.plan.style.equals(style),"ambient scene opened");
                    check(scene.group.getX()>=0 && scene.group.getY()>=0
                            && scene.group.getX()+scene.group.getWidth()<=scene.canvas.getWidth()
                            && scene.group.getY()+scene.group.getHeight()<=scene.canvas.getHeight(),"ambient bounds");
                    if ("ambientgallery".equals(screen)) {
                        check(scene.slides!=null && scene.slides.getDrawable()!=null,"bundled landscape rendered");
                        android.graphics.drawable.Drawable first=scene.slides.getDrawable();
                        android.os.SystemClock.sleep(14000);
                        check(scene.slides.getDrawable()!=null && scene.slides.getDrawable()!=first,"real timed change");
                    }
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                    waitForIdleSync();
                    check(sceneField.get(activity)==null,"remote exits ambient");
                } else sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                check(sourceSettings.equals(new Profile(c).json()),"ambient settings unchanged");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"ambient layout unchanged");
            } finally {runOnMainSync(activity::finish);waitForIdleSync();}
            return;
        }
        if ("packhome".equals(screen)) {
            try {
                android.os.SystemClock.sleep(650);
                java.lang.reflect.Field p=MainActivity.class.getDeclaredField("profile");
                java.lang.reflect.Method scan=MainActivity.class.getDeclaredMethod("scanApps");
                p.setAccessible(true);scan.setAccessible(true);
                Profile profile=(Profile)p.get(activity);
                ExtensionRegistry.Package item=ExtensionExamples.all().stream().filter(e->"artwork".equals(e.type))
                        .findFirst().orElseThrow(()->new AssertionError("missing pack"));
                runOnMainSync(()->{
                    try {
                        profile.preview(new org.json.JSONObject().put(PackDesign.KEY,item.payload.toString()));
                        scan.invoke(activity);
                    } catch (Exception error) {throw new AssertionError(error);}
                });
                waitForIdleSync();
                android.os.SystemClock.sleep(4900);
                check(PackDesign.selected(profile)!=null,"artwork active in preview");
                check(sourceSettings.equals(new Profile(c).json()),"pack preview preserves settings");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"pack preview preserves layout");
            } finally {runOnMainSync(activity::finish);waitForIdleSync();}
            return;
        }
        if ("extcatalog".equals(screen) || "extrepair".equals(screen) || "extart".equals(screen)) {
            try {
                android.os.SystemClock.sleep(700);
                new ExtensionTrial(c,activity).run("extrepair".equals(screen));
                check(sourceSettings.equals(new Profile(c).json()),"extension manager leaves saved settings intact");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"extension manager leaves layout intact");
            } finally {
                runOnMainSync(activity::finish);
                waitForIdleSync();
            }
            return;
        }
        if (Arrays.asList("colors","swatches","palette").contains(screen)) {
            try {
                android.os.SystemClock.sleep(800);
                java.lang.reflect.Field field=MainActivity.class.getDeclaredField("profile");
                java.lang.reflect.Field paletteField=MainActivity.class.getDeclaredField("palette");
                java.lang.reflect.Method draw=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
                java.lang.reflect.Method open=MainActivity.class.getDeclaredMethod("colors");
                field.setAccessible(true); draw.setAccessible(true); open.setAccessible(true); paletteField.setAccessible(true);
                Profile profile=(Profile)field.get(activity);
                runOnMainSync(()->{
                    try {
                        if ("palette".equals(screen)) {
                            profile.preview(new org.json.JSONObject().put("accentMode","wall").put("wallpaper","tideline")
                                    .put("surfaceHex","#3E2649").put("focusHex","#FAB771").put("focusWidth","bold")
                                    .put("textHex","#FFEBDA").put("lucentNightWallpaper",false).put("lucentRotation","off"));
                            draw.invoke(activity,"home","nav:home");
                        } else open.invoke(activity);
                    } catch (Exception failed) { throw new AssertionError(failed); }
                });
                waitForIdleSync();
                if ("swatches".equals(screen)) {
                    check(!activity.hasWindowFocus(),"editor available");
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                    waitForIdleSync();
                }
                android.os.SystemClock.sleep(3900);
                if ("palette".equals(screen)) {
                    LucentPalette palette=(LucentPalette)paletteField.get(activity);
                    check(palette!=null && palette.tint && palette.stroke>3,"rendered palette");
                    check(ThemePalette.contrast(palette.primary,palette.surface)>=4.5,"text contrast");
                    check(ThemePalette.contrast(palette.focus,palette.surface)>=3,"focus contrast");
                } else {
                    if ("swatches".equals(screen)) {
                        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN);
                        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
                        waitForIdleSync();
                        check("custom".equals(profile.get("accentMode","base")),"swatch selection applies to draft");
                    }
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                    waitForIdleSync();
                    check(profile.get("accentMode","base").equals(new Profile(c).get("accentMode","base")),"cancel clears draft");
                }
                check(sourceSettings.equals(new Profile(c).json()),"colors leave saved settings intact");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"colors leave layout intact");
            } finally {
                runOnMainSync(activity::finish);
                waitForIdleSync();
            }
            return;
        }
        if ("photos".equals(screen) || "photohome".equals(screen)) {
            try {
                PhotoLibrary library=new PhotoLibrary(c);
                check(!library.scope.isEmpty() && library.readable(),"disposable gallery available");
                if (library.count()==0) {
                    String album=library.createAlbum("he".equals(language)?"נופים":"Landscapes");
                    check(album!=null,"created album");
                    for (int art:new int[]{R.drawable.lucent_tideline,R.drawable.lucent_porcelain}) {
                        String id=library.newPhotoId();
                        check(id!=null,"reserve photo");
                        writePhoto(c,library.file(id),art);
                        String label=art==R.drawable.lucent_tideline?("he".equals(language)?"קו גאות":"Tideline"):
                                ("he".equals(language)?"חרסינה":"Porcelain");
                        check(library.addPhoto(id,label,album),"publish to gallery");
                        if (art==R.drawable.lucent_tideline) check(library.favoritePhoto(id,true),"favorite photo");
                    }
                }
                check(library.photos(null).size()==2 && library.favorites().size()==1,"saved album and favorite");
                String selected=library.favorites().get(0).id;
                android.os.SystemClock.sleep(850);
                java.lang.reflect.Field field=MainActivity.class.getDeclaredField("profile");
                java.lang.reflect.Field image=MainActivity.class.getDeclaredField("collectionImage");
                java.lang.reflect.Method draw=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
                java.lang.reflect.Method open=MainActivity.class.getDeclaredMethod("gallery");
                field.setAccessible(true); draw.setAccessible(true); open.setAccessible(true); image.setAccessible(true);
                Profile profile=(Profile)field.get(activity);
                runOnMainSync(()->{
                    try {
                        if ("photos".equals(screen)) open.invoke(activity);
                        else {
                            profile.preview(new org.json.JSONObject().put("wallpaper","gallery").put("wallSelected",selected)
                                    .put("lucentNightWallpaper",false).put("wallMotion","off").put("lucentRotation","off"));
                            draw.invoke(activity,"home","nav:home");
                        }
                    } catch (Exception failed) { throw new AssertionError(failed); }
                });
                waitForIdleSync();
                android.os.SystemClock.sleep(4000);
                if ("photohome".equals(screen)) check(image.get(activity)!=null,"selected full size photo decoded");
                else {
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN);
                    waitForIdleSync();
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
                }
                check(sourceSettings.equals(new Profile(c).json()),"photo preview leaves settings intact");
                check(sourceLayout.equals(new HomeLayouts(c).activeName()),"photo preview leaves layout intact");
            } finally {
                runOnMainSync(activity::finish);
                waitForIdleSync();
            }
            return;
        }
        if ("motion".equals(screen)) {
            String scope=LocalSpaces.suffix(c);
            java.io.File video=VideoStorage.file(c,scope);
            check(!scope.isEmpty() && !video.exists(),"empty lab clip slot");
            try {
                try (java.io.InputStream input=c.getAssets().open("gradient.mp4")) {
                    VideoStorage.importVideo(c,scope,input,VideoWallpaper::valid);
                }
                check(VideoWallpaper.valid(video),"accepted silent MP4");
                android.os.SystemClock.sleep(800);
                java.lang.reflect.Field profileField=MainActivity.class.getDeclaredField("profile");
                java.lang.reflect.Field moving=MainActivity.class.getDeclaredField("movingWallpaper");
                java.lang.reflect.Method draw=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
                profileField.setAccessible(true); moving.setAccessible(true); draw.setAccessible(true);
                Profile profile=(Profile)profileField.get(activity);
                java.util.concurrent.atomic.AtomicReference<VideoWallpaper> layer=new java.util.concurrent.atomic.AtomicReference<>();
                runOnMainSync(()->{
                    try {
                        profile.preview(new org.json.JSONObject().put("wallMotion","video").put("reduceMotion",true));
                        draw.invoke(activity,"home","nav:home");
                        check(moving.get(activity)==null,"reduced motion uses still background");
                        profile.preview(new org.json.JSONObject().put("wallMotion","video").put("reduceMotion",false));
                        draw.invoke(activity,"home","nav:home");
                        layer.set((VideoWallpaper)moving.get(activity));
                    } catch (Exception failed) { throw new AssertionError(failed); }
                });
                waitForIdleSync();
                check(layer.get()!=null,"video allowed under device policy");
                android.os.SystemClock.sleep(4700);
                java.util.concurrent.atomic.AtomicBoolean visible=new java.util.concurrent.atomic.AtomicBoolean();
                runOnMainSync(()->{
                    visible.set(layer.get().getAlpha()>.99f);
                    layer.get().setVisibility(android.view.View.GONE);
                });
                waitForIdleSync();
                check(visible.get(),"first frame");
                check(layer.get().getAlpha()==0f,"static fallback when hidden");
                runOnMainSync(()->layer.get().setVisibility(android.view.View.VISIBLE));
                android.os.SystemClock.sleep(2000);
                check(layer.get().getAlpha()>.99f,"resume when visible");
                runOnMainSync(()->activity.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW));
                waitForIdleSync();
                check(layer.get().getVisibility()==android.view.View.GONE && layer.get().getAlpha()==0f,"low memory fallback");
                check(sourceSettings.equals(new Profile(c).json()),"persistent settings preserved");
            } finally {
                runOnMainSync(activity::finish);
                waitForIdleSync();
                if (video.exists()) check(video.delete(),"remove test clip");
            }
            return;
        }
        if (Arrays.asList("universal","phonefocus","notices","switcher").contains(screen)) {
            android.os.SystemClock.sleep(1150);
            java.lang.reflect.Method render=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
            java.lang.reflect.Method key=MainActivity.class.getDeclaredMethod("dispatchPhoneKey",int.class);
            java.lang.reflect.Method switcher=MainActivity.class.getDeclaredMethod("showAppSwitcher");
            java.lang.reflect.Field targets=MainActivity.class.getDeclaredField("focusTargets");
            render.setAccessible(true);
            key.setAccessible(true);
            switcher.setAccessible(true);
            targets.setAccessible(true);
            java.util.concurrent.atomic.AtomicBoolean worked=new java.util.concurrent.atomic.AtomicBoolean();
            runOnMainSync(()->{
                try {
                    if ("phonefocus".equals(screen)) {
                        java.util.Map<?,?> items=(java.util.Map<?,?>)targets.get(activity);
                        android.view.View home=(android.view.View)items.get("nav:home");
                        if (home==null || !home.requestFocus()) return;
                        key.invoke(activity,"he".equals(language)?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT);
                        worked.set(activity.getCurrentFocus()!=home && activity.getCurrentFocus()!=null);
                    } else if ("universal".equals(screen)) {
                        render.invoke(activity,"search","first:query");
                        java.util.Map<?,?> items=(java.util.Map<?,?>)targets.get(activity);
                        android.widget.EditText search=(android.widget.EditText)items.get("first:query");
                        search.setText("he".equals(language)?"מרחב":"Space");
                        worked.set(items.containsKey("search:personal:0"));
                    } else {
                        if ("notices".equals(screen)) render.invoke(activity,"notifications","notice:history");
                        else switcher.invoke(activity);
                        worked.set(true);
                    }
                } catch (Exception error) { throw new AssertionError(error); }
            });
            waitForIdleSync();
            android.os.SystemClock.sleep(5700);
            runOnMainSync(activity::finish);
            check(worked.get(),"discovery navigation");
            check(sourceLayout.equals(new HomeLayouts(c).activeName()),"discovery preserves layout");
            check(sourceSettings.equals(new Profile(c).json()),"discovery preserves settings");
            return;
        }
        if ("smart".equals(screen) || "librarysort".equals(screen)) {
            android.os.SystemClock.sleep(950);
            boolean smart="smart".equals(screen);
            java.lang.reflect.Method method=smart?MainActivity.class.getDeclaredMethod("chooseSmartRule",String.class)
                    :MainActivity.class.getDeclaredMethod("librarySort");
            method.setAccessible(true);
            runOnMainSync(()->{
                try {
                    if (smart) method.invoke(activity,"Library");
                    else method.invoke(activity);
                } catch (Exception failed) { throw new AssertionError(failed); }
            });
            waitForIdleSync();
            check(activity.getWindow()!=null,"live lab screen");
            android.os.SystemClock.sleep(5700);
            check(sourceLayout.equals(new HomeLayouts(c).activeName()),"library menu preserves layout");
            check(sourceSettings.equals(new Profile(c).json()),"library menu preserves profile");
            runOnMainSync(activity::finish);
            return;
        }
        if (screen.equals("controls") || screen.equals("controlpicker")) {
            java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod(
                    screen.equals("controls") ? "showControlCenter" : "editControlTiles");
            method.setAccessible(true);
            runOnMainSync(() -> {
                try { method.invoke(activity); } catch (Exception failed) { throw new AssertionError(failed); }
            });
            waitForIdleSync();
            android.os.SystemClock.sleep(6500);
            check(sourceLayout.equals(new HomeLayouts(c).activeName()),"panel preserves layout");
            check(sourceSettings.equals(new Profile(c).json()),"panel preserves settings");
            runOnMainSync(activity::finish);
            return;
        }
        if (Arrays.asList("catalog","actions","tiles","tileopen").contains(screen)) {
            java.lang.reflect.Method edit=MainActivity.class.getDeclaredMethod("beginHomeEdit");
            java.lang.reflect.Method gallery=MainActivity.class.getDeclaredMethod("choosePersonalWidgets",String.class);
            java.lang.reflect.Method render=MainActivity.class.getDeclaredMethod("render",String.class,String.class);
            java.lang.reflect.Field preview=MainActivity.class.getDeclaredField("layoutPreview");
            edit.setAccessible(true); gallery.setAccessible(true); render.setAccessible(true); preview.setAccessible(true);
            runOnMainSync(() -> {
                try {
                    if ("tiles".equals(screen) || "tileopen".equals(screen)) {
                        HomeLayouts.Layout layout = new HomeLayouts.Layout();
                        String[] keys = {"spaces","routines","controls","cpu","server","sensor","music","photos","storage"};
                        for (int i=0;i<keys.length;i++) {
                            layout.modules.add(keys[i]);
                            layout.cells.put(keys[i],new HomeGrid.Cell(i%3*6,i/3*2,6,2));
                        }
                        preview.set(activity,layout);
                        render.invoke(activity,"home","widget:spaces");
                    } else {
                        edit.invoke(activity);
                        gallery.invoke(activity,"catalog".equals(screen) ? "" : "actions");
                    }
                } catch (Exception failed) { throw new AssertionError(failed); }
            });
            waitForIdleSync();
            if ("tileopen".equals(screen)) {
                android.os.SystemClock.sleep(950);
                java.lang.reflect.Field targets=MainActivity.class.getDeclaredField("focusTargets");
                targets.setAccessible(true);
                java.util.concurrent.atomic.AtomicBoolean invoked = new java.util.concurrent.atomic.AtomicBoolean();
                runOnMainSync(() -> {
                    try {
                        android.view.View tile=(android.view.View)((java.util.Map<?,?>)targets.get(activity)).get("widget:spaces");
                        if (tile==null || !tile.requestFocus() || !tile.hasFocus()) return;
                        int ok=android.view.KeyEvent.KEYCODE_DPAD_CENTER;
                        tile.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,ok));
                        invoked.set(tile.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,ok)));
                    } catch (ReflectiveOperationException failed) { throw new AssertionError(failed); }
                });
                waitForIdleSync();
                check(invoked.get(),"Space widget D-pad select");
            }
            android.os.SystemClock.sleep(6500);
            check(sourceLayout.equals(new HomeLayouts(c).activeName()),"preview cannot change saved layout");
            check(sourceSettings.equals(new Profile(c).json()),"preview cannot change settings");
            runOnMainSync(activity::finish);
            return;
        }
        if ("profile".equals(screen) || "restore".equals(screen)) {
            ProfileBackups copies = new ProfileBackups(c);
            String current = LocalProfiles.current(c);
            String original = new Profile(c).json();
            copies.save();
            byte[] data = copies.read(copies.list().get(0));
            ProfileArchive.Preview preview = ProfileArchive.inspect(data);
            check(preview.sourceName.equals(current) && preview.spaceCount>=2,"profile preview");
            if ("restore".equals(screen)) {
                check(!LocalProfiles.names(c).contains("Recovered"),"disposable restore already exists");
                int id = ProfileArchive.importAsNew(c,data,"Recovered");
                check(id>0 && current.equals(LocalProfiles.current(c)),"original stays active");
                check(original.equals(new Profile(c).json()),"original data retained");
                check(LocalProfiles.select(c,"Recovered",false),"activate restored profile");
                try {
                    check(new LocalSpaces(c).names().contains("Library"),"restored Space");
                    check(language.equals(new Profile(c).get("language","")),"restored language");
                    for (RoutineEngine.Rule rule : new RoutineEngine(c).rules()) check(!rule.enabled,"safe restore");
                    check(new LocalSpaces(c).select("Library"),"select recovered Space");
                    HomeLayouts.Layout layout = new HomeLayouts(c).active();
                    check(layout != null && "Studio".equals(layout.titles.get("date")),"recovered widget");
                } finally { check(LocalProfiles.select(c,current,false),"return to source profile"); }
            }
        }
        boolean template = "template".equals(screen);
        int before = new RoutineEngine(c).rules().size();
        ExtensionRegistry registry = new ExtensionRegistry(c);
        if (template) {
            for (ExtensionRegistry.Package sample : ExtensionExamples.all()) if ("routine".equals(sample.type)) {
                if (registry.list().isEmpty()) check(registry.install(sample),"install scene");
                if (!registry.list().get(0).enabled) check(registry.enable(sample.id,true),"enable scene");
            }
            RoutineEngine.Rule draft = ExtensionRegistry.routineTemplate(registry.list().get(0),"he".equals(language));
            check(!draft.enabled && draft.manual && draft.steps().size()==2,"manual disabled draft");
            java.lang.reflect.Field hostField = MainActivity.class.getDeclaredField("routineHost");
            hostField.setAccessible(true);
            RoutineEditor.Host host = (RoutineEditor.Host)hostField.get(activity);
            java.util.concurrent.atomic.AtomicReference<String> visible = new java.util.concurrent.atomic.AtomicReference<>();
            for (int i=0; i<50 && visible.get()==null; i++) {
                android.os.SystemClock.sleep(100);
                runOnMainSync(() -> {
                    java.util.Map<String,String> apps = host.apps();
                    if (!apps.isEmpty()) visible.set(apps.keySet().iterator().next());
                });
            }
            check(visible.get()!=null,"app discovery");
            runOnMainSync(() -> {
                String id = visible.get();
                check(!host.canApply(RoutineEngine.Action.OPEN_APP,id),"no automatic opens");
                check(host.apply(RoutineEngine.Action.CONTROL_SHORTCUT,id),"prioritize shortcut");
                check(id.equals(new Profile(c).list("lucentControlApps").get(0)),"saved shortcut");
            });
        }
        java.lang.reflect.Method open=template ? MainActivity.class.getDeclaredMethod("applyExtension",ExtensionRegistry.Package.class)
                : ("profile".equals(screen) || "restore".equals(screen)) ? MainActivity.class.getDeclaredMethod("profileBackups")
                : "sensor".equals(screen) ? MainActivity.class.getDeclaredMethod("homeAssistant")
                : "folders".equals(screen)
                ?MainActivity.class.getDeclaredMethod("openFolder",String.class)
                :MainActivity.class.getDeclaredMethod("slideshow".equals(screen)?"showAmbient":"spacePicker");
        open.setAccessible(true);
        runOnMainSync(() -> {
            try {
                if (template) open.invoke(activity,registry.list().get(0));
                else if ("folders".equals(screen)) open.invoke(activity,"Library");
                else open.invoke(activity);
            } catch (Exception invalid) { throw new AssertionError(invalid); }
        });
        waitForIdleSync();
        android.os.SystemClock.sleep(500);
        if ("gallery".equals(screen)) sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN);
        android.os.SystemClock.sleep("slideshow".equals(screen)?22000:6500);
        if (template) {
            check(new RoutineEngine(c).rules().size()==before,"review writes nothing");
            for (int i=0;i<6;i++) sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN);
            sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
            waitForIdleSync();
            RoutineEngine updated = new RoutineEngine(c);
            check(updated.rules().size()==before+1,"reviewed scene saved");
            RoutineEngine.Rule added = updated.rules().get(before);
            check(!added.enabled && added.manual && added.steps().size()==2,"saved disabled");
            check(updated.remove(added.id),"remove disposable scene");
            check(registry.remove(registry.list().get(0).id),"remove example");
        }
        check(new LocalSpaces(c).currentId()==0,"focus must not select");
        runOnMainSync(activity::finish);
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        try {
            Context c = getTargetContext();
            check("com.almog.nocturnetv.lab".equals(c.getPackageName()),"test package only");
            check("en".equals(language) || "he".equals(language),"language");
            if ("pincheck".equals(screen)) {
                String scope=LocalProfiles.suffix(c);
                check(!scope.isEmpty() && !ProfileAccess.protectedProfile(c,scope),"disposable test profile");
                String pin=Integer.toString(100000+new java.security.SecureRandom().nextInt(900000));
                check(ProfileAccess.create(c,scope,pin),"set test PIN");
                try {
                    check(ProfileAccess.protectedProfile(c,scope),"protected");
                    check(!ProfileShield.phoneSelectable(c,LocalProfiles.current(c)),"phone blocked");
                    check(!ProfileAccess.verify(c,scope,"0000"),"reject mismatch");
                    check(ProfileAccess.verify(c,scope,pin),"local verification");
                } finally {
                    check(ProfileAccess.remove(c,scope,pin),"remove test PIN");
                }
                check(!ProfileAccess.protectedProfile(c,scope),"restored lab state");
                report.putString("stream","PASS isolated profile PIN lifecycle");
                finish(-1,report);
                return;
            }
            if ("banner".equals(screen)) {
                String id="lab.disposable.banner";
                String initial=PhoneAppArtwork.revision(c,id);
                java.io.File temp=java.io.File.createTempFile("art-trial-",".jpg",c.getFilesDir());
                try {
                    writePhoto(c,temp,R.drawable.lucent_porcelain);
                    byte[] data=java.nio.file.Files.readAllBytes(temp.toPath());
                    byte[] before=PhoneAppArtwork.prepare(android.util.Base64.encodeToString(data,android.util.Base64.NO_WRAP));
                    writePhoto(c,temp,R.drawable.lucent_tideline);
                    byte[] next=PhoneAppArtwork.prepare(android.util.Base64.encodeToString(
                            java.nio.file.Files.readAllBytes(temp.toPath()),android.util.Base64.NO_WRAP));
                    check(!Arrays.equals(before,next),"distinct app banners");
                    PhoneAppArtwork.save(c,id,initial,before);
                    String revision=PhoneAppArtwork.revision(c,id);
                    PhoneAppArtwork.save(c,id,revision,next);
                    try {
                        PhoneAppArtwork.save(c,id,revision,before);
                        throw new AssertionError("stale banner accepted");
                    } catch (java.io.IOException correct) { check(true,"blocked stale banner"); }
                    check(Arrays.equals(next,java.nio.file.Files.readAllBytes(LocalArtwork.appArtwork(c,id).toPath())),"newer banner intact");
                    try {
                        PhoneAppArtwork.prepare("dGVzdA==");
                        throw new AssertionError("non-image accepted");
                    } catch (java.io.IOException correct) { check(true,"blocked invalid payload"); }
                    check(LocalArtwork.customApp(c,id)!=null,"visible JPEG");
                } finally { temp.delete(); }
                report.putString("stream","PASS isolated JPEG decode, replace, stale rejection and reload");
                finish(-1,report);
                return;
            }
            if ("artwork".equals(screen)) {
                check(!LocalProfiles.suffix(c).isEmpty(),"lab trial required");
                ArtworkRecovery photos=new ArtworkRecovery(c);
                java.io.File image=new java.io.File(c.getFilesDir(),"phone-wallpaper"+LocalSpaces.suffix(c)+".jpg");
                ArtworkRecovery.Decoder decoder=file -> LocalArtwork.load(file,128)!=null;
                writePhoto(c,image,R.drawable.lucent_stillwater);
                byte[] first=java.nio.file.Files.readAllBytes(image.toPath());
                photos.save(decoder);
                writePhoto(c,image,R.drawable.lucent_porcelain);
                byte[] second=java.nio.file.Files.readAllBytes(image.toPath());
                check(!Arrays.equals(first,second),"distinct JPEGs");
                photos.restore(photos.list(false).get(0),decoder);
                check(Arrays.equals(first,java.nio.file.Files.readAllBytes(image.toPath())),"image recovery");
                photos.restore(photos.list(true).get(0),decoder);
                check(Arrays.equals(second,java.nio.file.Files.readAllBytes(image.toPath())),"image undo");
                report.putString("stream","PASS private JPEG backup, restore and undo");
                finish(-1,report);
                return;
            }
            if (Arrays.asList("gallery","folders","slideshow","sensor","template","profile","restore","catalog","actions","tiles","tileopen","controls","controlpicker","private","guest","librarysort","smart","universal","phonefocus","notices","switcher","motion","photos","photohome","colors","swatches","palette","extcatalog","extrepair","extart","packhome","drawer","drawerhome","drawerbottom","drawertop","draweredit","drawerpage","drawertools","drawertall","moviecycle","linkfix","modulefix","crop","foldericons","photoarchive","ambientgrid","ambientcolumn","ambientgallery","ambientmusic","ambienttools").contains(screen)) {
                showGallery(c);
                report.putString("stream","PASS " + screen + " " + language);
                finish(-1,report);
                return;
            }
            check(screen.isEmpty(),"unknown lab scenario");
            // Earlier interrupted runs can leave isolated Space files behind. Avoid an occupied slot.
            while (LocalProfiles.names(c).size() < 8 && c.getSharedPreferences("lucent_spaces_p"
                    + LocalProfiles.names(c).size(),0).contains("spaces")) {
                check(LocalProfiles.select(c,"Prior " + LocalProfiles.names(c).size(),true),"reserve existing slot");
            }
            String before = c.getSharedPreferences("lucent_local_profiles",0).getAll().toString();
            String name = "Trial " + LocalProfiles.names(c).size();
            check(LocalProfiles.select(c,name,true),"profile creation");
            report.putString("profiles",before + " -> " + c.getSharedPreferences("lucent_local_profiles",0).getAll());
            check(name.equals(LocalProfiles.current(c)), "profile mismatch " + report.getString("profiles"));
            Profile profile = new Profile(c);
            profile.set("language",language);
            profile.set("lucentIsland",true);
            profile.set("lucentIslandPrivacy",true);
            profile.set("wallpaper","aurora");
            LocalSpaces spaces = new LocalSpaces(c);
            check(spaces.create("Studio",SpacePreset.MINIMAL),"Space preset " + LocalProfiles.suffix(c) + " " + LocalSpaces.suffix(c) + " " + spaces.names() + " " + report.getString("profiles"));
            check(spaces.rename("Library"),"rename " + LocalProfiles.suffix(c) + " " + LocalSpaces.suffix(c)
                    + " index=" + c.getSharedPreferences("lucent_spaces"+LocalProfiles.suffix(c),0).getAll()
                    + " profiles=" + c.getSharedPreferences("lucent_local_profiles",0).getAll());
            check(spaces.select(0) && spaces.select("Library"),"switch");
            HomeLayouts.Layout layout = new HomeLayouts(c).active();
            check(layout != null && layout.modules.contains("date"),"widget preset " + LocalSpaces.suffix(c)
                    + " selected=" + new HomeLayouts(c).activeName() + " raw="
                    + c.getSharedPreferences("nocturne_layouts"+LocalSpaces.suffix(c),0).getString("layouts","missing"));
            layout.titles.put("date","Studio");
            layout.stacks.put("date", Arrays.asList("clock","system"));
            check(new HomeLayouts(c).save("Saved",layout,false),"widget configuration");
            check(spaces.archiveCurrent() && spaces.currentId() == 0,"archive");
            check("aurora".equals(new Profile(c).get("wallpaper","")),"isolation");
            check(spaces.restore("Library") && spaces.select("Library"),"restore Space");
            layout = new HomeLayouts(c).active();
            check("Studio".equals(layout.titles.get("date")) && layout.stacks.get("date").size()==2,"widget reload");
            check(spaces.select(0),"original Space");

            ExtensionRegistry registry = new ExtensionRegistry(c);
            ExtensionRegistry.Package sample = ExtensionExamples.all().get(0);
            check(registry.install(sample) && registry.enable(sample.id,true),"extension activation");
            ExtensionRegistry.Package installed = new ExtensionRegistry(c).list().get(0);
            check(installed.enabled,"activation persistence");
            profile.applyAppearance(installed.payload);
            check("violet".equals(new Profile(c).get("theme","")),"apply theme");
            check(registry.install(ExtensionExamples.updateFor(installed)),"extension upgrade");
            check(registry.list().get(0).version == 2 && registry.list().get(0).enabled,"version and state");
            check(registry.rollback(sample.id,2) && registry.list().get(0).version == 1,"rollback");
            check(registry.enable(sample.id,false) && registry.remove(sample.id) && registry.list().isEmpty(),"remove");

            RoutineEngine engine = new RoutineEngine(c);
            RoutineEngine.Rule rule = new RoutineEngine.Rule();
            rule.name = "Gallery";
            rule.enabled = true;
            rule.action = RoutineEngine.Action.WALLPAPER;
            rule.value = "tideline";
            rule.additionalSteps.add(new RoutineEngine.Step(RoutineEngine.Action.AMBIENT,"glass"));
            check(engine.save(rule),"save routine");
            RecoveryStore backups = new RecoveryStore(c);
            check(backups.save("manual"),"checkpoint");
            RecoveryStore.Entry entry = backups.list().get(0);
            check(engine.run(rule.id,new RoutineEngine.Snapshot(ZonedDateTime.now(),0,false,true),
                    (action,value) -> { profile.set(action==RoutineEngine.Action.AMBIENT?"lucentAmbientStyle":"wallpaper",value); return true; }) == RoutineEngine.Result.APPLIED,"routine");
            check("tideline".equals(new Profile(c).get("wallpaper","")) && new RoutineEngine(c).history().size()==1,"action persisted");
            check("glass".equals(new Profile(c).get("lucentAmbientStyle","")),"scene second step");
            check(backups.restore(entry,0) && "dusk".equals(new Profile(c).get("wallpaper","")),"restore appearance");
            check(engine.remove(rule.id) && backups.inspect().previous.has(3),"previous rule");
            check(backups.restore(entry,3),"restore rules");
            RoutineEngine reload = new RoutineEngine(c);
            check(!reload.rules().get(0).enabled && reload.history().isEmpty(),"safe restore");
            check(reload.rules().get(0).steps().size()==2,"restore scene");
            report.putString("stream","PASS " + count + " device checks " + language);
            finish(-1,report);
        } catch (Throwable failure) {
            report.putString("stream",report.getString("profiles") + " FAIL after " + count + " checks " + android.util.Log.getStackTraceString(failure));
            finish(0,report);
        }
    }
}
