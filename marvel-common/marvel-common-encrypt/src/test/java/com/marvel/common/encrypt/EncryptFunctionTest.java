package com.marvel.common.encrypt;

import com.marvel.common.encrypt.utils.EncryptUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("common-encrypt 功能单元测试")
class EncryptFunctionTest {

    /**
     * 验证 Base64 和 AES 的常用加解密能够无损往返。
     */
    @Test
    @DisplayName("常用对称算法加解密往返")
    void shouldRoundTripCommonSymmetricAlgorithms() {
        String text = "Marvel-Plus";
        String aesKey = "1234567890abcdef";

        assertEquals("marvel-test", EncryptUtils.decryptByAes("2iINzOopcmVCfuAegG0k/g==", aesKey));
        assertEquals(text, EncryptUtils.decryptByBase64(EncryptUtils.encryptByBase64(text)));
        assertEquals(text, EncryptUtils.decryptByAes(EncryptUtils.encryptByAes(text, aesKey), aesKey));
    }

    /**
     * 验证非法对称密钥长度在执行加密前被拒绝。
     */
    @Test
    @DisplayName("校验对称算法密钥长度")
    void shouldRejectInvalidSymmetricKeys() {
        assertThrows(IllegalArgumentException.class, () -> EncryptUtils.encryptByAes("data", "short"));
    }

    /**
     * 验证生成的 RSA 密钥满足校验要求并可以完成公钥加密、私钥解密。
     */
    @Test
    @DisplayName("RSA 密钥生成和加解密往返")
    void shouldGenerateAndUseRsaKeys() {
        Map<String, String> keys = EncryptUtils.generateRsaKey();

        assertDoesNotThrow(() -> EncryptUtils.validateRsaPublicKey(keys.get(EncryptUtils.PUBLIC_KEY)));
        assertDoesNotThrow(() -> EncryptUtils.validateRsaPrivateKey(keys.get(EncryptUtils.PRIVATE_KEY)));
        String encrypted = EncryptUtils.encryptByRsa("secure-data", keys.get(EncryptUtils.PUBLIC_KEY));
        String payload = "测试数据".repeat(200);
        String blocks = EncryptUtils.encryptByRsa(payload, keys.get(EncryptUtils.PUBLIC_KEY));
        assertEquals(payload, EncryptUtils.decryptByRsa(blocks, keys.get(EncryptUtils.PRIVATE_KEY)));
        assertEquals("secure-data", EncryptUtils.decryptByRsa(encrypted, keys.get(EncryptUtils.PRIVATE_KEY)));
    }
}
