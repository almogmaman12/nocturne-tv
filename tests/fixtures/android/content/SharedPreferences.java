package android.content;
import java.util.*;
public final class SharedPreferences {
    private final Map<String,Object> data=new HashMap<>();
    private boolean failNextCommit;
    public void failNextCommit(){failNextCommit=true;}
    public Map<String,?> getAll(){return new HashMap<>(data);}
    public boolean contains(String key) {return data.containsKey(key);}
    public String getString(String key,String fallback){return (String)data.getOrDefault(key,fallback);}
    public long getLong(String k,long fallback){return (long)data.getOrDefault(k,fallback);}
    public int getInt(String key,int fallback){return (int)data.getOrDefault(key,fallback);}
    public boolean getBoolean(String key,boolean fallback){return (boolean)data.getOrDefault(key,fallback);}
    public Editor edit(){return new Editor();}
    public class Editor {
        final Map<String,Object> delta=new HashMap<>();
        public Editor putString(String k,String v){delta.put(k,v);return this;}
        public Editor putLong(String k,long v){delta.put(k,v);return this;}
        public Editor putInt(String k,int v){delta.put(k,v);return this;}
        public Editor putBoolean(String k,boolean v){delta.put(k,v);return this;}
        public Editor remove(String k){delta.remove(k);data.remove(k);return this;}
        public boolean commit(){
            apply();
            boolean success=!failNextCommit;
            failNextCommit=false;
            return success;
        }
        public void apply(){data.putAll(delta);}
    }
}
