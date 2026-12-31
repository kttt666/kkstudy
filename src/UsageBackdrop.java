package cn.practice.light;

import android.graphics.*;
import android.graphics.drawable.Drawable;

// 仅在卡片尺寸变化时重新计算曲线，数字刷新时复用背景。
final class UsageBackdrop extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] waves=new Path[64];
    private Shader base,light,lines;

    @Override protected void onBoundsChange(Rect bounds){
        float width=bounds.width(),height=bounds.height();
        if(width<=0 || height<=0)return;
        base=new LinearGradient(0,0,width,height,
            new int[]{0xff101c42,0xff173679,0xff5555d4},null,Shader.TileMode.CLAMP);
        light=new RadialGradient(width*.9f,height*.44f,width*.52f,
            new int[]{0x934475ff,0x581874ff,0x001b58e5},null,Shader.TileMode.CLAMP);
        lines=new LinearGradient(width*.28f,0,width,0,
            new int[]{0x00000000,0x836d9cff,0xff68ebff,0xffada7ff},
            new float[]{0,.4f,.75f,1},Shader.TileMode.CLAMP);
        for(int i=0;i<waves.length;i++){
            float t=i/(float)(waves.length-1);
            Path path=new Path();
            path.moveTo(width*.28f,height*(.53f+t*.52f));
            path.cubicTo(width*.65f,height*(.3f+t*1.12f),
                width*.68f,height*(1.25f-t*1.12f),width*1.08f,height*(.23f+t*.59f));
            waves[i]=path;
        }
    }

    @Override public void draw(Canvas canvas){
        if(base==null)return;
        // 软件绘制预览时 Android 不会应用 View 的轮廓裁剪。
        if(!canvas.isHardwareAccelerated()){
            canvas.save();
            Rect bounds=getBounds();
            float radius=Math.min(bounds.height()*.15f,bounds.width()*.08f);
            Path clip=new Path();
            clip.addRoundRect(new RectF(bounds),radius,radius,Path.Direction.CW);
            canvas.clipPath(clip);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(base);
        canvas.drawRect(getBounds(),paint);
        paint.setShader(light);
        canvas.drawRect(getBounds(),paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f,getBounds().width()*.0017f));
        paint.setShader(lines);
        for(int i=0;i<waves.length;i++){
            paint.setAlpha(45+(int)(145*Math.pow(1-i/(double)waves.length,3)));
            canvas.drawPath(waves[i],paint);
        }
        if(!canvas.isHardwareAccelerated())canvas.restore();
    }
    @Override public void getOutline(Outline outline){
        outline.setRoundRect(getBounds(),Math.min(getBounds().height()*.15f,getBounds().width()*.08f));
    }
    @Override public void setAlpha(int alpha){ }
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
