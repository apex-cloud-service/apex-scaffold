package com.apex.scaffold.seata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apex.scaffold.common.config.ApexBlockingIoProperties;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.KeyManagerFactory;
import javax.sql.DataSource;
import org.apache.seata.core.context.RootContext;
import org.apache.seata.core.rpc.netty.RmNettyRemotingClient;
import org.apache.seata.core.rpc.netty.TmNettyRemotingClient;
import org.apache.seata.rm.RMClient;
import org.apache.seata.rm.datasource.DataSourceProxy;
import org.apache.seata.tm.TMClient;
import org.apache.seata.tm.api.GlobalTransactionContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.adapter.WebHttpHandlerBuilder;
import reactor.netty.http.HttpResources;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.HttpClientSecurityUtils;
import reactor.netty.http.server.HttpServer;

/** Real AT phase one and phase two across an authenticated HTTPS boundary between two JVMs. */
@EnabledIfEnvironmentVariable(named = "APEX_SEATA_IT", matches = "true")
class SeataAtHttpsIntegrationTest {
    @RegisterExtension
    static final SeataRealCluster CLUSTER = SeataRealCluster.of("AT_HTTPS");

    private static final String BRANCH_PATH = "/internal/seata/debit";
    private static final String PROPAGATION_KEY = "APEX_SEATA_IT_PROPAGATION_KEY";
    private static final String KEYSTORE_PASSWORD = "integration-only";
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration WAIT = Duration.ofSeconds(30);

    @TempDir
    static Path temp;

    private static Process branch;
    private static TmNettyRemotingClient coordinatorTm;
    private static RmNettyRemotingClient coordinatorRm;
    private static List<JdbcTemplate> observers;
    private static AtAccount local;
    private static WebClient client;
    private static WebClient tlsOnly;

    @BeforeAll
    static void start() throws Exception {
        String user = SeataRealCluster.required("APEX_SEATA_IT_USER");
        String password = SeataRealCluster.required("APEX_SEATA_IT_PASSWORD");
        String db1 = withJdbcTimeouts(SeataRealCluster.required("APEX_SEATA_IT_DB1"));
        String db2 = withJdbcTimeouts(SeataRealCluster.required("APEX_SEATA_IT_DB2"));
        DataSource first = new DriverManagerDataSource(db1, user, password);
        observers =
                List.of(new JdbcTemplate(first), new JdbcTemplate(new DriverManagerDataSource(db2, user, password)));
        assertThat(observers.stream().map(db -> db.queryForObject("SELECT DATABASE()", String.class)))
                .doesNotHaveDuplicates();
        observers.forEach(SeataAtHttpsIntegrationTest::createSchema);

        Path store = temp.resolve("branch.p12");
        generateCertificate(store);
        String key = UUID.randomUUID().toString();
        Path ready = temp.resolve("branch.port");
        branch = startBranch(store, ready, db2, user, password, key);
        String origin = "https://127.0.0.1:" + awaitBranchPort(ready);
        var trust = SslContextBuilder.forClient()
                .trustManager((X509Certificate) loadKeys(store).getCertificate("branch"))
                .build();
        var transport = HttpClient.create()
                .secure(ssl -> ssl.sslContext(trust)
                        .handlerConfigurator(HttpClientSecurityUtils.HOSTNAME_VERIFICATION_CONFIGURER));
        tlsOnly = WebClient.builder()
                .baseUrl(origin)
                .clientConnector(new ReactorClientHttpConnector(transport))
                .build();
        var properties = new SeataProperties();
        properties.setPropagationSecret(key);
        properties.setAllowedOrigins(List.of(origin));
        client = tlsOnly.mutate()
                .filter(new SeataXidPropagation(properties).outbound())
                .build();

        coordinatorTm = TmNettyRemotingClient.getInstance();
        TMClient.init("apex-at-https-coordinator", SeataRealCluster.TX_GROUP);
        coordinatorRm = RmNettyRemotingClient.getInstance();
        RMClient.init("apex-at-https-coordinator", SeataRealCluster.TX_GROUP);
        local = new AtAccount(first);
    }

    private static String withJdbcTimeouts(String url) {
        return url + (url.contains("?") ? "&" : "?") + "connectTimeout=3000&socketTimeout=5000";
    }

    @Test
    void commitsAndRollsBackBothBranchesAcrossVerifiedHttps() throws Exception {
        var executor = new SeataTransactionExecutor(GlobalTransactionContext::createNew, 30000);
        String committedXid = executor.execute("https-at-commit", () -> {
                    String xid = Objects.requireNonNull(RootContext.getXID());
                    assertRejectedXid(xid, null);
                    assertRejectedXid(xid, "incorrect-test-key");
                    assertThat(balance(observers.get(1))).isEqualTo(100);
                    writeBothAndObserve(xid, 90);
                    return xid;
                })
                .block(WAIT);
        awaitOutcome(committedXid, 90);

        var rollbackXid = new AtomicReference<String>();
        var forcedRollback = new IllegalStateException("force global rollback after both writes");
        assertThatThrownBy(() -> executor.execute("https-at-rollback", () -> {
                            String xid = Objects.requireNonNull(RootContext.getXID());
                            assertThat(xid).isNotEqualTo(committedXid);
                            writeBothAndObserve(xid, 80);
                            rollbackXid.set(xid);
                            throw forcedRollback;
                        })
                        .block(WAIT))
                .isSameAs(forcedRollback);
        awaitOutcome(rollbackXid.get(), 90);
    }

    private static void assertRejectedXid(String xid, String key) {
        assertThatThrownBy(() -> tlsOnly.post()
                        .uri(BRANCH_PATH)
                        .header(SeataXidPropagation.XID_HEADER, xid)
                        .headers(headers -> {
                            if (key != null) {
                                headers.set(SeataXidPropagation.AUTH_HEADER, key);
                            }
                        })
                        .retrieve()
                        .toBodilessEntity()
                        .block(HTTP_TIMEOUT))
                .as(key == null ? "XID without a key" : "XID with an incorrect key")
                .isInstanceOf(WebClientResponseException.Forbidden.class);
    }

    private static void writeBothAndObserve(String xid, int expectedBalance) {
        assertThat(local.debit()).isEqualTo(xid);
        String branchReply = client.post()
                .uri(BRANCH_PATH)
                .retrieve()
                .bodyToMono(String.class)
                .contextWrite(context -> context.put(SeataTransactionExecutor.XID_CONTEXT_KEY, xid))
                .block(HTTP_TIMEOUT);
        assertThat(branchReply).isEqualTo(branch.pid() + " " + xid);
        for (JdbcTemplate db : observers) {
            assertThat(balance(db)).isEqualTo(expectedBalance);
            assertThat(undoCount(db, xid)).isEqualTo(1);
        }
    }

    private static void awaitOutcome(String xid, int expectedBalance) throws InterruptedException {
        long deadline = System.nanoTime() + WAIT.toNanos();
        while (System.nanoTime() < deadline
                && observers.stream().anyMatch(db -> balance(db) != expectedBalance || undoCount(db, xid) != 0)) {
            Thread.sleep(100);
        }
        for (JdbcTemplate db : observers) {
            assertThat(balance(db)).isEqualTo(expectedBalance);
            assertThat(undoCount(db, xid)).isZero();
        }
    }

    private static int balance(JdbcTemplate db) {
        return db.queryForObject("SELECT balance FROM account WHERE id=1", Integer.class);
    }

    private static int undoCount(JdbcTemplate db, String xid) {
        return db.queryForObject("SELECT COUNT(*) FROM undo_log WHERE xid=?", Integer.class, xid);
    }

    private static void createSchema(JdbcTemplate db) {
        db.execute("CREATE TABLE undo_log (branch_id BIGINT NOT NULL, xid VARCHAR(128) NOT NULL,"
                + " context VARCHAR(128) NOT NULL, rollback_info LONGBLOB NOT NULL, log_status INT NOT NULL,"
                + " log_created DATETIME(6) NOT NULL, log_modified DATETIME(6) NOT NULL,"
                + " UNIQUE KEY ux_undo_log(xid, branch_id)) ENGINE=InnoDB");
        db.execute("CREATE TABLE account (id BIGINT PRIMARY KEY, balance INT NOT NULL) ENGINE=InnoDB");
        db.update("INSERT INTO account VALUES (1, 100)");
    }

    private static void generateCertificate(Path store) throws Exception {
        Process keytool = new ProcessBuilder(
                        javaTool("keytool"),
                        "-genkeypair",
                        "-alias",
                        "branch",
                        "-keyalg",
                        "RSA",
                        "-dname",
                        "CN=apex-at-branch",
                        "-ext",
                        "SAN=ip:127.0.0.1",
                        "-validity",
                        "1",
                        "-storetype",
                        "PKCS12",
                        "-keystore",
                        store.toString(),
                        "-storepass",
                        KEYSTORE_PASSWORD,
                        "-noprompt")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        if (!keytool.waitFor(WAIT.toSeconds(), TimeUnit.SECONDS)) {
            keytool.destroyForcibly();
            throw new IllegalStateException("Timed out generating the branch TLS certificate");
        }
        assertThat(keytool.exitValue()).as("keytool exit code").isZero();
    }

    private static KeyStore loadKeys(Path store) throws Exception {
        return KeyStore.getInstance(store.toFile(), KEYSTORE_PASSWORD.toCharArray());
    }

    private static String javaTool(String name) {
        return Path.of(System.getProperty("java.home"), "bin", name).toString();
    }

    private static Process startBranch(Path store, Path ready, String db, String user, String password, String key)
            throws Exception {
        var command = new ArrayList<>(List.of(javaTool("java")));
        for (String property : List.of(
                "registry.type",
                "config.type",
                "seata.config.name",
                "service.vgroupMapping." + SeataRealCluster.TX_GROUP,
                "service.default.grouplist")) {
            command.add("-D" + property + "=" + SeataRealCluster.required(property));
        }
        command.addAll(List.of(
                "-cp",
                System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                HttpsBranch.class.getName(),
                store.toString(),
                ready.toString()));
        var builder = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(temp.resolve("branch.log").toFile());
        builder.environment().put("APEX_SEATA_IT_DB2", db);
        builder.environment().put("APEX_SEATA_IT_USER", user);
        builder.environment().put("APEX_SEATA_IT_PASSWORD", password);
        builder.environment().put(PROPAGATION_KEY, key);
        return builder.start();
    }

    private static int awaitBranchPort(Path ready) throws Exception {
        long deadline = System.nanoTime() + WAIT.toNanos();
        while (System.nanoTime() < deadline && branch.isAlive()) {
            if (Files.exists(ready)) {
                return Integer.parseInt(Files.readString(ready));
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException(
                branch.isAlive()
                        ? "Timed out waiting for HTTPS branch JVM readiness"
                        : "HTTPS branch JVM exited before readiness: " + branch.exitValue());
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            stopBranch();
        } finally {
            try {
                if (coordinatorRm != null) {
                    coordinatorRm.destroy();
                }
            } finally {
                if (coordinatorTm != null) {
                    coordinatorTm.destroy();
                }
            }
        }
    }

    private static void stopBranch() throws Exception {
        if (branch == null) {
            return;
        }
        try {
            branch.getOutputStream().close();
            assertThat(branch.waitFor(20, TimeUnit.SECONDS))
                    .as("HTTPS branch JVM must exit cooperatively after stdin closes")
                    .isTrue();
            assertThat(branch.exitValue()).as("HTTPS branch JVM exit code").isZero();
        } finally {
            if (branch.isAlive()) {
                branch.destroyForcibly();
                assertThat(branch.waitFor(5, TimeUnit.SECONDS))
                        .as("HTTPS branch JVM still running after forced termination")
                        .isTrue();
            }
        }
    }

    private record AtAccount(JdbcTemplate jdbc, TransactionTemplate transaction) {
        private AtAccount(DataSource plain) {
            this(new DataSourceProxy(plain));
        }

        private AtAccount(DataSourceProxy proxy) {
            this(new JdbcTemplate(proxy), new TransactionTemplate(new DataSourceTransactionManager(proxy)));
        }

        String debit() {
            return transaction.execute(status -> {
                String xid = Objects.requireNonNull(RootContext.getXID(), "Expected bound Seata XID");
                assertThat(jdbc.update("UPDATE account SET balance=balance-10 WHERE id=1"))
                        .isEqualTo(1);
                return xid;
            });
        }
    }

    /** Spawned JVM: owns the second AT resource manager and the TLS server. */
    public static final class HttpsBranch {
        /**
         * Runs the branch until the coordinator closes its stdin.
         * @param args PKCS12 store path and readiness file path
         * @throws Exception if the branch cannot start or stop
         */
        public static void main(String[] args) throws Exception {
            var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(loadKeys(Path.of(args[0])), KEYSTORE_PASSWORD.toCharArray());
            var ssl = SslContextBuilder.forServer(keys).build();
            var properties = new SeataProperties();
            properties.setPropagationSecret(System.getenv(PROPAGATION_KEY));
            var schedulers = new BlockingIoSchedulers(
                    new StaticListableBeanFactory().getBeanProvider(ApexBlockingIoProperties.class));
            var rm = RmNettyRemotingClient.getInstance();
            try {
                RMClient.init("apex-at-https-branch", SeataRealCluster.TX_GROUP);
                serve(args[1], ssl, properties);
            } finally {
                try {
                    rm.destroy();
                } finally {
                    schedulers.shutdown();
                    HttpResources.disposeLoopsAndConnectionsLater(Duration.ZERO, HTTP_TIMEOUT)
                            .block(HTTP_TIMEOUT.plusSeconds(1));
                }
            }
        }

        private static void serve(String readyFile, SslContext ssl, SeataProperties properties) throws Exception {
            var executor = new SeataTransactionExecutor(GlobalTransactionContext::createNew, 30000);
            var account = new AtAccount(new DriverManagerDataSource(
                    System.getenv("APEX_SEATA_IT_DB2"),
                    System.getenv("APEX_SEATA_IT_USER"),
                    System.getenv("APEX_SEATA_IT_PASSWORD")));
            var router = RouterFunctions.route()
                    .POST(
                            BRANCH_PATH,
                            request -> executor.branch(account::debit)
                                    .flatMap(xid -> ServerResponse.status(HttpStatus.OK)
                                            .bodyValue(ProcessHandle.current().pid() + " " + xid)))
                    .build();
            var handler = WebHttpHandlerBuilder.webHandler(RouterFunctions.toWebHandler(router))
                    .filter(new SeataXidPropagation(properties).inbound())
                    .build();
            var server = HttpServer.create()
                    .host("127.0.0.1")
                    .port(0)
                    .secure(spec -> spec.sslContext(ssl))
                    .handle(new ReactorHttpHandlerAdapter(handler))
                    .bindNow(WAIT);
            try {
                Path ready = Path.of(readyFile);
                Path staging =
                        Files.writeString(ready.resolveSibling("branch.port.tmp"), Integer.toString(server.port()));
                Files.move(staging, ready, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                System.in.read();
            } finally {
                server.disposeNow();
                RmNettyRemotingClient.getInstance().destroy();
            }
        }
    }
}
