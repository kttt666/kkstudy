package cn.practice.light;

import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;

final class Network {
    // 每次练习请求使用独立的工厂实例，避免取用池内旧连接。证书校验仍由系统负责。
    private static final class FreshSockets extends SSLSocketFactory {
        private final SSLSocketFactory system;
        private volatile boolean created;
        FreshSockets(SSLSocketFactory system){this.system=system;}
        private Socket record(Socket socket){
            created=true;
            return socket;
        }
        public String[] getDefaultCipherSuites(){return system.getDefaultCipherSuites();}
        public String[] getSupportedCipherSuites(){return system.getSupportedCipherSuites();}
        public Socket createSocket() throws IOException{return record(system.createSocket());}
        public Socket createSocket(Socket socket,String host,int port,boolean close) throws IOException{
            return record(system.createSocket(socket,host,port,close));
        }
        public Socket createSocket(String host,int port) throws IOException{
            return record(system.createSocket(host,port));
        }
        public Socket createSocket(InetAddress host,int port) throws IOException{
            return record(system.createSocket(host,port));
        }
        public Socket createSocket(String host,int port,InetAddress local,int localPort) throws IOException{
            return record(system.createSocket(host,port,local,localPort));
        }
        public Socket createSocket(InetAddress host,int port,InetAddress local,int localPort) throws IOException{
            return record(system.createSocket(host,port,local,localPort));
        }
    }
    static byte[] read(InputStream input, int limit) throws IOException {
        return read(input,limit,null);
    }
    private static byte[] read(InputStream input,int limit,Timing timing) throws IOException {
        if (input == null) throw new IOException("无法读取文件");
        try (InputStream stream = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                if(timing!=null && count>0 && out.size()==0)timing.next("等待正文首字节","接收剩余正文");
                if (out.size() + count > limit) throw new IOException("文件或响应超出大小限制");
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        }
    }

    private static final class Timing {
        long last=android.os.SystemClock.elapsedRealtime();
        String stage="建立连接";
        final boolean debug;
        Timing(Network session){
            debug=session!=null && session.app.getSharedPreferences("display",0).getBoolean("debug",false);
        }
        void next(String completed,String pending){
            long now=android.os.SystemClock.elapsedRealtime();
            String line=completed+" "+(now-last)+" ms";
            Jobs job=Jobs.current();
            if(job!=null)job.parts.append("\n").append(line);
            last=now;
            stage=pending;
            if(debug){
                android.util.Log.i("KKTiming",line);
                SessionTrace.step(pending.isEmpty()?line:pending+" · "+line);
            }
        }
    }

    private static final ThreadLocal<Network> current=new ThreadLocal<>();
    private final android.content.Context app;
    private final int timeout;
    private final boolean fresh;
    private Network(android.content.Context c,JSONObject p,boolean fresh) {
        this.fresh=fresh;
        app=c.getApplicationContext();
        timeout=Config.timeout(p)*1000;
    }
    static void begin(android.content.Context c,JSONObject p){begin(c,p,false);}
    static void begin(android.content.Context c,JSONObject p,boolean fresh){current.set(new Network(c,p,fresh));}
    static JSONObject request(String url,String key,String type,byte[] body) throws Exception {
        Network session=current.get();
        long start=android.os.SystemClock.elapsedRealtime();
        String stage=body==null?"模型列表":url.startsWith("https://api.tavily.com/")?"资料搜索":
            type.startsWith("multipart")?"语音转写":"模型请求";
        boolean success=false;
        try {
            for(int attempt=0;;attempt++) {
                try {
                    Jobs.check();
                    JSONObject result=once(url,key,type,body,session==null?60000:session.timeout);
                    if(session!=null && body!=null && !url.startsWith("https://api.tavily.com/"))
                        TokenUsage.record(session.app,result);
                    Jobs.check();
                    success=true;
                    return result;
                } catch(UnknownHostException|ConnectException error) {
                    // 仅在建立连接前失败时重试，避免重复发送已计费请求。
                    if(attempt>=1) throw error;
                    if(session!=null) Config.record(session.app,stage+" · 重试一次",-1);
                    Thread.sleep(750);
                }
            }
        } finally {
            if(session!=null) Config.record(session.app,stage+(Jobs.stopped()?" · 已取消":success?" · 响应成功":" · 失败"),android.os.SystemClock.elapsedRealtime()-start);
        }
    }
    static JSONObject once(String url, String key, String type, byte[] body,int timeout) throws Exception {
        if (!url.startsWith("https://") || key.isEmpty() || key.contains("\n") || key.contains("\r"))
            throw new IOException("请检查 HTTPS 完整地址和密钥");
        URL endpoint = new URL(url);
        if (endpoint.getHost().isEmpty() || endpoint.getUserInfo() != null) throw new IOException("接口地址无效");
        Jobs job=Jobs.current();
        HttpsURLConnection connection = (HttpsURLConnection) endpoint.openConnection();
        Network session=current.get();
        Timing timing=new Timing(session);
        try {
            if(job!=null)job.connection=connection;
            Jobs.check();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(timeout);
            connection.setRequestMethod(body==null ? "GET" : "POST");
            FreshSockets sockets=null;
            if(session!=null && session.fresh){
                sockets=new FreshSockets(connection.getSSLSocketFactory());
                connection.setSSLSocketFactory(sockets);
                connection.setRequestProperty("Connection","close");
            }
            connection.setRequestProperty("Authorization", "Bearer " + key);
            if (body!=null) {
                connection.setRequestProperty("Content-Type", type);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(body.length);
                connection.connect();
                timing.next(sockets==null?"建立连接":sockets.created?"新建 TLS 连接":"未确认新连接","发送请求");
                Jobs.check();
                try (OutputStream output = connection.getOutputStream()) { output.write(body); }
                timing.next("写入请求体","等待响应头");
            } else {
                connection.setUseCaches(false);
                connection.setRequestProperty("Accept","application/json");
                connection.connect();
                timing.next("建立连接","等待响应头");
            }
            int status = connection.getResponseCode();
            timing.next("等待响应头 HTTP "+status,"等待正文首字节");
            if(status<200||status>=300){
                String error="";
                try{error=new String(read(connection.getErrorStream(),32768,timing),StandardCharsets.UTF_8);}catch(Exception ignored){}
                timing.next("错误响应","处理接口错误");
                throw new IOException(Provider.error(status,error));
            }
            byte[] bytes=read(connection.getInputStream(),2097152,timing);
            timing.next(bytes.length==0?"空正文":"接收剩余正文","解析响应");
            JSONObject result=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
            timing.next("解析响应","");
            return result;
        } catch(Exception error){
            timing.next(timing.stage+(error instanceof SocketTimeoutException?"超时":"失败"),"");
            throw error;
        } finally {
            if(job!=null)job.connection=null;
            connection.disconnect();
        }
    }

    static JSONObject json(String url, String key, JSONObject data) throws Exception {
        return request(url, key, "application/json", data.toString().getBytes(StandardCharsets.UTF_8));
    }

    static String chat(String[] config, String prompt, byte[] image, String mime) throws Exception {
        if (config[2].isEmpty()) throw new IOException("未填写模型名称");
        JSONObject message = new JSONObject().put("role", "user").put("content", prompt);
        if (image != null) {
            String data = "data:" + mime + ";base64," + Base64.encodeToString(image, Base64.NO_WRAP);
            JSONArray parts = new JSONArray()
                .put(new JSONObject().put("type", "text").put("text", prompt))
                .put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", data)));
            message.put("content", parts);
        }
        JSONObject request = new JSONObject().put("model", config[2]).put("messages", new JSONArray().put(message));
        Provider.effort(request,config);
        JSONObject answer = json(config[0], config[1], request).getJSONArray("choices").getJSONObject(0).getJSONObject("message");
        return required(answer, "content");
    }

    static String required(JSONObject object, String field) throws IOException {
        Object value = object.opt(field);
        if (!(value instanceof String) || ((String)value).trim().isEmpty()) throw new IOException("模型没有返回有效文本");
        return ((String)value).trim();
    }

    static String search(String key, String query) throws Exception {
        if (query.length() > 400) throw new IOException("检索词过长，请缩短后再试");
        JSONObject request = new JSONObject().put("query", query).put("max_results", 3).put("search_depth", "basic");
        JSONArray results = json("https://api.tavily.com/search", key, request).getJSONArray("results");
        StringBuilder notes = new StringBuilder();
        for (int i = 0; i < Math.min(results.length(), 3); i++) {
            JSONObject item = results.getJSONObject(i);
            String snippet = item.optString("content");
            notes.append("[").append(i + 1).append("] ").append(item.optString("title")).append("\n")
                .append(item.optString("url")).append("\n").append(snippet, 0, Math.min(snippet.length(), 1200)).append("\n");
        }
        if (notes.length() == 0) throw new IOException("没有搜到资料，可关闭搜索后重试");
        return notes.toString();
    }

    static byte[] campusRecording(String source) throws IOException {
        if(source.length()>2048 || !source.startsWith("https://ucontent.cdn.unipus.cn/"))
            throw new IOException("题目音频来源暂不支持");
        // 播放器的时间片段仅用于本地定位，下载时取完整录音。
        int fragment=source.indexOf('#');
        if(fragment>=0)source=source.substring(0,fragment);
        if(source.endsWith("?"))source=source.substring(0,source.length()-1);
        URL url=new URL(source);
        if(!url.getPath().toLowerCase(java.util.Locale.ROOT).endsWith(".mp3") ||
                url.getQuery()!=null || url.getRef()!=null)
            throw new IOException("题目音频需要公开的 MP3 文件");
        // 只取播放器给出的公开音频，不携带模型密钥或登录信息。
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        Jobs job=Jobs.current();
        try {
            if(job!=null)job.connection=connection;
            Jobs.check();
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(20000);
            int status=connection.getResponseCode();
            if(status!=200)throw new IOException("题目音频读取失败 HTTP "+status);
            int limit=9*1024*1024;
            long length=connection.getContentLengthLong();
            if(length>limit)throw new IOException("题目音频超过 9 MB");
            byte[] bytes=read(connection.getInputStream(),limit);
            Jobs.check();
            if(bytes.length<4 || (length>=0 && bytes.length!=length) ||
                !((bytes[0]=='I' && bytes[1]=='D' && bytes[2]=='3') ||
                  (bytes[0]==(byte)0xff && (bytes[1]&0xe0)==0xe0)))
                throw new IOException("题目音频无效或不完整");
            return bytes;
        } finally {
            if(job!=null)job.connection=null;
            connection.disconnect();
        }
    }

    static String transcribe(String[] config, byte[] audio, String mime, String extension) throws Exception {
        if(audio==null || audio.length==0)throw new IOException("语音模型未收到音频");
        if (!config[2].matches("[a-zA-Z0-9_./:-]{1,180}")) throw new IOException("请检查语音模型名");
        String issue=Provider.audioIssue(config[2]);
        if(!issue.isEmpty())throw new IOException(issue);
        if(Provider.qwenAudio(config[2])){
            String data="data:"+mime+";base64,"+Base64.encodeToString(audio,Base64.NO_WRAP);
            JSONObject part=new JSONObject().put("type","input_audio")
                .put("input_audio",new JSONObject().put("data",data));
            JSONObject message=new JSONObject().put("role","user").put("content",new JSONArray().put(part));
            JSONObject body=new JSONObject().put("model",config[2]).put("stream",false)
                .put("messages",new JSONArray().put(message));
            JSONArray choices=json(config[0],config[1],body).optJSONArray("choices");
            JSONObject first=choices==null?null:choices.optJSONObject(0);
            JSONObject answer=first==null?null:first.optJSONObject("message");
            if(answer==null)throw new IOException("语音模型未返回千问转写结果，请检查接口协议");
            return required(answer,"content");
        }
        String boundary = "Practice" + java.util.UUID.randomUUID();
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        String header = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\n" + config[2]
            + "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"clip." + extension
            + "\"\r\nContent-Type: " + mime + "\r\n\r\n";
        data.write(header.getBytes(StandardCharsets.UTF_8));
        data.write(audio);
        data.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return required(request(config[0], config[1], "multipart/form-data; boundary=" + boundary, data.toByteArray()), "text");
    }
}




