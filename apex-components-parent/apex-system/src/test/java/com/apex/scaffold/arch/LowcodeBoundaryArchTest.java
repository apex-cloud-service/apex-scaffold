package com.apex.scaffold.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.elements.GivenClassesConjunction;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * 低代码能力包边界守卫（BE-124 W3）。
 *
 * <p>覆盖低代码核心能力包（领域模型、应用服务、DTO、转换器、领域仓储端口）、接口层（Handler/Router）
 * 与持久化适配层（PO、Mapper、Converter、仓储实现）。各层采用独立白名单：核心层只能依赖低代码自身
 * 包、共享底座 {@code common}、共享领域基类/异常、自身仓储端口，以及明确允许跨能力复用的权限服务与
 * 租户守卫；接口层仅可依赖核心层、低代码接口类型与公共 Web 工具；持久化适配层仅可依赖低代码模型/
 * 仓储与自身持久化类型，并显式允许治理适配器复用既有 Menu/Permission/Role Mapper 与 PO。
 *
 * <p>禁止低代码分层直接依赖无关 system 管理/运营服务或跨层越界。物理拆分为独立 Maven 模块仍按方案
 * 触发条件另行评审。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@AnalyzeClasses(
        packages = "com.apex.scaffold",
        importOptions = {ImportOption.DoNotIncludeTests.class, LowcodeBoundaryArchTest.DoNotIncludeBuildArtifacts.class
        })
class LowcodeBoundaryArchTest {

    /** 低代码核心包前缀。 */
    private static final String[] LOWCODE_CORE_PACKAGES = {
        "com.apex.scaffold.domain.model.lowcode..",
        "com.apex.scaffold.application.service.lowcode..",
        "com.apex.scaffold.application.dto.lowcode..",
        "com.apex.scaffold.application.assembler.lowcode.."
    };

    /** 低代码类名正则（覆盖表单、页面、发布与通用低代码制品）。 */
    private static final Pattern LOWCODE_NAME =
            Pattern.compile("(LowCode|FormSchema|PageSchema|SchemaRelease)[A-Za-z0-9]*");

    /** 明确允许核心层按业务语义跨能力复用的 system 应用服务。 */
    private static final Set<String> ALLOWED_SYSTEM_SERVICES = Set.of(
            "com.apex.scaffold.application.service.PermissionService",
            "com.apex.scaffold.application.service.TenantGuard");

    /** 明确允许低代码核心层使用的共享领域类和自身仓储端口。 */
    private static final Set<String> ALLOWED_DOMAIN_TYPES = Set.of(
            "com.apex.scaffold.domain.model.entity.BaseEntity",
            "com.apex.scaffold.domain.model.exception.SchemaValidationException",
            "com.apex.scaffold.domain.repository.FormSchemaRepository",
            "com.apex.scaffold.domain.repository.PageSchemaRepository",
            "com.apex.scaffold.domain.repository.SchemaReleaseRepository",
            "com.apex.scaffold.domain.repository.LowCodeDataModelRepository",
            "com.apex.scaffold.domain.repository.LowCodeDataSourceRepository",
            "com.apex.scaffold.domain.repository.LowCodeGovernanceRepository",
            "com.apex.scaffold.domain.repository.LowCodeMaterialRepository");

    /** 明确允许低代码接口层使用的公共协议辅助类型。 */
    private static final Set<String> ALLOWED_INTERFACE_TYPES = Set.of(
            "com.apex.scaffold.interfaces.handler.BaseHandler",
            "com.apex.scaffold.interfaces.util.MessageUtils",
            "com.apex.scaffold.interfaces.security.AuthenticatedUser",
            "com.apex.scaffold.interfaces.router.LowCodeRouter");

    /** 明确允许低代码治理适配器复用的既有系统持久化类型。 */
    private static final Set<String> ALLOWED_PERSISTENCE_TYPES = Set.of(
            "com.apex.scaffold.infrastructure.persistence.mapper.MenuMapper",
            "com.apex.scaffold.infrastructure.persistence.mapper.PermissionMapper",
            "com.apex.scaffold.infrastructure.persistence.mapper.RoleMapper",
            "com.apex.scaffold.infrastructure.persistence.mapper.RolePermissionMapper",
            "com.apex.scaffold.infrastructure.persistence.po.MenuPO",
            "com.apex.scaffold.infrastructure.persistence.po.PermissionPO",
            "com.apex.scaffold.infrastructure.persistence.po.RolePO",
            "com.apex.scaffold.infrastructure.persistence.po.RolePermissionPO");

    /**
     * 低代码核心能力包（模型/服务/DTO/转换器）只允许依赖核心白名单内部类型。
     *
     * @return ArchUnit 规则
     */
    @ArchTest
    static final ArchRule lowcode_core_depends_only_on_allowed_types = classes()
            .that()
            .resideInAnyPackage(LOWCODE_CORE_PACKAGES)
            .should(dependOnlyOnAllowedInternalTypes(
                    LowcodeBoundaryArchTest::isAllowedCoreType, "lowcode core whitelist types"))
            .because("低代码核心能力边界必须与无关 system 管理/运营服务解耦；新增跨包依赖须经架构评审后更新白名单");

    /**
     * 低代码领域仓储端口只允许依赖核心白名单内部类型。
     *
     * @return ArchUnit 规则
     */
    @ArchTest
    static final ArchRule lowcode_repository_ports_depend_only_on_allowed_types = lowcodeNamedClassesInPackage(
                    "com.apex.scaffold.domain.repository")
            .should(dependOnlyOnAllowedInternalTypes(
                    LowcodeBoundaryArchTest::isAllowedRepositoryPortType, "lowcode repository whitelist types"))
            .because("低代码仓储端口属于领域层，不得依赖应用层或基础设施实现");

    /**
     * 低代码接口层（Handler/Router）只允许依赖核心层、低代码接口类型与公共协议辅助类型。
     *
     * @return ArchUnit 规则
     */
    @ArchTest
    static final ArchRule lowcode_interfaces_depend_only_on_allowed_types = lowcodeInterfaces()
            .should(dependOnlyOnAllowedInternalTypes(
                    LowcodeBoundaryArchTest::isAllowedInterfaceType, "lowcode interfaces whitelist types"))
            .because("低代码接口层不得直接依赖其他 system 业务服务、仓储实现或持久化类型");

    /**
     * 低代码持久化适配层只允许依赖低代码模型/仓储、自身持久化类型与治理适配白名单类型。
     *
     * @return ArchUnit 规则
     */
    @ArchTest
    static final ArchRule lowcode_infrastructure_depends_only_on_allowed_types = lowcodeNamedClassesInPackage(
                    "com.apex.scaffold.infrastructure.persistence..")
            .should(dependOnlyOnAllowedInternalTypes(
                    LowcodeBoundaryArchTest::isAllowedPersistenceType, "lowcode persistence whitelist types"))
            .because("低代码持久化适配层不得依赖无关 system 服务；复用既有 Mapper/PO 仅限显式治理白名单");

    /**
     * 选择指定包中名称属于低代码的类。
     *
     * @param packagePattern ArchUnit 包匹配模式
     * @return 类选择器
     */
    private static GivenClassesConjunction lowcodeNamedClassesInPackage(String packagePattern) {
        return classes()
                .that()
                .resideInAPackage(packagePattern)
                .and()
                .haveNameMatching(".*\\.(?:LowCode|FormSchema|PageSchema|SchemaRelease)[A-Za-z0-9]*");
    }

    /**
     * 选择低代码接口层类（Handler/Router）。
     *
     * @return 类选择器
     */
    private static GivenClassesConjunction lowcodeInterfaces() {
        return classes()
                .that()
                .resideInAnyPackage("com.apex.scaffold.interfaces.handler..", "com.apex.scaffold.interfaces.router..")
                .and()
                .haveNameMatching(".*\\.(?:LowCode|FormSchema|PageSchema|SchemaRelease)[A-Za-z0-9]*");
    }

    /**
     * 构造内部依赖白名单条件。
     *
     * @param allowed 内部类型判定函数
     * @param description 允许范围描述
     * @return ArchUnit 条件
     */
    private static ArchCondition<JavaClass> dependOnlyOnAllowedInternalTypes(
            Predicate<String> allowed, String description) {
        return new ArchCondition<>("only depend on " + description) {
            @Override
            public void check(JavaClass source, ConditionEvents events) {
                for (JavaClass dependency : source.getDirectDependenciesFromSelf().stream()
                        .map(dep -> dep.getTargetClass())
                        .toList()) {
                    if (!dependency.getPackageName().startsWith("com.apex.scaffold")) {
                        continue;
                    }
                    String dependencyName = normalizeArrayName(dependency.getName());
                    if (allowed.test(dependencyName)) {
                        continue;
                    }
                    events.add(SimpleConditionEvent.violated(
                            source, "%s 依赖了边界外的内部类型 %s".formatted(source.getName(), dependencyName)));
                }
            }
        };
    }

    /**
     * 归一化数组类型名（如 {@code [Lcom.apex.Foo;} → com.apex.Foo}）。
     *
     * @param name ArchUnit 类型名
     * @return 归一化后的类名
     */
    private static String normalizeArrayName(String name) {
        String normalized = name;
        while (normalized.startsWith("[")) {
            normalized = normalized.substring(1);
        }
        if (normalized.startsWith("L") && normalized.endsWith(";")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return normalized;
    }

    /**
     * 判断核心层允许的内部类型。
     *
     * @param className 全限定类名
     * @return true=允许
     */
    private static boolean isAllowedCoreType(String className) {
        return isLowcodeCoreType(className)
                || ALLOWED_DOMAIN_TYPES.contains(className)
                || ALLOWED_SYSTEM_SERVICES.contains(className)
                || className.startsWith("com.apex.scaffold.common.");
    }

    /**
     * 判断接口层允许的内部类型。
     *
     * @param className 全限定类名
     * @return true=允许
     */
    private static boolean isAllowedInterfaceType(String className) {
        return isLowcodeCoreType(className)
                || isLowcodeInterfaceType(className)
                || ALLOWED_INTERFACE_TYPES.contains(className)
                || className.startsWith("com.apex.scaffold.common.");
    }

    /**
     * 判断持久化适配层允许的内部类型。
     *
     * @param className 全限定类名
     * @return true=允许
     */
    private static boolean isAllowedPersistenceType(String className) {
        String baseName = baseClassName(className);
        return isLowcodeDomainModelType(className)
                || ALLOWED_DOMAIN_TYPES.contains(className)
                || isLowcodePersistenceType(baseName)
                || ALLOWED_PERSISTENCE_TYPES.contains(baseName)
                || className.startsWith("com.apex.scaffold.common.");
    }

    /**
     * 判断领域仓储端口允许的内部类型（仅低代码领域模型、共享领域白名单与 common）。
     *
     * @param className 全限定类名
     * @return true=允许
     */
    private static boolean isAllowedRepositoryPortType(String className) {
        return isLowcodeDomainModelType(className)
                || ALLOWED_DOMAIN_TYPES.contains(className)
                || className.startsWith("com.apex.scaffold.common.");
    }

    /**
     * 判断是否为低代码领域模型类型。
     *
     * @param className 全限定类名
     * @return true=低代码领域模型类型
     */
    private static boolean isLowcodeDomainModelType(String className) {
        return className.startsWith("com.apex.scaffold.domain.model.lowcode.");
    }

    /**
     * 去掉嵌套类后缀（如 {@code Foo$FooBuilder} → {@code Foo}）。
     *
     * @param className 全限定类名
     * @return 顶层类名（无嵌套时原样返回）
     */
    private static String baseClassName(String className) {
        int nested = className.indexOf('$');
        return nested < 0 ? className : className.substring(0, nested);
    }

    /**
     * 判断是否为低代码核心包类型。
     *
     * @param className 全限定类名
     * @return true=低代码核心类型
     */
    private static boolean isLowcodeCoreType(String className) {
        for (String prefix : new String[] {
            "com.apex.scaffold.domain.model.lowcode.",
            "com.apex.scaffold.application.service.lowcode.",
            "com.apex.scaffold.application.dto.lowcode.",
            "com.apex.scaffold.application.assembler.lowcode."
        }) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否为低代码接口层类型。
     *
     * @param className 全限定类名
     * @return true=低代码接口类型
     */
    private static boolean isLowcodeInterfaceType(String className) {
        String packageName = packageNameOf(className);
        String simpleName = simpleNameOf(className);
        return ("com.apex.scaffold.interfaces.handler".equals(packageName)
                        || "com.apex.scaffold.interfaces.router".equals(packageName))
                && LOWCODE_NAME.matcher(simpleName).matches();
    }

    /**
     * 判断是否为低代码持久化适配层类型。
     *
     * @param className 全限定类名
     * @return true=低代码持久化类型
     */
    private static boolean isLowcodePersistenceType(String className) {
        String baseName = baseClassName(className);
        String packageName = packageNameOf(baseName);
        String simpleName = simpleNameOf(baseName);
        return packageName.startsWith("com.apex.scaffold.infrastructure.persistence")
                && LOWCODE_NAME.matcher(simpleName).matches();
    }

    /**
     * 提取全限定类名的包名。
     *
     * @param className 全限定类名
     * @return 包名；无包时为空串
     */
    private static String packageNameOf(String className) {
        int lastDot = className.lastIndexOf('.');
        return lastDot < 0 ? "" : className.substring(0, lastDot);
    }

    /**
     * 提取全限定类名的简单类名。
     *
     * @param className 全限定类名
     * @return 简单类名
     */
    private static String simpleNameOf(String className) {
        int lastDot = className.lastIndexOf('.');
        return lastDot < 0 ? className : className.substring(lastDot + 1);
    }

    /**
     * 仅导入主源码产物，避免把测试类与构建输出目录混入扫描。
     */
    static class DoNotIncludeBuildArtifacts implements ImportOption {
        @Override
        public boolean includes(Location location) {
            String uri = location.asURI().toString();
            return !uri.contains("/target/test-classes/") && !uri.contains("/META-INF/");
        }
    }
}
