package com.apex.scaffold.application.service.lowcode;

import com.apex.scaffold.application.assembler.lowcode.LowCodeMaterialAssembler;
import com.apex.scaffold.application.dto.lowcode.LowCodeMaterialDTO;
import com.apex.scaffold.common.context.TenantContext;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.lowcode.LowCodeMaterialEntity;
import com.apex.scaffold.domain.repository.LowCodeMaterialRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 低代码物料注册应用服务。
 *
 * <p>对外提供「内置物料 + 租户已发布物料」清单，并为发布前校验提供未注册
 * {@code customRender} 键检测。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Service
@RequiredArgsConstructor
public class LowCodeMaterialService {

    /** 内置物料清单（设计器物料面板兜底与发布校验白名单）。 */
    private static final List<LowCodeMaterialDTO> BUILTIN_MATERIALS = List.of(
            builtin("input", "单行文本", "basic", "input"),
            builtin("textarea", "多行文本", "basic", "textarea"),
            builtin("number", "数字", "basic", "number"),
            builtin("nullable-number", "可空数字", "basic", "nullable-number"),
            builtin("select", "下拉选择", "basic", "select"),
            builtin("switch", "开关", "basic", "switch"),
            builtin("date", "日期", "basic", "date"),
            builtin("datetime", "日期时间", "basic", "datetime"),
            builtin("tree-select", "树选择", "advanced", "tree-select"),
            builtin("file-upload", "文件上传", "advanced", "file-upload"),
            builtin("tags", "标签", "advanced", "tags"),
            builtin("custom", "自定义", "advanced", "custom"));

    /** 物料仓储。 */
    private final LowCodeMaterialRepository repository;

    /** 物料转换器。 */
    private final LowCodeMaterialAssembler assembler;

    /**
     * 查询当前租户可用物料（内置 + 已发布自定义物料）。
     *
     * @return 物料清单
     */
    public Mono<List<LowCodeMaterialDTO>> listPublished() {
        return tenantId()
                .flatMap(tenant -> repository.findPublished(tenant).map(list -> {
                    List<LowCodeMaterialDTO> result = new ArrayList<>(BUILTIN_MATERIALS);
                    result.addAll(assembler.toDTOList(list));
                    return result;
                }));
    }

    /**
     * 返回指定物料键中未注册（既非内置也无已发布记录）的键集合。
     *
     * @param tenantId 租户 ID
     * @param keys 待校验物料键
     * @return 未注册物料键集合
     */
    public Mono<Set<String>> findMissingPublishedKeys(String tenantId, Set<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return Mono.just(Set.of());
        }
        return repository.findPublished(tenantId).map(list -> {
            Set<String> available = new HashSet<>();
            for (LowCodeMaterialDTO material : BUILTIN_MATERIALS) {
                available.add(material.getCode());
            }
            for (LowCodeMaterialEntity entity : list) {
                available.add(entity.getCode());
            }
            Set<String> missing = new LinkedHashSet<>();
            for (String key : keys) {
                if (!available.contains(key)) {
                    missing.add(key);
                }
            }
            return missing;
        });
    }

    /**
     * 构造内置物料 DTO。
     *
     * @param code 物料键
     * @param name 名称
     * @param category 分类
     * @param control 控件类型
     * @return 物料 DTO
     */
    private static LowCodeMaterialDTO builtin(String code, String name, String category, String control) {
        return LowCodeMaterialDTO.builder()
                .code(code)
                .name(name)
                .category(category)
                .control(control)
                .propsSchema("{}")
                .version(1)
                .status(1)
                .builtin(true)
                .build();
    }

    /**
     * 读取当前租户 ID。
     *
     * @return 租户 ID
     */
    private Mono<String> tenantId() {
        return Mono.deferContextual(context -> {
            String tenant = context.getOrDefault(TenantContext.REACTOR_CONTEXT_KEY, null);
            return tenant == null || tenant.isBlank()
                    ? Mono.error(new BusinessException(ResultCode.FORBIDDEN, "租户上下文不能为空"))
                    : Mono.just(tenant);
        });
    }
}
