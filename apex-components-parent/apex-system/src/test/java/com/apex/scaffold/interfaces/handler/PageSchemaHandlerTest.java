package com.apex.scaffold.interfaces.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.dto.lowcode.PageSchemaDTO;
import com.apex.scaffold.application.dto.lowcode.PageSchemaRequest;
import com.apex.scaffold.application.dto.lowcode.PublishedPageDTO;
import com.apex.scaffold.application.service.lowcode.PageSchemaService;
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
 * 低代码页面处理器单元测试。
 *
 * <p>验证 {@link PageSchemaHandler} 对查询参数解析、请求体校验、路径参数解析与
 * 页面服务调用的编排行为，覆盖已发布页面清单端点。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PageSchemaHandler 单元测试")
class PageSchemaHandlerTest {

    @Mock
    private PageSchemaService pageSchemaService;

    @Mock
    private MessageUtils messageUtils;

    private PageSchemaHandler handler;

    private Validator validator;

    /**
     * 初始化处理器与校验器。
     */
    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
        handler = new PageSchemaHandler(pageSchemaService, messageUtils, validator);
        when(messageUtils.get(anyString())).thenReturn(Mono.just("错误消息"));
        when(messageUtils.get(anyString(), any())).thenReturn(Mono.just("错误消息"));
    }

    private static PageSchemaDTO dto() {
        PageSchemaDTO dto = new PageSchemaDTO();
        dto.setId(1L);
        dto.setCode("customer-page");
        dto.setName("客户管理");
        return dto;
    }

    private static PageSchemaRequest requestBody() {
        PageSchemaRequest req = new PageSchemaRequest();
        req.setCode("customer-page");
        req.setName("客户管理");
        req.setRoutePath("/lowcode/customer");
        req.setSchemaJson("{\"form\":[],\"columns\":[]}");
        return req;
    }

    @Nested
    @DisplayName("list 方法")
    class ListTests {

        @Test
        @DisplayName("缺省参数应使用 page=1,size=20")
        void list_defaultParams() {
            when(pageSchemaService.list(null, null, 1, 20))
                    .thenReturn(Mono.just(PageResponse.of(List.of(dto()), 1L, 1, 20)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/pages"))
                    .build();

            StepVerifier.create(handler.list(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).list(null, null, 1, 20);
        }

        @Test
        @DisplayName("显式参数应正确解析并透传")
        void list_explicitParams() {
            when(pageSchemaService.list("abc", 0, 2, 5)).thenReturn(Mono.just(PageResponse.of(List.of(), 0L, 2, 5)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/pages"))
                    .queryParam("page", "2")
                    .queryParam("size", "5")
                    .queryParam("keyword", "abc")
                    .queryParam("status", "0")
                    .build();

            StepVerifier.create(handler.list(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).list("abc", 0, 2, 5);
        }

        @Test
        @DisplayName("非法 status 应解析为 null")
        void list_invalidStatusBecomesNull() {
            when(pageSchemaService.list(null, null, 1, 20))
                    .thenReturn(Mono.just(PageResponse.of(List.of(), 0L, 1, 20)));

            ServerRequest outOfRange = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/pages"))
                    .queryParam("status", "2")
                    .build();
            StepVerifier.create(handler.list(outOfRange))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();

            verify(pageSchemaService).list(null, null, 1, 20);
        }
    }

    @Nested
    @DisplayName("create 与查询方法")
    class QueryTests {

        @Test
        @DisplayName("create 合法请求应调用服务并返回 200")
        void create_success() {
            when(pageSchemaService.create(any(PageSchemaRequest.class))).thenReturn(Mono.just(dto()));

            ServerRequest request =
                    MockServerRequest.builder().method(HttpMethod.POST).body(Mono.just(requestBody()));

            StepVerifier.create(handler.create(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).create(any(PageSchemaRequest.class));
        }

        @Test
        @DisplayName("create 请求体校验失败应报错且不调用服务")
        void create_validationFailed() {
            PageSchemaRequest bad = requestBody();
            bad.setName("");

            ServerRequest request =
                    MockServerRequest.builder().method(HttpMethod.POST).body(Mono.just(bad));

            StepVerifier.create(handler.create(request))
                    .expectErrorMatches(e ->
                            e instanceof BusinessException && e.getMessage().contains("页面名称不能为空"))
                    .verify();
            verify(pageSchemaService, never()).create(any());
        }

        @Test
        @DisplayName("getById 非法 id 应同步抛出格式错误")
        void getById_invalidIdThrows() {
            ServerRequest bad =
                    MockServerRequest.builder().pathVariable("id", "abc").build();
            assertThatThrownBy(() -> handler.getById(bad))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage("id格式错误");
            verify(pageSchemaService, never()).findById(any());
        }

        @Test
        @DisplayName("getById 与 getByCode 应正常返回 200")
        void getByIdAndCode_success() {
            when(pageSchemaService.findById(5L)).thenReturn(Mono.just(dto()));
            when(pageSchemaService.getByCode("customer-page")).thenReturn(Mono.just(dto()));

            StepVerifier.create(handler.getById(
                            MockServerRequest.builder().pathVariable("id", "5").build()))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            StepVerifier.create(handler.getByCode(MockServerRequest.builder()
                            .pathVariable("code", "customer-page")
                            .build()))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).findById(5L);
            verify(pageSchemaService).getByCode("customer-page");
        }

        @Test
        @DisplayName("published 应返回已发布页面清单")
        void published_success() {
            PublishedPageDTO published = new PublishedPageDTO();
            published.setCode("customer-page");
            published.setName("客户管理");
            when(pageSchemaService.publishedList()).thenReturn(Mono.just(List.of(published)));

            ServerRequest request = MockServerRequest.builder()
                    .method(HttpMethod.GET)
                    .uri(java.net.URI.create("/admin-api/v1/lowcode/pages/published"))
                    .build();

            StepVerifier.create(handler.published(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).publishedList();
        }
    }

    @Nested
    @DisplayName("更新、删除与发布方法")
    class MutateTests {

        @Test
        @DisplayName("update 应使用路径 id 与请求体更新")
        void update_success() {
            when(pageSchemaService.update(any(Long.class), any(PageSchemaRequest.class)))
                    .thenReturn(Mono.just(dto()));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "7").body(Mono.just(requestBody()));

            StepVerifier.create(handler.update(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).update(eq(7L), any(PageSchemaRequest.class));
        }

        @Test
        @DisplayName("delete 成功返回 deleted 标记")
        void delete_success() {
            when(pageSchemaService.delete(5L)).thenReturn(Mono.just(true));
            ServerRequest request =
                    MockServerRequest.builder().pathVariable("id", "5").build();

            StepVerifier.create(handler.delete(request))
                    .assertNext(response ->
                            assertThat(response.statusCode().value()).isEqualTo(200))
                    .verifyComplete();
            verify(pageSchemaService).delete(5L);
        }

        @Test
        @DisplayName("publish 与 unpublish 应分别委托服务")
        void publishAndUnpublish_success() {
            when(pageSchemaService.publish(5L)).thenReturn(Mono.just(dto()));
            when(pageSchemaService.unpublish(5L)).thenReturn(Mono.just(dto()));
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
            verify(pageSchemaService).publish(5L);
            verify(pageSchemaService).unpublish(5L);
        }
    }
}
