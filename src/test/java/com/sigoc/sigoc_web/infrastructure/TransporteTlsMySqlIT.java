package com.sigoc.sigoc_web.infrastructure;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** TLS real, verificación del certificado y cookies del perfil local, sin desactivar confianza TLS. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.config.import=", "server.address=127.0.0.1"})
@ActiveProfiles("local")
@org.springframework.test.context.TestPropertySource(properties="sigoc.biometria.motor=opencv")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TransporteTlsMySqlIT {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36")
            .withDatabaseName("transporte_tls");
    private static final Path DIRECTORIO;
    private static final String PASSWORD;
    static {
        try {
            DIRECTORIO = Files.createTempDirectory("sigoc-tls-it-");
            byte[] random = new byte[32];
            new java.security.SecureRandom().nextBytes(random);
            PASSWORD = Base64.getEncoder().encodeToString(random);
            String executable = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
            var builder = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                    "-genkeypair", "-alias", "sigoc-test", "-keyalg", "RSA", "-keysize", "2048", "-validity", "2",
                    "-dname", "CN=localhost", "-ext", "SAN=dns:localhost,ip:127.0.0.1", "-storetype", "PKCS12",
                    "-keystore", DIRECTORIO.resolve("server.p12").toString(),
                    "-storepass:env", "SIGOC_TLS_PASSWORD", "-keypass:env", "SIGOC_TLS_PASSWORD", "-noprompt")
                    .redirectErrorStream(true).redirectOutput(DIRECTORIO.resolve("keytool.log").toFile());
            builder.environment().put("SIGOC_TLS_PASSWORD", PASSWORD);
            Process process = builder.start();
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue(process.waitFor(5, TimeUnit.SECONDS));
                throw new IllegalStateException("Timeout al preparar certificado efimero");
            }
            if (process.exitValue() != 0) throw new IllegalStateException("No se pudo preparar certificado efimero");
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @DynamicPropertySource
    static void base(DynamicPropertyRegistry registry) {
        MySqlPropiedadesPrueba.registrar(registry, MYSQL);
        registry.add("server.ssl.key-store", () -> DIRECTORIO.resolve("server.p12").toUri().toString());
        registry.add("server.ssl.key-store-password", () -> PASSWORD);
    }

    @LocalServerPort
    int puerto;

    @Test
    void httpsValidaCertificadoYEntregaSesionSecureHttpOnlySameSite() throws Exception {
        KeyStore server = KeyStore.getInstance("PKCS12");
        try (var in = Files.newInputStream(DIRECTORIO.resolve("server.p12"))) {
            server.load(in, PASSWORD.toCharArray());
        }
        KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
        trust.load(null, null);
        trust.setCertificateEntry("sigoc-test", server.getCertificate("sigoc-test"));
        var manager = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        manager.init(trust);
        var ssl = SSLContext.getInstance("TLS");
        ssl.init(null, manager.getTrustManagers(), null);
        try (var client = HttpClient.newBuilder().sslContext(ssl).connectTimeout(Duration.ofSeconds(10)).build()) {
            var request = HttpRequest.newBuilder(URI.create("https://localhost:" + puerto + "/api/auth/captcha"))
                    .timeout(Duration.ofSeconds(20)).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertTrue(response.sslSession().isPresent());
            assertTrue(response.body().contains("data:image/png;base64,"));
            String cookie = response.headers().allValues("Set-Cookie").stream()
                    .filter(value -> value.startsWith("JSESSIONID=")).findFirst().orElseThrow();
            assertTrue(cookie.contains("Secure"), cookie);
            assertTrue(cookie.contains("HttpOnly"), cookie);
            assertTrue(cookie.contains("SameSite=Lax"), cookie);
        }
    }

    @Test
    void httpEnPuertoTlsNoProcesaCredencialesNiCreaSesion() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/auth/login"))
                    .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            assertEquals(400, response.statusCode());
            assertTrue(response.headers().allValues("Set-Cookie").isEmpty());
        }
    }

    @AfterAll
    static void retirarCertificadoEfimero() throws Exception {
        for (String file : new String[]{"server.p12", "keytool.log"}) Files.deleteIfExists(DIRECTORIO.resolve(file));
        Files.deleteIfExists(DIRECTORIO);
    }
}
