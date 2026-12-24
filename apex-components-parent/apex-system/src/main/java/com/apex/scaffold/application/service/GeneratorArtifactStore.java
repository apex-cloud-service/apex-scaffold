package com.apex.scaffold.application.service;

import com.apex.scaffold.application.dto.admin.GenArtifactDTO;
import com.apex.scaffold.application.dto.admin.GenExecutionResponse;
import com.apex.scaffold.application.dto.admin.GenIssueDTO;
import com.apex.scaffold.common.exception.BusinessException;
import com.apex.scaffold.common.result.ResultCode;
import com.apex.scaffold.domain.model.generator.GenArtifactEntity;
import com.apex.scaffold.domain.model.generator.GenHistoryEntity;
import com.apex.scaffold.domain.repository.GenHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * 代码生成向导产物文件存储与生成历史落库辅助。
 *
 * <p>负责任务目录与序号管理、产物写盘（含路径白名单与符号链接保护）、
 * 按产物读取下载内容、生成历史落库及执行结果组装。任务目录按
 * {@code outputRoot/tenant/taskId} 隔离。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
final class GeneratorArtifactStore {

    /** 输出根目录，按租户/任务隔离。 */
    private final String outputRoot;

    /** 生成历史仓储。 */
    private final GenHistoryRepository historyRepository;

    /** JSON 序列化器，用于写入历史产物清单。 */
    private final ObjectMapper objectMapper;

    /** 任务序号生成器，与毫秒时间戳组合保证任务号唯一。 */
    private final AtomicLong taskSequence = new AtomicLong();

    /**
     * 构造产物存储辅助。
     *
     * @param outputRoot 产物输出根目录
     * @param historyRepository 生成历史仓储
     * @param objectMapper JSON 序列化器
     */
    GeneratorArtifactStore(String outputRoot, GenHistoryRepository historyRepository, ObjectMapper objectMapper) {
        this.outputRoot = outputRoot;
        this.historyRepository = historyRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 解析并校验任务目录。
     *
     * @param tenant 租户标识
     * @param taskId 任务号
     * @return 规范化后的任务目录
     * @throws BusinessException 当任务目录超出输出根目录时抛出
     */
    Path taskDirectory(String tenant, long taskId) {
        Path root = Paths.get(outputRoot).toAbsolutePath().normalize();
        Path directory = root.resolve(tenant).resolve(String.valueOf(taskId)).normalize();
        if (!directory.startsWith(root)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "任务目录超出输出根目录");
        }
        return directory;
    }

    /**
     * 解析任务目录的真实路径并确认仍位于输出根目录内。
     *
     * @param taskDirectory 任务目录
     * @return 任务目录真实路径
     * @throws IOException 当目录无法解析真实路径时抛出
     * @throws BusinessException 当真实路径超出输出根目录时抛出
     */
    Path realTaskDirectory(Path taskDirectory) throws IOException {
        Path real = taskDirectory.toRealPath();
        Path root = Paths.get(outputRoot).toAbsolutePath().normalize().toRealPath();
        if (!real.startsWith(root)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "任务目录超出输出根目录");
        }
        return real;
    }

    /**
     * 返回写库用的相对任务目录。
     *
     * @param tenant 租户标识
     * @param taskId 任务号
     * @return 相对任务目录
     */
    String relativeTaskDirectory(String tenant, long taskId) {
        return tenant + "/" + taskId;
    }

    /**
     * 生成下一个任务号。
     *
     * @return 任务号
     */
    long nextTaskId() {
        long sequence = taskSequence.updateAndGet(current -> current >= Long.MAX_VALUE - 1 ? 1 : current + 1);
        return System.currentTimeMillis() * 1000 + sequence % 1000;
    }

    /**
     * 根据文件名推断响应内容类型。
     *
     * @param fileName 文件名
     * @return 内容类型
     */
    String contentType(String fileName) {
        return fileName != null && fileName.endsWith(".xml") ? "application/xml" : "text/plain;charset=UTF-8";
    }

    /**
     * 读取产物内容并复核磁盘路径。
     *
     * <p>任务目录必须真实存在，目标文件解析真实路径后仍须落在任务目录内，防止符号链接逃逸。</p>
     *
     * @param tenant 租户标识
     * @param artifact 产物实体
     * @return 下载载荷
     * @throws IOException 当文件读取失败时抛出
     */
    GeneratorWizardService.ArtifactDownload readArtifact(String tenant, GenArtifactEntity artifact) throws IOException {
        Path taskDirectory =
                taskDirectory(tenant, artifact.getTaskId()).toAbsolutePath().normalize();
        if (!Files.isDirectory(taskDirectory, LinkOption.NOFOLLOW_LINKS)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "产物文件已不可用");
        }
        Path target = taskDirectory.resolve(artifact.getRelativePath()).normalize();
        if (!target.startsWith(taskDirectory) || !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "产物文件已不可用");
        }
        Path realTarget = target.toRealPath();
        if (!realTarget.startsWith(taskDirectory.toRealPath())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "产物路径超出任务目录");
        }
        return new GeneratorWizardService.ArtifactDownload(
                artifact.getFileName(), contentType(artifact.getFileName()), Files.readAllBytes(realTarget));
    }

    /**
     * 写入单个产物文件，失败时记录问题项并将产物标记为 FAILED。
     *
     * @param file 渲染产物
     * @param configId 配置 ID
     * @param tenant 租户标识
     * @param taskId 任务号
     * @param taskDirectory 任务目录
     * @param overwrite 是否允许覆盖
     * @param issues 问题项收集器
     * @return 产物实体
     */
    GenArtifactEntity writeArtifact(
            GeneratorRenderingSupport.RenderedFile file,
            Long configId,
            String tenant,
            long taskId,
            Path taskDirectory,
            boolean overwrite,
            List<GenIssueDTO> issues) {
        GenArtifactEntity artifact = baseArtifact(file, configId, tenant, taskId);
        Path target = taskDirectory.resolve(file.relativePath()).normalize();
        try {
            if (!target.startsWith(taskDirectory)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "模板输出路径超出任务目录");
            }
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
                if (!parent.toRealPath().startsWith(realTaskDirectory(taskDirectory))) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "模板输出路径包含非法符号链接");
                }
            }
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.isSymbolicLink(target)) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "禁止覆盖符号链接文件");
                }
                if (!overwrite) {
                    throw new BusinessException(ResultCode.BUSINESS_ERROR, "目标文件已存在，未允许覆盖");
                }
            }
            byte[] bytes = file.content().getBytes(StandardCharsets.UTF_8);
            Files.write(target, bytes);
            artifact.setStatus(GeneratorWizardService.STATUS_PUBLISHED);
            artifact.setFileSize((long) bytes.length);
        } catch (IOException | BusinessException error) {
            log.warn("产物写入失败: table={}, path={}", file.table().source().getTableName(), file.relativePath());
            artifact.setStatus(GeneratorWizardService.STATUS_FAILED);
            artifact.setErrorMessage(error.getMessage());
            issues.add(GeneratorSupport.issue(
                    GeneratorWizardService.ISSUE_ERROR,
                    error instanceof BusinessException ? "ARTIFACT_WRITE_REJECTED" : "ARTIFACT_WRITE_FAILED",
                    file.relativePath(),
                    error.getMessage()));
        }
        return artifact;
    }

    /**
     * 构造待写入的产物基础实体。
     *
     * @param file 渲染产物
     * @param configId 配置 ID
     * @param tenant 租户标识
     * @param taskId 任务号
     * @return 产物实体
     */
    private GenArtifactEntity baseArtifact(
            GeneratorRenderingSupport.RenderedFile file, Long configId, String tenant, long taskId) {
        GenArtifactEntity artifact = new GenArtifactEntity();
        artifact.setTaskId(taskId);
        artifact.setConfigId(configId);
        artifact.setTableName(file.table().source().getTableName());
        artifact.setTemplateId(file.template().getId());
        artifact.setTemplateType(file.template().getTemplateType());
        artifact.setRelativePath(file.relativePath());
        artifact.setFileName(Paths.get(file.relativePath()).getFileName().toString());
        artifact.setFileSize(0L);
        artifact.setContentDigest(GeneratorSupport.digest(file.content()));
        artifact.setTenantId(tenant);
        return artifact;
    }

    /**
     * 落库生成历史，并把主键回填到同批产物。
     *
     * <p>历史状态与产物发布状态保持一致：全部成功为 {@code SUCCESS}，
     * 部分成功为 {@code PARTIAL}，全部失败为 {@code FAILED}。</p>
     *
     * @param configId 配置 ID
     * @param tenant 租户标识
     * @param taskId 任务号
     * @param operatorId 操作人 ID
     * @param artifacts 产物列表
     * @return 落库后的历史实体
     */
    Mono<GenHistoryEntity> saveHistory(
            Long configId, String tenant, long taskId, Long operatorId, List<GenArtifactEntity> artifacts) {
        long published = artifacts.stream()
                .filter(artifact -> GeneratorWizardService.STATUS_PUBLISHED.equals(artifact.getStatus()))
                .count();
        GenHistoryEntity history = new GenHistoryEntity();
        history.setConfigId(configId);
        history.setOutputPath(relativeTaskDirectory(tenant, taskId));
        history.setTenantId(tenant);
        history.setOperatorId(operatorId);
        history.setStatus(
                published == 0
                        ? GeneratorWizardService.HISTORY_FAILED
                        : published == artifacts.size()
                                ? GeneratorWizardService.HISTORY_SUCCESS
                                : GeneratorWizardService.HISTORY_PARTIAL);
        history.setGeneratedFiles(GeneratorSupport.toJson(objectMapper, artifacts));
        if (published < artifacts.size()) {
            history.setErrorMessage(artifacts.stream()
                    .filter(artifact -> GeneratorWizardService.STATUS_FAILED.equals(artifact.getStatus()))
                    .map(GenArtifactEntity::getErrorMessage)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse("部分产物写入失败"));
        }
        return historyRepository
                .insert(history)
                .doOnNext(persisted -> artifacts.forEach(artifact -> artifact.setHistoryId(persisted.getId())));
    }

    /**
     * 组装同步执行结果。
     *
     * @param taskId 任务号
     * @param historyId 历史 ID
     * @param tenant 租户标识
     * @param artifacts 产物列表
     * @param issues 问题项列表
     * @return 执行结果
     */
    GenExecutionResponse executionResponse(
            long taskId, Long historyId, String tenant, List<GenArtifactEntity> artifacts, List<GenIssueDTO> issues) {
        long published = artifacts.stream()
                .filter(artifact -> GeneratorWizardService.STATUS_PUBLISHED.equals(artifact.getStatus()))
                .count();
        String status = published == 0
                ? GeneratorWizardService.STATUS_FAILED
                : published == artifacts.size()
                        ? GeneratorWizardService.STATUS_PUBLISHED
                        : GeneratorWizardService.STATUS_PARTIAL;
        List<GenArtifactDTO> publishedArtifacts = artifacts.stream()
                .filter(artifact -> GeneratorWizardService.STATUS_PUBLISHED.equals(artifact.getStatus()))
                .map(this::toArtifactDTO)
                .toList();
        return GenExecutionResponse.builder()
                .taskId(taskId)
                .historyId(historyId)
                .status(status)
                .taskDirectory(relativeTaskDirectory(tenant, taskId))
                .artifacts(publishedArtifacts)
                .issues(List.copyOf(issues))
                .build();
    }

    /**
     * 将产物实体转换为产物 DTO。
     *
     * @param artifact 产物实体
     * @return 产物 DTO
     */
    GenArtifactDTO toArtifactDTO(GenArtifactEntity artifact) {
        return GenArtifactDTO.builder()
                .id(artifact.getId())
                .taskId(artifact.getTaskId())
                .configId(artifact.getConfigId())
                .historyId(artifact.getHistoryId())
                .tableName(artifact.getTableName())
                .templateId(artifact.getTemplateId())
                .templateType(artifact.getTemplateType())
                .relativePath(artifact.getRelativePath())
                .fileName(artifact.getFileName())
                .fileSize(artifact.getFileSize())
                .contentDigest(artifact.getContentDigest())
                .status(artifact.getStatus())
                .errorMessage(artifact.getErrorMessage())
                .createTime(artifact.getCreateTime())
                .build();
    }
}
