package com.apex.scaffold.systemservice.arch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;
import java.util.jar.JarFile;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

/**
 * 读取 system-service 的实际发布包，验证异常适配器与 Sentinel 运行依赖按档配套。
 *
 * @author Apex Team
 * @since 1.3.2
 */
class SystemServiceArchiveIntegrationTest {
    private static final String ADVICE_PATH = "com/apex/scaffold/interfaces/exception/";

    @Test
    void packagedAdvicesMatchTheBuildProfile() throws IOException {
        var build = new Properties();
        try (var resource = getClass().getResourceAsStream("/apex-build.properties")) {
            assertThat(resource).isNotNull();
            build.load(resource);
        }
        String version = build.getProperty("build.version");
        String profile = build.getProperty("build.profile.id");
        assertThat(version).isNotBlank();
        assertThat(profile).isIn("basic", "standard", "enterprise");
        var artifact = Path.of("target", "apex-system-service-" + version + ".jar");
        try (var jar = new JarFile(artifact.toFile())) {
            var library = jar.getJarEntry("BOOT-INF/lib/apex-system-" + version + ".jar");
            assertThat(library).isNotNull();
            boolean basic = "basic".equals(profile);
            assertThat(jar.stream().anyMatch(entry -> entry.getName().startsWith("BOOT-INF/lib/sentinel-core-")))
                    .isEqualTo(!basic);
            boolean globalAdvice = false;
            boolean sentinelAdvice = false;
            boolean sentinelCallbacks = false;
            try (var entries = new ZipInputStream(jar.getInputStream(library))) {
                for (var entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry()) {
                    globalAdvice |= (ADVICE_PATH + "GlobalExceptionHandler.class").equals(entry.getName());
                    sentinelAdvice |= (ADVICE_PATH + "SentinelExceptionHandler.class").equals(entry.getName());
                    sentinelCallbacks |=
                            "com/apex/scaffold/application/service/AuthSentinelCallbacks.class".equals(entry.getName());
                }
            }
            assertThat(globalAdvice).as("全局异常处理器在三档均保留").isTrue();
            assertThat(sentinelAdvice).as("Sentinel 专用异常适配器只随非基本档发布").isEqualTo(!basic);
            assertThat(sentinelCallbacks).as("Sentinel 回调与专用异常适配器同时打包").isEqualTo(!basic);
        }
    }
}
