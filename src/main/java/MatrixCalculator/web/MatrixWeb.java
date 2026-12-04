package MatrixCalculator.web;

import MatrixCalculator.Matrix;
import MatrixCalculator.exception.SingularMatrixException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Pattern;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class MatrixWeb {
    private static final String LOCAL_ADDRESS = "127.0.0.1";
    private static final int PORT = 8080;
    private static final int MAX_BODY_BYTES = 16 * 1024;
    private static final int MAX_DIMENSION = 10;
    private static final String FORM_TYPE = "application/x-www-form-urlencoded";
    private static final String TEXT = "text/plain; charset=utf-8";
    private static final Set<String> FIELDS = Set.of("operacao", "linhas", "colunas", "valor");
    private static final Pattern DECIMAL = Pattern.compile(
            "[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)(?:[eE][+-]?[0-9]+)?");

    private MatrixWeb() {
    }

    public static boolean launch(PrintStream output, PrintStream errors) {
        try {
            HttpServer server = start(PORT);
            output.println("Abra " + baseUrl(server) + " no navegador. Use Ctrl+C para encerrar.");
            return true;
        } catch (IOException exception) {
            errors.println("Não foi possível iniciar a calculadora web na porta " + PORT
                    + ". Verifique se outro programa está usando a porta.");
            return false;
        }
    }

    static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(LOCAL_ADDRESS, port), 0);
        String address = LOCAL_ADDRESS + ":" + server.getAddress().getPort();
        server.createContext("/", exchange -> handle(exchange, address));
        server.start();
        return server;
    }

    static String baseUrl(HttpServer server) {
        return "http://" + LOCAL_ADDRESS + ":" + server.getAddress().getPort();
    }

    private static void handle(HttpExchange exchange, String address) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; "
                            + "form-action 'self'; base-uri 'none'; frame-ancestors 'none'");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            if (!List.of(address).equals(exchange.getRequestHeaders().get("Host"))) {
                sendText(exchange, 403, "Endereço de acesso inválido.");
                return;
            }
            List<String> origins = exchange.getRequestHeaders().get("Origin");
            if (origins != null && !origins.equals(List.of("http://" + address))) {
                sendText(exchange, 403, "Origem de acesso inválida.");
                return;
            }

            switch (exchange.getRequestURI().getRawPath()) {
                case "/" -> serveAsset(exchange, "index.html", "text/html; charset=utf-8");
                case "/app.css" -> serveAsset(exchange, "app.css", "text/css; charset=utf-8");
                case "/app.js" -> serveAsset(exchange, "app.js", "text/javascript; charset=utf-8");
                case "/calcular" -> calculate(exchange);
                default -> sendText(exchange, 404, "Página não encontrada.");
            }
        }
    }

    private static void serveAsset(HttpExchange exchange, String name, String contentType) throws IOException {
        if (!requireMethod(exchange, "GET")) {
            return;
        }
        try (InputStream asset = MatrixWeb.class.getResourceAsStream("/web/" + name)) {
            if (asset == null) {
                sendText(exchange, 404, "Página não encontrada.");
                return;
            }
            send(exchange, 200, contentType, asset.readAllBytes());
        }
    }

    private static void calculate(HttpExchange exchange) throws IOException {
        if (!requireMethod(exchange, "POST")) {
            return;
        }
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !FORM_TYPE.equals(contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT))) {
            sendText(exchange, 415, "Envie os valores como formulário.");
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            exchange.getResponseHeaders().set("Connection", "close");
            sendText(exchange, 413, "Os dados da matriz excedem o tamanho permitido.");
            return;
        }

        String result;
        try {
            result = calculate(parseForm(new String(body, UTF_8)));
        } catch (SingularMatrixException exception) {
            sendText(exchange, 422, "Esta matriz não tem inversa.");
            return;
        } catch (ArithmeticException exception) {
            sendText(exchange, 422, "O resultado ultrapassa o intervalo numérico suportado.");
            return;
        } catch (InvalidInput exception) {
            sendText(exchange, 400, exception.getMessage());
            return;
        }
        sendText(exchange, 200, result);
    }

    private static Map<String, List<String>> parseForm(String body) {
        Map<String, List<String>> fields = new HashMap<>();
        try {
            for (String field : body.split("&", -1)) {
                String[] pair = field.split("=", 2);
                if (pair.length != 2) {
                    throw new InvalidInput("O formulário da matriz está incompleto.");
                }
                String name = URLDecoder.decode(pair[0], UTF_8);
                if (!FIELDS.contains(name)) {
                    throw new InvalidInput("O formulário contém um campo desconhecido.");
                }
                fields.computeIfAbsent(name, ignored -> new ArrayList<>()).add(URLDecoder.decode(pair[1], UTF_8));
            }
        } catch (IllegalArgumentException exception) {
            throw new InvalidInput("O formulário da matriz está malformado.");
        }
        return fields;
    }

    private static String calculate(Map<String, List<String>> fields) {
        String operation = single(fields, "operacao");
        int rows = dimension(fields, "linhas");
        int columns = dimension(fields, "colunas");
        List<String> cells = fields.getOrDefault("valor", List.of());
        if (cells.size() != rows * columns) {
            throw new InvalidInput("A quantidade de valores não corresponde às dimensões da matriz.");
        }
        if ((operation.equals("inversa") || operation.equals("determinante")) && rows != columns) {
            throw new InvalidInput("Esta operação exige uma matriz quadrada.");
        }

        double[][] values = new double[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                values[row][column] = cell(cells.get(row * columns + column), row, column);
            }
        }
        Matrix matrix = new Matrix(values);
        return switch (operation) {
            case "inversa" -> format(matrix.inverse());
            case "determinante" -> format(matrix.determinant());
            case "transpor" -> format(matrix.transpose());
            default -> throw new InvalidInput("Escolha uma operação válida.");
        };
    }

    private static String single(Map<String, List<String>> fields, String name) {
        List<String> values = fields.getOrDefault(name, List.of());
        if (values.size() != 1) {
            throw new InvalidInput("Informe uma vez cada dimensão e a operação.");
        }
        return values.get(0);
    }

    private static int dimension(Map<String, List<String>> fields, String name) {
        try {
            int value = Integer.parseInt(single(fields, name));
            if (value >= 1 && value <= MAX_DIMENSION) {
                return value;
            }
        } catch (NumberFormatException exception) {
            throw new InvalidInput("Informe dimensões inteiras entre 1 e " + MAX_DIMENSION + ".");
        }
        throw new InvalidInput("Informe dimensões inteiras entre 1 e " + MAX_DIMENSION + ".");
    }

    private static double cell(String input, int row, int column) {
        String value = input.strip();
        String position = "linha " + (row + 1) + ", coluna " + (column + 1) + ".";
        if (value.isEmpty()) {
            throw new InvalidInput("Preencha a célula na " + position);
        }
        if (DECIMAL.matcher(value).matches()) {
            double number = Double.parseDouble(value.replace(',', '.'));
            if (Double.isFinite(number)) {
                return number;
            }
        }
        throw new InvalidInput("Informe um número finito na " + position);
    }

    private static String format(Matrix matrix) {
        StringJoiner rows = new StringJoiner("\n");
        for (int row = 0; row < matrix.getRows(); row++) {
            StringJoiner columns = new StringJoiner("\t");
            for (int column = 0; column < matrix.getCols(); column++) {
                columns.add(format(matrix.get(row, column)));
            }
            rows.add(columns.toString());
        }
        return rows.toString();
    }

    private static String format(double number) {
        if (!Double.isFinite(number)) {
            throw new ArithmeticException("Resultado fora do intervalo de double.");
        }
        return Double.toString(number);
    }

    private static boolean requireMethod(HttpExchange exchange, String method) throws IOException {
        if (exchange.getRequestMethod().equals(method)) {
            return true;
        }
        exchange.getResponseHeaders().set("Allow", method);
        sendText(exchange, 405, "Método não permitido.");
        return false;
    }

    private static void sendText(HttpExchange exchange, int status, String content) throws IOException {
        send(exchange, status, TEXT, content.getBytes(UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] content) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, content.length);
        exchange.getResponseBody().write(content);
    }

    private static final class InvalidInput extends RuntimeException {
        private InvalidInput(String message) {
            super(message);
        }
    }
}
