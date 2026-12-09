package com.trendyshefinds.labelmaster;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/** Local remembered credentials. No plaintext password is written to preferences. */
final class AccountStore {
    private static final String ALIAS="label_master_session_v4";
    private final SharedPreferences prefs;
    AccountStore(Context c){prefs=c.getSharedPreferences("account_v4",Context.MODE_PRIVATE);}
    static final class Session {
        final String user, password;
        Session(String u,String p){user=u;password=p;}
    }
    private SecretKey key(boolean create) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new IllegalStateException("Missing session key");
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
    void save(Session s) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        JSONObject json=new JSONObject();json.put("user",s.user);json.put("password",s.password);
        byte[] enc=cipher.doFinal(json.toString().getBytes(StandardCharsets.UTF_8));
        if(!prefs.edit().putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).putString("session",Base64.encodeToString(enc,Base64.NO_WRAP)).commit())throw new IllegalStateException("Could not save login");
    }
    Session load(){try{
        String enc=prefs.getString("session",null),iv=prefs.getString("iv",null);if(enc==null||iv==null)return null;
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));
        JSONObject j=new JSONObject(new String(c.doFinal(Base64.decode(enc,Base64.NO_WRAP)),StandardCharsets.UTF_8));return new Session(j.getString("user"),j.getString("password"));
    }catch(Exception e){clear();return null;}}
    void clear(){prefs.edit().remove("iv").remove("session").commit();}
    static String accountId(String user){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(("https://label-master.onrender.com\n"+user).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte n:digest)b.append(String.format(java.util.Locale.ROOT,"%02x",n&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
}
