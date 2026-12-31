package cn.practice.light;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

final class GlassSelector extends LinearLayout {
    private final GradientDrawable lens;
    private final float density;
    private int selected=-1;
    private float position,stretch;
    private ValueAnimator motion;
    private View.OnTouchListener press;

    @android.annotation.TargetApi(33)
    void attachPress(View tab){
        if(press==null)press=new GlassPress(this);
        tab.setOnTouchListener(press);
    }

    GlassSelector(Context context){
        super(context);
        density=getResources().getDisplayMetrics().density;
        int inset=Math.round(3*density);
        setPadding(inset,inset,inset,inset);
        setBackground(glass(new int[]{0x49ffffff,0x1bafceff,0x28213969,0x36c4e6ff},0x60ffffff));
        lens=glass(new int[]{0xfeffffff,0xddd6edff,0xc8c2d6ff,0xf2ffffff},0xf5ffffff);
        setClipToOutline(true);
        setWillNotDraw(false);
    }

    private GradientDrawable glass(int[] colors,int rim){
        GradientDrawable layer=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,colors);
        layer.setCornerRadius(50*density);
        layer.setStroke(Math.max(1,Math.round(.65f*density)),rim);
        return layer;
    }

    void select(int index){
        if(index<0 || index>=getChildCount() || index==selected)return;
        if(motion!=null)motion.cancel();
        selected=index;
        for(int i=0;i<getChildCount();i++)getChildAt(i).setSelected(i==index);
        if(!isLaidOut() || !ValueAnimator.areAnimatorsEnabled()){
            move(index,0);
            return;
        }
        float start=position;
        motion=ValueAnimator.ofFloat(0,1);
        motion.setInterpolator(new PathInterpolator(.32f,.14f,.2f,1f));
        motion.setDuration(420);
        motion.addUpdateListener(animation->{
            float t=(float)animation.getAnimatedValue();
            move(start+(index-start)*t,(float)Math.sin(t*Math.PI));
        });
        motion.start();
    }

    private void move(float value,float expansion){
        position=value;
        stretch=expansion;
        for(int i=0;i<getChildCount();i++){
            TextView label=(TextView)getChildAt(i);
            label.setTextColor(Math.abs(i-value)<.53f?0xff102755:Color.WHITE);
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(selected<0 || selected>=getChildCount())return;
        // 以实际文字布局定位，切换中段横向舒展，到达后收回。
        int leftIndex=(int)position;
        View from=getChildAt(leftIndex);
        View to=getChildAt(Math.min(leftIndex+1,getChildCount()-1));
        float fraction=position-leftIndex;
        float left=from.getLeft()+(to.getLeft()-from.getLeft())*fraction;
        float right=from.getRight()+(to.getRight()-from.getRight())*fraction;
        int inset=Math.round(density*stretch);
        lens.setBounds(Math.round(left-6*density*stretch),getPaddingTop()+inset,
            Math.round(right+6*density*stretch),getHeight()-getPaddingBottom()-inset);
        lens.draw(canvas);
    }

    @Override protected void onDetachedFromWindow(){
        if(motion!=null)motion.cancel();
        super.onDetachedFromWindow();
    }
}
