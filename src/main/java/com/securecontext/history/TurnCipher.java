package com.securecontext.history;

import com.securecontext.security.UserIdentity;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

@Component
public class TurnCipher {
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();
    private final JsonMapper json = new JsonMapper();

    public TurnCipher(Environment env) {
        byte[] raw = Base64.getDecoder().decode(env.getRequiredProperty("HISTORY_KEY"));
        byte[] signing = Base64.getDecoder().decode(env.getRequiredProperty("JWT_SECRET"));
        if (raw.length != 32 || MessageDigest.isEqual(raw, signing)) {
            throw new IllegalStateException("Separate 256-bit history key required");
        }
        key = new SecretKeySpec(raw, "AES");
    }

    private Cipher cipher(int mode, UserIdentity user, UUID id, byte[] nonce) throws GeneralSecurityException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode,key,new GCMParameterSpec(128,nonce));
        cipher.updateAAD(("turn-v1/" + user.subject + "/" + id).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    public byte[] seal(UserIdentity user, UUID id, History.Turn turn) {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE,user,id,nonce).doFinal(json.writeValueAsBytes(turn));
            return ByteBuffer.allocate(12 + encrypted.length).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("History unavailable");
        }
    }

    public History.Turn open(UserIdentity user, UUID id, byte[] payload) {
        try {
            byte[] nonce = Arrays.copyOf(payload,12);
            byte[] clear = cipher(Cipher.DECRYPT_MODE,user,id,nonce).doFinal(payload,12,payload.length-12);
            return json.readValue(clear, History.Turn.class);
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new IllegalStateException("History unavailable");
        }
    }
}
