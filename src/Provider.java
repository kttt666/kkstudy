package cn.practice.light;

import java.net.URI;
import java.util.Locale;
import org.json.JSONObject;

final class Provider {
    static boolean qwenAudio(String model){
        String name=model.substring(model.lastIndexOf('/')+1).trim().toLowerCase(Locale.ROOT);
        return name.equals("qwen3-asr-flash") || name.startsWith("qwen3-asr-flash-");
    }
    static String audioIssue(String model){
        if(!qwenAudio(model))return "";
        String name=model.toLowerCase(Locale.ROOT);
        if(name.contains("-realtime") || name.contains("-filetrans"))
            return "语音模型需要专用协议，请改用 qwen3-asr-flash";
        return "";
    }
    static String detect(String address){
        try{
            URI uri=new URI(address.trim());
            if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null || uri.getFragment()!=null)return "请填写有效的 HTTPS 地址";
            String path=uri.getPath().replaceFirst("/+$","");
            if(path.endsWith("/chat/completions"))return "文字或图片对话";
            if(path.endsWith("/audio/transcriptions"))return "语音转写";
            if(path.endsWith("/models"))return "模型列表";
            if(path.endsWith("/messages")||path.endsWith("/responses"))return "请改用兼容的对话接口";
            return "基础地址";
        }catch(Exception e){return "请检查地址格式";}
    }
    static String issue(JSONObject p,int group,boolean listing){
        if(group==3)return p.optString("f9").trim().isEmpty()?"请填写 Tavily 密钥":"";
        boolean shared=group>0 && p.optBoolean("share"+group);
        int base=shared?0:group*3;
        String address=p.optString("f"+base).trim();
        if(address.isEmpty())return "接口地址未填写";
        String shape=detect(address);
        if(shape.startsWith("请"))return shape;
        if(!listing && group==2){
            String model=p.optString("f8").trim();
            String issue=audioIssue(model);
            if(!issue.isEmpty())return issue;
            if(!shared && !qwenAudio(model) && shape.equals("文字或图片对话"))
                return "文件转写请使用 audio/transcriptions 接口";
            if(!shared && qwenAudio(model) && p.optBoolean("custom2") && shape.equals("语音转写"))
                return "千问请关闭完整路径或改用 chat/completions";
        }
        if(!shared && !listing && group!=2 && shape.equals("语音转写"))return "接口用途与当前配置不匹配";
        if(!listing && p.optBoolean("custom"+group)&&!shared && shape.equals("模型列表"))return "模型列表地址不能直接用于推理";
        String key=p.optString("f"+(base+1)).trim();
        if(key.isEmpty())return "请填写接口密钥";
        if(key.matches("(?is)^bearer\\s+.*")||key.contains("\n")||key.contains("\r"))return "只填密钥本身，不加 Bearer 或换行";
        if(!listing && p.optString("f"+(group*3+2)).trim().isEmpty())return "请选择模型或输入模型名";
        return "";
    }
    static void effort(JSONObject request,String[] config)throws Exception{
        if(config.length<4 || config[3].isEmpty())return;
        String value=config[3];
        String host=new URI(config[0]).getHost();
        if("api.deepseek.com".equalsIgnoreCase(host)){
            boolean off=value.equals("none");
            request.put("thinking",new JSONObject().put("type",off?"disabled":"enabled"));
            if(off)return;
            if(value.equals("minimal"))value="low";
            if(value.equals("medium")||value.equals("xhigh"))value="high";
        }
        request.put("reasoning_effort",value);
    }
    static String error(int status,String body){
        String code="";
        try{
            JSONObject err=new JSONObject(body).optJSONObject("error");
            if(err!=null)code=(err.optString("code")+" "+err.optString("type")+" "+err.optString("message")).toLowerCase(Locale.ROOT);
        }catch(Exception ignored){}
        String prefix="HTTP "+status+" · ";
        if(status==402 || code.matches("(?s).*(insufficient_quota|insufficient balance|insufficient_balance|余额不足|额度不足|billing_hard_limit).*"))return prefix+"余额或额度不足";
        if(status==401)return prefix+"密钥无效或已过期";
        if(status==403)return prefix+"当前密钥没有访问权限";
        if(code.contains("reasoning_effort")||code.contains("thinking"))return prefix+"不支持当前思考参数，请改为默认";
        if(code.contains("model_not_found")||code.contains("unknown model")||code.contains("model not found"))return prefix+"模型不存在或不可用";
        if(status==404)return prefix+"请核对接口路径或模型名";
        if(status==429)return prefix+"请求受限，请检查频率和剩余额度";
        if(status>=500)return prefix+"供应商服务暂时不可用";
        return prefix+"请检查参数和接口格式";
    }
}
