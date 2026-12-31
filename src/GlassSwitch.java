package cn.practice.light;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.Switch;

// 保留系统的触摸、无障碍和滑动行为，沿原生滑块位置绘制完整圆钮。
final class GlassSwitch extends Switch {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.animation.ArgbEvaluator colors=new android.animation.ArgbEvaluator();
    private final float unit;
    private final int off;

    GlassSwitch(Context context,boolean checked,boolean dark){
        super(context);
        off=dark?0xff606b82:0xff939eb5;
        unit=getResources().getDisplayMetrics().density;
        setBackground(null);
        setShowText(false);
        setSplitTrack(false);
        setSwitchMinWidth(Math.round(54*unit));
        setMinHeight(Math.round(40*unit));
        setThumbTintList(null);
        setTrackTintList(null);
        setThumbDrawable(spacer(27));
        setTrackDrawable(spacer(54));
        setChecked(checked);
    }

    private GradientDrawable spacer(int width){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(Color.TRANSPARENT);
        shape.setSize(Math.round(width*unit),Math.round(32*unit));
        return shape;
    }

    @Override public void draw(Canvas canvas){
        super.draw(canvas);
        Rect track=getTrackDrawable().getBounds();
        Rect thumb=getThumbDrawable().getBounds();
        float range=track.width()-thumb.width();
        if(range<=0)return;
        float position=Math.max(0,Math.min(1,(thumb.left-track.left)/range));
        float progress=getLayoutDirection()==LAYOUT_DIRECTION_RTL?1-position:position;
        float radius=track.height()/2f;
        float center=track.exactCenterY();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((int)colors.evaluate(progress,off,0xff0abb68));
        canvas.drawRoundRect(track.left,track.top,track.right,track.bottom,radius,radius,paint);
        float x=track.left+radius+position*(track.width()-2*radius);
        float knob=radius-3*unit;
        float extra=isPressed()?1.6f*unit:0;
        paint.setColor(0x40213152);
        canvas.drawRoundRect(x-knob-extra,center-knob+unit,x+knob+extra,center+knob+unit,knob,knob,paint);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(x-knob-extra,center-knob,x+knob+extra,center+knob,knob,knob,paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit*.6f);
        paint.setColor(0x30304676);
        canvas.drawRoundRect(x-knob-extra,center-knob,x+knob+extra,center+knob,knob,knob,paint);
    }
}
