package cn.practice.light;

import android.animation.ValueAnimator;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

// 在控件自己的渲染层折射文字和图形，指尖位置随触摸更新。
@android.annotation.TargetApi(33)
final class GlassPress implements View.OnTouchListener {
    private static final String SOURCE=
        "uniform shader content; uniform float2 size, center; uniform float amount;"+
        "half4 main(float2 p){"+
        " float radius=min(size.x*.65,size.y*1.12);"+
        " float2 d=(p-center)/radius; float r=length(d);"+
        " float lens=1.-smoothstep(.05,1.,r);"+
        " float2 bend=d*radius*(.24*lens-.07*exp(-95.*(r-.79)*(r-.79)));"+
        " float2 margin=min(p,size-p);"+
        " float fade=smoothstep(0.,radius*.21,min(margin.x,margin.y));"+
        " float2 uv=clamp(p-bend*amount*fade,float2(.5),size-.5);"+
        " half4 color=content.eval(uv);"+
        " float edge=exp(-220.*(r-.83)*(r-.83));"+
        " float light=clamp(.52-dot(d,float2(.48,.73)),0.,1.);"+
        " float shine=amount*(.22*lens+.6*edge)*light;"+
        " float shade=amount*(.13*lens+.24*edge)*(1.-light);"+
        " color=mix(color,half4(.22,.50,1.,1.),half(shade));"+
        " return mix(color,half4(.91,.98,1.,1.),half(shine));"+
        "}";
    private final View target;
    private RuntimeShader shader;
    private ValueAnimator animation;
    private float amount;
    private boolean held;

    GlassPress(View target){this.target=target;}

    @Override public boolean onTouch(View child,MotionEvent event){
        if(!target.isHardwareAccelerated() || !ValueAnimator.areAnimatorsEnabled())return false;
        int action=event.getActionMasked();
        try{
            if(action==MotionEvent.ACTION_DOWN){
                if(shader==null)shader=new RuntimeShader(SOURCE);
                shader.setFloatUniform("size",target.getWidth(),target.getHeight());
                held=true;
                locate(child,event);
                animate(true,260);
            }else if(held && action==MotionEvent.ACTION_MOVE){
                locate(child,event);
                draw();
            }else if(held && (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL)){
                held=false;
                animate(false,action==MotionEvent.ACTION_CANCEL?125:420);
            }
        }catch(RuntimeException failure){
            if(animation!=null)animation.cancel();
            child.setOnTouchListener(null);
            reset();
            android.util.Log.w("KKGlass","触摸效果已降级 "+failure.getClass().getSimpleName());
        }
        return false;
    }

    private void locate(View child,MotionEvent event){
        float x=event.getX(),y=event.getY();
        if(child!=target){x+=child.getLeft();y+=child.getTop();}
        shader.setFloatUniform("center",x,y);
    }

    private void animate(boolean pressed,long duration){
        if(animation!=null)animation.cancel();
        animation=ValueAnimator.ofFloat(amount,pressed?1f:0f);
        animation.setDuration(duration);
        animation.setInterpolator(pressed?new PathInterpolator(.3f,.35f,.24f,1f)
            :new PathInterpolator(.28f,.15f,.18f,1f));
        animation.addUpdateListener(frame->{
            amount=(float)frame.getAnimatedValue();
            if(amount==0 || !target.isAttachedToWindow()){
                reset();
                return;
            }
            try{draw();}
            catch(RuntimeException failure){
                frame.cancel();
                held=false;
                reset();
            }
        });
        animation.start();
    }

    private void draw(){
        shader.setFloatUniform("amount",amount);
        target.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader,"content"));
        if(target.getClipToOutline()){
            target.setScaleX(1+.018f*amount);
            target.setScaleY(1-.037f*amount);
        }
    }

    private void reset(){
        amount=0;
        target.setRenderEffect(null);
        target.setScaleX(1);
        target.setScaleY(1);
    }
}
