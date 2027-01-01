package cn.practice.light;

import android.app.Activity;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.*;
import android.os.*;
import android.text.*;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

public class Main extends Activity {
    private static final String[] titles={"文字模型","图片识别","语音转写","联网搜索","配置方案","高级设置","运行记录","环境检测","配置备份","手动测试","关于","使用声明与隐私","首次使用"};
    private static final int[] colors={0xff3376ff,0xff9259f7,0xffff8845,0xff12b596,0xff437cff,0xff70809c,0xfffa9b34,0xff19b990,0xff359cf8,0xff7565ef,0xff3071ef,0xff19a58a,0xff7264ee};
    private final Handler handler=new Handler(Looper.getMainLooper());
    private JSONObject book,p;
    private LinearLayout list,card;
    private ScrollView scroll;
    private FrameLayout stage;
    private View navigationBar;
    private int statusInset,gestureInset;
    private final Navigation nav=new Navigation();
    private final android.view.animation.Interpolator ease=new android.view.animation.PathInterpolator(.28f,.25f,.16f,1f);
    private static final String PROJECT = "https://github.com/kttt666/kkstudy";
    private static final String QQ_GROUP = "1084985196";
    private static final int NOTICE_REVISION = 2;
    private static final int WELCOME = 13;
    private TextView state,notice;
    private static final String[] targets={"com.chaoxing.mobile","com.yiban.app","cn.unipus.cloud"};
    private static final String[] targetNames={"学习通","易班","U 校园"};
    private final TextView[] appStatus = new TextView[targets.length];
    private TextView rootStatus, health;
    private int page=-1,bg,ink,sub,paper,blue,tint;
    private boolean dark,dirty;
    private final ArrayList<Runnable> masks=new ArrayList<>();
    private final ArrayList<Runnable> updates=new ArrayList<>();
    private int usageRange;
    private TextView usageTotal,usageInput,usageOutput,usageNote;
    private GlassSelector periods;
    private LinearLayout usageBar;
    private View statusDot;
    private LinearLayout activeJobs;
    private final Runnable refreshJobs=new Runnable(){
        public void run(){
            handler.removeCallbacks(this);
            if(page!=-1||activeJobs==null||isDestroyed())return;
            if(activeJobs.getChildCount()>0)updateUsage();
            activeJobs.removeAllViews();
            for(String name:new String[]{"练习分析","手动分析",testTask(0),testTask(1),testTask(2),testTask(3)}){
                if(!Jobs.active(name))continue;
                TextView c=button(activeJobs,"取消 · "+name,false,()->Jobs.cancel(name));
                c.setOnClickListener(v->{Jobs.cancel(name);c.setText("正在取消…");});
            }
            if(activeJobs.getChildCount()>0)handler.postDelayed(this,1600);
        }
    };

    private void maskAll(){for(Runnable mask:masks)mask.run();}
    private String testTask(int group){return titles[group]+"请求";}
    private int tick;
    private String password;
    private Uri audio;
    private final Runnable commit=this::flush;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int r){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;
    }
    private LinearLayout line(LinearLayout parent,boolean horizontal) {
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal) box.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(box,new LinearLayout.LayoutParams(-1,-2));
        return box;
    }
    private void gap(int h){list.addView(new View(this),-1,dp(h));}
    private TextView text(LinearLayout parent,String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(size);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false);t.setPadding(0,dp(3),0,dp(3));parent.addView(t);return t;
    }
    private void stretch(View view){view.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    private void sectionTitle(String title){
        gap(title==null?16:page==-1?22:17);
        if(title!=null){
            TextView label=text(list,title,page==-1?18:14,page==-1?ink:sub,true);
            label.setPadding(dp(4),0,0,dp(10));
        }
    }
    private void section(String title){
        sectionTitle(title);
        card=line(list,false);
        card.setBackground(page==-1?round(paper,19):frost(21));
        card.setPadding(dp(16),0,dp(16),0);
        card.setClipToPadding(false);
        card.setClipToOutline(true);
    }
    private void divider(){
        if(card.getChildCount()==0)return;
        View d=new View(this);d.setBackgroundColor(dark?0xff39393d:0xffdcdce0);
        card.addView(d,-1,Math.max(1,dp(1)/2));
    }
    private LinearLayout row(){
        divider();
        LinearLayout r=line(card,true);
        // 行的点击区域延伸到卡片边缘，图标和文字仍按原来的内边距对齐。
        int inset=card.getPaddingLeft();
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-1,-2);
        layout.setMargins(-inset,0,-inset,0);
        r.setLayoutParams(layout);
        r.setMinimumHeight(dp(52));
        r.setPadding(inset,dp(7),inset,dp(7));
        return r;
    }
    private void action(View view,Runnable run){
        if(Build.VERSION.SDK_INT>=33){
            if(view.getParent() instanceof GlassSelector)
                ((GlassSelector)view.getParent()).attachPress(view);
            else view.setOnTouchListener(new GlassPress(view));
        }
        StateListDrawable feedback=new StateListDrawable();
        boolean fullRow=view.getParent()==card && view instanceof LinearLayout;
        int radius=fullRow || view.getClipToOutline()?0:12;
        feedback.addState(new int[]{android.R.attr.state_pressed},round(dark?0x1fffffff:0x100f3477,radius));
        feedback.addState(new int[]{},new ColorDrawable(Color.TRANSPARENT));
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){
            feedback.setEnterFadeDuration(80);
            feedback.setExitFadeDuration(210);
        }
        view.setForeground(feedback);
        view.setOnClickListener(button->{
            if(!button.isAttachedToWindow() || !button.isShown())return;
            try{run.run();}
            catch(Exception error){warn("操作失败，请检查配置");}
        });
    }
    private void expand(View view,boolean open){
        if((view.getVisibility()==View.VISIBLE)==open)return;
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){
            android.transition.TransitionSet effect=new android.transition.TransitionSet();
            effect.addTransition(new android.transition.ChangeBounds());
            effect.addTransition(new android.transition.Fade().addTarget(view));
            effect.setDuration(320).setInterpolator(ease);
            android.transition.TransitionManager.beginDelayedTransition(list,effect);
        }
        view.setVisibility(open?View.VISIBLE:View.GONE);
    }
    private void warn(String msg){
        if(notice!=null){notice.setText(msg);notice.setVisibility(View.VISIBLE);scroll.smoothScrollTo(0,0);}
    }
    private TextView button(LinearLayout parent,String title,boolean primary,Runnable run){
        TextView t=text(parent,title,15,primary?Color.WHITE:blue,true);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(46));t.setPadding(dp(9),dp(9),dp(9),dp(9));
        t.setBackground(round(primary?(dark?0xff0066d9:blue):tint,23));t.setClipToOutline(true);t.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        action(t,run);return t;
    }
    private void icon(LinearLayout parent,int id,int size){
        ImageView image=new ImageView(this);
        int pad=dp(7);
        image.setPadding(pad,pad,pad,pad);
        image.setImageResource(getResources().getIdentifier("menu"+id,"drawable",getPackageName()));
        int color=colors[id];
        image.setColorFilter(dark?Color.rgb(90+Color.red(color)*165/255,
            90+Color.green(color)*165/255,90+Color.blue(color)*165/255):color);
        image.setBackground(round((color&0xffffff)|(dark?0x3a000000:0x19000000),11));
        parent.addView(image,dp(size),dp(size));
    }
    private void menu(int id,String desc){
        int before=card.getChildCount();
        LinearLayout r=row();
        if(before>0 && card.getChildAt(before-1) instanceof LinearLayout){
            LinearLayout previous=(LinearLayout)card.getChildAt(before-1);
            if(previous.getChildAt(0) instanceof ImageView){
                LinearLayout.LayoutParams rule=(LinearLayout.LayoutParams)card.getChildAt(before).getLayoutParams();
                rule.setMarginStart(dp(50));
            }
        }
        icon(r,id,36);
        LinearLayout col=line(r,false);
        stretch(col);
        col.setPadding(dp(14),0,dp(8),0);
        text(col,titles[id],16,ink,true);
        if(desc!=null&&!desc.isEmpty()){
            TextView t=text(col,desc,12,sub,false);
            t.setSingleLine();
            t.setEllipsize(TextUtils.TruncateAt.END);
        }
        if(page==-1 && id<4 && Config.ready(p,id) && (id!=3 || Config.mode(p)!=0)){
            String result=p.optString("test"+id);
            boolean ok="测试通过".equals(result);
            int color=result.isEmpty()?sub:ok?(dark?0xff6de8b5:0xff087a5d):0xffdf514a;
            TextView badge=text(r,result.isEmpty()?"未测试":result,11,color,true);
            badge.setBackground(round((color&0xffffff)|0x15000000,8));
            badge.setPadding(dp(7),dp(4),dp(7),dp(4));
            r.addView(new View(this),dp(9),1);
        }
        text(r,"›",22,dark?0xff808086:0xffa4abba,true);
        action(r,()->show(id));
    }
    private void note(String content){
        TextView t=text(card,content,14,sub,false);t.setLineSpacing(dp(2),1);t.setPadding(0,dp(10),0,dp(10));
    }
    private void flush(){
        handler.removeCallbacks(commit);
        if(!dirty)return;
        try {Vault.save(book);dirty=false;}
        catch(Exception error){warn("保存失败，已保留上一份配置");}
    }
    private void put(String key,Object value){
        try {
            if(value.equals(p.opt(key)))return;
            p.put(key,value);
            if(key.matches("f[0-9]|share[12]|effort|custom[012]")){
                int n=key.startsWith("f")?Integer.parseInt(key.substring(1))/3:key.startsWith("effort")?0:Integer.parseInt(key.substring(key.length()-1));
                p.remove("test"+n);p.remove("last"+n);
                if(key.matches("f[013467]|share[12]|custom[012]")){
                    p.remove("cache"+n);
                    if(n==0)for(int j=1;j<3;j++)if(p.optBoolean("share"+j))p.remove("cache"+j);
                }
                if(n==0) for(int i=1;i<=2;i++) if(p.optBoolean("share"+i)){p.remove("test"+i);p.remove("last"+i);}
            }
            dirty=true;handler.removeCallbacks(commit);handler.postDelayed(commit,850);
            for(Runnable update:updates)update.run();
        } catch(Exception e){warn("无法保存当前设置");}
    }
    private GradientDrawable frost(int radius){
        int[] shades=dark?new int[]{0xf22c364e,0xef1c2231,0xf21e2539}:
            new int[]{0xfaffffff,0xeef8fbff,0xf4ffffff};
        GradientDrawable layer=new GradientDrawable(GradientDrawable.Orientation.TL_BR,shades);
        layer.setCornerRadius(dp(radius));
        layer.setStroke(Math.max(1,dp(1)),dark?0x33c0d5ff:0xffffffff);
        return layer;
    }
    private GradientDrawable glassButton(int accent){
        int base=dark?0xff23314b:0xffffffff;
        int shade=accent==0?base:Color.rgb(
            (Color.red(base)*6+Color.red(accent))/7,
            (Color.green(base)*6+Color.green(accent))/7,
            (Color.blue(base)*6+Color.blue(accent))/7);
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{base,shade,(shade&0xffffff)|0xa8000000,shade});
        glass.setCornerRadius(dp(24));
        glass.setStroke(dp(1),dark?0x55cde0ff:0xfaffffff);
        return glass;
    }
    private void applySafeSpacing(){
        if(list==null || scroll==null)return;
        // 留白随列表滚动，系统栏下方仍可绘制内容。
        int top=statusInset+dp(12);
        if(navigationBar!=null){
            int side=navigationBar.getPaddingLeft();
            navigationBar.setPadding(side,statusInset+dp(8),side,dp(8));
            scroll.setPadding(0,statusInset+dp(58),0,0);
            top=dp(4);
        }else{
            scroll.setVerticalFadingEdgeEnabled(true);
            scroll.setFadingEdgeLength(statusInset);
        }
        list.setPadding(list.getPaddingLeft(),top,list.getPaddingRight(),gestureInset+dp(52));
    }
    private View addNavigationGlass(FrameLayout panel,ScrollView source,LinearLayout content,View bar){
        // 磨砂层一直延伸到屏幕顶端，返回按钮单独避开状态栏。
        boolean blur=Build.VERSION.SDK_INT>=31;
        View mist=new View(this){
            @Override protected void onDraw(Canvas canvas){
                if(!blur || !canvas.isHardwareAccelerated() || source.getScrollY()<=0)return;
                canvas.save();
                canvas.clipRect(0,0,getWidth(),getHeight());
                canvas.translate(0,content.getTop()-source.getScrollY());
                content.draw(canvas);
                canvas.restore();
            }
        };
        if(blur)mist.setRenderEffect(RenderEffect.createBlurEffect(dp(12),dp(12),Shader.TileMode.CLAMP));
        mist.setAlpha(0);
        panel.addView(mist,1,new FrameLayout.LayoutParams(-1,source.getPaddingTop()));
        bar.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int height=b-t;
            if(height==source.getPaddingTop() && height==mist.getLayoutParams().height)return;
            source.setPadding(0,height,0,0);
            mist.getLayoutParams().height=height;
            mist.requestLayout();
        });
        GradientDrawable veil=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{bg&0xffffff,(bg&0xffffff)|0x99000000,(bg&0xffffff)|0xc0000000});
        veil.setAlpha(0);
        bar.setBackground(veil);
        return mist;
    }
    private Switch settingSwitch(boolean checked){
        Switch s=new GlassSwitch(this,checked,dark);
        if(Build.VERSION.SDK_INT>=33)s.setOnTouchListener(new GlassPress(s));
        return s;
    }
    private void toggle(String title,String key,boolean initial,boolean refresh){
        LinearLayout r=row();stretch(text(r,title,15,ink,false));
        Switch s=settingSwitch(p.optBoolean(key,initial));
        r.addView(s);
        action(r,s::toggle);
        s.setOnCheckedChangeListener((v,b)->{
            if("smartCache".equals(key) && !b)StudyCache.clear();
            put(key,b);
            flush();
            if(refresh)show(page);
        });
    }
    private EditText field(String label,String key,boolean secret){
        divider();gapInside(7);
        text(card,label,13,sub,true);LinearLayout r=line(card,true);
        EditText e=new EditText(this);e.setBackground(null);e.setTextSize(16);e.setTextColor(ink);e.setHintTextColor(sub);
        e.setPadding(0,dp(7),0,dp(11));e.setSingleLine();e.setSaveEnabled(false);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if(key!=null)e.setText(p.optString(key));
        r.addView(e);stretch(e);
        if(secret){
            e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
            e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            TextView eye=text(r,"显示",14,blue,true);eye.setMinHeight(dp(42));eye.setGravity(Gravity.CENTER);
            Runnable hide=()->{
                if(e.getTransformationMethod()==null){
                    e.setTransformationMethod(PasswordTransformationMethod.getInstance());
                    eye.setText("显示");
                }
            };
            masks.add(hide);
            action(eye,()->{
                handler.removeCallbacks(hide);
                if(e.getTransformationMethod()==null)hide.run();
                else {
                    e.setTransformationMethod(null);e.setSelection(e.length());eye.setText("隐藏");
                    handler.postDelayed(hide,10000);
                }
            });
        }
        if(key!=null)e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){put(key,s.toString());}
        });
        return e;
    }
    private void gapInside(int h){card.addView(new View(this),-1,dp(h));}
    private void select(String caption,String key,String[] names,int initial){
        LinearLayout r=row();stretch(text(r,caption,15,ink,false));
        int current=p.optInt(key,initial);
        TextView value=text(r,names[current]+"  ﹀",15,blue,true);
        LinearLayout options=line(card,false);options.setVisibility(View.GONE);
        Runnable marks=()->{
            int active=p.optInt(key,initial);
            for(int k=0;k<names.length;k++){
                TextView t=(TextView)options.getChildAt(k);t.setText((active==k?"✓  ":"")+names[k]);
                t.setTextColor(active==k?blue:ink);t.setBackground(active==k?round(tint,11):null);
            }
        };
        for(int i=0;i<names.length;i++){
            int pos=i;TextView item=text(options,names[i],15,ink,false);
            item.setGravity(Gravity.CENTER);item.setMinHeight(dp(44));item.setWidth(dp(550));
            action(item,()->{put(key,pos);marks.run();flush();value.setText(names[pos]+"  ﹀");expand(options,false);});
        }
        marks.run();
        action(r,()->expand(options,options.getVisibility()!=View.VISIBLE));
    }

    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        bg=dark?0xff0d1018:0xfff3f5fa;paper=dark?0xff1b202d:Color.WHITE;
        ink=dark?0xfffafafa:0xff141c31;sub=dark?0xffadb6cb:0xff646e85;
        blue=dark?0xff82b2ff:0xff225fed;tint=dark?0xff243652:0xffeaf1ff;
        Window window=getWindow();
        window.setBackgroundDrawable(new ColorDrawable(bg));
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29){
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        int flags=dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
        else flags|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        window.getDecorView().setSystemUiVisibility(flags);
        stage=new FrameLayout(this);
        // 首页、子页和系统栏共用这一层背景，页面切换只动画内容。
        stage.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            dark?new int[]{0xff152645,bg,0xff17172d}:new int[]{0xffdae8ff,bg,0xffe9e5fb}));
        stage.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                int keyboard=insets.getInsets(WindowInsets.Type.ime()).bottom;
                statusInset=safe.top;
                gestureInset=Math.max(0,safe.bottom-keyboard);
                view.setPadding(safe.left,0,safe.right,keyboard);
            }else{
                statusInset=insets.getSystemWindowInsetTop();
                gestureInset=Math.min(insets.getStableInsetBottom(),insets.getSystemWindowInsetBottom());
                view.setPadding(insets.getSystemWindowInsetLeft(),0,insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom()-gestureInset);
            }
            applySafeSpacing();
            return insets;
        });
        setContentView(stage);
        try {
            Vault.open(this);book=Vault.snapshot();
            if(!noticeAccepted(this)) nav.page=WELCOME;
            else if(saved!=null)nav.restore(saved.getIntegerArrayList("navigation"));
            render(0);
        }catch(Exception e){
            stage.removeAllViews();list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);stage.addView(list);
            list.setPadding(dp(24),dp(64),dp(24),0);
            text(list,"无法读取配置",25,ink,true);
            text(list,"已停止写入。请解锁设备后重试，不要卸载应用或清除数据。",16,sub,false);
            android.util.Log.w("KKSetup","读取失败 "+e.getClass().getSimpleName());
        }
    }
    protected void onSaveInstanceState(Bundle out){
        flush();
        if(scroll!=null)out.putIntegerArrayList("navigation",nav.save(scroll.getScrollY()));
        super.onSaveInstanceState(out);
    }
    protected void onPause(){handler.removeCallbacks(refreshJobs);maskAll();flush();super.onPause();}
    protected void onResume(){
        super.onResume();
        refreshJobs.run();
        if(page==-1)updateUsage();
        if(book!=null && (page==-1||page==7))probe();
    }
    public void onBackPressed(){
        if(page==WELCOME)finish();
        else if(page!=-1)goBack();
        else super.onBackPressed();
    }
    private void goBack(){
        flush();if(dirty)return;
        nav.back();render(-1);
    }
    private void show(int id){
        flush();if(dirty)return;
        nav.open(id,scroll.getScrollY());render(id==page?2:1);
    }
    private void render(int direction){
        maskAll();masks.clear();updates.clear();
        boolean system=Build.VERSION.SDK_INT>=31 && getSharedPreferences("display",0).getBoolean("system",false);
        blue=system?getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_600):dark?0xff409cff:0xff006bdf;
        tint=system?getColor(dark?android.R.color.system_accent1_800:android.R.color.system_accent1_50):dark?0xff243652:0xffeaf1ff;
        View previous=scroll==null?null:(View)scroll.getParent();
        if(previous!=null){
            previous.animate().cancel();
            previous.clearFocus();
            android.view.inputmethod.InputMethodManager input=getSystemService(android.view.inputmethod.InputMethodManager.class);
            if(input!=null)input.hideSoftInputFromWindow(previous.getWindowToken(),0);
        }
        while(stage.getChildCount()>1)stage.removeViewAt(0);
        int id=nav.page;
        tick++;page=id;state=null;health=null;rootStatus=null;
        Arrays.fill(appStatus,null);
        scroll=new ScrollView(this){
            @Override public boolean shouldDelayChildPressedState(){return false;}
        };
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusableInTouchMode(true);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);
        FrameLayout panel=new FrameLayout(this);
        panel.addView(scroll,-1,-1);
        stage.addView(panel,-1,-1);
        scroll.requestFocus();
        ScrollView incoming=scroll;
        int y=nav.offset;
        // 布局完成后、第一帧绘制前恢复位置，避免先闪到顶部。
        incoming.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                incoming.getViewTreeObserver().removeOnPreDrawListener(this);
                if(incoming!=scroll)return true;
                incoming.scrollTo(0,y);
                return true;
            }
        });
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){
            if(previous!=null){
                previous.setEnabled(false);
                previous.animate().alpha(0f).translationX(dp(direction==1?-24:direction==-1?35:0))
                    .setDuration(290).setInterpolator(ease).withEndAction(()->stage.removeView(previous)).start();
            }
            panel.setAlpha(direction==2?0.85f:0f);
            float width=getResources().getDisplayMetrics().widthPixels;
            panel.setTranslationX(direction==1?width*.23f:direction==-1?-width*.1f:0);
            panel.setTranslationY(dp(direction==0?20:0));
            panel.animate().alpha(1f).translationX(0).translationY(0)
                .setDuration(direction==0?420:direction==2?215:410).setInterpolator(ease).start();
        }else if(previous!=null)stage.removeView(previous);
        int pad=Math.max(dp(17),(getResources().getDisplayMetrics().widthPixels-dp(570))/2);
        list.setPadding(pad,dp(12),pad,dp(52));
        navigationBar=null;
        if(id==WELCOME || id==-1)applySafeSpacing();
        notice=text(list,"",14,0xffed7550,false);notice.setVisibility(View.GONE);
        try {
            p=book.getJSONArray("profiles").getJSONObject(book.getInt("index"));
            if(id==WELCOME){welcome();return;}
            if(id==-1){home();return;}
            LinearLayout navigation=new LinearLayout(this);
            navigation.setGravity(Gravity.CENTER_VERTICAL);
            navigation.setPadding(pad,dp(8),pad,dp(8));
            navigation.setClickable(true);
            panel.addView(navigation,-1,-2);
            TextView back=text(navigation,"‹  返回",16,blue,true);
            back.setBackground(glassButton(0));
            back.setClipToOutline(true);
            back.setPadding(dp(15),dp(6),dp(15),dp(6));
            back.setMinHeight(dp(42));
            back.setGravity(Gravity.CENTER);
            action(back,this::goBack);
            TextView profile=text(navigation,(id>=10 || id==7)?"KK Study  ·  "+installed(getPackageName()):p.optString("name")+"  ·  自动保存",12,sub,false);
            profile.setSingleLine();
            profile.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            profile.setGravity(Gravity.END);
            profile.setPadding(dp(12),0,dp(4),0);
            stretch(profile);
            navigationBar=navigation;
            applySafeSpacing();
            View mist=addNavigationGlass(panel,incoming,list,navigation);
            TextView heading=text(list,titles[id],30,ink,true);
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            heading.setPivotX(0);
            incoming.setOnScrollChangeListener((v,x,scrollY,oldX,oldY)->{
                float amount=Math.min(1f,Math.max(0f,(float)scrollY/dp(46)));
                navigation.getBackground().setAlpha(Math.round(255*amount));
                mist.setAlpha(.42f*amount);
                mist.invalidate();
                heading.setScaleX(1-.24f*amount);heading.setScaleY(1-.24f*amount);
                heading.setTranslationY(-dp(4)*amount);
            });
            if(id<=3)model(id);
            else if(id==4)profiles();
            else if(id==5)advanced();
            else if(id==6)logs();
            else if(id==7)environment();
            else if(id==8)backup();
            else if(id==9)manual();
            else if(id==10)about();
            else if(id==11)declaration();
            else if(id==12)guide();
        }catch(Exception e){warn("页面加载失败，请检查配置");}
    }
    static boolean noticeAccepted(Context context) {
        return context.getSharedPreferences("onboarding",MODE_PRIVATE)
            .getInt("notice",0) >= NOTICE_REVISION;
    }

    private void brandCard(String caption) {
        gap(12);
        LinearLayout banner=line(list,false);
        banner.setBackground(new UsageBackdrop());
        banner.setClipToOutline(true);
        banner.setPadding(dp(19),dp(18),dp(19),dp(20));
        LinearLayout header=line(banner,true);
        ImageView mark=new ImageView(this);
        mark.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        header.addView(mark,dp(44),dp(44));
        TextView title=text(header,"KK Study",24,Color.WHITE,true);
        title.setPadding(dp(10),0,0,0);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        stretch(title);
        TextView version=text(header,"v"+installed(getPackageName()),12,Color.WHITE,true);
        version.setBackground(round(0x33ffffff,16));
        version.setPadding(dp(10),dp(5),dp(10),dp(5));
        TextView detail=text(banner,caption,14,0xffe1edff,false);
        detail.setPadding(0,dp(15),0,0);
    }

    private void detailRow(String title,String description) {
        LinearLayout item=line(card,false);
        item.setPadding(0,dp(9),0,dp(9));
        text(item,title,15,ink,true);
        TextView descriptionView=text(item,description,13,sub,false);
        descriptionView.setLineSpacing(dp(3),1);
    }

    private void groupAnnouncement() {
        section("公告");
        LinearLayout group = row();
        stretch(text(group,"QQ 交流群  ·  "+QQ_GROUP,15,ink,true));
        TextView copy = text(group,"复制群号",13,blue,true);
        copy.setPadding(dp(10),dp(6),dp(10),dp(6));
        copy.setBackground(round(tint,16));
        Runnable reset = () -> copy.setText("复制群号");
        action(group,()->{
            android.content.ClipboardManager clipboard = getSystemService(android.content.ClipboardManager.class);
            if (clipboard == null) {
                warn("剪贴板不可用，请手动记录群号");
                return;
            }
            try {
                clipboard.setPrimaryClip(ClipData.newPlainText("KK Study QQ 群号",QQ_GROUP));
                copy.setText("已复制");
                copy.removeCallbacks(reset);
                copy.postDelayed(reset,1800);
            } catch (SecurityException error) {
                warn("系统未允许复制，请手动记录群号");
            }
        });
    }

    private void declaration() {
        groupAnnouncement();
        section("个人使用许可");
        note("KK Study 永久免费。允许个人学习和自用修改。未经许可，禁止转售、付费分发及商业打包。");
        linkRow("官方来源  ·  github.com/kttt666/kkstudy",()->openLink(new Intent(Intent.ACTION_VIEW,Uri.parse(PROJECT))));
        section("免责声明");
        detailRow("日常练习","仅限个人学习与日常练习。请遵守学校和平台规定，自行核对答案并对使用行为负责。");
        divider();
        detailRow("模型与费用","模型可能答错。测试和分析会调用你配置的服务，费用由服务商按用量收取。");
        section("隐私与数据");
        detailRow("发给谁","题目文字发给所选模型。按键触发的 U 校园听力主录音和手选音频发给语音服务，转写文字用于答题。题区图片、检索词按设置发给对应服务商。");
        divider();
        detailRow("保存在本机","配置与密钥加密保存。备份包含密钥，请保管好文件和密码。运行记录保留最近 80 条状态。最近参考答案和智能缓存仅在内存保留 5 分钟，可在高级设置清空。");
    }

    private void welcome() {
        brandCard("欢迎使用  ·  KK Study 永久免费");
        declaration();
        gap(12);
        CheckBox agree=new CheckBox(this);
        agree.setText("我已阅读并理解以上说明");
        agree.setTextColor(ink);
        agree.setTextSize(14);
        agree.setMinHeight(dp(46));
        agree.setButtonTintList(ColorStateList.valueOf(blue));
        list.addView(agree,-1,-2);
        gap(4);
        TextView proceed=button(list,"同意并继续",true,()->{
            if (!agree.isChecked() || page!=WELCOME) return;
            boolean saved=getSharedPreferences("onboarding",MODE_PRIVATE)
                .edit().putInt("notice",NOTICE_REVISION).commit();
            if (!saved) {
                warn("无法保存确认状态，请检查存储空间后重试");
                return;
            }
            nav.page=-1;
            nav.open(12,0);
            render(1);
        });
        proceed.setEnabled(false);
        proceed.setAlpha(.46f);
        agree.setOnCheckedChangeListener((view,checked)->{
            proceed.setEnabled(checked);
            proceed.animate().alpha(checked?1f:.46f).setDuration(180).start();
        });
        gap(8);
        button(list,"暂不使用",false,this::finish);
    }

    private void guide() {
        section(null);
        detailRow("01   启用模块","打开 LSPosed，在模块中启用 KK Study，勾选学习通、易班或 U 校园。完全退出并重新打开勾选的应用。");
        divider();
        detailRow("02   配置文字模型","在首页填写接口地址、密钥和模型名称，点「测试文字模型」。已有配置可直接沿用。");
        divider();
        detailRow("03   开始练习","在高级设置开启「音量下键自动作答」。进入日常练习，完整显示一道题，短按一次音量下键。");
        section("首次打开授权");
        note("若系统询问是否允许打开 KK Study，可选「允许一次」或「始终允许」。权限由系统管理，你可以在发起应用的详情页调整链式启动设置。");
        for(int i=0;i<targets.length;i++){
            final int index=i;
            if(!"未检测到".equals(installed(targets[i]))){
                linkRow(targetNames[i]+"应用详情",()->openLink(new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+targets[index]))));
            }
        }
        gap(18);
        button(list,"完成",true,this::goBack);
    }

    private void linkRow(String title,Runnable run) {
        LinearLayout link=row();
        stretch(text(link,title,15,ink,true));
        text(link,"↗",18,blue,true);
        action(link,run);
    }

    private void openLink(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException error) { warn("系统无法打开该页面"); }
    }

    private void about() {
        brandCard("永久免费  ·  仅限个人非商业使用");
        groupAnnouncement();
        section("使用与隐私");
        menu(12,"模块启用与系统授权");
        menu(11,"个人许可、隐私与接口费用");
        section("项目");
        note("允许个人学习和自用修改。未经许可，禁止转售、付费分发及商业打包。");
        linkRow("官方来源  ·  github.com/kttt666/kkstudy",()->openLink(new Intent(Intent.ACTION_VIEW,Uri.parse(PROJECT))));
        linkRow("完整许可条款",()->openLink(new Intent(Intent.ACTION_VIEW,Uri.parse(PROJECT+"/blob/main/LICENSE.md"))));
        linkRow("更新日志",()->openLink(new Intent(Intent.ACTION_VIEW,Uri.parse(PROJECT+"/blob/main/docs/CHANGELOG.md"))));
        gap(18);
        button(list,"查看最新版本",false,()->openLink(new Intent(Intent.ACTION_VIEW,Uri.parse(PROJECT+"/releases/latest"))));
    }

    // 仅读取应用可见的线索，不运行命令或发起授权请求。
    private String rootHint() {
        try {
            for(String path:new String[]{"/system/bin/su","/system/xbin/su","/sbin/su","/su/bin/su"}){
                if(new File(path).isFile())return "发现 su 文件";
            }
            for(String pkg:new String[]{"com.topjohnwu.magisk","me.weishu.kernelsu","me.bmax.apatch"}){
                if(!"未检测到".equals(installed(pkg)))return "发现管理器";
            }
            return "未发现线索";
        } catch (SecurityException ignored) { return "无法判断"; }
    }

    private TextView statusRow(String label,String value) {
        LinearLayout item=row();
        stretch(text(item,label,15,ink,true));
        TextView result=text(item,value,13,sub,true);
        result.setPadding(dp(9),dp(4),dp(9),dp(4));
        result.setGravity(Gravity.CENTER);
        result.setMaxWidth(getResources().getDisplayMetrics().widthPixels/2);
        return result;
    }

    private void environment() {
        section("模块响应");
        for(int i=0;i<targets.length;i++){
            String version=installed(targets[i]);
            String label=targetNames[i];
            if(!"未检测到".equals(version))label+="  "+version;
            appStatus[i]=statusRow(label,"检测中…");
        }
        health=text(card,"",13,sub,false);
        health.setPadding(0,dp(4),0,dp(14));
        section("设备环境");
        statusRow("LSPosed 管理器",installed("org.lsposed.manager"));
        rootStatus=statusRow("Root 线索","检测中…");
        note("仅检查可见的文件和管理器，结果仅供参考。KK Study 无需申请 Root 权限。");
        section("接口配置");
        for(int i=0;i<4;i++){
            String issue=Provider.issue(p,i,false);
            statusRow(titles[i],issue.isEmpty()?"配置完整":issue);
        }
        note("仅检查当前方案的配置，不调用模型。");
        gap(14);
        button(list,"重新检测",true,this::probe);
        gap(10);
        button(list,"查看授权指南",false,()->show(12));
        probe();
    }

    private void home(){
        gap(6);
        LinearLayout header=line(list,true);
        ImageView mark=new ImageView(this);
        mark.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        header.addView(mark,dp(38),dp(38));
        TextView title=text(header,"KK Study",24,ink,true);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(-.04f);
        title.setPadding(dp(9),0,dp(5),0);
        title.setSingleLine();
        title.setAutoSizeTextTypeUniformWithConfiguration(14,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        stretch(title);
        LinearLayout status=line(header,true);
        status.setLayoutParams(new LinearLayout.LayoutParams(-2,dp(44)));
        status.setPadding(dp(9),0,dp(3),0);
        statusDot=new View(this);
        statusDot.setBackground(round(sub,4));
        status.addView(statusDot,dp(7),dp(7));
        state=text(status,"检测中",12,sub,true);
        state.setPadding(dp(6),0,0,0);
        text(status,"  ›",16,sub,false);
        action(status,()->show(7));
        usageCard();
        activeJobs=line(list,false);
        refreshJobs.run();
        gap(14);
        LinearLayout shortcuts=line(list,true);
        shortcut(shortcuts,4,p.optString("name"));
        shortcuts.addView(new View(this),dp(12),1);
        shortcut(shortcuts,5,p.optBoolean("enabled")?"自动作答已开启":"自动作答已关闭");
        section("模型与搜索");
        for(int i=0;i<4;i++){
            String desc=i==3&&Config.mode(p)==0?"已关闭":Config.ready(p,i)?(i==3?new String[]{"已关闭","智能联网","始终联网"}[Config.mode(p)]:p.optString("f"+(3*i+2))):"待配置";
            menu(i,desc);
        }
        section("工具");
        menu(9,null);menu(6,null);menu(7,null);menu(8,null);menu(10,"使用指南、隐私与更新记录");
        gap(20);
        TextView footer=text(list,"KK Study   ·   "+installed(getPackageName()),12,sub,false);
        footer.setGravity(Gravity.CENTER);
        footer.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        probe();
    }
    private void shortcut(LinearLayout parent,int id,String subtitle){
        LinearLayout box=line(parent,false);
        stretch(box);
        int[] shades=dark?new int[]{0xff333f5d,0xf5222b44,0xff1c243b}:
            new int[]{0xfaffffff,id==4?0xd4e1efff:0xdbece8ff,0xf9ffffff};
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TR_BL,shades);
        glass.setCornerRadius(dp(22));
        glass.setStroke(Math.max(1,dp(1)),dark?0x4affffff:0xfaffffff);
        box.setBackground(glass);
        box.setClipToOutline(true);
        box.setElevation(dp(3));
        box.setOutlineAmbientShadowColor(0xff788ac2);
        box.setOutlineSpotShadowColor(0xff7387bf);
        box.setPadding(dp(16),dp(14),dp(16),dp(13));
        LinearLayout top=line(box,true);
        icon(top,id,34);
        View space=new View(this);
        top.addView(space,new LinearLayout.LayoutParams(0,1,1));
        text(top,"›",22,sub,false);
        box.addView(new View(this),1,dp(7));
        text(box,titles[id],16,ink,true);
        TextView detail=text(box,subtitle,12,sub,false);
        detail.setSingleLine();
        detail.setEllipsize(TextUtils.TruncateAt.END);
        action(box,()->show(id));
    }
    private void usageCard(){
        gap(18);
        card=line(list,false);
        card.setBackground(new UsageBackdrop());
        card.setClipToOutline(true);
        card.setPadding(dp(20),dp(18),dp(20),dp(17));
        card.setElevation(dp(4));
        if(Build.VERSION.SDK_INT>=28){
            card.setOutlineAmbientShadowColor(0xff375acf);
            card.setOutlineSpotShadowColor(0xff375acf);
        }
        LinearLayout header=line(card,true);
        TextView label=text(header,"Token 用量",16,Color.WHITE,true);
        stretch(label);
        label.setSingleLine();
        label.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        GlassSelector selector=new GlassSelector(this);
        periods=selector;
        header.addView(selector,new LinearLayout.LayoutParams(-2,-2));
        String[] labels={"今日","本月","累计"};
        for(int i=0;i<labels.length;i++){
            int index=i;
            TextView tab=text(selector,labels[i],13,Color.WHITE,true);
            tab.setGravity(Gravity.CENTER);
            tab.setMinWidth(dp(46));
            tab.setMinHeight(dp(31));
            tab.setPadding(dp(5),dp(4),dp(5),dp(4));
            tab.setBackground(round(Color.TRANSPARENT,20));
            tab.setClipToOutline(true);
            action(tab,()->{
                if(index==usageRange)return;
                usageRange=index;
                updateUsage();
                if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                    usageTotal.animate().cancel();
                    usageTotal.setAlpha(.55f);
                    usageTotal.animate().alpha(1f).setDuration(300).setInterpolator(ease).start();
                }
            });
        }
        gapInside(8);
        usageTotal=text(card,"0",44,Color.WHITE,true);
        usageTotal.setTypeface(Typeface.DEFAULT_BOLD);
        usageTotal.setLetterSpacing(-.035f);
        usageTotal.setSingleLine();
        usageTotal.setAutoSizeTextTypeUniformWithConfiguration(14,44,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        usageTotal.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(62)));
        gapInside(13);
        usageBar=line(card,true);
        usageBar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(4)));
        usageBar.setBackground(round(0x35ffffff,3));
        usageBar.setClipToOutline(true);
        gapInside(10);
        LinearLayout details=line(card,true);
        usageInput=usageLabel(details,0xff65edff);
        usageOutput=usageLabel(details,0xffe0c1ff);
        usageNote=text(card,"",12,0xffe1e9ff,false);
        updateUsage();
    }
    private TextView usageLabel(LinearLayout parent,int color){
        TextView label=text(parent,"",14,Color.WHITE,false);
        GradientDrawable dot=round(color,4);
        dot.setBounds(0,0,dp(8),dp(8));
        label.setCompoundDrawables(dot,null,null,null);
        label.setCompoundDrawablePadding(dp(6));
        stretch(label);
        return label;
    }
    private void updateUsage(){
        if(page!=-1 || usageNote==null)return;
        periods.select(usageRange);
        TokenUsage usage=TokenUsage.read(this,usageRange);
        java.text.NumberFormat format=java.text.NumberFormat.getIntegerInstance(Locale.CHINA);
        boolean unknown=usage.missing>0 && usage.total==0;
        usageTotal.setText(unknown?"—":format.format(usage.total));
        usageInput.setText("输入  "+(usage.partial || unknown?"—":format.format(usage.input)));
        usageOutput.setText("输出  "+(usage.partial || unknown?"—":format.format(usage.output)));
        usageBar.removeAllViews();
        if(!usage.partial && usage.total>0){
            addBar(usage.input,0xff65edff);
            addBar(usage.output,0xffe0c1ff);
        }
        String note=usage.partial?"部分接口仅提供总量":"";
        if(usage.missing>0)note+=(note.isEmpty()?"":" · ")+usage.missing+" 次请求未返回用量";
        usageNote.setText(note);
        usageNote.setVisibility(note.isEmpty()?View.GONE:View.VISIBLE);
    }
    private void addBar(long amount,int color){
        if(amount<=0)return;
        View segment=new View(this);
        segment.setBackgroundColor(color);
        usageBar.addView(segment,new LinearLayout.LayoutParams(0,-1,(float)amount));
    }
    private String installed(String pkg) {
        try{return getPackageManager().getPackageInfo(pkg,0).versionName;}
        catch(Exception e){return "未检测到";}
    }
    private int checkId;
    private final int[] versions=new int[targets.length];
    private void probe(){
        int id=++checkId;
        if(state==null&&health==null)return;
        Arrays.fill(versions,0);
        if (health!=null) {
            rootStatus.setText(rootHint());
            for(TextView label:appStatus)label.setText("检测中…");
            health.setText("正在确认模块响应…");
        }
        handler.postDelayed(()->displayStatus(id),1600);
        for(int i=0;i<targets.length;i++){
            int index=i;
            Intent intent=new Intent("cn.practice.light.CHECK").setPackage(targets[i]);
            intent.putExtra("debug",getSharedPreferences("display",0).getBoolean("debug",false));
            intent.putExtra("reply",new ResultReceiver(handler){
                protected void onReceiveResult(int code,Bundle data){
                    if(id!=checkId)return;
                    versions[index]=code;
                    displayStatus(id);
                }
            });
            try{sendBroadcast(intent);}catch(RuntimeException ignored){}
        }
    }
    private String status(int index){
        int version=versions[index];
        return version==37?"已激活":version==0?"等待响应":"请重启应用";
    }
    private void displayStatus(int id){
        if(id!=checkId || isDestroyed())return;
        boolean ready=false;
        for(int version:versions)if(version==37)ready=true;
        if(state!=null){
            state.setText(ready?"已激活":"等待应用");
            statusDot.setBackground(round(ready?0xff34c759:0xffff9f0a,5));
        }
        if(health!=null){
            for(int i=0;i<targets.length;i++){
                boolean missing="未检测到".equals(installed(targets[i]));
                appStatus[i].setText(versions[i]==0 && missing ? "未检测到" : status(i));
                boolean active=versions[i]==37;
                appStatus[i].setTextColor(active?(dark?0xff79efc6:0xff067654):sub);
                appStatus[i].setBackground(round(active?0x2427ce96:0x168088aa,12));
            }
            health.setText(ready?"已收到模块响应。只需启用你使用的应用。":
                "请在 LSPosed 勾选目标应用，完全退出并重新打开它，再点重新检测。");
        }
    }

    private void model(int group){
        int base=group*3;
        section("接口配置");
        if(group==1||group==2) toggle("共用文字接口地址和密钥","share"+group,false,true);
        if(group==3){
            field("Tavily 密钥","f9",true);
            select("联网方式","net",new String[]{"关闭","智能联网","始终联网"},Config.mode(p));
            toggle("检索失败时仅用模型分析","fallback",true,false);
            note("智能联网由文字模型判断是否需要查资料。降级时会在运行记录标记未联网核实。");
        } else {
            boolean shared=group!=0 && p.optBoolean("share"+group);
            if(!shared) {
                EditText address=field("接口地址","f"+base,false);
                address.setHint("https://…/v1");
                TextView shape=text(card,"",13,sub,false);
                Runnable detect=()->{
                    String raw=address.getText().toString().trim();
                    shape.setText(raw.isEmpty()?"可粘贴完整地址或基础路径":"已识别 · "+Provider.detect(raw));
                };
                updates.add(detect);detect.run();
                toggle("直接使用完整路径","custom"+group,false,false);
                field("API 密钥","f"+(base+1),true);
            }
            EditText name=field("模型名称","f"+(base+2),false);
            name.setHint("手动输入或从列表选择");
            if(group==0) select("思考强度","effort",new String[]{"默认","关闭","极低","低","中","高","超高","最大"},0);
            note(group==0?"模型不支持所选强度时请改回默认。默认不发送强度参数。":shared?"共用时保留此前单独配置的地址和密钥。":"只填域名或基础路径即可自动补全接口。");
            gap(12);
            LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
            button(list,"更新模型列表",false,()->runModel(group,true,panel,name));
            TextView cached=button(list,"从缓存选择",false,()->{
                JSONArray saved=p.optJSONArray("cache"+group);
                if(saved==null)return;
                String[] names=new String[saved.length()];
                for(int i=0;i<names.length;i++)names[i]=saved.optString(i);
                panel.removeAllViews();chooseModel(names,panel,name);
            });
            Runnable cacheState=()->{
                cached.setVisibility(p.has("cache"+group)?View.VISIBLE:View.GONE);
                if(!p.has("cache"+group))panel.setVisibility(View.GONE);
            };
            updates.add(cacheState);cacheState.run();
            list.addView(panel,-1,-2);
        }
        gap(10);
        TextView check=text(list,"",14,sub,false);
        Runnable validate=()->{
            String issue=Provider.issue(p,group,false);
            String status="✓  配置格式完整";
            if(group==2)status=Provider.qwenAudio(p.optString("f8"))?"✓  自动识别 · 千问语音转写":"✓  自动识别 · Whisper 兼容转写";
            check.setText(issue.isEmpty()?status:issue);
            check.setTextColor(issue.isEmpty()?blue:sub);
        };
        updates.add(validate);validate.run();gap(7);
        button(list,"测试"+titles[group],true,()->runModel(group,false,null,null));
        loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        loading.setIndeterminate(true);loading.setVisibility(View.GONE);list.addView(loading,-1,dp(12));
        stop=button(list,"取消当前请求",false,()->Jobs.cancel(testTask(group)));
        stop.setVisibility(Jobs.active(testTask(group))?View.VISIBLE:View.GONE);
        result=text(list,p.optString("last"+group,"测试使用内置样例，可能消耗接口额度。"),14,sub,false);
    }
    private TextView result,stop;
    private ProgressBar loading;
    private final boolean[] working=new boolean[4];
    private void runModel(int group,boolean fetch,LinearLayout panel,EditText name){
        String issue=Provider.issue(p,group,fetch);
        if(!issue.isEmpty()){result.setText(issue);return;}
        if(working[group]||Jobs.active(testTask(group))){result.setText("正在请求，请稍候");return;}
        flush();
        try {
            JSONObject config=new JSONObject(p.toString());
            int token=tick;
            String[] values=Config.values(config,group);
            if(fetch){panel.removeAllViews();panel.setVisibility(View.GONE);}
            working[group]=true;
            loading.setVisibility(View.VISIBLE);stop.setVisibility(View.VISIBLE);
            result.setText(fetch?"正在获取模型…":"正在连接…");
            if(!Jobs.start(testTask(group),()->{
                long start=SystemClock.elapsedRealtime();
                String message;String[] choices=null;boolean ok=false;
                try {
                    Network.begin(this,config);
                    if(fetch) {
                        choices=Models.parse(Network.request(Models.endpoint(values[0],"models"),values[1],null,null));
                        message=choices.length+" 个模型可选";
                    } else {
                        message=ConnectionTest.run(this,group,values);
                        ok=!message.contains("不符")&&!message.contains("未按");
                    }
                }catch(Exception e){message=Solver.safe(e);}
                long ms=SystemClock.elapsedRealtime()-start;
                if(Jobs.stopped()){message="已取消";ok=false;choices=null;}
                String output=message+"\n"+Jobs.timings(ms);
                String[] names=choices;boolean success=ok;
                Config.record(this,titles[group]+(fetch?"列表":"测试")+" · "+message,ms);
                handler.post(()->{
                    working[group]=false;
                    if(isDestroyed())return;
                    if(page==group){loading.setVisibility(View.GONE);stop.setVisibility(View.GONE);}
                    if(token!=tick)return;
                    try {
                        if(!Arrays.equals(values,Config.values(p,group))){result.setText("配置已变化，请重新测试");return;}
                        result.setText(output);
                        if(fetch && names!=null){
                            JSONArray cache=new JSONArray();
                            for(int i=0;i<Math.min(names.length,2000);i++)cache.put(names[i]);
                            put("cache"+group,cache);flush();chooseModel(names,panel,name);
                        }
                        if(!fetch){
                            put("test"+group,success?"测试通过":"测试失败");
                            put("last"+group,Config.now()+"  "+output);flush();
                        }
                    }catch(Exception e){result.setText("请核对接口地址");}
                });
            })){working[group]=false;loading.setVisibility(View.GONE);stop.setVisibility(View.GONE);result.setText("已有任务运行中");}
        }catch(Exception e){result.setText(Solver.safe(e));}
    }
    private void chooseModel(String[] names,LinearLayout panel,EditText name){
        expand(panel,true);panel.setBackground(round(paper,17));panel.setPadding(dp(12),dp(9),dp(12),dp(9));
        EditText search=new EditText(this);search.setHint("搜索模型");search.setTextColor(ink);search.setHintTextColor(sub);search.setSingleLine();panel.addView(search);
        ListView choices=new ListView(this);
        int group=page;
        String fav="fav"+group,recent="recent"+group;
        ArrayList<String> stars=history(fav),used=history(recent);
        ArrayList<String> filtered=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return filtered.size();}
            public String getItem(int i){return filtered.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int pos,View old,ViewGroup parent){
                String value=getItem(pos);
                LinearLayout r=new LinearLayout(Main.this);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(50));
                TextView model=text(r,(value.equals(name.getText().toString())?"✓  ":"")+value,14,ink,false);
                stretch(model);
                TextView star=text(r,stars.contains(value)?"★":"☆",23,stars.contains(value)?0xfff6a821:sub,false);
                star.setGravity(Gravity.CENTER);star.setWidth(dp(44));star.setMinHeight(dp(45));
                action(star,()->{
                    if(!stars.remove(value))stars.add(0,value);
                    put(fav,new JSONArray(stars));search.setText(search.getText().toString());search.setSelection(search.length());
                });
                action(model,()->{
                    used.remove(value);used.add(0,value);if(used.size()>8)used.remove(used.size()-1);
                    put(recent,new JSONArray(used));name.setText(value);flush();expand(panel,false);result.setText("已选择模型，请测试连通性");
                });
                return r;
            }
        };
        choices.setAdapter(adapter);choices.setNestedScrollingEnabled(true);
        panel.addView(choices,-1,dp(235));
        button(panel,"收起列表",false,()->expand(panel,false));
        HashSet<String> available=new HashSet<>(Arrays.asList(names));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable input){
                String term=input.toString().trim().toLowerCase(Locale.ROOT);
                LinkedHashSet<String> sorted=new LinkedHashSet<>(stars);
                sorted.addAll(used);sorted.addAll(Arrays.asList(names));
                filtered.clear();
                for(String item:sorted)if(available.contains(item)&&item.toLowerCase(Locale.ROOT).contains(term))filtered.add(item);
                adapter.notifyDataSetChanged();
            }
        });
        search.setText("");
    }
    private ArrayList<String> history(String key){
        ArrayList<String> out=new ArrayList<>();JSONArray data=p.optJSONArray(key);
        if(data!=null)for(int i=0;i<data.length();i++)out.add(data.optString(i));
        return out;
    }
    private void advanced(){
        if(Build.VERSION.SDK_INT>=31){
            section("外观");
            SharedPreferences prefs=getSharedPreferences("display",0);
            LinearLayout r=row();stretch(text(r,"跟随系统主题色",15,ink,false));
            Switch sw=settingSwitch(prefs.getBoolean("system",false));r.addView(sw);
            sw.setOnCheckedChangeListener((v,b)->{prefs.edit().putBoolean("system",b).apply();show(page);});
            action(r,sw::toggle);
        }
        section("通用识题");
        toggle("通用识题","general",true,false);
        note("学习通、易班、U 校园内音量下键专用于识题，未识别到题目时也不会调低音量。专用适配未匹配时自动尝试通用识题。其他学习应用请在下方授权并在 LSPosed 勾选。");
        LinearLayout appsRow=row();
        stretch(text(appsRow,"授权其他学习应用",15,ink,false));
        text(appsRow,"›",22,sub,true);
        action(appsRow,this::studyApps);
        section("智能缓存");
        toggle("复用题目、材料、转写和上下文","smartCache",true,false);
        note("按应用和配置方案区分，最多保留 64 项，5 分钟后失效。图片和听力音频只缓存识别文字。");
        LinearLayout clear=row();
        text(clear,"清空缓存和最近答案",15,blue,true);
        action(clear,()->{StudyCache.clear();SessionTrace.clearAnswer();warn("已清空");});
        section("调试");
        SharedPreferences tracePrefs=getSharedPreferences("display",0);
        LinearLayout debugRow=row();stretch(text(debugRow,"显示调试面板",15,ink,false));
        Switch debug=settingSwitch(tracePrefs.getBoolean("debug",false));debugRow.addView(debug);
        action(debugRow,debug::toggle);
        debug.setOnCheckedChangeListener((view,enabled)->{
            tracePrefs.edit().putBoolean("debug",enabled).apply();
            for(String target:targets){
                try{sendBroadcast(new Intent("cn.practice.light.CHECK").setPackage(target).putExtra("debug",enabled));}
                catch(Exception ignored){}
            }
            if(!enabled){
                SessionTrace.clear();
            }
        });
        note("进入练习题后显示就绪条，按音量下键后查看响应。运行记录可查看最近一次详情，关闭后清空。");
        menu(6,"查看最近一次调试");
        section("作答");
        toggle("音量下键自动作答","enabled",false,false);
        toggle("允许覆盖已有答案","overwrite",true,false);
        note("开启后，按音量下键会重新核对已有答案，只修改与模型回复不同的部分。模型也可能答错。");
        toggle("允许发送题区图片","vision",false,false);
        select("单次读取超时","timeout",new String[]{"15 秒","30 秒","60 秒","120 秒","300 秒"},2);
        note("未完成的任务不会重复发起。域名解析或连接失败时自动重试一次，已发送的请求不重发。");
        section("思考与联网");menu(0,"思考强度、文字模型");menu(3,"联网方式、失败降级");
    }
    private void studyApps(){
        SharedPreferences prefs=getSharedPreferences("studyApps",MODE_PRIVATE);
        Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        android.content.pm.PackageManager pm=getPackageManager();
        TreeMap<String,String> choices=new TreeMap<>();
        for(android.content.pm.ResolveInfo info:pm.queryIntentActivities(launcher,0)){
            String name=info.activityInfo.packageName;
            if(name.equals(getPackageName()) || Arrays.asList(targets).contains(name) ||
                    (info.activityInfo.applicationInfo.flags&android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0)continue;
            choices.put(info.loadLabel(pm)+"\n"+name,name);
        }
        String[] names=choices.values().toArray(new String[0]);
        boolean[] checked=new boolean[names.length];
        for(int i=0;i<names.length;i++)checked[i]=prefs.getBoolean(names[i],false);
        new android.app.AlertDialog.Builder(this).setTitle("允许调用当前模型的学习应用")
            .setMultiChoiceItems(choices.keySet().toArray(new String[0]),checked,(d,i,on)->checked[i]=on)
            .setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,which)->{
                SharedPreferences.Editor edit=prefs.edit().clear();
                for(int i=0;i<names.length;i++)if(checked[i])edit.putBoolean(names[i],true);
                edit.apply();
                StudyCache.clear();
            }).show();
    }
    private void profiles() throws Exception {
        section("切换方案");
        JSONArray all=book.getJSONArray("profiles");
        for(int i=0;i<all.length();i++){
            int index=i;JSONObject item=all.getJSONObject(i);
            LinearLayout r=row();stretch(text(r,item.optString("name"),16,ink,true));
            boolean current=p==item;
            TextView badge=text(r,current?"●  使用中":"切换",13,current?blue:sub,true);
            if(current){
                badge.setBackground(round(tint,18));
                badge.setPadding(dp(11),dp(5),dp(11),dp(5));
            }
            action(r,()->{
                try {flush();book.put("index",index);dirty=true;show(4);}
                catch(Exception e){warn("切换失败");}
            });
        }
        section("当前方案");
        EditText title=field("方案名称",null,false);title.setText(p.optString("name"));
        title.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){if(!s.toString().trim().isEmpty())put("name",s.toString().trim());}
        });
        menu(0,null);menu(1,null);menu(2,null);menu(3,null);
        gap(14);
        button(list,"＋  新建空白方案",true,()->{
            try {
                if(all.length()>=50){warn("最多保存 50 套方案");return;}
                all.put(new JSONObject().put("name","方案 "+(all.length()+1)));
                book.put("index",all.length()-1);dirty=true;show(4);
            }catch(Exception e){warn("新建失败");}
        });
        sectionTitle("管理当前方案");
        TextView duplicate=button(list,"复制并切换到副本",false,()->{
            try{
                flush();
                if(all.length()>=50){warn("最多保存 50 套方案");return;}
                JSONObject copy=new JSONObject(p.toString());
                copy.put("name",p.optString("name")+" · 副本");
                all.put(copy);book.put("index",all.length()-1);dirty=true;show(4);
            }catch(Exception e){warn("复制失败");}
        });
        duplicate.setBackground(glassButton(blue));
        Drawable copyIcon=getDrawable(getResources().getIdentifier("copy","drawable",getPackageName())).mutate();
        copyIcon.setTint(blue);
        duplicate.setCompoundDrawablesRelativeWithIntrinsicBounds(copyIcon,null,null,null);
        duplicate.setPaddingRelative(dp(18),dp(9),dp(37),dp(9));
        int active=book.getInt("index");
        if(all.length()==1)return;
        gap(10);
        LinearLayout order=line(list,true);
        for(int shift:new int[]{-1,1}){
            int target=active+shift;
            if(shift>0)order.addView(new View(this),dp(10),1);
            TextView move=button(order,shift<0?"↑  上移":"↓  下移",false,()->{
                try{
                    flush();JSONObject other=all.getJSONObject(target);
                    all.put(target,p);all.put(active,other);
                    book.put("index",target);dirty=true;show(4);
                }catch(Exception e){warn("排序失败");}
            });
            stretch(move);
            move.setBackground(glassButton(0));
            if(target<0||target>=all.length()){
                move.setEnabled(false);
                move.setAlpha(.48f);
            }
        }
        gap(10);
        LinearLayout confirm=line(list,false);confirm.setVisibility(View.GONE);
        TextView remove=button(list,"删除当前方案",false,()->expand(confirm,confirm.getVisibility()!=View.VISIBLE));
        remove.setTextColor(dark?0xffff9991:0xffbb302b);
        remove.setBackground(glassButton(0xffef4444));
        text(confirm,"确认删除「"+p.optString("name")+"」和其中的密钥？删除后将切换到相邻方案。",14,ink,false);
        TextView delete=button(confirm,"确认删除",false,()->{
            try{
                flush();all.remove(active);
                book.put("index",Math.min(active,all.length()-1));
                dirty=true;show(4);
            }catch(Exception e){warn("删除失败");}
        });
        delete.setTextColor(remove.getCurrentTextColor());
        delete.setBackground(glassButton(0xffef4444));
        confirm.setPadding(0,0,0,dp(10));
    }
    private void logs(){
        String answer=SessionTrace.answer();
        if(!answer.isEmpty()){
            section("最近参考答案 · 5 分钟内可见");
            note(answer);
        }
        if(getSharedPreferences("display",0).getBoolean("debug",false)){
            section("调试详情 · 仅本次进程");
            TextView detail=text(card,SessionTrace.read(),14,ink,false);
            detail.setLineSpacing(dp(3),1);gapInside(8);
            button(card,"刷新详情",false,()->detail.setText(SessionTrace.read()));
            gapInside(8);
        }
        section("最近 80 条  ·  仅保存在本机");
        note("模型分析完成后，页面会单独回报填写结果。耗时从开始分析算起。");
        button(card,"刷新记录",false,()->render(2));
        String rows=getSharedPreferences("stats",0).getString("rows","暂无运行记录");
        for(String row:rows.split("\n")){
            divider();int split=row.indexOf("  ");
            gapInside(6);
            if(split>0)text(card,row.substring(0,split),12,sub,false);
            text(card,split<0?row:row.substring(split+2),15,ink,false);gapInside(6);
        }
    }
    private void manual(){
        section("手动分析");
        EditText prompt=field("练习题",null,false);prompt.setSingleLine(false);prompt.setMinLines(3);
        note("可附加一个不超过 10 MB 的 MP3，点击分析后发送一次。");
        gap(12);button(list,"选择 MP3",false,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/mpeg").addCategory(Intent.CATEGORY_OPENABLE),1));
        gap(10);button(list,"开始分析",true,()->{
            if(working[0])return;
            String input=prompt.getText().toString();
            Uri file=audio;audio=null;int token=tick;
            result.setText("正在分析…");working[0]=true;
            if(!Jobs.start("手动分析",()->{
                String reply;
                try{
                    byte[] clip=file==null?null:Network.read(getContentResolver().openInputStream(file),10485760);
                    if(clip!=null&&clip.length==0)throw new IOException();
                    reply=Solver.solve(this,input,null,clip,null,0);
                }catch(Exception e){reply=Solver.safe(e);}
                String output=reply;
                handler.post(()->{working[0]=false;if(tick==token&&!isDestroyed())result.setText(output);});
            })) {working[0]=false;result.setText("已有任务运行中");}
        });
        gap(10);button(list,"取消分析",false,()->Jobs.cancel("手动分析"));
        result=text(list,"",16,ink,false);result.setTextIsSelectable(true);
    }
    private void backup(){
        section("加密备份");
        note("含全部方案与密钥，不含历史记录。请单独保管密码，遗忘后无法恢复。导入会追加方案，不覆盖现有配置。");
        EditText pass=field("备份密码 · 至少 8 位",null,true);
        gap(14);
        for(int code=2;code<=3;code++){
            int action=code;
            button(list,code==2?"导出加密备份":"导入备份",code==2,()->{
                flush();password=pass.getText().toString();
                if(password.length()<8){result.setText("密码至少需要 8 个字符");return;}
                Intent intent=new Intent(action==2?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
                intent.setType(action==2?"application/octet-stream":"*/*").addCategory(Intent.CATEGORY_OPENABLE);
                if(action==2)intent.putExtra(Intent.EXTRA_TITLE,"kkstudy.kkb");
                startActivityForResult(intent,action);
            });gap(10);
        }
        result=text(list,"",14,sub,false);
        section("升级保护");
        note("首次升级时保留了旧版配置的加密副本。仅在本机可用，卸载或清除数据后无法恢复。");
        button(card,"将升级前配置添加为新方案",false,()->{
            try{append(Vault.original(),"升级前");}catch(Exception e){warn("恢复失败，原配置保持不变");}
        });gapInside(8);
    }
    private void append(JSONObject imported,String prefix) throws Exception {
        JSONObject next=new JSONObject(book.toString());
        JSONArray profiles=next.getJSONArray("profiles"), incoming=imported.getJSONArray("profiles");
        if(profiles.length()+incoming.length()>50){warn("导入后方案会超过 50 套");return;}
        for(int i=0;i<incoming.length();i++){
            JSONObject item=incoming.getJSONObject(i);
            item.put("name",prefix+" · "+item.optString("name"));
            profiles.put(item);
        }
        Vault.save(next);book=next;show(4);
    }
    protected void onActivityResult(int code,int status,Intent data){
        super.onActivityResult(code,status,data);
        String pass=password;password=null;
        if(status!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(code==1 && page==9){audio=uri;result.setText("已选择音频");return;}
        if(page!=8 || (code!=2 && code!=3))return;
        if(pass==null){result.setText("请重新输入密码并选择文件");return;}
        result.setText("处理中…");int token=tick;
        new Thread(()->{
            try{
                if(code==2){
                    byte[] bytes=Vault.exportData(pass);
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException();out.write(bytes);
                    }
                    handler.post(()->{if(token==tick)result.setText("已导出全部方案");});
                }else{
                    JSONObject incoming=Vault.readBackup(Network.read(getContentResolver().openInputStream(uri),16777216),pass);
                    handler.post(()->{
                        if(token!=tick)return;
                        try{append(incoming,"导入");}catch(Exception e){warn("导入失败，原配置保持不变");}
                    });
                }
            }catch(Exception e){handler.post(()->{if(token==tick)result.setText("请检查文件、密码和读写权限，原配置未变");});}
        }).start();
    }
}










