package cn.practice.light;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.*;

final class Vault {
    private static final String ALIAS="kk.config.v1";
    private static SharedPreferences store;
    private static JSONObject book;
    private static SecretKey device;
    private static final SecureRandom random=new SecureRandom();

    static synchronized void open(Context context) throws Exception {
        if(book!=null) return;
        store=context.getSharedPreferences("local",0);
        KeyStore keys=KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        if(!keys.containsAlias(ALIAS)) {
            if(store.contains("vault")) throw new IOException("设备密钥不可用");
            KeyGenerator generator=KeyGenerator.getInstance("AES","AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
            generator.generateKey();
        }
        device=(SecretKey)keys.getKey(ALIAS,null);
        if(store.contains("vault")) {
            book=decode(store.getString("vault",""));
            return;
        }
        JSONObject profile=new JSONObject().put("name","默认方案");
        for(int i=0;i<10;i++) profile.put("f"+i,store.getString("f"+i,""));
        for(String key:new String[]{"enabled","vision","search"}) profile.put(key,store.getBoolean(key,false));
        for(int group=0;group<3;group++){
            String address=profile.optString("f"+(3*group));
            if(address.isEmpty())continue;
            try{
                String complete=Models.endpoint(address,group==2?"audio/transcriptions":"chat/completions");
                profile.put("custom"+group,!address.equals(complete));
            }catch(Exception e){profile.put("custom"+group,true);}
        }
        JSONObject initial=new JSONObject().put("version",1).put("index",0).put("profiles",new JSONArray().put(profile));
        // 两阶段迁移。先持久化并读回校验，再一次提交新配置与旧字段清理。
        String encrypted=encode(initial);
        if(!store.edit().putString("original",encrypted).commit()) throw new IOException();
        JSONObject checked=decode(store.getString("original",""));
        JSONObject first=checked.getJSONArray("profiles").getJSONObject(0);
        java.util.Iterator<String> fields=profile.keys();
        while(fields.hasNext()){
            String key=fields.next();
            if(!profile.get(key).equals(first.get(key))) throw new IOException();
        }
        SharedPreferences.Editor edit=store.edit().putString("vault",encrypted);
        for(int i=0;i<10;i++) edit.remove("f"+i);
        if(!edit.remove("enabled").remove("vision").remove("search").commit()) throw new IOException();
        book=checked;
        android.util.Log.i("KKSetup","旧配置逐项校验完成");
    }

    static synchronized JSONObject snapshot() throws Exception {return new JSONObject(book.toString());}
    static synchronized JSONObject active(Context context) throws Exception {
        open(context);
        return new JSONObject(book.getJSONArray("profiles").getJSONObject(book.getInt("index")).toString());
    }
    static synchronized void save(JSONObject value) throws Exception {
        String raw=value.toString();
        if(book!=null && raw.equals(book.toString()))return;
        JSONObject checked=new JSONObject(raw);
        validate(checked);
        String data=encode(checked);
        store.edit().putString("vault",data).apply();
        book=checked;
    }
    static JSONObject original() throws Exception {return decode(store.getString("original",""));}
    static void validate(JSONObject data) throws Exception {
        JSONArray profiles=data.getJSONArray("profiles");
        if(data.getInt("version")!=1 || profiles.length()<1 || profiles.length()>50 ||
            data.getInt("index")<0 || data.getInt("index")>=profiles.length()) throw new IOException();
        for(int i=0;i<profiles.length();i++){
            JSONObject p=profiles.getJSONObject(i);
            if(p.optString("name").trim().isEmpty()) throw new IOException();
            for(int n=0;n<10;n++) if(p.optString("f"+n).length()>16000) throw new IOException();
            for(String key:new String[]{"effort","timeout","net"}) if(p.optInt(key)<0 ||
                p.optInt(key)>(key.equals("effort")?7:key.equals("timeout")?4:2)) throw new IOException();
        }
    }

    private static String encode(JSONObject data) throws Exception {
        return seal(data.toString(),device);
    }
    private static JSONObject decode(String data) throws Exception {
        JSONObject result=new JSONObject(unseal(data,device));
        validate(result);
        return result;
    }
    private static String seal(String text,SecretKey key) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key);
        byte[] encrypted=cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(cipher.getIV(),2)+"."+Base64.encodeToString(encrypted,2);
    }
    private static String unseal(String token,SecretKey key) throws Exception {
        String[] parts=token.split("\\.");
        if(parts.length!=2) throw new IOException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(parts[0],2)));
        return new String(cipher.doFinal(Base64.decode(parts[1],2)),StandardCharsets.UTF_8);
    }
    private static SecretKey derive(String pass,byte[] salt) throws Exception {
        if(pass.length()<8 || salt.length!=16) throw new IOException();
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,600000,256);
        try {return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally {spec.clearPassword();}
    }
    static byte[] exportData(String pass) throws Exception {
        byte[] salt=new byte[16];random.nextBytes(salt);
        String data="KK1:"+Base64.encodeToString(salt,2)+":"+seal(snapshot().toString(),derive(pass,salt));
        return data.getBytes(StandardCharsets.UTF_8);
    }
    static JSONObject readBackup(byte[] bytes,String pass) throws Exception {
        String[] parts=new String(bytes,StandardCharsets.UTF_8).split(":");
        if(parts.length!=3 || !"KK1".equals(parts[0])) throw new IOException();
        JSONObject data=new JSONObject(unseal(parts[2],derive(pass,Base64.decode(parts[1],2))));
        validate(data);
        return data;
    }
}




