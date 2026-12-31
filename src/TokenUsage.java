package cn.practice.light;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import org.json.JSONObject;

final class TokenUsage {
    long total, input, output, missing;
    boolean partial;

    private static long count(JSONObject usage,String key,String alternate){
        if(usage==null)return -1;
        Object value=usage.opt(key);
        if(value==null && alternate!=null)value=usage.opt(alternate);
        if(value==null)return -1;
        try{
            long number=Long.parseLong(value.toString());
            return number>=0 && number<=Integer.MAX_VALUE?number:-1;
        }catch(NumberFormatException invalid){return -1;}
    }

    void add(JSONObject usage){
        long sent=count(usage,"prompt_tokens","input_tokens");
        long received=count(usage,"completion_tokens","output_tokens");
        long reported=count(usage,"total_tokens",null);
        if(reported<0){
            if(sent<0 || received<0){missing++;return;}
            reported=sent+received;
        }
        total+=reported;
        if(sent<0 || received<0 || sent+received!=reported){
            partial=true;
            return;
        }
        input+=sent;
        output+=received;
    }

    private static String period(LocalDate date,int range){
        if(range==0)return date.toString();
        if(range==1)return java.time.YearMonth.from(date).toString();
        return "all";
    }

    private static TokenUsage load(SharedPreferences prefs,String key,String period){
        TokenUsage usage=new TokenUsage();
        if(period.equals(prefs.getString(key,""))){
            usage.total=prefs.getLong(key+"total",0);
            usage.input=prefs.getLong(key+"in",0);
            usage.output=prefs.getLong(key+"out",0);
            usage.partial=prefs.getBoolean(key+"partial",false);
            usage.missing=prefs.getLong(key+"missing",0);
        }
        return usage;
    }

    static synchronized TokenUsage read(Context context,int range){
        return load(context.getSharedPreferences("token_usage",0),"range"+range,period(LocalDate.now(),range));
    }

    // 同一进程内串行合并并发请求，按手机本地日期滚动保存三个区间。
    static synchronized void record(Context context,JSONObject response){
        try{
            SharedPreferences prefs=context.getSharedPreferences("token_usage",0);
            SharedPreferences.Editor edit=prefs.edit();
            LocalDate date=LocalDate.now();
            for(int range=0;range<3;range++){
                String key="range"+range;
                String stamp=period(date,range);
                TokenUsage usage=load(prefs,key,stamp);
                usage.add(response.optJSONObject("usage"));
                edit.putString(key,stamp).putLong(key+"total",usage.total)
                    .putLong(key+"in",usage.input).putLong(key+"out",usage.output)
                    .putBoolean(key+"partial",usage.partial).putLong(key+"missing",usage.missing);
            }
            edit.apply();
        }catch(RuntimeException error){
            android.util.Log.w("KKUsage","用量统计更新失败");
        }
    }
}
