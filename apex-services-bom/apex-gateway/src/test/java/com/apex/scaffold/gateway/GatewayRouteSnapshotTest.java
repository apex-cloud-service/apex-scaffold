package com.apex.scaffold.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

/**
 * 网关路由语义快照测试（BE-124 W0）。
 *
 * <p>三份网关配置（基础、生产 profile、Nacos 下发）各自整表声明路由列表。本测试使用与
 * 生产相同的 Spring Boot Binder 绑定路由，并把每条路由的标识、目标、顺序、谓词、过滤器与
 * 元数据归一化为有序结构后写入固定快照，防止后续重构无意改变既有路由语义、顺序或兜底关系。
 *
 * <p>只比较语义字段，不比较 YAML 注释、缩进与占位符默认值之外的表现形式；显式更新快照需在
 * 评审通过的变更中执行：{@code -Dgateway.snapshot.update=true}。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@DisplayName("网关路由语义快照测试")
class GatewayRouteSnapshotTest {

    /** 快照资源路径（基于仓库根定位，避免依赖模块工作目录）。 */
    private static final Path SNAPSHOT_PATH = repoRoot()
            .resolve(Path.of(
                    "apex-services-bom", "apex-gateway", "src", "test", "resources", "gateway-route-snapshots.json"));

    /** 三份路由配置源及其逻辑名称。 */
    private static final Map<String, Resource> SOURCES = new LinkedHashMap<>();

    static {
        SOURCES.put("application.yml", new ClassPathResource("application.yml"));
        SOURCES.put("application-prod.yml", new ClassPathResource("application-prod.yml"));
        SOURCES.put(
                "nacos/apex-gateway.yaml",
                new FileSystemResource(repoRoot().resolve(Path.of("config", "nacos", "apex-gateway.yaml"))));
    }

    /**
     * 校验三份配置源的路由语义与快照完全一致。
     *
     * @throws IOException 读取配置或快照失败
     */
    @Test
    @DisplayName("三份配置源的路由语义与固定快照一致")
    void routesMatchSnapshot() throws IOException {
        String actual = snapshotJson();
        if (Boolean.getBoolean("gateway.snapshot.update")) {
            Files.createDirectories(SNAPSHOT_PATH.getParent());
            Files.writeString(SNAPSHOT_PATH, actual + System.lineSeparator(), StandardCharsets.UTF_8);
        }
        assertThat(SNAPSHOT_PATH)
                .as("缺少网关路由快照文件，需在评审通过的变更中生成：%s", SNAPSHOT_PATH.toAbsolutePath())
                .exists();
        String expected =
                Files.readString(SNAPSHOT_PATH, StandardCharsets.UTF_8).trim();
        assertThat(actual)
                .as("网关路由语义与快照不一致；如属经评审的路由变更，请以 -Dgateway.snapshot.update=true 更新快照")
                .isEqualTo(expected);
    }

    /**
     * 生成归一化路由语义快照 JSON。
     *
     * @return 稳定排序、缩进统一的 JSON 字符串
     * @throws IOException 配置加载失败
     */
    private static String snapshotJson() throws IOException {
        Map<String, Object> snapshot = new TreeMap<>();
        for (Map.Entry<String, Resource> entry : SOURCES.entrySet()) {
            List<Map<String, Object>> routes = new ArrayList<>();
            for (RouteDefinition route : routesFrom(entry.getValue())) {
                routes.add(canonicalRoute(route));
            }
            snapshot.put(entry.getKey(), routes);
        }
        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        return mapper.writeValueAsString(snapshot);
    }

    /**
     * 将单条路由归一化为语义字段映射。
     *
     * @param route 路由定义
     * @return 有序语义映射
     */
    private static Map<String, Object> canonicalRoute(RouteDefinition route) {
        Map<String, Object> canonical = new TreeMap<>();
        canonical.put("id", route.getId());
        canonical.put("uri", String.valueOf(route.getUri()));
        canonical.put("order", route.getOrder());
        canonical.put(
                "predicates",
                route.getPredicates().stream()
                        .map(GatewayRouteSnapshotTest::canonicalPredicate)
                        .toList());
        canonical.put(
                "filters",
                route.getFilters().stream()
                        .map(GatewayRouteSnapshotTest::canonicalFilter)
                        .toList());
        canonical.put("metadata", normalize(route.getMetadata()));
        return canonical;
    }

    /**
     * 归一化谓词定义（名称 + 参数）。
     *
     * @param part 谓词定义
     * @return 有序映射
     */
    private static Map<String, Object> canonicalPredicate(
            org.springframework.cloud.gateway.handler.predicate.PredicateDefinition part) {
        Map<String, Object> canonical = new TreeMap<>();
        canonical.put("name", part.getName());
        canonical.put("args", normalize(part.getArgs()));
        return canonical;
    }

    /**
     * 归一化过滤器定义（名称 + 参数）。
     *
     * @param part 过滤器定义
     * @return 有序映射
     */
    private static Map<String, Object> canonicalFilter(org.springframework.cloud.gateway.filter.FilterDefinition part) {
        Map<String, Object> canonical = new TreeMap<>();
        canonical.put("name", part.getName());
        canonical.put("args", normalize(part.getArgs()));
        return canonical;
    }

    /**
     * 递归归一化值为有序映射 / 列表，保证快照序列化稳定。
     *
     * @param value 原始值
     * @return 归一化值
     */
    private static Object normalize(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                sorted.put(String.valueOf(entry.getKey()), normalize(entry.getValue()));
            }
            return sorted;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(GatewayRouteSnapshotTest::normalize).toList();
        }
        return value;
    }

    /**
     * 绑定单个配置文件的路由列表，避免多文件列表按下标串写。
     *
     * @param resource 配置文件资源
     * @return 绑定后的路由定义
     */
    private static List<RouteDefinition> routesFrom(Resource resource) {
        assertThat(resource.exists())
                .as("未找到网关配置：%s", resource.getDescription())
                .isTrue();
        StandardEnvironment environment = new StandardEnvironment();
        // 仅绑定配置文件本身，移除宿主系统属性/环境变量，避免同名变量导致快照漂移误报
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        try {
            for (PropertySource<?> source : loader.load(resource.getFilename(), resource)) {
                environment.getPropertySources().addLast(source);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("无法加载网关配置：" + resource, exception);
        }
        return Binder.get(environment)
                .bind("spring.cloud.gateway.server.webflux.routes", Bindable.listOf(RouteDefinition.class))
                .orElseGet(List::of);
    }

    /**
     * 定位仓库根目录（包含 AGENTS.md）。
     *
     * @return 仓库根
     */
    private static Path repoRoot() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null && !Files.exists(current.resolve("AGENTS.md"))) {
            current = current.getParent();
        }
        assertThat(current).as("未找到仓库根（AGENTS.md）").isNotNull();
        return current;
    }
}
