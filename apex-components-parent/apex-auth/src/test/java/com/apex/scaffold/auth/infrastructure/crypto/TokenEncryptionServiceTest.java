package com.apex.scaffold.auth.infrastructure.crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.apex.scaffold.auth.domain.service.TokenEncryptionService;
import com.apex.scaffold.auth.domain.service.TokenEncryptionService.EncryptedToken;
import com.apex.scaffold.auth.infrastructure.encryption.TokenEncryptionServiceImpl;
import com.apex.scaffold.infrastructure.encryption.EncryptionKeyProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TokenEncryptionServiceImpl 单元测试
 */
@DisplayName("Token加密服务测试")
class TokenEncryptionServiceTest {

    private TokenEncryptionService encryptionService;
    private static final String TEST_ENCRYPTION_KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    @BeforeEach
    void setUp() {
        encryptionService = new TokenEncryptionServiceImpl(new EncryptionKeyProvider(TEST_ENCRYPTION_KEY));
    }

    @Test
    @DisplayName("测试Token加密和解密")
    void testEncryptAndDecrypt() {
        // 前置条件
        String originalToken =
                "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U";

        // 触发操作
        EncryptedToken encryptedToken = encryptionService.encrypt(originalToken);
        String decryptedToken = encryptionService.decrypt(encryptedToken.encryptedData(), encryptedToken.iv());

        // 断言结果
        assertNotNull(encryptedToken, "加密结果不应为空");
        assertNotNull(encryptedToken.encryptedData(), "加密后的Token不应为空");
        assertNotNull(encryptedToken.iv(), "加密IV不应为空");
        assertNotEquals(originalToken, encryptedToken.encryptedData(), "加密后的Token应与原始Token不同");
        assertEquals(originalToken, decryptedToken, "解密后的Token应与原始Token相同");
    }

    @Test
    @DisplayName("测试存储格式加密和解密")
    void testEncryptForStorageAndDecrypt() {
        // 前置条件
        String originalToken = "storage-format-test-token";

        // 触发操作
        String storedToken = encryptionService.encryptForStorage(originalToken);
        String decryptedToken = encryptionService.decrypt(storedToken);

        // 断言结果
        assertNotNull(storedToken, "存储格式密文不应为空");
        assertTrue(storedToken.contains(":"), "存储格式应包含IV分隔符");
        assertEquals(originalToken, decryptedToken, "解密后的Token应与原始Token相同");
    }

    @Test
    @DisplayName("测试空Token处理")
    void testEncryptNullOrEmpty() {
        // 触发并断言
        assertThrows(RuntimeException.class, () -> encryptionService.encrypt(null), "加密null应抛出异常");

        assertThrows(IllegalArgumentException.class, () -> encryptionService.decrypt((String) null), "解密null应抛出异常");
        assertThrows(IllegalArgumentException.class, () -> encryptionService.decrypt(""), "解密空字符串应抛出异常");
    }

    @Test
    @DisplayName("测试加密结果的唯一性（相同明文每次加密结果不同）")
    void testEncryptionUniqueness() {
        // 前置条件
        String token = "test-token-12345";

        // 触发操作
        EncryptedToken encrypted1 = encryptionService.encrypt(token);
        EncryptedToken encrypted2 = encryptionService.encrypt(token);

        // 断言结果
        assertNotEquals(encrypted1.encryptedData(), encrypted2.encryptedData(), "相同明文每次加密应产生不同的密文（因为IV随机）");

        // 但两者应解密得到相同的值
        assertEquals(token, encryptionService.decrypt(encrypted1.encryptedData(), encrypted1.iv()));
        assertEquals(token, encryptionService.decrypt(encrypted2.encryptedData(), encrypted2.iv()));
    }

    @Test
    @DisplayName("测试解密失败场景")
    void testDecryptionFailure() {
        // 前置条件
        String invalidBase64Data = "aXY=:invalid-base64-!@#$%";

        // 触发并断言
        assertThrows(RuntimeException.class, () -> encryptionService.decrypt(invalidBase64Data), "解密无效Base64密文应抛出异常");

        assertThrows(
                IllegalArgumentException.class,
                () -> encryptionService.decrypt("no-colon-separator"),
                "缺少IV分隔符的存储数据应抛出异常");
    }

    @Test
    @DisplayName("测试Token哈希")
    void testHashToken() {
        // 前置条件
        String token = "hash-test-token";

        // 触发操作
        String hash1 = encryptionService.hashToken(token);
        String hash2 = encryptionService.hashToken(token);

        // 断言结果
        assertNotNull(hash1, "哈希值不应为空");
        assertEquals(hash1, hash2, "相同Token的哈希值应相同");
        assertNotEquals(token, hash1, "哈希值应与原始Token不同");
    }

    @Test
    @DisplayName("测试长Token加密")
    void testEncryptLongToken() {
        // 前置条件
        String longToken = "a".repeat(1000); // 1000字符的Token

        // 触发操作
        EncryptedToken encrypted = encryptionService.encrypt(longToken);
        String decrypted = encryptionService.decrypt(encrypted.encryptedData(), encrypted.iv());

        // 断言结果
        assertEquals(longToken, decrypted, "长Token加密解密后应保持一致");
    }

    @Test
    @DisplayName("测试特殊字符Token")
    void testEncryptSpecialCharacters() {
        // 前置条件
        String specialToken = "token+with/special=characters&symbols!@#$%^&*()中文字符";

        // 触发操作
        EncryptedToken encrypted = encryptionService.encrypt(specialToken);
        String decrypted = encryptionService.decrypt(encrypted.encryptedData(), encrypted.iv());

        // 断言结果
        assertEquals(specialToken, decrypted, "包含特殊字符的Token加密解密后应保持一致");
    }

    @Test
    @DisplayName("测试错误的密钥长度")
    void testInvalidKeyLength() {
        // 触发并断言
        assertThrows(IllegalArgumentException.class, () -> new EncryptionKeyProvider("short-key"), "非法Base64密钥应抛出异常");

        assertThrows(
                IllegalArgumentException.class,
                () -> new EncryptionKeyProvider("this-key-is-way-too-long-and-exceeds-32-bytes"),
                "非法Base64密钥应抛出异常");
    }

    @Test
    void shouldRejectMissingAndIncorrectlySizedKeys() {
        for (String key :
                new String[] {null, "", " ", "AAAAAAAAAAAAAAAAAAAAAA==", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"}) {
            assertThrows(IllegalArgumentException.class, () -> new EncryptionKeyProvider(key));
        }
    }

    @Test
    void shouldDecryptAcrossInstancesWithSameConfiguredKey() {
        String stored = encryptionService.encryptForStorage("restart-token");
        TokenEncryptionService restarted =
                new TokenEncryptionServiceImpl(new EncryptionKeyProvider(TEST_ENCRYPTION_KEY));
        assertEquals("restart-token", restarted.decrypt(stored));
    }

    @Test
    @DisplayName("测试加密性能")
    void testEncryptionPerformance() {
        // 前置条件
        String token = "performance-test-token-12345";
        int iterations = 1000;

        // 触发操作
        long startTime = System.currentTimeMillis();
        for (int i = 0; i < iterations; i++) {
            String encrypted = encryptionService.encryptForStorage(token);
            encryptionService.decrypt(encrypted);
        }
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;

        // 断言结果
        System.out.printf("加密解密%d次耗时: %d ms (平均: %.2f ms/次)%n", iterations, duration, (double) duration / iterations);

        assertTrue(duration < 5000, String.format("1000次加密解密应在5秒内完成，实际耗时: %d ms", duration));
    }
}
