package MatrixCalculator.web;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixWebTest {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final String FORM_TYPE = "application/x-www-form-urlencoded; charset=utf-8";
    private static final String EXAMPLE = "&linhas=2&colunas=2&valor=4&valor=1&valor=2&valor=3";
    private static HttpServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = MatrixWeb.start(0);
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void calculatesDeterminantAndInverse() throws Exception {
        HttpResponse<String> determinant = post("operacao=determinante" + EXAMPLE);
        assertEquals(200, determinant.statusCode());
        assertEquals(10.0, Double.parseDouble(determinant.body()));

        HttpResponse<String> inverse = post("operacao=inversa" + EXAMPLE);
        assertEquals(200, inverse.statusCode());
        String[] cells = inverse.body().split("[\t\n]");
        assertEquals(4, cells.length);
        double[] expected = {0.3, -0.1, -0.2, 0.4};
        for (int index = 0; index < expected.length; index++) {
            assertEquals(expected[index], Double.parseDouble(cells[index]), 1e-12);
        }
    }

    @Test
    void transposesRectangularMatrixAndAcceptsDecimalComma() throws Exception {
        HttpResponse<String> response = post("operacao=transpor&linhas=2&colunas=3"
                + "&valor=-1%2C5&valor=2&valor=3.25&valor=4&valor=5&valor=6");

        assertEquals(200, response.statusCode());
        assertEquals("-1.5\t4.0\n2.0\t5.0\n3.25\t6.0", response.body());
    }

    @ParameterizedTest
    @CsvSource(value = {
            "operacao=inversa&linhas=2&colunas=2&valor=1&valor=2&valor=2&valor=4|422|não tem inversa",
            "operacao=determinante&linhas=2&colunas=2&valor=1e308&valor=0&valor=0&valor=1e308|422|intervalo numérico",
            "operacao=determinante&linhas=1&colunas=2&valor=1&valor=2|400|matriz quadrada",
            "operacao=transpor&linhas=1&colunas=2&valor=1&valor=|400|Preencha a célula na linha 1, coluna 2",
            "operacao=transpor&linhas=1&colunas=2&valor=1&valor=NaN|400|número finito na linha 1, coluna 2",
            "operacao=transpor&linhas=1&colunas=1&valor=1e999|400|número finito",
            "operacao=transpor&linhas=11&colunas=1&valor=1|400|dimensões inteiras",
            "operacao=transpor&linhas=1&colunas=2&valor=1|400|quantidade de valores",
            "operacao=transpor&linhas=1&linhas=2&colunas=1&valor=1|400|Informe uma vez",
            "operacao=transpor&linhas=1&colunas=1&valor=%ZZ|400|malformado",
            "operacao=outra&linhas=1&colunas=1&valor=1|400|operação válida"
    }, delimiter = '|')
    void rejectsInvalidCalculation(String form, int status, String message) throws Exception {
        HttpResponse<String> response = post(form);
        assertEquals(status, response.statusCode());
        assertTrue(response.body().contains(message), response.body());
    }

    @Test
    void limitsBodyAndRejectsUnexpectedContentTypeAndMethod() throws Exception {
        assertEquals(413, post("valor=" + "a".repeat(16 * 1024)).statusCode());
        HttpResponse<String> wrongType = send(request("/calcular")
                .POST(HttpRequest.BodyPublishers.ofString("{}")));
        assertEquals(415, wrongType.statusCode());

        HttpResponse<String> wrongMethod = send(request("/calcular"));
        assertEquals(405, wrongMethod.statusCode());
        assertEquals("POST", wrongMethod.headers().firstValue("Allow").orElseThrow());
        assertEquals(404, send(request("/calcular/extra")).statusCode());
    }

    @Test
    void permitsSameOriginAndRejectsForeignOrigin() throws Exception {
        String form = "operacao=determinante" + EXAMPLE;
        assertEquals(200, send(postRequest(form).header("Origin", MatrixWeb.baseUrl(server))).statusCode());
        assertEquals(403, send(postRequest(form).header("Origin", "https://example.org")).statusCode());
    }

    @Test
    void rejectsForeignHost() throws IOException {
        try (Socket socket = new Socket("127.0.0.1", server.getAddress().getPort())) {
            socket.setSoTimeout(5000);
            socket.getOutputStream().write(("GET / HTTP/1.1\r\nHost: example.org\r\n"
                    + "Connection: close\r\n\r\n").getBytes(UTF_8));
            String response = new String(socket.getInputStream().readAllBytes(), UTF_8);
            assertTrue(response.startsWith("HTTP/1.1 403 "), response);
        }
    }

    @Test
    void servesOnlyPackagedPageAssetsWithBrowserSecurityHeaders() throws Exception {
        HttpResponse<String> page = send(request("/"));

        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Calculadora de matrizes"));
        assertTrue(page.headers().firstValue("Content-Security-Policy").orElseThrow().contains("frame-ancestors 'none'"));
        assertEquals("nosniff", page.headers().firstValue("X-Content-Type-Options").orElseThrow());
        assertEquals(200, send(request("/app.css")).statusCode());
        assertEquals(200, send(request("/app.js")).statusCode());
        assertEquals(404, send(request("/%2e%2e/pom.xml")).statusCode());
    }

    private static HttpResponse<String> post(String form) throws Exception {
        return send(postRequest(form));
    }

    private static HttpRequest.Builder postRequest(String form) {
        return request("/calcular").header("Content-Type", FORM_TYPE)
                .POST(HttpRequest.BodyPublishers.ofString(form));
    }

    private static HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(MatrixWeb.baseUrl(server) + path)).timeout(Duration.ofSeconds(5));
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString(UTF_8));
    }
}
