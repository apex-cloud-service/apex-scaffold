package com.apex.scaffold.interfaces.handler;

import com.apex.scaffold.application.service.lowcode.LowCodeMaterialService;
import com.apex.scaffold.common.annotation.OperationLog;
import com.apex.scaffold.common.annotation.RequirePermission;
import com.apex.scaffold.interfaces.util.MessageUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * 低代码物料注册处理器（函数式端点）。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 * @see LowCodeMaterialService
 * @see LowCodeRouter
 */
@Component
@Tag(name = "后台-低代码平台-物料", description = "低代码物料注册中心")
public class LowCodeMaterialHandler extends BaseHandler {

    /** 物料应用服务。 */
    private final LowCodeMaterialService lowCodeMaterialService;

    /**
     * 创建物料处理器。
     *
     * @param lowCodeMaterialService 物料应用服务
     * @param messageUtils 国际化消息工具
     * @param validator Jakarta Bean Validation 校验器
     */
    public LowCodeMaterialHandler(
            LowCodeMaterialService lowCodeMaterialService, MessageUtils messageUtils, Validator validator) {
        super(messageUtils, validator);
        this.lowCodeMaterialService = lowCodeMaterialService;
    }

    /**
     * 查询已发布物料清单（内置 + 租户自定义）。
     *
     * @param request HTTP 请求
     * @return 物料列表响应
     */
    @RequirePermission("lowcode:material:read")
    @Operation(operationId = "adminListLowcodeMaterials", summary = "查询物料清单", description = "返回内置物料与当前租户已发布自定义物料")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "查询成功"),
        @ApiResponse(responseCode = "403", description = "权限不足，需要 lowcode:material:read 权限")
    })
    @OperationLog(
            module = "低代码平台-物料",
            type = OperationLog.OperationType.SELECT,
            description = "查询物料清单",
            saveRequest = false,
            saveResponse = false)
    public Mono<ServerResponse> list(ServerRequest request) {
        return lowCodeMaterialService.listPublished().flatMap(this::buildSuccess);
    }
}
