package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.domain.model.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * SchemaJsonValidator 动作编排、字段事件、选项来源与数据源注册扩展校验测试。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@DisplayName("SchemaJsonValidator 批次 C 扩展校验")
class SchemaJsonValidatorActionTest {

    private SchemaJsonValidator validator;

    /**
     * 初始化待测校验器。
     */
    @BeforeEach
    void setUp() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers", "/api/v1/x"));
        validator = new SchemaJsonValidator(new ObjectMapper(), properties);
    }

    /**
     * 断言页面 schema 在指定路径校验失败。
     *
     * @param schema 页面 schema
     * @param path 期望错误路径
     * @param messagePart 期望错误信息片段
     */
    private void assertInvalidPage(String schema, String path, String messagePart) {
        assertThatThrownBy(() -> validator.validatePageSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .satisfies(ex -> {
                    SchemaValidationException e = (SchemaValidationException) ex;
                    assertThat(e.getPath()).isEqualTo(path);
                    assertThat(e.getMessage()).contains(messagePart);
                });
    }

    @Test
    @DisplayName("合法动作编排、字段事件、选项来源与数据源注册引用应通过校验")
    void validExtendedPage_shouldPass() {
        String schema = """
                {
                  "title": "客户列表",
                  "columns": [{"prop": "name", "label": "名称"}],
                  "form": [
                    {
                      "prop": "status",
                      "label": "状态",
                      "control": "select",
                      "optionsSource": {"type": "dict", "dictCode": "sys_status"},
                      "events": {
                        "onChange": [
                          {"type": "api", "operation": "custom:refresh", "permission": "customer:update", "confirm": "确认刷新？"},
                          {"type": "message", "level": "info", "text": "状态已变更"}
                        ]
                      }
                    },
                    {
                      "prop": "region",
                      "label": "区域",
                      "control": "select",
                      "optionsSource": {"type": "api", "api": {"url": "/admin-api/v1/customers/options", "method": "GET"}}
                    },
                    {
                      "prop": "owner",
                      "label": "负责人",
                      "control": "custom",
                      "customRender": "input"
                    }
                  ],
                  "dataSource": {
                    "code": "customer_api",
                    "resultPath": "data.list",
                    "totalPath": "data.total",
                    "paramMap": {"keyword": "name"},
                    "operations": {
                      "custom:approve": {"url": "/admin-api/v1/customers/{id}/approve", "method": "POST", "permission": "customer:approve"}
                    }
                  },
                  "rowActions": [
                    {
                      "key": "approve",
                      "label": "审批",
                      "action": {"type": "api", "operation": "custom:approve", "confirm": "确认审批？", "successMessage": "已审批"}
                    },
                    {
                      "key": "detail",
                      "label": "详情",
                      "action": {"type": "navigate", "path": "/lowcode/customer-detail"}
                    }
                  ],
                  "toolbar": [
                    {"key": "open", "label": "打开表单", "action": {"type": "openForm", "formCode": "customer_form", "mode": "create"}},
                    {"key": "flow", "label": "发起流程", "action": {"type": "startWorkflow", "workflowCode": "customer_approval"}}
                  ]
                }
                """;
        validator.validatePageSchema(schema);
        assertThat(validator.extractDataSourceCode(schema)).isEqualTo("customer_api");
        assertThat(validator.extractCustomRenderKeys(schema)).isEqualTo(Set.of("input"));
    }

    @Test
    @DisplayName("非法动作类型应被拒绝")
    void invalidActionType_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "toolbar": [{"key": "x", "label": "X", "action": {"type": "exec"}}]
                }
                """;
        assertInvalidPage(schema, "toolbar[0].action.type", "不支持的动作类型");
    }

    @Test
    @DisplayName("跳转动作仅允许站内绝对路径")
    void navigateExternal_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "toolbar": [{"key": "x", "label": "X", "action": {"type": "navigate", "path": "https://evil.example"}}]
                }
                """;
        assertInvalidPage(schema, "toolbar[0].action.path", "仅允许站内绝对路径");
    }

    @Test
    @DisplayName("打开表单动作缺少 formCode 应被拒绝")
    void openFormMissingCode_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "toolbar": [{"key": "x", "label": "X", "action": {"type": "openForm", "mode": "create"}}]
                }
                """;
        assertInvalidPage(schema, "toolbar[0].action.formCode", "必填字符串字段缺失或为空");
    }

    @Test
    @DisplayName("字段事件未知事件名应被拒绝")
    void unknownFieldEvent_shouldReject() {
        String schema = """
                {
                  "title": "表单",
                  "form": [
                    {
                      "prop": "name",
                      "label": "名称",
                      "control": "input",
                      "events": {"onFocus": [{"type": "message", "text": "hi"}]}
                    }
                  ]
                }
                """;
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .satisfies(ex -> {
                    SchemaValidationException e = (SchemaValidationException) ex;
                    assertThat(e.getPath()).isEqualTo("form[0].events.onFocus");
                    assertThat(e.getMessage()).contains("不支持的字段");
                });
    }

    @Test
    @DisplayName("字典选项来源缺少 dictCode 应被拒绝")
    void dictOptionsMissingCode_shouldReject() {
        String schema = """
                {
                  "title": "表单",
                  "form": [
                    {"prop": "status", "label": "状态", "control": "select", "optionsSource": {"type": "dict"}}
                  ]
                }
                """;
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .satisfies(ex -> {
                    SchemaValidationException e = (SchemaValidationException) ex;
                    assertThat(e.getPath()).isEqualTo("form[0].optionsSource.dictCode");
                    assertThat(e.getMessage()).contains("必填字符串字段缺失或为空");
                });
    }

    @Test
    @DisplayName("接口选项来源仅支持 GET")
    void apiOptionsPost_shouldReject() {
        String schema = """
                {
                  "title": "表单",
                  "form": [
                    {
                      "prop": "region",
                      "label": "区域",
                      "control": "select",
                      "optionsSource": {"type": "api", "api": {"url": "/admin-api/v1/customers/options", "method": "POST"}}
                    }
                  ]
                }
                """;
        assertThatThrownBy(() -> validator.validateFormSchema(schema))
                .isInstanceOf(SchemaValidationException.class)
                .satisfies(ex -> {
                    SchemaValidationException e = (SchemaValidationException) ex;
                    assertThat(e.getPath()).isEqualTo("form[0].optionsSource.api.method");
                    assertThat(e.getMessage()).contains("仅支持 GET");
                });
    }

    @Test
    @DisplayName("数据源编码格式非法应被拒绝")
    void invalidDataSourceCode_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "dataSource": {"code": "bad code!"}
                }
                """;
        assertInvalidPage(schema, "dataSource.code", "数据源编码格式不合法");
    }

    @Test
    @DisplayName("数据源参数映射非法字段名应被拒绝")
    void invalidParamMap_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "dataSource": {"code": "customer_api", "paramMap": {"bad key": "name"}}
                }
                """;
        assertInvalidPage(schema, "dataSource.paramMap.bad key", "字段名不合法");
    }

    @Test
    @DisplayName("数据源操作名非内置且非 custom: 前缀应被拒绝")
    void invalidOperationName_shouldReject() {
        String schema = """
                {
                  "title": "页面",
                  "columns": [],
                  "form": [],
                  "dataSource": {
                    "baseUrl": "/admin-api/v1/customers",
                    "operations": {"drop": {"url": "/admin-api/v1/customers/{id}", "method": "DELETE", "permission": "customer:delete"}}
                  }
                }
                """;
        assertInvalidPage(schema, "dataSource.operations.drop", "不支持的字段");
    }
}
