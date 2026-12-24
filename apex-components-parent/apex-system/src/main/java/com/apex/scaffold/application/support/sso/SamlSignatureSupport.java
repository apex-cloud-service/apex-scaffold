package com.apex.scaffold.application.support.sso;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * SAML 2.0 签名验证与证书解析辅助。
 *
 * <p>提供 IdP 证书清理、公钥/证书解析（不持有缓存，由适配器负责缓存）、
 * XML 签名验证与签名算法协商等静态能力。</p>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
@Slf4j
final class SamlSignatureSupport {

    /** 兼容旧系统的 SHA1 签名算法标识。 */
    private static final String SIGNATURE_ALGORITHM = "SHA1withRSA";

    /** XML 数字签名命名空间。 */
    private static final String XMLDSIG_NS = "http://www.w3.org/2000/09/xmldsig#";

    /** 默认签名算法（向后兼容）。 */
    private static final String DEFAULT_SIGNATURE_ALGORITHM = "SHA256withRSA";

    /**
     * 支持的SAML签名算法映射表。
     * Key: 算法名称（配置中使用）
     * Value: Java Signature算法名称
     */
    private static final Map<String, String> SUPPORTED_SIGNATURE_ALGORITHMS = Map.of(
            "SHA256withRSA",
            "SHA256withRSA",
            "SHA384withRSA",
            "SHA384withRSA",
            "SHA512withRSA",
            "SHA512withRSA",
            SIGNATURE_ALGORITHM,
            SIGNATURE_ALGORITHM);

    /** 禁止外部实例化签名辅助。 */
    private SamlSignatureSupport() {}

    /**
     * 验证 SAML 签名。
     *
     * <p>使用 IdP 公钥验证 XML 元素的数字签名，确保数据完整性和来源可信性。
     * 签名验证步骤：提取 Signature 元素、获取 SignedInfo 与 SignatureValue、
     * 使用公钥和指定的签名算法验证签名。</p>
     *
     * @param element 待验证的 XML 元素（通常是 Assertion）
     * @param publicKey IdP 公钥
     * @param signatureAlgorithm 签名算法名称（如 "SHA256withRSA"）
     * @throws Exception 签名验证失败时抛出异常
     */
    static void verifySignature(Element element, PublicKey publicKey, String signatureAlgorithm) throws Exception {
        NodeList signatureNodes = element.getElementsByTagNameNS(XMLDSIG_NS, "Signature");
        if (signatureNodes.getLength() == 0) {
            throw new IllegalArgumentException("Assertion 未签名");
        }

        Element signature = (Element) signatureNodes.item(0);
        Element signedInfo = (Element)
                signature.getElementsByTagNameNS(XMLDSIG_NS, "SignedInfo").item(0);
        Element signatureValue = (Element)
                signature.getElementsByTagNameNS(XMLDSIG_NS, "SignatureValue").item(0);

        String signedInfoStr = SamlXmlBuilder.documentToString(signedInfo.getOwnerDocument())
                .replaceAll("<\\?xml.*?\\?>", "")
                .trim();

        byte[] signatureBytes =
                Base64.getDecoder().decode(signatureValue.getTextContent().replaceAll("\\s", ""));

        // 验证算法是否支持
        if (!SUPPORTED_SIGNATURE_ALGORITHMS.containsKey(signatureAlgorithm)) {
            throw new IllegalArgumentException("不支持的签名算法: " + signatureAlgorithm + ", 支持的算法: "
                    + String.join(", ", SUPPORTED_SIGNATURE_ALGORITHMS.keySet()));
        }

        // 如果使用SHA1，记录安全警告
        if (SIGNATURE_ALGORITHM.equals(signatureAlgorithm)) {
            log.warn("使用不安全的签名算法SHA1withRSA，建议升级到SHA256withRSA或更高版本");
        }

        Signature sig = Signature.getInstance(signatureAlgorithm);
        sig.initVerify(publicKey);
        sig.update(signedInfoStr.getBytes(StandardCharsets.UTF_8));

        if (!sig.verify(signatureBytes)) {
            throw new SecurityException("SAML 签名验证失败: 签名算法=" + signatureAlgorithm);
        }

        log.debug("SAML 签名验证成功: 算法={}", signatureAlgorithm);
    }

    /**
     * 解析 X.509 证书的公钥。
     *
     * <p>支持两种格式：PEM 格式（带 BEGIN/END CERTIFICATE 头尾）与
     * Base64 编码的 DER 格式（纯 Base64 字符串）。本方法不读写缓存。</p>
     *
     * @param certificateStr 证书字符串
     * @return 公钥对象
     * @throws Exception 解析失败时抛出异常
     */
    static PublicKey parsePublicKey(String certificateStr) throws Exception {
        String cleanCert = cleanCertificate(certificateStr);
        byte[] certBytes = Base64.getDecoder().decode(cleanCert);

        try {
            CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
            X509Certificate cert =
                    (X509Certificate) certFactory.generateCertificate(new ByteArrayInputStream(certBytes));
            return cert.getPublicKey();
        } catch (Exception e) {
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(certBytes);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return keyFactory.generatePublic(keySpec);
        }
    }

    /**
     * 解析 X.509 证书对象（用于验证有效期），不读写缓存。
     *
     * @param certificateStr 证书字符串
     * @return X509Certificate 对象
     * @throws Exception 解析失败时抛出异常
     */
    static X509Certificate parseCertificate(String certificateStr) throws Exception {
        String cleanCert = cleanCertificate(certificateStr);
        byte[] certBytes = Base64.getDecoder().decode(cleanCert);
        CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) certFactory.generateCertificate(new ByteArrayInputStream(certBytes));
    }

    /**
     * 清理证书字符串，移除 PEM 头尾和空白字符。
     *
     * @param certificate 原始证书字符串
     * @return 纯 Base64 字符串
     */
    static String cleanCertificate(String certificate) {
        return certificate
                .replace("-----BEGIN CERTIFICATE-----", "")
                .replace("-----END CERTIFICATE-----", "")
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");
    }

    /**
     * 从配置中获取 SAML 签名算法。
     *
     * <p>配置项 {@code signatureAlgorithm} 可选，默认值 SHA256withRSA，支持
     * SHA256withRSA、SHA384withRSA、SHA512withRSA 与 SHA1withRSA；
     * 未配置或不受支持时回退默认算法。</p>
     *
     * @param config SAML提供商配置
     * @return 签名算法名称，未配置时返回默认值SHA256withRSA
     */
    static String getSignatureAlgorithm(Map<String, Object> config) {
        String algorithm = (String) config.get("signatureAlgorithm");

        // 未配置时使用默认算法
        if (algorithm == null || algorithm.trim().isEmpty()) {
            log.debug("未配置签名算法，使用默认值: {}", DEFAULT_SIGNATURE_ALGORITHM);
            return DEFAULT_SIGNATURE_ALGORITHM;
        }

        // 验证算法是否受支持
        if (!SUPPORTED_SIGNATURE_ALGORITHMS.containsKey(algorithm)) {
            log.warn(
                    "配置的签名算法 {} 不受支持，回退到默认算法 {}。支持的算法: {}",
                    algorithm,
                    DEFAULT_SIGNATURE_ALGORITHM,
                    String.join(", ", SUPPORTED_SIGNATURE_ALGORITHMS.keySet()));
            return DEFAULT_SIGNATURE_ALGORITHM;
        }

        log.debug("使用配置的签名算法: {}", algorithm);
        return algorithm;
    }
}
