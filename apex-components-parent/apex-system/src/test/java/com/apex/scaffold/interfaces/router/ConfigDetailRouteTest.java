package com.apex.scaffold.interfaces.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.apex.scaffold.application.service.ConfigService;
import com.apex.scaffold.application.service.OperationLogService;
import com.apex.scaffold.application.service.UserService;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.entity.OperationLogEntity;
import com.apex.scaffold.interfaces.aspect.OperationLogAspect;
import com.apex.scaffold.interfaces.handler.ConfigDetailErrorMapper;
import com.apex.scaffold.interfaces.handler.ConfigHandler;
import com.apex.scaffold.interfaces.util.MessageUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

class ConfigDetailRouteTest {
    @Test
    void missingConfigReturns404AndRecordsFailedOperation() {
        ConfigService configs = mock(ConfigService.class);
        OperationLogService logs = mock(OperationLogService.class);
        MessageUtils messages = mock(MessageUtils.class);
        ResultCode notFound = ResultCode.CONFIG_NOT_FOUND;
        when(configs.getConfig(42L)).thenReturn(Mono.error(new BusinessException(notFound)));
        when(messages.get(notFound.getMessageKey())).thenReturn(Mono.just(notFound.getMsg()));

        ConfigHandler handler = new ConfigHandler(configs, messages, mock(Validator.class));
        AspectJProxyFactory factory = new AspectJProxyFactory(handler);
        factory.addAspect(new OperationLogAspect(
                logs, mock(UserService.class), new ObjectMapper(), true, true, true, 2000, 2000));

        WebTestClient.bindToRouterFunction(
                        new ConfigRouter().adminConfigRoutes(factory.getProxy(), new ConfigDetailErrorMapper(messages)))
                .build()
                .get()
                .uri("/admin-api/v1/configs/42")
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo(notFound.getCode());

        ArgumentCaptor<OperationLogEntity> record = ArgumentCaptor.forClass(OperationLogEntity.class);
        verify(logs).saveAsync(record.capture(), nullable(String.class));
        assertThat(record.getValue().getStatus()).isEqualTo(1);
    }
}
