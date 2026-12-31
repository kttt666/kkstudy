package cn.practice.light;

import android.content.Context;
import android.graphics.*;
import java.io.*;

final class ConnectionTest {
    static String run(Context context, int group, String[] values) throws Exception {
        if (group == 3) {
            if (values[0].isEmpty()) throw new IOException("请填写 Tavily 密钥");
            Network.search(values[0], "水的化学式");
            return "搜索成功，已返回资料";
        }
        if (values[0].isEmpty() || values[1].isEmpty() || values[2].isEmpty())
            throw new IOException("请填全接口地址、密钥和模型");
        if (group == 2) {
            byte[] sample = Network.read(context.getAssets().open("check.wav"), 512000);
            Network.transcribe(values, sample, "audio/wav", "wav");
            return "语音接口已返回转写文字";
        }
        if (group == 1) {
            Bitmap image = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888);
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try {
                image.eraseColor(Color.WHITE);
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setTextSize(80);
                new Canvas(image).drawText("728", 50, 92, paint);
                image.compress(Bitmap.CompressFormat.PNG, 100, data);
            } finally { image.recycle(); }
            String reply = Network.chat(values,"仅返回图中的三位数字",data.toByteArray(),"image/png");
            return reply.contains("728") ? "图片识别成功" : "接口已响应，测试图数字识别不符";
        }
        String reply = Network.chat(values,"请仅回复 OK",null,null);
        return reply.equalsIgnoreCase("OK") ? "文字模型测试成功" : "文字接口已响应，但未按要求回复 OK";
    }
}
