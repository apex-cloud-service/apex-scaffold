package com.apex.scaffold.knowledge.interfaces.util;

import java.util.Locale;

/**
 * 知识库协议层常量。
 *
 * <p>2026-12-15 从运行模块 {@code knowledgeservice.config.KnowledgeI18nConfig}
 * 迁入本业务库：协议层过滤器（{@code KnowledgeLocaleWebFilter}）与消息工具
 * （{@link KnowledgeMessageUtils}）需要默认语言常量，而业务库不能依赖运行模块。
 * 运行模块的 {@code KnowledgeI18nConfig} 改为引用本类常量。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
public final class KnowledgeInterfaceConstants {

    /** 默认语言：简体中文，用于无法解析请求 Locale 的异步链路。 */
    public static final Locale DEFAULT_LOCALE = Locale.SIMPLIFIED_CHINESE;

    /** 工具类禁止实例化。 */
    private KnowledgeInterfaceConstants() {
        throw new AssertionError("禁止实例化常量类");
    }
}
