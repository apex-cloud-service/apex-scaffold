package com.apex.scaffold.application.support.sso;

import java.io.StringWriter;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * SAML 2.0 协议 XML 构建辅助。
 *
 * <p>使用 Java 标准库（javax.xml）构建 AuthnRequest、LogoutRequest 与 SP 元数据文档，
 * 并提供安全的 XML 解析工厂构造与文档序列化能力。构建失败时由调用方统一记录日志并包装异常。</p>
 *
 * @author Apex Team
 * @version 1.3.1
 * @since 1.3.1
 */
final class SamlXmlBuilder {

    /** SAML 2.0 协议命名空间。 */
    static final String SAML_PROTOCOL_NS = "urn:oasis:names:tc:SAML:2.0:protocol";

    /** SAML 2.0 断言命名空间。 */
    static final String SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion";

    /** SAML 2.0 元数据命名空间。 */
    private static final String SAML_METADATA_NS = "urn:oasis:names:tc:SAML:2.0:metadata";

    /** XML 数字签名命名空间。 */
    private static final String XMLDSIG_NS = "http://www.w3.org/2000/09/xmldsig#";

    /** SAML 协议版本。 */
    private static final String SAML_VERSION = "2.0";

    /** 禁止外部实例化 XML 构建辅助。 */
    private SamlXmlBuilder() {}

    /**
     * 构建 SAML AuthnRequest XML。
     *
     * @param requestId 请求唯一标识
     * @param issueInstant 签发时间（ISO 8601 格式）
     * @param issuer SP 实体 ID
     * @param acsUrl Assertion Consumer Service URL
     * @return AuthnRequest XML 字符串
     * @throws Exception 当 XML 文档构建或序列化失败时抛出
     */
    static String buildAuthnRequest(String requestId, String issueInstant, String issuer, String acsUrl)
            throws Exception {
        DocumentBuilderFactory factory = createSecureDocumentBuilderFactory();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.newDocument();

        Element authnRequest = doc.createElementNS(SAML_PROTOCOL_NS, "samlp:AuthnRequest");
        authnRequest.setAttribute("xmlns:samlp", SAML_PROTOCOL_NS);
        authnRequest.setAttribute("xmlns:saml", SAML_ASSERTION_NS);
        authnRequest.setAttribute("ID", requestId);
        authnRequest.setAttribute("Version", SAML_VERSION);
        authnRequest.setAttribute("IssueInstant", issueInstant);
        authnRequest.setAttribute("AssertionConsumerServiceURL", acsUrl);
        authnRequest.setAttribute("ProtocolBinding", "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
        doc.appendChild(authnRequest);

        Element issuerElement = doc.createElementNS(SAML_ASSERTION_NS, "saml:Issuer");
        issuerElement.setTextContent(issuer);
        authnRequest.appendChild(issuerElement);

        Element nameIdPolicy = doc.createElementNS(SAML_PROTOCOL_NS, "samlp:NameIDPolicy");
        nameIdPolicy.setAttribute("Format", "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified");
        nameIdPolicy.setAttribute("AllowCreate", "true");
        authnRequest.appendChild(nameIdPolicy);

        return documentToString(doc);
    }

    /**
     * 构建 SAML LogoutRequest XML。
     *
     * @param requestId 请求唯一标识
     * @param issueInstant 签发时间
     * @param issuer SP 实体 ID
     * @param sessionIndex 会话索引
     * @return LogoutRequest XML 字符串
     * @throws Exception 当 XML 文档构建或序列化失败时抛出
     */
    static String buildLogoutRequest(String requestId, String issueInstant, String issuer, String sessionIndex)
            throws Exception {
        DocumentBuilderFactory factory = createSecureDocumentBuilderFactory();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.newDocument();

        Element logoutRequest = doc.createElementNS(SAML_PROTOCOL_NS, "samlp:LogoutRequest");
        logoutRequest.setAttribute("xmlns:samlp", SAML_PROTOCOL_NS);
        logoutRequest.setAttribute("xmlns:saml", SAML_ASSERTION_NS);
        logoutRequest.setAttribute("ID", requestId);
        logoutRequest.setAttribute("Version", SAML_VERSION);
        logoutRequest.setAttribute("IssueInstant", issueInstant);
        doc.appendChild(logoutRequest);

        Element issuerElement = doc.createElementNS(SAML_ASSERTION_NS, "saml:Issuer");
        issuerElement.setTextContent(issuer);
        logoutRequest.appendChild(issuerElement);

        if (sessionIndex != null && !sessionIndex.isEmpty()) {
            Element sessionIndexElement = doc.createElementNS(SAML_PROTOCOL_NS, "samlp:SessionIndex");
            sessionIndexElement.setTextContent(sessionIndex);
            logoutRequest.appendChild(sessionIndexElement);
        }

        return documentToString(doc);
    }

    /**
     * 构建 SAML SP 元数据 XML。
     *
     * @param entityId SP 实体 ID
     * @param acsUrl ACS URL
     * @param spCertificate SP 证书（可选）
     * @return SP 元数据 XML 字符串
     * @throws Exception 当 XML 文档构建或序列化失败时抛出
     */
    static String buildSpMetadata(String entityId, String acsUrl, String spCertificate) throws Exception {
        DocumentBuilderFactory factory = createSecureDocumentBuilderFactory();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.newDocument();

        Element entityDescriptor = doc.createElementNS(SAML_METADATA_NS, "md:EntityDescriptor");
        entityDescriptor.setAttribute("xmlns:md", SAML_METADATA_NS);
        entityDescriptor.setAttribute("xmlns:ds", XMLDSIG_NS);
        entityDescriptor.setAttribute("entityID", entityId);
        doc.appendChild(entityDescriptor);

        Element spSsoDescriptor = doc.createElementNS(SAML_METADATA_NS, "md:SPSSODescriptor");
        spSsoDescriptor.setAttribute("protocolSupportEnumeration", SAML_PROTOCOL_NS);
        spSsoDescriptor.setAttribute("AuthnRequestsSigned", "false");
        spSsoDescriptor.setAttribute("WantAssertionsSigned", "true");
        entityDescriptor.appendChild(spSsoDescriptor);

        if (spCertificate != null && !spCertificate.isEmpty()) {
            Element keyDescriptor = doc.createElementNS(SAML_METADATA_NS, "md:KeyDescriptor");
            keyDescriptor.setAttribute("use", "signing");
            spSsoDescriptor.appendChild(keyDescriptor);

            Element keyInfo = doc.createElementNS(XMLDSIG_NS, "ds:KeyInfo");
            keyDescriptor.appendChild(keyInfo);

            Element x509Data = doc.createElementNS(XMLDSIG_NS, "ds:X509Data");
            keyInfo.appendChild(x509Data);

            Element x509Certificate = doc.createElementNS(XMLDSIG_NS, "ds:X509Certificate");
            x509Certificate.setTextContent(SamlSignatureSupport.cleanCertificate(spCertificate));
            x509Data.appendChild(x509Certificate);
        }

        Element nameIdFormat = doc.createElementNS(SAML_METADATA_NS, "md:NameIDFormat");
        nameIdFormat.setTextContent("urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified");
        spSsoDescriptor.appendChild(nameIdFormat);

        Element assertionConsumerService = doc.createElementNS(SAML_METADATA_NS, "md:AssertionConsumerService");
        assertionConsumerService.setAttribute("Binding", "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
        assertionConsumerService.setAttribute("Location", acsUrl);
        assertionConsumerService.setAttribute("index", "0");
        spSsoDescriptor.appendChild(assertionConsumerService);

        return documentToString(doc);
    }

    /**
     * 创建安全的 DocumentBuilderFactory。
     *
     * <p>禁用 XXE（XML 外部实体）攻击防护，防止 XML 注入漏洞。</p>
     *
     * @return 安全配置的 DocumentBuilderFactory
     * @throws Exception 配置失败时抛出异常
     */
    static DocumentBuilderFactory createSecureDocumentBuilderFactory() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory;
    }

    /**
     * 将 XML Document 或 Element 转换为字符串。
     *
     * @param doc XML 文档或包含元素的文档
     * @return XML 字符串
     * @throws Exception 转换失败时抛出异常
     */
    static String documentToString(Document doc) throws Exception {
        TransformerFactory tf = TransformerFactory.newInstance();
        tf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");

        Transformer transformer = tf.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        transformer.setOutputProperty(OutputKeys.INDENT, "no");

        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(doc), new StreamResult(writer));
        return writer.toString();
    }
}
