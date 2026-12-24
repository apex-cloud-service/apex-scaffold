package com.apex.scaffold.tools.build;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class KubernetesReleaseContractTest {

    private final Path root = BuildManifestSyncTest.projectRoot();

    @Test
    void stableAndCanaryResourcesUseDisjointTrackSelectors() throws Exception {
        String stable = Files.readString(root.resolve("k8s/deployment.yaml"));
        String canary = Files.readString(root.resolve("k8s/canary-deployment.yaml"));
        String pdb = Files.readString(root.resolve("k8s/pod-disruption-budget.yaml"));
        String ingress = Files.readString(root.resolve("k8s/canary-ingress.yaml"));

        assertTrue(stable.contains("selector:\n    matchLabels:\n      app: apex-gateway\n  strategy:"));
        assertTrue(stable.contains("labels:\n        app: apex-gateway\n        track: stable"));
        assertTrue(stable.contains("selector:\n    app: apex-gateway\n    track: stable"));
        assertTrue(canary.contains("track: canary"));
        assertTrue(canary.contains("name: apex-gateway-canary-service"));
        assertTrue(!canary.contains("kind: Ingress"));
        assertTrue(pdb.contains("track: stable"));
        assertTrue(ingress.contains("nginx.ingress.kubernetes.io/canary-by-weight: \"0\""));
    }

    @Test
    void deploymentManifestProvidesRequiredDatabaseAndInternalRoutingEnv() throws Exception {
        String deployment = Files.readString(root.resolve("k8s/deployment.yaml"));
        String helmValues = Files.readString(root.resolve("charts/apex-scaffold/values.yaml"));

        for (String key : new String[] {
            "DB_USERNAME",
            "DB_PASSWORD",
            "DB_MASTER_URL",
            "DB_SLAVE_URL",
            "APEX_SYSTEM_BASE_URL",
            "ROUTE_SYSTEM_URI",
            "ROUTE_AUTH_URI",
            "ROUTE_WORKFLOW_URI",
            "ROUTE_OFFICE_URI",
            "ROUTE_OFFICE_WS_URI",
            "ROUTE_OFFICE_MESSAGE_URI",
            "ROUTE_FILE_URI",
            "ROUTE_KNOWLEDGE_URI",
            "ROUTE_JOB_URI",
            "ROUTE_MASKING_URI",
            "ROUTE_INTEGRATION_URI",
            "ROUTE_AGGREGATION_URI",
            "APEX_OVERVIEW_SOURCES_FILE",
            "APEX_OVERVIEW_SOURCES_WORKFLOW",
            "APEX_OVERVIEW_SOURCES_OFFICE",
            "APEX_OVERVIEW_SOURCES_INTEGRATION",
            "APEX_OVERVIEW_PERMISSION_BASE_URL"
        }) {
            assertTrue(deployment.contains(key), "k8s/deployment.yaml 缺少 " + key);
        }
        for (String key : new String[] {
            "ROUTE_SYSTEM_URI",
            "ROUTE_AUTH_URI",
            "ROUTE_WORKFLOW_URI",
            "ROUTE_OFFICE_URI",
            "ROUTE_OFFICE_WS_URI",
            "ROUTE_OFFICE_MESSAGE_URI",
            "ROUTE_FILE_URI",
            "ROUTE_KNOWLEDGE_URI",
            "ROUTE_JOB_URI",
            "ROUTE_MASKING_URI",
            "ROUTE_INTEGRATION_URI",
            "ROUTE_AGGREGATION_URI",
            "APEX_OVERVIEW_SOURCES_FILE",
            "APEX_OVERVIEW_SOURCES_WORKFLOW",
            "APEX_OVERVIEW_SOURCES_OFFICE",
            "APEX_OVERVIEW_SOURCES_INTEGRATION",
            "APEX_OVERVIEW_PERMISSION_BASE_URL"
        }) {
            assertTrue(helmValues.contains(key), "Helm values 缺少 " + key);
        }
        assertTrue(deployment.contains("containerPort: 18080"), "网关管理端口必须独立为 18080");
        assertTrue(deployment.contains(
                "GATEWAY_JDBC_URL\n              value: jdbc:mysql://mysql-service:3306/apex_gateway"));
    }

    @Test
    void deploymentOrchestrationFailsClosedAndChecksActualGatewayEndpoints() throws Exception {
        String script = Files.readString(root.resolve("apex-tools-parent/apex-tools-build/bin/apex.sh"));
        String jq = Files.readString(root.resolve("apex-tools-parent/apex-tools-build/bin/gateway-endpoints.jq"));
        String ingressPolicy =
                Files.readString(root.resolve("apex-tools-parent/apex-tools-build/bin/canary-ingress.jq"));

        assertTrue(script.contains("k8s_require_stable_layout 0"));
        assertTrue(script.contains("k8s_rollout apex-gateway 300s"));
        assertTrue(script.contains("k8s_rollout apex-gateway-canary 300s"));
        assertTrue(script.contains("k8s_wait_gateway_endpoints 1"));
        assertTrue(script.contains("canary-ingress.yaml"));
        assertTrue(!script.contains("deployment/apex-scaffold"));
        assertTrue(jq.contains("conditions.ready == true"));
        assertTrue(jq.contains("targetRef.uid"));
        assertTrue(jq.contains("track == $track"));
        assertTrue(script.contains("spec.controller == $controller"));
        assertTrue(ingressPolicy.contains(".spec.ingressClassName == $class"));
    }
}
