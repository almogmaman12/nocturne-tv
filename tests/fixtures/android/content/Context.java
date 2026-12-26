package android.content;
import java.util.HashMap;
public final class Context {
    public static final int MODE_PRIVATE=0;
    private final java.io.File files = new java.io.File("build/space-fixtures",java.util.UUID.randomUUID().toString());
    public java.io.File getFilesDir() { return files; }
    public java.io.File getExternalFilesDir(String key) { throw new UnsupportedOperationException(); }
    public ContentResolver getContentResolver() { throw new UnsupportedOperationException(); }
    private final HashMap<String,SharedPreferences> stores = new HashMap<>();
    public SharedPreferences getSharedPreferences(String name,int mode) {
        return stores.computeIfAbsent(name,n->new SharedPreferences());
    }
    public boolean deleteSharedPreferences(String name) { return stores.remove(name) != null; }
}
