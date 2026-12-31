package cn.practice.light;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;

final class DebugPanel {
    static boolean enabled;
    static void ready(Activity host){
        if(!enabled || last.get()!=null || host==null || !host.hasWindowFocus())return;
        DebugPanel tip=new DebugPanel(host);
        tip.update("就绪 · 按音量下键","识别到练习页。按音量下键后显示读题、模型响应和填写结果。");
        if(tip.toggle!=null)tip.toggle.performClick();
    }
    private static WeakReference<DebugPanel> last=new WeakReference<>(null);
    private final Activity page;
    private final float density;
    private LinearLayout box;
    private TextView title,body,toggle,cancel;
    private ScrollView content;
    private boolean closed;
    DebugPanel(Activity host){
        clear();page=host;density=host.getResources().getDisplayMetrics().density;
        last=new WeakReference<>(this);
    }
    static void clear(){
        DebugPanel old=last.get();last.clear();if(old!=null)old.dismiss();
    }
    private int dp(int n){return Math.round(n*density);}
    private TextView label(int size,int color){
        TextView view=new TextView(page);view.setTextSize(size);view.setTextColor(color);return view;
    }
    private void dismiss(){
        closed=true;
        if(body!=null)body.setText("");
        if(box!=null && box.getParent() instanceof ViewGroup)((ViewGroup)box.getParent()).removeView(box);
    }
    private void create(){
        box=new LinearLayout(page);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12),dp(3),dp(6),dp(6));box.setElevation(dp(7));
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xf51a2540);bg.setCornerRadius(dp(16));box.setBackground(bg);
        LinearLayout header=new LinearLayout(page);header.setGravity(Gravity.CENTER_VERTICAL);box.addView(header,-1,-2);
        title=label(13,0xffa9dcff);title.setMaxLines(2);title.setGravity(Gravity.CENTER_VERTICAL);title.setMinHeight(dp(40));
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        cancel=label(13,0xffffb2a9);cancel.setText("取消");cancel.setGravity(Gravity.CENTER);
        cancel.setVisibility(View.GONE);header.addView(cancel,dp(45),dp(40));
        toggle=label(13,Color.WHITE);toggle.setText("收起");toggle.setGravity(Gravity.CENTER);
        header.addView(toggle,dp(46),dp(40));
        TextView close=label(22,Color.WHITE);close.setText("×");close.setGravity(Gravity.CENTER);
        close.setContentDescription("关闭本次调试面板");header.addView(close,dp(36),dp(40));
        content=new ScrollView(page);body=label(13,Color.WHITE);body.setLineSpacing(dp(2),1);
        body.setPadding(0,0,dp(6),dp(6));content.addView(body);
        box.addView(content,-1,Math.min(dp(144),page.getResources().getDisplayMetrics().heightPixels/4));
        View.OnClickListener fold=v->{
            boolean open=content.getVisibility()==View.VISIBLE;
            content.setVisibility(open?View.GONE:View.VISIBLE);toggle.setText(open?"展开":"收起");
        };
        title.setOnClickListener(fold);toggle.setOnClickListener(fold);close.setOnClickListener(v->dismiss());
        int width=Math.min(dp(345),page.getResources().getDisplayMetrics().widthPixels-dp(24));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(width,-2,Gravity.END|Gravity.TOP);
        params.topMargin=dp(76);params.rightMargin=dp(12);
        page.addContentView(box,params);
        android.util.Log.i("PracticeCheck","调试面板已挂载");
    }
    void progress(String name,Runnable stop){
        if(closed||box==null||page.isDestroyed()||page.isFinishing())return;
        title.setText("调试  ·  "+name);
        cancel.setVisibility(stop==null?View.GONE:View.VISIBLE);
        cancel.setOnClickListener(stop==null?null:v->stop.run());
    }
    boolean isClosed(){return closed;}
    void update(String name,String details){
        if(closed||page.isDestroyed()||page.isFinishing())return;
        try {
            if(box==null)create();
            title.setText("调试  ·  "+name);body.setText(details);
            if(details.contains("模型响应"))android.util.Log.i("PracticeCheck","已刷新模型响应");
            content.post(()->content.fullScroll(View.FOCUS_DOWN));
        }catch(Throwable error){android.util.Log.w("PracticeCheck","面板异常 "+error.getClass().getSimpleName());dismiss();}
    }
}



