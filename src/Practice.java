package cn.practice.light;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.webkit.WebView;

import java.io.ByteArrayOutputStream;
import org.json.*;

final class Practice {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static Practice current;
    private long started,repeatUntil;
    private String stage="正在读题";
    private ResultReceiver cancel;
    private long lastReply;
    // 只在本题请求期间同步助手状态，避免题页独自计时却无法判断助手是否在运行。
    private final Runnable poll=new Runnable(){
        public void run(){
            if(done || cancel==null)return;
            try{cancel.send(2,null);}
            catch(RuntimeException error){finish("无法联系助手，请重试");return;}
            main.postDelayed(this,1000);
        }
    };
    private IBinder owner;
    private final IBinder.DeathRecipient disconnected=()->main.post(()->finish("助手进程已结束，可重新按键"));
    private final Runnable timer=new Runnable(){
        public void run(){
            if(done)return;
            if(DebugPanel.enabled && panel!=null && !panel.isClosed()){
                long now=SystemClock.elapsedRealtime();
                String state=now<repeatUntil?"仍在处理，未重复发送":stage;
                if(lastReply>0 && now-lastReply>3500)state="等待助手响应";
                panel.progress(state+" · "+((now-started)/1000)+" 秒",cancel==null?null:Practice.this::cancelTask);
            }
            main.postDelayed(this,1000);
        }
    };
    private void stopRemote(){
        if(cancel!=null)try{cancel.send(1,null);}catch(Exception ignored){}
    }
    private void cancelTask(){
        if(done)return;
        stopRemote();
        finish("已取消，本次不会填写");
    }
    private void repeated(){
        if(done)return;
        android.util.Log.i("PracticeCheck","处理中，未重复发起请求");
        if(DebugPanel.enabled && active()){
            if(panel==null||panel.isClosed())panel=new DebugPanel(page);
            repeatUntil=SystemClock.elapsedRealtime()+2300;
            panel.update("正在处理",steps.isEmpty()?stage:steps);
            main.removeCallbacks(timer);timer.run();
        }
    }
    private final Activity page;
    private final WebView web;
    private final boolean yiban;
    private final Rect area = new Rect();
    private boolean done;
    private DebugPanel panel;
    private ResultReceiver ack;
    private String steps="";
    static final int REQUEST = 27563;
    static Practice pending;
    private Bitmap original;
    private JSONObject question;
    private byte[] picture;
    private final Runnable timeout = () -> {stopRemote();finish("请求超时，可重新按键");};

    Practice(Activity page, WebView web) {
        this.page = page;
        this.web = web;
        yiban="com.yiban.app".equals(page.getPackageName());
    }

    static WebView find(View root) {
        if (!root.isShown()) return null;
        if (root instanceof WebView) return (WebView)root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)root;
            for (int i = 0; i < group.getChildCount(); i++) {
                WebView child = find(group.getChildAt(i));
                if (child != null) return child;
            }
        }
        return null;
    }

    private void finish(String note) {
        if (done) return;
        done = true;
        if(current==this)current=null;
        main.removeCallbacks(timer);
        main.removeCallbacks(poll);
        if(owner!=null)try{owner.unlinkToDeath(disconnected,0);}catch(Exception ignored){}
        owner=null;cancel=null;
        main.removeCallbacks(timeout);
        if (pending==this) pending=null;
        if (original != null) original.recycle();
        if (note != null) android.util.Log.i("PracticeCheck",note);
        if(ack!=null && note!=null){
            int result=0;
            if(note.startsWith("已填写"))result=1;
            else if(note.startsWith("已点击选项"))result=2;
            else if(note.startsWith("答案一致"))result=3;
            else if(note.contains("变化") || note.contains("已切换") || note.contains("离开题目"))result=4;
            else if(note.contains("超时") || note.contains("未及时"))result=5;
            else if(note.contains("遮挡") || note.contains("可见"))result=6;
            else if(note.contains("取消"))result=7;
            try{ack.send(result,null);}catch(RuntimeException ignored){}
            ack=null;
        }
        if(DebugPanel.enabled && panel==null && active())panel=new DebugPanel(page);
        if(panel!=null && note!=null && DebugPanel.enabled){
            panel.progress(note,null);
            panel.update(note,steps+"\n\n"+note);
        }
    }

    private boolean active() {
        return !page.isDestroyed() && page.hasWindowFocus() && web.isShown()
            && (page.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0;
    }

    void start() {
        if(!active()){
            if(yiban)android.util.Log.i("PracticeCheck","易班题页当前不可操作");
            return;
        }
        if(current!=null){current.repeated();return;}
        current=this;
        started=SystemClock.elapsedRealtime();
        timer.run();
        DebugPanel.clear();

        main.postDelayed(timeout,20000);
        try {
            web.evaluateJavascript("("+PageScript.CODE+")(null,null,"+yiban+")", value -> {
                if (done) return;
                try {
                    if (!active()) { finish("已离开题目"); return; }
                    question = new JSONObject(value);
                    if (question.has("error")) {finish(question.getString("error"));return;}
                    String kind = question.getString("kind");
                    int count = question.getInt("count");
                    android.util.Log.i("PracticeCheck",kind+" "+count+" filled="+question.getBoolean("filled"));
                    if (question.optBoolean("attachment")) {finish("已有附件，保留原答案");return;}
                    if (question.getBoolean("image")) capture();
                    else connect();
                } catch (Throwable error) { finish("未读到完整的练习题"); }
            });
        } catch (Throwable error) {finish("当前网页不可用");}
    }

    private void connect() throws Exception {
        Intent intent = new Intent().setClassName("cn.practice.light","cn.practice.light.Solver");
        intent.putExtra("question",question.getString("text")+"\n"+question.getJSONArray("options").join("\n"));
        intent.putExtra("kind",question.getString("kind"));
        intent.putExtra("count",question.getInt("count"));
        intent.putExtra("filled",question.getBoolean("filled"));
        if (picture!=null) intent.putExtra("image",picture);
        intent.putExtra("callback",new ResultReceiver(main) {
            protected void onReceiveResult(int status,Bundle data) {
                if (done) return;
                if(status==44){lastReply=SystemClock.elapsedRealtime();return;}
                if(status==43 && data!=null){
                    try{
                        cancel=data.getParcelable("cancel");
                        owner=data.getBinder("owner");
                        if(owner!=null)owner.linkToDeath(disconnected,0);
                        int seconds=data.getInt("seconds",90);
                        main.removeCallbacks(timeout);
                        main.postDelayed(timeout,Math.max(20,Math.min(1320,seconds))*1000L);
                        if(data.getBoolean("progress",false)){
                            lastReply=SystemClock.elapsedRealtime();
                            main.removeCallbacks(poll);
                            main.postDelayed(poll,1000);
                        }
                        main.removeCallbacks(timer);timer.run();
                    }catch(RemoteException error){finish("助手已退出，请重试");}
                    catch(Exception error){android.util.Log.w("PracticeCheck","任务状态同步失败");}
                    return;
                }
                if(status==42 && data!=null){
                    try {
                        DebugPanel.enabled=true;
                        if(panel==null)panel=new DebugPanel(page);
                        steps=data.getString("steps","");
                        stage=data.getString("label","处理中").split(" · ")[0];
                        panel.update(stage,steps);
                        main.removeCallbacks(timer);timer.run();
                    }catch(Throwable ignored){android.util.Log.w("PracticeCheck","跳过异常调试事件");}
                    return;
                }
                main.removeCallbacks(poll);
                lastReply=0;
                if (status!=Activity.RESULT_OK || data==null) finish("任务已取消或助手仍在处理上次请求");
                else if (data.containsKey("error")) {ack=null;finish(data.getString("error"));}
                else {
                    ack = data.getParcelable("ack");
                    waitForPage(data.getString("answer"),30);
                }
            }
        });
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if(DebugPanel.enabled){
            panel=new DebugPanel(page);
            stage="正在连接助手";panel.update("已读题","正在连接助手…");
        }
        pending=this;
        try {page.startActivityForResult(intent,REQUEST);}
        catch (Exception error) {finish("无法打开 KK Study，请检查应用启动权限");}
    }

    static boolean receive(Activity owner, int request, int status, Intent data) {
        Practice job=pending;
        if (job==null || job.page!=owner || request!=REQUEST) return false;
        pending=null;
        if (status!=Activity.RESULT_OK) job.finish("未启动练习助手");
        return true;
    }

    // 返回结果先于页面恢复焦点，等原页面可见后再次核对题目。
    private void waitForPage(String answer,int attempts) {
        if (done) return;
        try {
            if (active()) apply(answer);
            else if (attempts>0) main.postDelayed(()->waitForPage(answer,attempts-1),100);
            else finish("原题目页面未恢复，未填写");
        } catch (Throwable error) {finish("核对答案失败");}
    }
    private void capture() throws Exception {
        int[] origin = new int[2];
        web.getLocationInWindow(origin);
        int height = web.getHeight();
        int top = (int)(question.getDouble("top")*height);
        int bottom = (int)Math.ceil(question.getDouble("bottom")*height);
        if (top<0 || bottom>height || top>=bottom || (long)web.getWidth()*(bottom-top)>8000000) {
            finish("请完整显示图片题"); return;
        }
        area.set(origin[0],origin[1]+top,origin[0]+web.getWidth(),origin[1]+bottom);
        original = Bitmap.createBitmap(area.width(),area.height(),Bitmap.Config.ARGB_8888);
        PixelCopy.request(page.getWindow(),area,original,status -> {
            if (done) return;
            try {
                if (status!=PixelCopy.SUCCESS || !active()) {finish("无法读取当前题图");return;}
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (!original.compress(Bitmap.CompressFormat.JPEG,88,output) || output.size()>480000) {
                    finish("题图过大或编码失败");return;
                }
                picture = output.toByteArray();
                connect();
            } catch (Throwable error) {finish("读取图片失败");}
        },main);
    }

    private void apply(String json) throws Exception {
        if (!active()) {finish("已离开题目");return;}
        answers = new JSONArray(json);
        continueWriting(question.getString("key"), -1);
    }

    private JSONArray answers;
    private int multiSteps;

    private int scrollAttempts;
    private int polls;

    private void continueWriting(String key, int pendingIndex) {
        String code = "("+PageScript.CODE+")("+JSONObject.quote(key)+","+answers.toString()+","+yiban;
        writeOrVerify(code,false,pendingIndex);
    }

    private void tapOption(JSONObject result, String code) throws JSONException {
        double u = result.getDouble("x"), v = result.getDouble("y");
        Rect visible = new Rect();
        float x = (float)(u * web.getWidth()), y = (float)(v * web.getHeight());
        if (!(u > 0 && u < 1 && v > 0 && v < 1) || !active() || !web.getLocalVisibleRect(visible)
                || !visible.contains((int)x, (int)y)) {
            finish("目标选项不可见，请调整页面后重试");
            return;
        }
        long time = SystemClock.uptimeMillis();
        if (!sendTouch(time, MotionEvent.ACTION_DOWN, x, y)) {
            finish("题页未接收触摸");
            return;
        }
        main.postDelayed(() -> {
            boolean ready = !done && active();
            boolean received = sendTouch(time, ready ? MotionEvent.ACTION_UP : MotionEvent.ACTION_CANCEL, x, y);
            if (!ready || !received) {
                finish("题页触摸已中止，请核对");
                return;
            }
            if (result.has("nextKey")) scheduleNext(result);
            else main.postDelayed(() -> writeOrVerify(code, true, -1), 250);
        }, 65);
    }

    private void scheduleNext(JSONObject result) {
        String nextKey = result.optString("nextKey");
        if (nextKey.isEmpty()) {
            finish("多选状态异常，请核对页面");
            return;
        }
        if (result.optBoolean("scrolled")) {
            if (++scrollAttempts > 2) {
                finish("选项被遮挡，请调整页面后重试");
                return;
            }
            main.postDelayed(() -> continueWriting(nextKey, -1), 240);
            return;
        }
        int index = result.optInt("pendingIndex", -1);
        if (index<0 || index>=question.optInt("count") || ++multiSteps>question.optInt("count")) {
            finish("多选状态异常，请核对页面");
            return;
        }
        scrollAttempts = 0;
        polls = 0;
        main.postDelayed(() -> continueWriting(nextKey, index), 200);
    }

    private boolean sendTouch(long downTime, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0);
        try {
            event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            return web.dispatchTouchEvent(event);
        } catch (RuntimeException error) {
            return false;
        } finally {
            event.recycle();
        }
    }

    private void writeOrVerify(String code,boolean verifyOnly,int pendingIndex){
        if(done)return;
        if(!active()){finish("已离开题目");return;}
        try{
            web.evaluateJavascript(code+","+verifyOnly+","+pendingIndex+")", value -> {
                if (done) return;
                try {
                    JSONObject result = new JSONObject(value);
                    if (result.optBoolean("waiting")) {
                        if (++polls <= 10) {
                            main.postDelayed(() -> writeOrVerify(code,verifyOnly,pendingIndex),200);
                        } else {
                            finish(result.optString("message","页面未及时确认选项，请核对"));
                        }
                        return;
                    }
                    if (!verifyOnly && !yiban && result.optBoolean("touch")) {
                        tapOption(result, code);
                        return;
                    }
                    if (!verifyOnly && !yiban && result.has("nextKey")) {
                        scheduleNext(result);
                        return;
                    }
                    if(!verifyOnly && result.optBoolean("verifyLater")){
                        main.postDelayed(()->writeOrVerify(code,true,-1),350);
                        return;
                    }
                    String note = result.optString("error",result.optString("message","请核对页面"));
                    if (multiSteps > 0 && note.startsWith("答案一致")) note = "已填写，请核对";
                    finish(note);
                } catch (Exception error) {finish("页面未确认，请核对");}
            });
        }catch(RuntimeException error){finish("页面不可用，请核对");}
    }

}






