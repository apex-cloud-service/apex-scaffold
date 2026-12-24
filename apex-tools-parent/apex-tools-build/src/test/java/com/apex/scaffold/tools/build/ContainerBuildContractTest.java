package com.apex.scaffold.tools.build;

import static com.apex.scaffold.tools.build.MavenModuleInventoryTest.parent;
import static com.apex.scaffold.tools.build.MavenModuleInventoryTest.pom;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContainerBuildContractTest {

    @TempDir
    Path temp;

    @Test
    void allRecursivePomsMustBeCopiedBeforeDependencyResolution() throws Exception {
        MavenModuleInventory.Inventory inventory = inventory();
        Path file = containerfile(
                "COPY pom.xml .\nCOPY group/pom.xml group/\nCOPY group/child/pom.xml group/child/\n" + offline());
        ContainerBuildContract.assertPomCopies(inventory, Files.readString(file));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"missing", "late", "duplicate", "extra", "wrong-destination", "no-boundary", "early-source"})
    void incompleteOrIncorrectPomCopiesFail(String scenario) throws Exception {
        MavenModuleInventory.Inventory inventory = inventory();
        String copies = "COPY pom.xml .\nCOPY group/pom.xml group/\n";
        String content = switch (scenario) {
            case "missing" -> copies + offline();
            case "late" -> copies + offline() + "COPY group/child/pom.xml group/child/\n";
            case "duplicate" ->
                copies + "COPY group/child/pom.xml group/child/\nCOPY group/child/pom.xml group/child/\n" + offline();
            case "extra" -> copies + "COPY group/child/pom.xml group/child/\nCOPY stale/pom.xml stale/\n" + offline();
            case "wrong-destination" -> copies + "COPY group/child/pom.xml group/\n" + offline();
            case "no-boundary" -> copies + "COPY group/child/pom.xml group/child/\n";
            case "early-source" -> copies + "COPY group/child/pom.xml group/child/\nCOPY . .\n" + offline();
            default -> throw new IllegalArgumentException(scenario);
        };
        Path file = containerfile(content);
        assertThrows(
                AssertionError.class, () -> ContainerBuildContract.assertPomCopies(inventory, Files.readString(file)));
    }

    @Test
    void containerfileBaseImagesArePinnedByDigest() throws Exception {
        Path projectRoot = projectRoot();
        ContainerBuildContract.assertPinnedBaseImages(Files.readString(projectRoot.resolve("Containerfile")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"unpinned", "short-digest", "tagless-digest"})
    void unpinnedBaseImagesFail(String scenario) throws Exception {
        String digest = "sha256:" + "a".repeat(64);
        String content = switch (scenario) {
            case "unpinned" -> "FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS builder\n";
            case "short-digest" -> "FROM docker.io/library/maven:3.9-eclipse-temurin-21@sha256:abc AS builder\n";
            case "tagless-digest" -> "FROM docker.io/library/maven@" + digest + " AS builder\n";
            default -> throw new IllegalArgumentException(scenario);
        };
        AssertionError error =
                assertThrows(AssertionError.class, () -> ContainerBuildContract.assertPinnedBaseImages(content));
        assertTrue(error.getMessage().contains("基础镜像"));
    }

    @Test
    void standardServiceDirectoryAndJarAllowlistIsOrderedAfterTargetExclusion() throws Exception {
        Path file = ignore("**/target\n**/classes\n!gateway/target/\n!gateway/target/gateway-*.jar\n"
                + "!aggregate/target/\n!aggregate/target/aggregate-*.jar\n");
        ContainerBuildContract.assertPrebuiltAllowlist(Set.of("gateway", "aggregate"), Files.readString(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-directory", "missing-jar", "early", "wrong-jar", "reexcluded"})
    void incompletePrebuiltAllowlistFails(String scenario) throws Exception {
        String content = switch (scenario) {
            case "missing-directory" -> "**/target\n**/classes\n!aggregate/target/aggregate-*.jar\n";
            case "missing-jar" -> "**/target\n**/classes\n!aggregate/target/\n";
            case "early" -> "!aggregate/target/\n!aggregate/target/aggregate-*.jar\n**/target\n**/classes\n";
            case "wrong-jar" -> "**/target\n**/classes\n!aggregate/target/\n!aggregate/target/gateway-*.jar\n";
            case "reexcluded" ->
                "**/target\n**/classes\n!aggregate/target/\n!aggregate/target/aggregate-*.jar\naggregate/target/\n";
            default -> throw new IllegalArgumentException(scenario);
        };
        Path file = ignore(content);
        AssertionError error = assertThrows(
                AssertionError.class,
                () -> ContainerBuildContract.assertPrebuiltAllowlist(Set.of("aggregate"), Files.readString(file)));
        assertTrue(error.getMessage().contains("aggregate"));
    }

    private static Path projectRoot() {
        Path current = Path.of("").toAbsolutePath();
        while (current != null && !Files.exists(current.resolve("AGENTS.md"))) {
            current = current.getParent();
        }
        assertTrue(current != null, "未找到仓库根（AGENTS.md）");
        return current;
    }

    private MavenModuleInventory.Inventory inventory() throws Exception {
        Path root = Files.createDirectory(temp.resolve("repository"));
        pom(root, "root", "", "<modules><module>group</module></modules>");
        pom(root.resolve("group"), "group", parent("root", "../pom.xml"), "<modules><module>child</module></modules>");
        pom(root.resolve("group/child"), "child", parent("group", "../pom.xml"), "");
        return MavenModuleInventory.read(root);
    }

    private Path containerfile(String content) throws Exception {
        Path file = temp.resolve("Containerfile");
        Files.writeString(file, "# COPY ignored/pom.xml ignored/\nFROM builder\n" + content);
        return file;
    }

    private Path ignore(String content) throws Exception {
        Path file = temp.resolve(".containerignore");
        Files.writeString(file, content);
        return file;
    }

    private static String offline() {
        return "RUN if [ \"${BUILD_MODE}\" = \"source\" ]; then \\\n    mvn dependency:go-offline; fi\n";
    }
}
