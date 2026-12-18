package com.apex.scaffold.interfaces.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.dto.lowcode.FormSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.FormSchemaRequest;
import com.apex.scaffold.application.service.lowcode.FormSchemaService;
import com.apex.scaffold.common.dto.PageResponse;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.interfaces.util.MessageUtils;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.reactive.function.server.MockServerRequest;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * 低代码表单处理器单元测试。
 *
 * <p>验证 {@link FormSchemaHandler} 对查询参数解析、请求体校验、路径参数解析与
 * 服务层调用的编排行为。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FormSchemaHandler 单元测试")
class FormSchemaHandlerTest {

    @Mock
    private FormSchemaService formSchemaService;

    @Mock
    private MessageUtils messageUtils;

    private FormSchemaHandler handler;

    private Validator validator;

    /**
     * 初始化处理器与校验器。
     */
    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
        handler = new FormSchemaHandler(formSchemaService, messageUtils, validator);
        when(messageUtils.get(anyString())).thenReturn(Mono.just("错误消息"));
        when(messageUtils.get(anyString(), any())).thenReturn(Mono.just("错误消息"));
    }

    private static FormSchemaDTO dto() {
        FormSchemaDTO dto = new FormSchemaDTO();
        dto.setId(1L);
        dto.setCode("customer");
        dto.setName("客户表单");
        return dto;
    }

    private static FormSchemaRequest requestBody() {
        FormSchemaRequest req = new FormSchemaRequest();
        req.setCode("customer");
        req.setName("客户表单");
        req.setSchemaJson("{\"form\":[]}");
        return req;
    }

    @Nested
    @DisplayName("list 方法")
    class ListTests {

        @Test
        @DisplayName("缺省参数应使用 page=1,size=20")
        void list_defaultParams() {
            when(formSchemaService.list(null, null, 1, 20))
                    .thenReturn(Mono.just(PageResponse.of(List.of(dto()), 1L, 1, 20)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .build();

            StepVerifier.create(handler.list(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).list(null, null, 1, 20);
        }

        @Test
        @DisplayName("显式参数应正确解析并透传")
        void list_explicitParams() {
            when(formSchemaService.list("abc", 1, 2, 5)).thenReturn(Mono.just(PageResponse.of(List.of(), 0L, 2, 5)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .queryParam("page", "2")
                    .queryParam("size", "5")
                    .queryParam("keyword", "abc")
                    .queryParam("status", "1")
                    .build();

            StepVerifier.create(handler.list(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).list("abc", 1, 2, 5);
        }

        @Test
        @DisplayName("非法 status 应解析为 null")
        void list_invalidStatusBecomesNull() {
            when(formSchemaService.list(null, null, 1, 20))
                    .thenReturn(Mono.just(PageResponse.of(List.of(), 0L, 1, 20)));

            ServerRequest nonNumeric = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .queryParam("status", "abc")
                    .build();
            StepVerifier.create(handler.list(nonNumeric))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            ServerRequest negative = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .queryParam("status", "-1")
                    .build();
            StepVerifier.create(handler.list(negative))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            ServerRequest outOfRange = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .queryParam("status", "2")
                    .build();
            StepVerifier.create(handler.list(outOfRange))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(formSchemaService, org.mockito.Mockito.times(3)).list(null, null, 1, 20);
        }

        @Test
        @DisplayName("status=0 应解析为 0 而非 null")
        void list_zeroStatus() {
            when(formSchemaService.list(null, 0, 1, 20)).thenReturn(Mono.just(PageResponse.of(List.of(), 0L, 1, 20)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/forms"))
                    .queryParam("status", "0")
                    .build();

            StepVerifier.create(handler.list(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).list(null, 0, 1, 20);
        }
    }

    @Nested
    @DisplayName("create 方法")
    class CreateTests {

        @Test
        @DisplayName("合法请求应调用服务并返回 200")
        void create_success() {
            when(formSchemaService.create(any(FormSchemaRequest.class))).thenReturn(Mono.just(dto()));

            ServerRequest request =
                    MockServerRequest.builder().method(HttpMethod.POST).body(Mono.just(requestBody()));

            StepVerifier.create(handler.create(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).create(any(FormSchemaRequest.class));
        }

        @Test
        @DisplayName("请求体校验失败应报错且不调用服务")
        void create_validationFailed() {
            FormSchemaRequest bad = requestBody();
            bad.setCode(" ");

            ServerRequest request =
                    MockServerRequest.builder().method(HttpMethod.POST).body(Mono.just(bad));

            StepVerifier.create(handler.create(request))
                    .expectErrorMatches(e ->
                            e instanceof BusinessException && e.getMessage().contains("表单编码不能为空"))
                    .verify();
            verify(formSchemaService, never()).create(any());
        }
    }

    @Nested
    @DisplayName("查询与更新方法")
    class QueryAndUpdateTests {

        @Test
        @DisplayName("getById 非法 id 应同步抛出格式错误")
        void getById_invalidIdThrows() {
            ServerRequest zero =
                    MockServerRequest.builder().pathVariable("id", "0").build();
            assertThatThrownBy(() -> handler.getById(zero))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage("id格式错误");
            ServerRequest abc =
                    MockServerRequest.builder().pathVariable("id", "abc").build();
            assertThatThrownBy(() -> handler.getById(abc))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage("id格式错误");
            verify(formSchemaService, never()).findById(any());
        }

        @Test
        @DisplayName("getById 合法 id 应返回 200")
        void getById_success() {
            when(formSchemaService.findById(5L)).thenReturn(Mono.just(dto()));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "5").build();

            StepVerifier.create(handler.getById(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).findById(5L);
        }

        @Test
        @DisplayName("getByCode 应透传路径编码")
        void getByCode_success() {
            when(formSchemaService.getByCode("customer")).thenReturn(Mono.just(dto()));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("code", "customer").build();

            StepVerifier.create(handler.getByCode(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).getByCode("customer");
        }

        @Test
        @DisplayName("update 应使用路径 id 与请求体更新")
        void update_success() {
            when(formSchemaService.update(any(Long.class), any(FormSchemaRequest.class)))
                    .thenReturn(Mono.just(dto()));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "7").body(Mono.just(requestBody()));

            StepVerifier.create(handler.update(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).update(org.mockito.ArgumentMatchers.eq(7L), any(FormSchemaRequest.class));
        }
    }

    @Nested
    @DisplayName("删除与发布方法")
    class MutateTests {

        @Test
        @DisplayName("delete 成功返回 deleted 标记")
        void delete_success() {
            when(formSchemaService.delete(5L)).thenReturn(Mono.just(true));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "5").build();

            StepVerifier.create(handler.delete(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).delete(5L);
        }

        @Test
        @DisplayName("publish 与 unpublish 应分别委托服务")
        void publishAndUnpublish_success() {
            when(formSchemaService.publish(5L)).thenReturn(Mono.just(dto()));
            when(formSchemaService.unpublish(5L)).thenReturn(Mono.just(dto()));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "5").build();

            StepVerifier.create(handler.publish(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            StepVerifier.create(handler.unpublish(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(formSchemaService).publish(5L);
            verify(formSchemaService).unpublish(5L);
        }
    }
}
