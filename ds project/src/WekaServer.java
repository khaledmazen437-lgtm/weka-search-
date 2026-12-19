import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

public class WekaServer {
    private final IndexManager indexManager = new IndexManager();
    private final QueryQueue queryQueue = new QueryQueue();
    private final TopResultsFilter filter = new TopResultsFilter();
    private final SearchHistory history = new SearchHistory();

    public WekaServer() { indexManager.loadDocumentsFromFolder(); }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", ex -> {
            Path p = Files.exists(Path.of("index.html")) ? Path.of("index.html") : Path.of("src", "index.html");
            if (!Files.exists(p)) {
                send(ex, 404, "text/plain; charset=UTF-8", ("Error: index.html not found").getBytes(StandardCharsets.UTF_8));
                return;
            }
            send(ex, 200, "text/html; charset=UTF-8", Files.readAllBytes(p));
        });

        server.createContext("/api/search", ex -> {
            var params = parseParams(ex.getRequestURI().getRawQuery());
            queryQueue.addQuery(params.getOrDefault("q", ""));
            String current = queryQueue.nextQuery();
            if (current != null) {
                history.recordSearch(current);
                if ("true".equalsIgnoreCase(params.getOrDefault("web", "true"))) indexManager.fetchSmartWebResults(current);
            }
            sendJson(ex, current);
        });

        server.createContext("/api/back", ex -> sendJson(ex, history.goBack()));
        server.createContext("/api/forward", ex -> sendJson(ex, history.goForward()));

        server.createContext("/api/add", ex -> {
            var params = parseParams(ex.getRequestURI().getRawQuery());
            indexManager.addDocument(params.getOrDefault("title", "Untitled"), params.getOrDefault("content", ""));
            send(ex, 200, "application/json; charset=UTF-8", "{\"status\":\"ok\"}".getBytes(StandardCharsets.UTF_8));
        });

        server.start();
        System.out.println("Weka Search Engine is running at: http://localhost:" + port);
    }

    private void sendJson(HttpExchange ex, String query) throws IOException {
        var results = (query != null) ? filter.getTop5(query, indexManager.getDocTitles(), indexManager.getInvertedIndex()) : List.<SearchResult>of();
        String items = results.stream().map(r -> String.format(
                "{\"docId\":%d,\"title\":\"%s\",\"url\":\"%s\",\"score\":%d,\"snippet\":\"%s\"}",
                r.docId, esc(r.title), esc(indexManager.getDocUrl(r.docId)), r.score, esc(indexManager.getDocContent(r.docId))
        )).collect(Collectors.joining(","));

        String json = String.format("{\"query\":%s,\"canBack\":%b,\"canForward\":%b,\"results\":[%s]}",
                query == null ? "null" : "\"" + esc(query) + "\"", history.canGoBack(), history.canGoForward(), items);
        send(ex, 200, "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private void send(HttpExchange ex, int code, String type, byte[] data) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, data.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(data); }
    }

    private Map<String, String> parseParams(String raw) {
        if (raw == null || raw.isEmpty()) return Map.of();
        Map<String, String> map = new HashMap<>();
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return map;
    }

    private String esc(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", ""); }

    public static void main(String[] args) throws IOException {
        WekaServer weka = new WekaServer();
        Runtime.getRuntime().addShutdownHook(new Thread(weka.indexManager::saveAllNewDocumentsToFiles));
        weka.start(9090);
    }
}