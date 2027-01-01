package cn.practice.light;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import org.json.JSONObject;

// 助手进程内的短期缓存。键只保存摘要，原图和 API 配置都不进入缓存。
final class StudyCache {
    private static final long TTL=300000L;
    private static final Handler handler=new Handler(Looper.getMainLooper());
    private static final LinkedHashMap<String,Item> entries=new LinkedHashMap<>();
    private static int generation;
    private final int start;
    private final String scope;

    private static final class Item {
        final String value;
        final long expires=SystemClock.elapsedRealtime()+TTL;
        Item(String value){this.value=value;}
    }
    private static final Runnable expire=new Runnable(){
        public void run(){
            synchronized(StudyCache.class){
                long now=SystemClock.elapsedRealtime();
                entries.values().removeIf(item->item.expires<=now);
                if(!entries.isEmpty())handler.postDelayed(this,Math.max(1,entries.values().iterator().next().expires-now));
            }
        }
    };
    static synchronized void clear(){
        generation++;
        entries.clear();
        handler.removeCallbacks(expire);
    }
    StudyCache(String caller,JSONObject settings) throws Exception {
        synchronized(StudyCache.class){start=generation;}
        scope=settings.optBoolean("smartCache",true) && caller!=null?
            digest(caller+"\n"+settings.toString(),null):null;
    }
    private static String digest(String text,byte[] bytes) throws Exception {
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        hash.update(text.getBytes(StandardCharsets.UTF_8));
        if(bytes!=null){hash.update((byte)0);hash.update(bytes);}
        return Base64.encodeToString(hash.digest(),Base64.NO_WRAP);
    }
    String key(String category,String text,byte[] image) throws Exception {
        return scope==null?null:scope+category+digest(text,image);
    }
    String get(String key){
        synchronized(StudyCache.class){
            if(key==null || start!=generation)return null;
            Item item=entries.get(key);
            return item==null || item.expires<=SystemClock.elapsedRealtime()?null:item.value;
        }
    }
    void put(String key,String value){
        synchronized(StudyCache.class){
            if(key==null || start!=generation || value==null || value.isEmpty() || value.length()>13000)return;
            entries.remove(key);
            if(entries.size()>=64)entries.remove(entries.keySet().iterator().next());
            entries.put(key,new Item(value));
            if(entries.size()==1){
                handler.removeCallbacks(expire);
                handler.postDelayed(expire,TTL);
            }
        }
    }
}
