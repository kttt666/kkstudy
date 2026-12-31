package cn.practice.light;

import android.content.Context;
import android.os.*;
import org.json.JSONObject;

// 只在助手进程中保留最近一轮，不持久化模型返回的文本。
final class SessionTrace {
    private static final ThreadLocal<SessionTrace> owner=new ThreadLocal<>();
    private static SessionTrace latest;
    private final long start=SystemClock.elapsedRealtime();
    private final StringBuilder lines=new StringBuilder();
    private ResultReceiver target;
    private String[] secrets={};
    private final ResultReceiver ack=new ResultReceiver(new Handler(Looper.getMainLooper())){
        protected void onReceiveResult(int code,Bundle data){
            synchronized(SessionTrace.class){
                if(latest==SessionTrace.this)
                    add(code==1?"页面已确认填写":code==2?"已点击选项，请核对页面":"页面未确认填写，请检查",false);
            }
        }
    };
    // 跨进程只传系统 ResultReceiver，避免接收端尝试加载助手内部匿名类。
    static ResultReceiver systemReceiver(ResultReceiver local){
        Parcel parcel=Parcel.obtain();
        try{
            local.writeToParcel(parcel,0);
            parcel.setDataPosition(0);
            return ResultReceiver.CREATOR.createFromParcel(parcel);
        }finally{parcel.recycle();}
    }
    static synchronized void begin(Context c,ResultReceiver target,String summary){
        if(!c.getSharedPreferences("display",0).getBoolean("debug",false))return;
        latest=new SessionTrace();
        owner.set(latest);latest.target=target;
        latest.add(summary,true);
    }
    static synchronized void config(JSONObject settings){
        if(latest==null||owner.get()!=latest)return;
        latest.secrets=new String[]{settings.optString("f1"),settings.optString("f4"),settings.optString("f7"),settings.optString("f9")};
    }
    static synchronized void step(String text){
        if(latest!=null && owner.get()==latest)latest.add(text,true);
    }
    static synchronized void end(){
        if(latest!=null && owner.get()==latest){latest.target=null;latest.secrets=new String[0];}
        owner.remove();
    }
    static synchronized void clear(){
        if(latest!=null){latest.target=null;latest.lines.setLength(0);latest.secrets=new String[0];}
        latest=null;
    }
    static synchronized String read(){return latest==null?"等待下一次练习请求":latest.lines.toString();}
    private void add(String text,boolean send){
        try {
            for(String key:secrets)if(!key.trim().isEmpty())text=text.replace(key.trim(),"[已隐藏]");
            text=text.replaceAll("(?i)(?:bearer\\s+|sk-)[A-Za-z0-9._~+/=-]+","[已隐藏]");
            if(text.length()>1800)text=text.substring(0,1800)+"…";
            long ms=SystemClock.elapsedRealtime()-start;
            if(lines.length()>0)lines.append("\n\n");
            lines.append(ms).append(" ms   ").append(text);
            if(send&&target!=null){
                Bundle data=new Bundle();data.putString("steps",lines.toString());
                data.putString("label",text.split("\n",2)[0]);if(text.startsWith("格式校验通过"))data.putParcelable("ack",systemReceiver(ack));
                target.send(42,data);
            }
        } catch(Exception ignored){}
    }
}


