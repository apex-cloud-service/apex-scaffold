package com.apex.scaffold.domain.model.lowcode;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 低代码页面数据源安全策略配置。
 *
 * <p>{@code allowed-prefixes} 为允许的数据源同源路径前缀白名单，未配置时默认
 * fail-closed（拒绝所有 dataSource）；{@code forbidden-prefixes} 为固定禁止前缀，
 * 即使被误加入白名单也会被拒绝。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Component
@ConfigurationProperties(prefix = "apex.lowcode.datasource")
public class LowCodeDataSourceProperties {

    /** 允许的数据源同源路径前缀（默认空，fail-closed）。 */
    private List<String> allowedPrefixes = new ArrayList<>();

    /** 固定禁止的数据源路径前缀。 */
    private List<String> forbiddenPrefixes = new ArrayList<>(
            List.of("/internal/", "/auth/", "/actuator/", "/admin-api/v1/lowcode/", "/admin-api/v1/system/"));

    /** 服务端代理目标基础地址（默认指向本机 system 服务；生产按部署注入网关/服务地址）。 */
    private String proxyBaseUrl = "http://127.0.0.1:8082";
}
