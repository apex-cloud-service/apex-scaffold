package com.apex.scaffold.interfaces.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.apex.scaffold.infrastructure.mq.listener.DeadLetterQueueProcessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * 低代码平台真实全链路集成测试（真实 MySQL + Flyway V1-V100 + 真实 HTTP Handler 链路）。
 *
 * <p>默认跳过，仅在显式启用远程集成测试并准备好 MySQL（默认 127.0.0.1:3306/apex_test，
 * 账号 root/apex-root，可用 DB_MASTER_* 环境变量覆盖）时执行：</p>
 * <pre>
 * mvnd -pl :apex-system test -Dtest=LowCodeFullChainE2ETest -Dapex.remote-it.enabled=true
 * </pre>
 *
 * <p>覆盖链路：数据源注册创建/发布/禁止前缀拒绝 → 表单创建/发布/运行期读取 →
 * 页面引用数据源与表单创建/校验/发布/运行期读取 → 更新发布 v2 → 回滚 v1 生成 v3。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@EnabledIfSystemProperty(named = "apex.remote-it.enabled", matches = "true")
@ActiveProfiles({"it-local", "it"})
@TestPropertySource(
        properties = {
            "apex.lowcode.datasource.allowed-prefixes=/admin-api/v1/customers",
            "apex.features.auth-center-permission=false",
            "security.config.encryption.key=01234567890123456789012345678901",
            "apex.security.data-encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "security.encryption.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        })
@DisplayName("低代码平台真实全链路 E2E（MySQL + HTTP）")
class LowCodeFullChainE2ETest extends BaseLocalIntegrationTest {

    private final DataSource dataSource;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 屏蔽死信处理器初始化时的 RocketMQ 连接（本测试不覆盖消息链路）。 */
    @MockBean
    private DeadLetterQueueProcessor deadLetterQueueProcessor;

    /**
     * 构造测试实例。
     *
     * @param dataSource 测试数据源
     */
    LowCodeFullChainE2ETest(DataSource dataSource) {
        super(dataSource);
        this.dataSource = dataSource;
    }

    /**
     * 准备低代码权限与角色绑定（data-it.sql 会重置 sys_permission，这里幂等补回）。
     *
     * @throws Exception SQL 执行异常
     */
    @BeforeEach
    void grantLowCodePermissions() throws Exception {
        String[] codes = {
            "lowcode:runtime:read",
            "lowcode:datasource:read",
            "lowcode:datasource:create",
            "lowcode:datasource:update",
            "lowcode:datasource:delete",
            "lowcode:datasource:publish",
            "lowcode:material:read",
            "lowcode:form:read",
            "lowcode:form:create",
            "lowcode:form:update",
            "lowcode:form:delete",
            "lowcode:form:publish",
            "lowcode:page:read",
            "lowcode:page:create",
            "lowcode:page:update",
            "lowcode:page:delete",
            "lowcode:page:publish",
            "lowcode:model:read",
            "lowcode:model:create",
            "lowcode:model:update",
            "lowcode:model:delete",
            "lowcode:model:publish"
        };
        try (var conn = dataSource.getConnection();
                var stmt = conn.createStatement()) {
            // 清理低代码测试数据，保证多次运行幂等
            for (String table : new String[] {
                "lowcode_schema_release",
                "lowcode_page_schema",
                "lowcode_form_schema",
                "lowcode_data_source",
                "lowcode_material",
                "lowcode_data_field",
                "lowcode_data_relation",
                "lowcode_data_model"
            }) {
                stmt.execute("DELETE FROM " + table);
            }
            long permissionId = 3030L;
            for (String code : codes) {
                stmt.execute("INSERT IGNORE INTO sys_permission (id, name, code, description, status) " + "VALUES ("
                        + permissionId + ", '" + code + "', '" + code + "', '" + code + "', 1)");
                long rolePermissionId = 800000L + permissionId;
                stmt.execute("INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id) "
                        + "VALUES (" + rolePermissionId + ", 1, "
                        + "(SELECT id FROM sys_permission WHERE code = '" + code + "'))");
                permissionId++;
            }
            stmt.execute("UPDATE sys_user_role SET tenant_id = 'default'");
            stmt.execute("UPDATE sys_role_permission SET tenant_id = 'default'");
            stmt.execute("UPDATE sys_role SET tenant_id = 'default'");
            stmt.execute("UPDATE sys_tenant SET package_code = 'platform-full' WHERE tenant_code = 'default'");
            stmt.execute("UPDATE sys_tenant_package SET permission_codes = "
                    + "(SELECT CAST(JSON_ARRAYAGG(code) AS JSON) FROM sys_permission WHERE deleted = 0) "
                    + "WHERE package_code = 'platform-full'");
        }
    }

    /**
     * 解析统一响应并断言业务成功。
     *
     * @param body 响应体字节
     * @return data 节点
     * @throws Exception JSON 解析异常
     */
    private JsonNode assertSuccess(byte[] body) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        assertThat(root.path("code").asInt()).as("响应码: " + root).isEqualTo(0);
        return root.path("data");
    }

    /**
     * 发送带认证头的 JSON 请求并返回响应体。
     *
     * @param method 方法
     * @param uri 路径
     * @param token 访问令牌
     * @param payload 请求体（可空）
     * @return 响应体字节
     */
    private byte[] send(org.springframework.http.HttpMethod method, String uri, String token, Object payload) {
        WebTestClient.RequestBodySpec spec = webTestClient.method(method).uri(uri);
        spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        WebTestClient.ResponseSpec response =
                payload != null ? spec.bodyValue(payload).exchange() : spec.exchange();
        var result = response.expectBody().returnResult();
        byte[] body = result.getResponseBody();
        if (result.getStatus().value() != 200) {
            throw new AssertionError("HTTP " + result.getStatus().value() + " body="
                    + new String(body, java.nio.charset.StandardCharsets.UTF_8));
        }
        return body;
    }

    @Test
    @DisplayName("数据源→表单→页面→发布→更新→回滚真实链路")
    void fullLowCodeLifecycle_shouldWorkEndToEnd() throws Exception {
        String token = generateAccessToken(TEST_OPEN_ID, 30);

        // 1. 禁止前缀的数据源创建被拒绝（业务失败码非 0）
        var forbiddenResult = webTestClient
                .post()
                .uri("/admin-api/v1/lowcode/data-sources")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .bodyValue(Map.of(
                        "code", "internal_api",
                        "name", "内部接口",
                        "baseUrl", "/internal/secret",
                        "operationsJson", "{}"))
                .exchange()
                .expectBody()
                .returnResult();
        assertThat(forbiddenResult.getStatus().value()).isNotEqualTo(200);
        assertThat(objectMapper
                        .readTree(forbiddenResult.getResponseBody())
                        .path("code")
                        .asInt())
                .isNotEqualTo(0);

        // 2. 创建并发布数据源
        String operationsJson =
                "{\"remove\":{\"url\":\"/admin-api/v1/customers/{id}\",\"method\":\"DELETE\",\"permission\":\"customer:delete\"},"
                        + "\"custom:approve\":{\"url\":\"/admin-api/v1/customers/{id}/approve\",\"method\":\"POST\",\"permission\":\"customer:approve\"}}";
        byte[] dsBody = send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/data-sources",
                token,
                Map.of(
                        "code", "customer_api",
                        "name", "客户接口",
                        "baseUrl", "/admin-api/v1/customers",
                        "operationsJson", operationsJson));
        JsonNode ds = assertSuccess(dsBody);
        long dsId = idOf(ds);
        assertThat(ds.path("status").asInt()).isEqualTo(0);
        JsonNode publishedDs = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/data-sources/" + dsId + "/publish",
                token,
                null));
        assertThat(publishedDs.path("status").asInt()).isEqualTo(1);

        // 3. 创建并发布表单（含动作事件、字典选项、内置物料 customRender）
        String formSchema = """
                {
                  "title": "客户表单",
                  "form": [
                    {
                      "prop": "name",
                      "label": "名称",
                      "control": "input",
                      "rules": [{"required": true, "message": "请输入名称", "trigger": "blur"}]
                    },
                    {
                      "prop": "status",
                      "label": "状态",
                      "control": "select",
                      "optionsSource": {"type": "dict", "dictCode": "sys_status"},
                      "events": {"onChange": [{"type": "message", "level": "info", "text": "状态已变更"}]}
                    },
                    {
                      "prop": "owner",
                      "label": "负责人",
                      "control": "custom",
                      "customRender": "input"
                    }
                  ]
                }
                """;
        JsonNode form = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/forms",
                token,
                Map.of("code", "customer_form", "name", "客户表单", "schemaJson", formSchema)));
        long formId = idOf(form);
        JsonNode publishedForm = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/forms/" + formId + "/publish",
                token,
                null));
        assertThat(publishedForm.path("releaseVersion").asInt()).isEqualTo(1);

        // 4. 运行期按编码读取已发布表单
        JsonNode runtimeForm = assertSuccess(send(
                org.springframework.http.HttpMethod.GET,
                "/admin-api/v1/lowcode/forms/by-code/customer_form",
                token,
                null));
        assertThat(runtimeForm.path("releaseVersion").asInt()).isEqualTo(1);
        assertThat(runtimeForm.path("schemaJson").asText()).contains("customRender");

        // 5. 创建引用数据源与表单的页面，校验通过后发布
        String pageSchemaV1 = """
                {
                  "title": "客户列表",
                  "columns": [{"prop": "name", "label": "名称"}],
                  "form": [],
                  "dataSource": {
                    "code": "customer_api",
                    "resultPath": "data.list",
                    "totalPath": "data.total",
                    "paramMap": {"keyword": "name"}
                  },
                  "rowActions": [
                    {
                      "key": "approve",
                      "label": "审批",
                      "action": {"type": "api", "operation": "custom:approve", "confirm": "确认审批？"}
                    }
                  ],
                  "toolbar": [
                    {"key": "open", "label": "打开表单", "action": {"type": "openForm", "formCode": "customer_form", "mode": "create"}}
                  ]
                }
                """;
        JsonNode page = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/pages",
                token,
                Map.of(
                        "code", "customer_page",
                        "name", "客户列表",
                        "routePath", "/lowcode/customer-e2e",
                        "formCode", "customer_form",
                        "registerMenu", false,
                        "schemaJson", pageSchemaV1)));
        long pageId = idOf(page);
        JsonNode validation = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/pages/" + pageId + "/validate",
                token,
                null));
        assertThat(validation.path("valid").asBoolean())
                .as("校验结果: " + validation)
                .isTrue();
        JsonNode publishedPage = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/pages/" + pageId + "/publish",
                token,
                null));
        assertThat(publishedPage.path("releaseVersion").asInt()).isEqualTo(1);

        // 6. 运行期按编码读取页面与已发布页面清单
        JsonNode runtimePage = assertSuccess(send(
                org.springframework.http.HttpMethod.GET,
                "/admin-api/v1/lowcode/pages/by-code/customer_page",
                token,
                null));
        assertThat(runtimePage.path("schemaJson").asText()).contains("customer_form");
        assertThat(runtimePage.path("schemaJson").asText()).contains("customer_api");
        JsonNode publishedPages = assertSuccess(
                send(org.springframework.http.HttpMethod.GET, "/admin-api/v1/lowcode/pages/published", token, null));
        boolean found = false;
        for (JsonNode item : publishedPages) {
            if ("customer_page".equals(item.path("code").asText())) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        // 7. 更新工作副本并发布 v2，再回滚到 v1 生成 v3
        JsonNode pageDetail = assertSuccess(
                send(org.springframework.http.HttpMethod.GET, "/admin-api/v1/lowcode/pages/" + pageId, token, null));
        int lockVersion = pageDetail.path("lockVersion").asInt();
        String pageSchemaV2 = pageSchemaV1.replace("\"客户列表\"", "\"客户列表V2\"");
        assertSuccess(send(
                org.springframework.http.HttpMethod.PUT,
                "/admin-api/v1/lowcode/pages/" + pageId,
                token,
                Map.of(
                        "code", "customer_page",
                        "name", "客户列表V2",
                        "routePath", "/lowcode/customer-e2e",
                        "formCode", "customer_form",
                        "registerMenu", false,
                        "schemaJson", pageSchemaV2,
                        "version", lockVersion)));
        JsonNode publishedV2 = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/pages/" + pageId + "/publish",
                token,
                null));
        assertThat(publishedV2.path("releaseVersion").asInt()).isEqualTo(2);
        JsonNode rolledBack = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/pages/" + pageId + "/rollback/1",
                token,
                null));
        assertThat(rolledBack.path("releaseVersion").asInt()).isEqualTo(3);
        JsonNode afterRollback = assertSuccess(send(
                org.springframework.http.HttpMethod.GET,
                "/admin-api/v1/lowcode/pages/by-code/customer_page",
                token,
                null));
        assertThat(afterRollback.path("schemaJson").asText()).contains("客户列表").doesNotContain("客户列表V2");

        // 8. 数据模型元数据：创建、DDL 预览、发布、导出（批次 D1）
        JsonNode createdModel = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/data-models",
                token,
                Map.of(
                        "code", "customer",
                        "name", "客户",
                        "physicalTable", "lc_customer",
                        "description", "E2E 客户模型",
                        "fields",
                                java.util.List.of(
                                        Map.of(
                                                "fieldCode",
                                                "name",
                                                "label",
                                                "名称",
                                                "type",
                                                "string",
                                                "length",
                                                64,
                                                "nullable",
                                                false,
                                                "indexed",
                                                true),
                                        Map.of(
                                                "fieldCode", "amount",
                                                "label", "金额",
                                                "type", "decimal",
                                                "precision", 2,
                                                "nullable", true)),
                        "relations",
                                java.util.List.of(Map.of(
                                        "fieldCode", "name",
                                        "targetModelCode", "sys_owner",
                                        "relationType", "many-to-one",
                                        "targetTable", "sys_user",
                                        "targetDisplayField", "nick_name")))));
        long modelId = idOf(createdModel);
        assertThat(modelId).isPositive();
        JsonNode ddl = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/data-models/" + modelId + "/ddl-preview",
                token,
                null));
        assertThat(ddl.path("mysql").asText()).contains("CREATE TABLE IF NOT EXISTS `lc_customer`");
        assertThat(ddl.path("postgresql").asText()).contains("CREATE TABLE IF NOT EXISTS lc_customer");
        JsonNode publishedModel = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/data-models/" + modelId + "/publish",
                token,
                null));
        assertThat(publishedModel.path("status").asInt()).isEqualTo(1);
        JsonNode exportedModels = assertSuccess(
                send(org.springframework.http.HttpMethod.GET, "/admin-api/v1/lowcode/data-models/export", token, null));
        assertThat(exportedModels.path("models").size()).isGreaterThanOrEqualTo(1);
        assertThat(exportedModels.path("models").get(0).path("code").asText()).isEqualTo("customer");
        JsonNode exportedRelation =
                exportedModels.path("models").get(0).path("relations").get(0);
        assertThat(exportedRelation.path("targetTable").asText()).isEqualTo("sys_user");
        assertThat(exportedRelation.path("targetDisplayField").asText()).isEqualTo("nick_name");

        // 9. 应用模板资产库（批次 D3）
        JsonNode appTemplates = assertSuccess(
                send(org.springframework.http.HttpMethod.GET, "/admin-api/v1/lowcode/app-templates", token, null));
        assertThat(appTemplates.size()).isGreaterThanOrEqualTo(2);
        assertThat(appTemplates.get(0).path("type").asText()).isEqualTo("APP");
        assertThat(appTemplates.get(0).path("schemaJson").asText()).contains("models");

        // 9. 应用模板一键实例化（审批应用：模型 + 表单 + 页面草稿）
        JsonNode instantiated = assertSuccess(send(
                org.springframework.http.HttpMethod.POST,
                "/admin-api/v1/lowcode/app-templates/approval-app/instantiate",
                token,
                null));
        assertThat(instantiated.path("templateKey").asText()).isEqualTo("approval-app");
        assertThat(instantiated.path("models")).hasSize(1);
        assertThat(instantiated.path("models").get(0).path("code").asText()).isEqualTo("leave_apply");
        assertThat(instantiated.path("forms")).hasSize(1);
        assertThat(instantiated.path("forms").get(0).path("code").asText()).isEqualTo("leave_apply_form");
        assertThat(instantiated.path("pages")).hasSize(1);
        assertThat(instantiated.path("pages").get(0).path("code").asText()).isEqualTo("leave_apply_page");
    }

    private static long idOf(JsonNode node) {
        return Long.parseLong(node.path("id").asText());
    }
}
