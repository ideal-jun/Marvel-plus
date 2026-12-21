package com.marvel.common.encrypt.utils;

import com.marvel.common.core.utils.StringUtils;
import org.apache.commons.lang3.ArrayUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * 安全相关工具类
 *
 * @author 老马
 */
public class EncryptUtils {

    // 与现有前端报文的填充方式及 Base64 编码保持一致。
    private static String transform(String data, Key key, int mode) {
        boolean encrypt = mode == Cipher.ENCRYPT_MODE;
        byte[] input = encrypt ? data.getBytes(StandardCharsets.UTF_8) : Base64.getDecoder().decode(data);
        try {
            Cipher cipher = Cipher.getInstance(key instanceof RSAKey ? "RSA/ECB/PKCS1Padding" : "AES/ECB/PKCS5Padding");
            cipher.init(mode, key);
            byte[] output;
            if (key instanceof RSAKey rsa) {
                int block = (rsa.getModulus().bitLength() + 7) / 8 - (encrypt ? 11 : 0);
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                for (int offset = 0; offset < input.length; offset += block) {
                    buffer.writeBytes(cipher.doFinal(input, offset, Math.min(block, input.length - offset)));
                }
                output = buffer.toByteArray();
            } else {
                output = cipher.doFinal(input);
            }
            return encrypt ? Base64.getEncoder().encodeToString(output) : new String(output, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("报文处理失败", e);
        }
    }

    /**
     * RSA密钥最小位数
     */
    public static final int MIN_RSA_KEY_SIZE = 1024;

    /**
     * 公钥
     */
    public static final String PUBLIC_KEY = "publicKey";

    /**
     * 私钥
     */
    public static final String PRIVATE_KEY = "privateKey";

    /**
     * Base64加密
     *
     * @param data 待加密数据
     * @return 加密后字符串
     */
    public static String encryptByBase64(String data) {
        return Base64.getEncoder().encodeToString(data.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Base64解密
     *
     * @param data 待解密数据
     * @return 解密后字符串
     */
    public static String decryptByBase64(String data) {
        return new String(Base64.getDecoder().decode(data), StandardCharsets.UTF_8);
    }

    /**
     * AES加密
     *
     * @param data     待加密数据
     * @param password 秘钥字符串
     * @return 加密后字符串, 采用Base64编码
     */
    public static String encryptByAes(String data, String password) {
        if (StringUtils.isBlank(password)) {
            throw new IllegalArgumentException("AES需要传入秘钥信息");
        }
        // aes算法的秘钥要求是16位、24位、32位
        int[] array = {16, 24, 32};
        if (!ArrayUtils.contains(array, password.length())) {
            throw new IllegalArgumentException("AES秘钥长度要求为16位、24位、32位");
        }
        return transform(data, new SecretKeySpec(password.getBytes(StandardCharsets.UTF_8), "AES"), Cipher.ENCRYPT_MODE);
    }

    /**
     * AES解密
     *
     * @param data     待解密数据
     * @param password 秘钥字符串
     * @return 解密后字符串
     */
    public static String decryptByAes(String data, String password) {
        if (StringUtils.isBlank(password)) {
            throw new IllegalArgumentException("AES需要传入秘钥信息");
        }
        // aes算法的秘钥要求是16位、24位、32位
        int[] array = {16, 24, 32};
        if (!ArrayUtils.contains(array, password.length())) {
            throw new IllegalArgumentException("AES秘钥长度要求为16位、24位、32位");
        }
        return transform(data, new SecretKeySpec(password.getBytes(StandardCharsets.UTF_8), "AES"), Cipher.DECRYPT_MODE);
    }

    /**
     * 产生RSA加解密需要的公钥和私钥
     *
     * @return 公私钥Map
     */
    public static Map<String, String> generateRsaKey() {
        try {
            Map<String, String> keyMap = new HashMap<>(2);
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(MIN_RSA_KEY_SIZE);
            KeyPair keyPair = keyPairGenerator.generateKeyPair();
            keyMap.put(PRIVATE_KEY, Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()));
            keyMap.put(PUBLIC_KEY, Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
            return keyMap;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("生成RSA密钥失败", e);
        }
    }

    /**
     * rsa公钥加密
     *
     * @param data      待加密数据
     * @param publicKey 公钥
     * @return 加密后字符串, 采用Base64编码
     */
    public static String encryptByRsa(String data, String publicKey) {
        if (StringUtils.isBlank(publicKey)) {
            throw new IllegalArgumentException("RSA需要传入公钥进行加密");
        }
        return transform(data, publicKey(publicKey), Cipher.ENCRYPT_MODE);
    }

    /**
     * rsa私钥解密
     *
     * @param data       待解密数据
     * @param privateKey 私钥
     * @return 解密后字符串
     */
    public static String decryptByRsa(String data, String privateKey) {
        if (StringUtils.isBlank(privateKey)) {
            throw new IllegalArgumentException("RSA需要传入私钥进行解密");
        }
        return transform(data, privateKey(privateKey), Cipher.DECRYPT_MODE);
    }

    /**
     * 校验RSA公钥最低位数
     *
     * @param publicKey 公钥
     */
    public static void validateRsaPublicKey(String publicKey) {
        publicKey(publicKey);
    }

    private static Key publicKey(String publicKey) {
        if (StringUtils.isBlank(publicKey)) {
            throw new IllegalArgumentException("RSA需要传入公钥");
        }
        try {
            byte[] keyBytes = Base64.getDecoder().decode(publicKey);
            Key rsaKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(keyBytes));
            validateRsaKeySize((RSAKey) rsaKey);
            return rsaKey;
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            throw new IllegalArgumentException("RSA公钥格式错误或密钥长度低于" + MIN_RSA_KEY_SIZE + "位", e);
        }
    }

    /**
     * 校验RSA私钥最低位数
     *
     * @param privateKey 私钥
     */
    public static void validateRsaPrivateKey(String privateKey) {
        privateKey(privateKey);
    }

    private static Key privateKey(String privateKey) {
        if (StringUtils.isBlank(privateKey)) {
            throw new IllegalArgumentException("RSA需要传入私钥");
        }
        try {
            byte[] keyBytes = Base64.getDecoder().decode(privateKey);
            Key rsaKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
            validateRsaKeySize((RSAKey) rsaKey);
            return rsaKey;
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            throw new IllegalArgumentException("RSA私钥格式错误或密钥长度低于" + MIN_RSA_KEY_SIZE + "位", e);
        }
    }

    /**
     * 校验 RSA 密钥长度是否满足最低安全要求。
     *
     * @param rsaKey RSA 密钥
     */
    private static void validateRsaKeySize(RSAKey rsaKey) {
        int keySize = rsaKey.getModulus().bitLength();
        if (keySize < MIN_RSA_KEY_SIZE) {
            throw new IllegalArgumentException("RSA密钥长度不能低于" + MIN_RSA_KEY_SIZE + "位，当前为" + keySize + "位");
        }
    }

}
