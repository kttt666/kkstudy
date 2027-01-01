package cn.practice.light;

import android.app.Activity;
import android.view.KeyEvent;
import android.webkit.WebView;
import android.os.Handler;
import android.os.Looper;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class Entry implements IXposedHookLoadPackage {
    private boolean listening;
    private void registerStatus(Activity activity) {
        if(listening) return;
        android.content.Context app=activity.getApplicationContext();
        android.content.BroadcastReceiver receiver=new android.content.BroadcastReceiver(){
            public void onReceive(android.content.Context context,android.content.Intent intent) {
                try {
                    if("cn.practice.light.CLEAR_TRACE".equals(intent.getAction())){DebugPanel.enabled=false;DebugPanel.clear();return;}
                    if(intent.hasExtra("debug")){
                        DebugPanel.enabled=intent.getBooleanExtra("debug",false);
                        if(!DebugPanel.enabled)DebugPanel.clear();
                        else if(questionWeb!=null)DebugPanel.ready(viewer);
                    }
                    android.os.ResultReceiver reply=intent.getParcelableExtra("reply");
                    if((yiban || uCampus) && isOrderedBroadcast()){
                        if(viewer!=null)check.run();
                        setResultData((uCampus?"U校园":"易班")+(viewer==null?"未进入网页":lastStatus));
                    }
                    if(reply!=null)reply.send(37,null);
                } catch(Exception ignored) {}
            }
        };
        android.content.IntentFilter filter=new android.content.IntentFilter("cn.practice.light.CHECK");
        filter.addAction("cn.practice.light.CLEAR_TRACE");
        if(android.os.Build.VERSION.SDK_INT>=33) app.registerReceiver(receiver,filter,android.content.Context.RECEIVER_EXPORTED);
        else app.registerReceiver(receiver,filter);
        listening=true;
    }
    private Activity viewer;
    private WebView questionWeb;
    private boolean yiban;
    private boolean uCampus;
    private boolean generalApp;
    private String lastStatus="";
    private void report(String status){
        if(!lastStatus.equals(status)){
            lastStatus=status;
            android.util.Log.i("PracticeCheck",(uCampus?"U校园 ":yiban?"易班 ":"学习通 ")+status);
        }
    }
    private void openPractice(Activity page,WebView web){
        if(!yiban || practicePage.get()==web){
            new Practice(page,web).start();
            return;
        }
        String address=web.getUrl();
        web.evaluateJavascript("((read)=>read(undefined,null,true)===true || read(undefined,null,'general')===true)("+
            PageScript.CODE+")",ready->{
            if("true".equals(ready) && page==viewer && web.isShown() && address!=null && address.equals(web.getUrl()))
                confirmPractice(page,web,address);
        });
    }
    private void confirmPractice(Activity page,WebView web,String address){
        new android.app.AlertDialog.Builder(page)
            .setTitle("确认练习课群")
            .setMessage("当前页面直接恢复了题目。请确认这是日常练习课群。")
            .setNegativeButton("取消",null)
            .setPositiveButton("是练习课群",(dialog,which)->{
                if(page!=viewer || !web.isShown() || address==null || !address.equals(web.getUrl()))return;
                practicePage=new java.lang.ref.WeakReference<>(web);
                web.postDelayed(()->{
                    if(page==viewer && web.isShown() && address.equals(web.getUrl()))
                        new Practice(page,web).start();
                },350);
            }).show();
    }
    private java.lang.ref.WeakReference<WebView> practicePage=new java.lang.ref.WeakReference<>(null);
    private static final String YIBAN_CHECK="(function(){const t=document.body?.innerText||'';"+
        "if(t.includes('请完成安全验证'))return 'wait';"+
        "if(t.includes('考试须知'))return /这是练习课群|本课群为练习课群/.test(t)?'practice':'other';"+
        "return /单选题|多选题|判断题|填空题|简答题|单项选择|多项选择/.test(t)&&/上一题|下一题/.test(t)?'question':'wait';})()";
    private long downTime = -1;
    private Handler main;
    private boolean dedicated(android.net.Uri url) {
        String host=url.getHost();
        if(uCampus && "http".equals(url.getScheme()) && "127.0.0.1:8290".equals(url.getAuthority()))
            return "/app/explorationmobile/".equals(url.getPath());
        if(generalApp || !"https".equals(url.getScheme()) || host==null)return false;
        return uCampus?host.endsWith(".unipus.cn"):yiban?"exam.yooc.me".equals(host):host.endsWith(".chaoxing.com");
    }

    // 预检复用读题规则，只返回是否就绪。
    private static final String QUESTION = "("+PageScript.CODE+")()===true";

    // 预检只供调试面板和练习课群识别使用，按键时重新读取前台页面。
    private final Runnable check = new Runnable() {
        public void run() {
            scheduled=false;
            Activity page = viewer;
            if (page==null || page.isDestroyed() || page.isFinishing()) {
                viewer=null;
                questionWeb=null;
                return;
            }

            try {
                if (!page.hasWindowFocus()) return;
                WebView web = Practice.find(page.getWindow().getDecorView());
                if (web==null || web.getUrl()==null) {report("等待网页");questionWeb=null;return;}
                android.net.Uri url = android.net.Uri.parse(web.getUrl());
                if (!dedicated(url)) {
                    report("https".equals(url.getScheme())?"按键时通用识题":"暂不支持该页面协议");
                    questionWeb=null;
                    return;
                }
                String checkScript=uCampus?"("+PageScript.CODE+")(undefined,null,'ucampus')":yiban?YIBAN_CHECK:QUESTION;
                web.evaluateJavascript(checkScript, found -> {
                    if (page!=viewer || !url.toString().equals(web.getUrl())) return;
                    if(yiban && "\"practice\"".equals(found) && practicePage.get()!=web){
                        practicePage=new java.lang.ref.WeakReference<>(web);
                        android.util.Log.i("PracticeCheck","易班练习课群已确认");
                    }
                    if(yiban && "\"other\"".equals(found))practicePage.clear();
                    boolean ready=yiban?"\"question\"".equals(found):"true".equals(found);
                    report(ready?"题页已就绪":uCampus?"等待读题 "+found:"等待读题");
                    WebView next=ready?web:null;
                    if (next!=questionWeb) android.util.Log.i("PracticeCheck",next==null?"离开题页":"音量下已就绪");
                    if(next!=null && questionWeb==null)DebugPanel.ready(page);
                    if(next==null && questionWeb!=null)DebugPanel.clear();
                    questionWeb=next;
                });
            } catch (Throwable ignored) {report("网页检查异常");questionWeb=null;}
        }
    };


    // 页面布局变化时合并检查，网页内异步切题由定时检查补充。
    private boolean scheduled;
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener layout=()->{
        if(viewer!=null && (DebugPanel.enabled || yiban) && !scheduled){scheduled=true;main.postDelayed(check,160);}
    };
    private final Runnable afterLoad=()->{if(viewer!=null)check.run();};
    private final Runnable watchPractice=new Runnable(){
        public void run(){
            if(viewer==null)return;
            if(DebugPanel.enabled || yiban)check.run();
            main.postDelayed(this,1200);
        }
    };
    private void detach(){
        main.removeCallbacks(watchPractice);
        main.removeCallbacks(afterLoad);
        main.removeCallbacks(check);
        if(viewer!=null){
            android.view.ViewTreeObserver tree=viewer.getWindow().getDecorView().getViewTreeObserver();
            if(tree.isAlive())tree.removeOnGlobalLayoutListener(layout);
        }
    }
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam app) {
        if(main!=null)return;
        uCampus="cn.unipus.cloud".equals(app.packageName);
        yiban="com.yiban.app".equals(app.packageName);
        generalApp=!uCampus && !yiban && !"com.chaoxing.mobile".equals(app.packageName);
        if(generalApp && (!app.isFirstApplication || app.appInfo==null ||
            (app.appInfo.flags&android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0 ||
            "cn.practice.light".equals(app.packageName)))return;
        try {
            main = new Handler(Looper.getMainLooper());
            XposedHelpers.findAndHookMethod(Activity.class,"onActivityResult",int.class,int.class,android.content.Intent.class,new XC_MethodHook() {
                protected void beforeHookedMethod(MethodHookParam event) {
                    if (Practice.pending==null) return;
                    if (Practice.receive((Activity)event.thisObject,(Integer)event.args[0],(Integer)event.args[1],
                            (android.content.Intent)event.args[2])) event.setResult(null);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class,"onPostResume",new XC_MethodHook() {
                protected void afterHookedMethod(MethodHookParam event) {
                    Activity page = (Activity)event.thisObject;
                    try {registerStatus(page);} catch(Throwable ignored) {}
                    detach();
                    viewer=page;
                    if (generalApp) return;
                    report("已进入网页");
                    // 网页内部切题可能不会触发 Android 布局变化。
                    main.postDelayed(watchPractice,1200);
                    page.getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(layout);
                    main.postDelayed(afterLoad,400);
                    questionWeb=null;
                    main.removeCallbacks(check);
                    main.post(check);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class,"onPause",new XC_MethodHook() {
                protected void beforeHookedMethod(MethodHookParam event) {
                    if (viewer!=event.thisObject) return;
                    detach();
                    // 短暂启动助手时保留本轮面板，真正离开题页才清理。
                    if(Practice.pending==null)DebugPanel.clear();
                    viewer=null;
                    questionWeb=null;
                    downTime=-1;
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class,"dispatchKeyEvent",KeyEvent.class,new XC_MethodHook() {
                protected void beforeHookedMethod(MethodHookParam event) {
                    KeyEvent key=(KeyEvent)event.args[0];
                    if(yiban && key.getKeyCode()==KeyEvent.KEYCODE_VOLUME_DOWN && key.getAction()==KeyEvent.ACTION_DOWN)
                        android.util.Log.i("PracticeCheck","易班按键 "+lastStatus);
                    if (key.getKeyCode()!=KeyEvent.KEYCODE_VOLUME_DOWN || viewer!=event.thisObject) return;
                    // 三个内置应用先接收完整按键序列，再异步读题，避免漏出音量条。
                    if(!generalApp)event.setResult(true);
                    if (key.getDownTime()==downTime) {
                        event.setResult(true);
                        if (key.getAction()==KeyEvent.ACTION_UP) downTime=-1;
                        return;
                    }
                    if (key.getAction()!=KeyEvent.ACTION_DOWN || key.getRepeatCount()!=0 || !viewer.hasWindowFocus() ||
                        (viewer.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0)return;
                    try{
                        WebView web=Practice.find(viewer.getWindow().getDecorView());
                        if(web!=null){
                            if(web.getUrl()==null)return;
                            android.net.Uri url=android.net.Uri.parse(web.getUrl());
                            if(dedicated(url))openPractice(viewer,web);
                            else if("https".equals(url.getScheme()))new Practice(viewer,web,true).start();
                            else return;
                        }else{
                            NativeQuestion nativePage=NativeQuestion.read(viewer);
                            if(nativePage==null)return;
                            new Practice(viewer,nativePage).start();
                        }
                        downTime=key.getDownTime();
                        event.setResult(true);
                    }catch(Throwable ignored){report("通用识题暂不可用");}
                }
            });
        } catch (Throwable ignored) {
            android.util.Log.w("PracticeCheck","按键监听不可用");
        }
    }
}









