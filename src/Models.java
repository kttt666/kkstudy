package cn.practice.light;

import java.io.IOException;
import java.net.URI;
import java.util.TreeSet;
import org.json.JSONArray;
import org.json.JSONObject;

final class Models {
    // 只替换末尾的接口名，保留中转服务的路径前缀。
    static String endpoint(String address, String method) throws IOException {
        try {
            URI uri = new URI(address.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null ||
                    uri.getUserInfo()!=null || uri.getFragment()!=null) throw new IOException("请填写有效的 HTTPS 接口地址");
            String path = uri.getRawPath().replaceFirst("/+$","");
            if (path.isEmpty()) path="/v1";
            else path=path.replaceFirst("/(chat/completions|audio/transcriptions|models)$","");
            String query = uri.getRawQuery()==null ? "" : "?"+uri.getRawQuery();
            return "https://"+uri.getRawAuthority()+path+"/"+method+query;
        } catch (java.net.URISyntaxException error) {
            throw new IOException("接口地址格式不正确");
        }
    }

    static String[] parse(JSONObject response) throws IOException {
        JSONArray data = response.optJSONArray("data");
        if (data==null) data=response.optJSONArray("models");
        if (data==null) throw new IOException("服务未返回兼容的模型列表");
        TreeSet<String> names = new TreeSet<>();
        for (int i=0; i<data.length(); i++) {
            Object item = data.opt(i);
            if (item instanceof JSONObject) item=((JSONObject)item).opt("id");
            if (!(item instanceof String)) continue;
            String name=((String)item).trim();
            if (!name.isEmpty() && name.length()<=256 && !name.matches(".*[\\p{Cntrl}].*")) names.add(name);
        }
        if (names.isEmpty()) throw new IOException("没有可选模型，请核对密钥权限或手动输入");
        return names.toArray(new String[0]);
    }
}
