package com.apex.scaffold.bootall;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;

/**
 * 组件入口注册检查。
 *
 * <p>验证组件自动装配入口确实声明在 {@code AutoConfiguration.imports} 中，并且入口条件
 * 与扫描范围符合约定。完整业务域上下文还需要各域 MapperScan、数据库与外部设施，
 * 由拆分服务启动与部署阶段验证，本测试不把它伪装成“已可运行”。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@DisplayName("组件入口注册")
class ComponentAssemblyContextTest {

    @Test
    @DisplayName("七个业务库组件入口均应声明在自动装配清单")
    void componentEntriesDeclaredInImports() {
        java.util.List<String> declared = ImportCandidates.load(
                        AutoConfiguration.class, getClass().getClassLoader())
                .getCandidates();

        assertThat(declared)
                .contains(
                        "com.apex.scaffold.autoconfigure.SystemComponentAutoConfiguration",
                        "com.apex.scaffold.auth.autoconfigure.AuthComponentAutoConfiguration",
                        "com.apex.scaffold.workflow.autoconfigure.WorkflowComponentAutoConfiguration",
                        "com.apex.scaffold.file.autoconfigure.FileComponentAutoConfiguration",
                        "com.apex.scaffold.office.autoconfigure.OfficeComponentAutoConfiguration",
                        "com.apex.scaffold.integration.connector.autoconfigure.IntegrationComponentAutoConfiguration",
                        "com.apex.scaffold.integration.device.autoconfigure.IotDeviceComponentAutoConfiguration");
    }

    @Test
    @DisplayName("五域协议层（interfaces）归属业务库，运行模块不再保留")
    void businessLibrariesOwnInterfacesDirectory() {
        // 2026-12-15 ADR-002 方案乙：协议层统一进业务库。
        // 本断言原为「业务库不应有 interfaces 目录」（旧约定：协议层属运行模块）；
        // 方案乙翻转后改为「业务库必须有 interfaces 目录」，并反向断言运行模块不再有。
        // 保留目录守护的意义：路径漂移或只搬一半时能立刻失败。
        String[] modules = {
            "apex-components-parent/apex-auth",
            "apex-components-parent/apex-workflow",
            "apex-components-parent/apex-file",
            "apex-components-parent/apex-office",
            "apex-business-parent/apex-knowledge"
        };
        String[] domains = {"auth", "workflow", "file", "office", "knowledge"};
        String[] services = {
            "apex-auth-service",
            "apex-workflow-service",
            "apex-file-service",
            "apex-office-service",
            "apex-knowledge-service"
        };

        for (int i = 0; i < domains.length; i++) {
            String domain = domains[i];
            java.nio.file.Path librarySources =
                    java.nio.file.Path.of("..", "..", modules[i], "src/main/java/com/apex/scaffold/" + domain);
            assertThat(java.nio.file.Files.isDirectory(librarySources))
                    .as("业务库源码目录必须存在（守护面自检）：" + domain)
                    .isTrue();
            assertThat(java.nio.file.Files.isDirectory(librarySources.resolve("interfaces")))
                    .as("ADR-002 方案乙：业务库必须持有协议层 interfaces 目录：" + domain)
                    .isTrue();

            // 反向：运行模块的旧协议层目录应已被删除，避免同一套 Router/Handler 两份并存
            // apex-auth-service -> 旧包前缀 authservice（apex- 与 -service 之间那段 + service）
            String svcPkg = services[i].replace("apex-", "").replace("-service", "") + "service";
            java.nio.file.Path oldRunModuleInterfaces = java.nio.file.Path.of(
                    "..",
                    "..",
                    "apex-services-bom",
                    services[i],
                    "src/main/java/com/apex/scaffold/" + svcPkg + "/interfaces");
            assertThat(java.nio.file.Files.exists(oldRunModuleInterfaces))
                    .as("运行模块不应保留旧协议层目录：" + services[i])
                    .isFalse();
        }
    }
}
