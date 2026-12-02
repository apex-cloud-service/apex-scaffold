package com.apex.scaffold.application.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 能力目录治理契约测试（BE-079：SLO 告警接线 / 生命周期语义 / 能力版本映射）。
 *
 * <p>三项守护，任一侧变更未同步即失败：
 *
 * <ol>
 *   <li><b>SLO 告警一致性</b>：{@code config/monitoring/prometheus/capability-slo.rules.yml}
 *       中每个能力的告警（按能力编码标签、由提供组件推导的服务 job、由 SLO 数值推导的
 *       5xx 错误率阈值）必须与 {@link CapabilityCatalog} 登记一致，且
 *       {@code prometheus.yml} 已加载该规则文件；</li>
 *   <li><b>生命周期枚举</b>：能力 {@code lifecycle} 仅允许 {@code active}/{@code deprecated}/
 *       {@code retired}（语义见能力目录文档"生命周期与变更评审"节）；</li>
 *   <li><b>能力版本映射</b>：能力目录 {@code version} 必须等于仓库根 POM 的发布版本
 *       （单 reactor 单版本模型下，能力版本与提供组件发布版本同步演进）。</li>
 * </ol>
 *
 * <p>路径按模块 basedir（{@code apex-components-parent/apex-system}）解析：仓库根为
 * {@code ../../}；Surefire 工作目录为模块 basedir。
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
@DisplayName("能力目录治理契约测试（BE-079）")
class CapabilityCatalogGovernanceContractTest {

    /** Prometheus 能力 SLO 告警规则文件（相对仓库根）。 */
    private static final Path SLO_RULES_PATH =
            Path.of("..", "..", "config", "monitoring", "prometheus", "capability-slo.rules.yml");

    /** Prometheus 主抓取配置（相对仓库根）。 */
    private static final Path PROMETHEUS_CONFIG_PATH =
            Path.of("..", "..", "config", "monitoring", "prometheus", "prometheus.yml");

    /** 根 POM（相对仓库根）。 */
    private static final Path ROOT_POM_PATH = Path.of("..", "..", "pom.xml");

    /** SLO 文本中的数值（如 "99.9% 可用性" 中的 99.9）。 */
    private static final Pattern SLO_NUMBER = Pattern.compile("(\\d+(?:\\.\\d+)?)%");

    /** 根 POM 项目版本：锚定根坐标 {@code apex-scaffold} 后紧跟的 {@code <version>}。 */
    private static final Pattern POM_VERSION =
            Pattern.compile("<artifactId>apex-scaffold</artifactId>\\s*<version>([^<]+)</version>");

    /** 合法生命周期取值（与能力目录文档"生命周期与变更评审"节一致）。 */
    private static final List<String> ALLOWED_LIFECYCLES = List.of("active", "deprecated", "retired");

    @Test
    @DisplayName("SLO 告警规则与能力目录一致且已被 prometheus.yml 加载")
    void sloAlertRulesMatchCatalog() throws IOException {
        String rules = readRepoFile(SLO_RULES_PATH);
        String prometheusConfig = readRepoFile(PROMETHEUS_CONFIG_PATH);

        assertThat(prometheusConfig)
                .as("prometheus.yml rule_files 必须加载 capability-slo.rules.yml")
                .contains("- capability-slo.rules.yml");

        for (CapabilityCatalog.Capability capability : CapabilityCatalog.all()) {
            String alertName = "CapabilitySloBreach" + pascalCase(capability.code());
            assertThat(rules)
                    .as("能力 %s 的告警规则 %s 必须存在", capability.code(), alertName)
                    .contains(alertName);
            assertThat(rules)
                    .as("能力 %s 告警必须携带 capability 标签", capability.code())
                    .contains("capability: " + capability.code());
            String expectedJob = capability.component() + "-service";
            assertThat(rules)
                    .as("能力 %s（提供组件 %s）告警必须命中服务 job %s",
                            capability.code(), capability.component(), expectedJob)
                    .contains("job=\"" + expectedJob + "\"");
            assertThat(rules)
                    .as("能力 %s 告警阈值必须等于 SLO %s 推导的错误率 %s",
                            capability.code(), capability.slo(), errorRatioThreshold(capability.slo()))
                    .contains("> " + errorRatioThreshold(capability.slo()));
        }
    }

    @Test
    @DisplayName("能力生命周期仅允许 active/deprecated/retired")
    void lifecycleValuesAreGoverned() {
        for (CapabilityCatalog.Capability capability : CapabilityCatalog.all()) {
            assertThat(capability.lifecycle())
                    .as("能力 %s 生命周期必须为 %s 之一，实际：%s",
                            capability.code(), ALLOWED_LIFECYCLES, capability.lifecycle())
                    .isIn(ALLOWED_LIFECYCLES);
        }
    }

    @Test
    @DisplayName("能力版本与仓库根发布版本一致")
    void capabilityVersionsTrackRootRelease() throws IOException {
        String pom = readRepoFile(ROOT_POM_PATH);
        Matcher matcher = POM_VERSION.matcher(pom);
        assertThat(matcher.find()).as("根 POM 必须声明项目版本").isTrue();
        String releaseVersion = matcher.group(1);

        for (CapabilityCatalog.Capability capability : CapabilityCatalog.all()) {
            assertThat(capability.version())
                    .as("能力 %s 版本必须与根发布版本 %s 一致（单 reactor 单版本模型）",
                            capability.code(), releaseVersion)
                    .isEqualTo(releaseVersion);
        }
    }

    /**
     * 由 SLO 文本推导 5xx 错误率阈值：{@code 99.9%} → {@code 0.001}。
     *
     * @param slo 能力目录登记的 SLO 文本（如 "99.9% 可用性"）
     * @return 错误率阈值字符串（普通十进制表示）
     */
    private static String errorRatioThreshold(String slo) {
        Matcher matcher = SLO_NUMBER.matcher(slo);
        assertThat(matcher.find())
                .as("能力 SLO 文本必须包含百分比数值，实际：%s", slo)
                .isTrue();
        BigDecimal sloRatio = new BigDecimal(matcher.group(1)).movePointLeft(2);
        return BigDecimal.ONE.subtract(sloRatio).toPlainString();
    }

    /**
     * 将能力编码转为 PascalCase（{@code identity-auth} → {@code IdentityAuth}），
     * 用于推导告警规则名。
     *
     * @param code 能力编码
     * @return PascalCase 名称
     */
    private static String pascalCase(String code) {
        StringBuilder builder = new StringBuilder();
        for (String part : code.split("-")) {
            if (!part.isEmpty()) {
                builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return builder.toString();
    }

    /**
     * 读取仓库根相对路径文件全文。
     *
     * @param relativePath 相对模块 basedir 的路径
     * @return 文件全文
     * @throws IOException 读取失败
     */
    private static String readRepoFile(Path relativePath) throws IOException {
        assertThat(Files.exists(relativePath))
                .as("文件必须存在（相对 %s 解析）: %s",
                        Path.of("").toAbsolutePath(), relativePath.toAbsolutePath())
                .isTrue();
        return Files.readString(relativePath);
    }
}
