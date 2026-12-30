package com.apex.scaffold.contract.dto.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.common.util.JsonUtil;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 共享内部契约 JSON 字段快照测试（BE-124 W1）。
 *
 * <p>对跨服务高频内部 DTO 以固定对象序列化并锁定完整字段集合、时间格式与空值语义。
 * 新增字段必须显式更新本测试并在跨域契约矩阵登记，避免提供方与消费方无感知漂移。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@DisplayName("共享内部契约 JSON 字段快照测试")
class InternalContractSerializationTest {

    /** 生产统一 ObjectMapper（含 Java 时间与统一序列化配置）。 */
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = JsonUtil.getObjectMapper();

    /**
     * 提取 JSON 对象直接字段名。
     *
     * @param node JSON 节点
     * @return 字段名列表
     */
    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    @Test
    @DisplayName("UserSnapshotDTO 字段集合与时间序列化保持稳定")
    void userSnapshotShape() {
        UserSnapshotDTO dto = UserSnapshotDTO.builder()
                .accountId(1L)
                .tenantId(2L)
                .username("alice")
                .nickname("Alice")
                .email("a@example.com")
                .deptId(3L)
                .status(1)
                .createdAt(LocalDateTime.of(2026, 12, 30, 8, 0, 0))
                .permissionCodes(List.of("system:user:list"))
                .build();

        JsonNode node = MAPPER.valueToTree(dto);

        assertThat(fieldNames(node))
                .containsExactlyInAnyOrder(
                        "accountId",
                        "tenantId",
                        "username",
                        "nickname",
                        "email",
                        "deptId",
                        "status",
                        "createdAt",
                        "permissionCodes");
        assertThat(node.get("accountId").isNumber()).isTrue();
        assertThat(node.get("createdAt").isTextual()).isTrue();
        assertThat(node.get("permissionCodes").isArray()).isTrue();
    }

    @Test
    @DisplayName("TokenValidationRequest/TokenValidationDTO 字段集合保持稳定")
    void tokenValidationShape() {
        JsonNode request = MAPPER.valueToTree(TokenValidationRequest.builder()
                .token("raw")
                .tenantId(2L)
                .source("system-service")
                .build());
        assertThat(fieldNames(request)).containsExactlyInAnyOrder("token", "tenantId", "source");

        JsonNode response = MAPPER.valueToTree(TokenValidationDTO.builder()
                .valid(true)
                .reason(null)
                .accountId(1L)
                .tenantId(2L)
                .clientType("WEB")
                .permissionCodes(List.of("system:user:list"))
                .expiresAt(LocalDateTime.of(2026, 12, 31, 0, 0, 0))
                .build());
        assertThat(fieldNames(response))
                .containsExactlyInAnyOrder(
                        "valid", "reason", "accountId", "tenantId", "clientType", "permissionCodes", "expiresAt");
        assertThat(response.get("valid").isBoolean()).isTrue();
        assertThat(response.get("expiresAt").isTextual()).isTrue();
    }

    @Test
    @DisplayName("UnifiedTodoResponse 嵌套结构与可空字段语义保持稳定")
    void unifiedTodoShape() {
        UnifiedTodoResponse response = new UnifiedTodoResponse(
                1L,
                LocalDateTime.of(2026, 12, 30, 8, 0, 0),
                false,
                java.util.Map.of(
                        "workflow",
                        UnifiedTodoResponse.SourceSection.up(
                                1L,
                                List.of(new UnifiedTodoResponse.TodoItem(
                                        "workflow",
                                        "workflow_task",
                                        "待办",
                                        "/workflow/monitor",
                                        LocalDateTime.of(2026, 12, 30, 7, 0, 0),
                                        "PENDING",
                                        "42")))));

        JsonNode node = MAPPER.valueToTree(response);

        assertThat(fieldNames(node)).containsExactlyInAnyOrder("userId", "retrievedAt", "degraded", "sources");
        JsonNode section = node.path("sources").path("workflow");
        assertThat(fieldNames(section)).containsExactlyInAnyOrder("status", "error", "total", "items");
        JsonNode item = section.path("items").get(0);
        assertThat(fieldNames(item))
                .containsExactlyInAnyOrder("source", "type", "title", "link", "occurredAt", "status", "refId");
        assertThat(section.path("error").isNull()).isTrue();
        assertThat(item.get("occurredAt").isTextual()).isTrue();
    }

    @Test
    @DisplayName("OpenAppRegistrationResponse 字段集合保持稳定")
    void openAppRegistrationResponseShape() {
        JsonNode node = MAPPER.valueToTree(OpenAppRegistrationResponse.builder()
                .clientId("cid")
                .appName("App")
                .description("desc")
                .redirectUris(java.util.Set.of("https://example.com/cb"))
                .scopes(java.util.Set.of("open:user:read"))
                .rateLimitTier("standard")
                .contact("ops")
                .enabled(true)
                .createdAt("2026-12-30T08:00:00")
                .clientSecret("secret")
                .subjectUserId(1L)
                .build());

        assertThat(fieldNames(node))
                .containsExactlyInAnyOrder(
                        "clientId",
                        "appName",
                        "description",
                        "redirectUris",
                        "scopes",
                        "rateLimitTier",
                        "contact",
                        "enabled",
                        "createdAt",
                        "clientSecret",
                        "subjectUserId");
    }
}
