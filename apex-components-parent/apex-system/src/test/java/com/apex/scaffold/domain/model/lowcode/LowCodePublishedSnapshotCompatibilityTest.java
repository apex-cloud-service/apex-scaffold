package com.apex.scaffold.domain.model.lowcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import com.apex.scaffold.application.service.lowcode.LowCodeReleaseService;
import com.apex.scaffold.domain.repository.SchemaReleaseRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 低代码已发布快照兼容性黄金用例（BE-124 W3）。
 *
 * <p>使用发布快照的存量格式固定样例验证：元数据 JSON 解析与再序列化不丢字段，
 * 存量的表单/页面 Schema 在新代码下校验规则与顶层 formCode 提取语义不变。
 * 本测试不做数据迁移，也不新增 schema 版本。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@DisplayName("低代码已发布快照兼容性黄金用例")
class LowCodePublishedSnapshotCompatibilityTest {

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("已发布快照元数据解析与序列化字段无损")
    void releaseMetaRoundTrip() throws Exception {
        String legacyMetaJson = "{\"name\":\"客户登记页\",\"routePath\":\"/lowcode/customer\","
                + "\"icon\":\"UserFilled\",\"perms\":\"lowcode:customer:view\","
                + "\"description\":\"存量发布快照\",\"formCode\":\"customer_form\"}";
        LowCodeReleaseService service = new LowCodeReleaseService(mock(SchemaReleaseRepository.class), objectMapper);

        SchemaReleaseMeta meta = service.parseMeta(legacyMetaJson);
        assertThat(meta.getName()).isEqualTo("客户登记页");
        assertThat(meta.getRoutePath()).isEqualTo("/lowcode/customer");
        assertThat(meta.getIcon()).isEqualTo("UserFilled");
        assertThat(meta.getPerms()).isEqualTo("lowcode:customer:view");
        assertThat(meta.getDescription()).isEqualTo("存量发布快照");
        assertThat(meta.getFormCode()).isEqualTo("customer_form");

        JsonNode reserialized = objectMapper.readTree(service.serializeMeta(meta));
        assertThat(reserialized.fieldNames())
                .toIterable()
                .containsExactlyInAnyOrder("name", "routePath", "icon", "perms", "description", "formCode");
        assertThat(service.parseMeta(service.serializeMeta(meta))).isEqualTo(meta);
    }

    @Test
    @DisplayName("非法/空元数据保守退回空对象，不抛错")
    void invalidMetaFallsBackSafely() {
        LowCodeReleaseService service = new LowCodeReleaseService(mock(SchemaReleaseRepository.class), objectMapper);

        assertThat(service.parseMeta(null).getName()).isNull();
        assertThat(service.parseMeta("not-json").getName()).isNull();
        assertThat(service.serializeMeta(null)).contains("\"name\":null");
    }

    @Test
    @DisplayName("存量表单与页面 Schema 在现行校验下保持不变")
    void legacySchemasStillValid() {
        LowCodeDataSourceProperties properties = new LowCodeDataSourceProperties();
        properties.setAllowedPrefixes(List.of("/admin-api/v1/customers/"));
        SchemaJsonValidator validator = new SchemaJsonValidator(objectMapper, properties);

        String formSchema = "{\"key\":\"customer_form\",\"title\":\"客户登记\",\"form\":["
                + "{\"prop\":\"name\",\"label\":\"客户名称\",\"control\":\"input\"},"
                + "{\"prop\":\"phone\",\"label\":\"电话\",\"control\":\"input\"}]}";
        String pageSchema = "{\"key\":\"customer_page\",\"formCode\":\"customer_form\",\"title\":\"客户登记页\","
                + "\"form\":[{\"prop\":\"name\",\"label\":\"客户名称\",\"control\":\"input\"}],"
                + "\"columns\":[{\"prop\":\"name\",\"label\":\"客户名称\"}],"
                + "\"dataSource\":{\"baseUrl\":\"/admin-api/v1/customers/\","
                + "\"operations\":{\"list\":{\"url\":\"/admin-api/v1/customers/\",\"method\":\"GET\"}}}}";

        assertThatCode(() -> validator.validateFormSchema(formSchema)).doesNotThrowAnyException();
        assertThatCode(() -> validator.validatePageSchema(pageSchema)).doesNotThrowAnyException();
        assertThat(validator.extractFormCode(pageSchema)).isEqualTo("customer_form");
    }
}
