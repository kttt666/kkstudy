package cn.practice.light;

import android.content.*;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Config {
    static final String[] EFFORT={"","none","minimal","low","medium","high","xhigh","max"};
    static final int[] TIME={15,30,60,120,300};
    static int timeout(JSONObject p){return TIME[p.optInt("timeout",2)];}
    static int mode(JSONObject p){return p.optInt("net",p.optBoolean("search")?2:0);}
    static String[] values(JSONObject p,int group) throws Exception {
        if(group==3) return new String[]{p.optString("f9").trim()};
        int start=group>0 && p.optBoolean("share"+group)?0:group*3;
        String url=p.optString("f"+start).trim();
        String model=p.optString("f"+(group*3+2)).trim();
        if(!url.isEmpty() && (!p.optBoolean("custom"+group) || start!=group*3)){
            if(group==2 && Provider.qwenAudio(model))url=Models.qwenEndpoint(url);
            else url=Models.endpoint(url,group==2?"audio/transcriptions":"chat/completions");
        }
        return new String[]{url,p.optString("f"+(start+1)).trim(),model,
            group==0?EFFORT[p.optInt("effort",0)]:""};
    }
    static boolean ready(JSONObject p,int group) {
        try {
            if(!Provider.issue(p,group,false).isEmpty())return false;
            String[] v=values(p,group);
            return group==3?!v[0].isEmpty():v[0].startsWith("https://")&&!v[1].isEmpty()&&!v[2].isEmpty();
        } catch(Exception e){return false;}
    }
    static String now(){return new SimpleDateFormat("MM-dd HH:mm:ss",Locale.CHINA).format(new Date());}
    static synchronized void record(Context c,String stage,long ms) {
        SharedPreferences log=c.getSharedPreferences("stats",0);
        String old=log.getString("rows","");
        String[] lines=old.split("\n");
        StringBuilder out=new StringBuilder(now()+"  "+stage+(ms<0?"":"  ·  "+ms+" 毫秒"));
        for(int i=0;i<Math.min(79,lines.length);i++) if(!lines[i].isEmpty()) out.append("\n").append(lines[i]);
        log.edit().putString("rows",out.toString()).apply();
    }
}

