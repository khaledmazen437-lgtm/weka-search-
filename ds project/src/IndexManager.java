import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

public class IndexManager {
    private final Map<Integer, Document> documents = new HashMap<>();
    private final Map<String, LinkedList<Posting>> invertedIndex = new HashMap<>();
    private final List<Document> newlyAddedDocs = new ArrayList<>();
    private final Set<String> indexedTitlesLower = new HashSet<>();
    private final String folderPath = "documents";
    private int nextDocId = 1;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "is", "are", "was", "were", "in", "on", "at", "to", "for", "of", "and", "a", "an", "how", "what", "why",
            "في", "من", "على", "إلى", "عن", "مع", "هذا", "هذه", "ما", "هو", "هي", "كيف", "لماذا", "أن", "إن"
    );

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public void loadDocumentsFromFolder() {
        File folder = new File(folderPath);
        if (!folder.exists()) {
            folder.mkdirs();
            createSampleFiles();
        }
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".txt"));
        if (files == null) return;

        for (File file : files) {
            try {
                String raw = Files.readString(file.toPath());
                String url = "#", content = raw;
                int nl = raw.indexOf('\n');
                if (raw.startsWith("URL: ") && nl != -1) {
                    url = raw.substring(5, nl).trim();
                    content = raw.substring(nl + 1).trim();
                }
                indexInMemory(new Document(nextDocId++, file.getName().replace(".txt", "").replace("_", " "), content, url));
            } catch (IOException e) {
                System.err.println("Error reading: " + file.getName());
            }
        }
        System.out.println("Loaded " + documents.size() + " documents.");
    }

    public synchronized void addDocument(String title, String content) {
        addDocument(title, content, "#");
    }

    public synchronized void addDocument(String title, String content, String url) {
        if (title == null || title.isBlank() || content == null || content.isBlank()) return;
        if (!indexedTitlesLower.add(title.toLowerCase().trim())) return;
        Document doc = new Document(nextDocId++, title.trim(), content.trim(), url);
        indexInMemory(doc);
        newlyAddedDocs.add(doc);
    }

    public void fetchSmartWebResults(String query) {
        if (query == null || query.isBlank()) return;
        fetchFromWikipedia(query);
        fetchFromDuckDuckGo(query);
    }

    private void fetchFromWikipedia(String query) {
        try {
            String lang = query.matches(".*[\\u0600-\\u06FF]+.*") ? "ar" : "en";
            String url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&list=search&srsearch="
                    + URLEncoder.encode(query.trim(), StandardCharsets.UTF_8) + "&srlimit=5&format=json";
            HttpResponse<String> res = sendGet(url, "WekaSearchEngine/2.0");
            if (res.statusCode() != 200) return;

            Matcher m = Pattern.compile("\"title\":\"(.*?)\".*?\"snippet\":\"(.*?)\"").matcher(res.body());
            while (m.find()) {
                String title = unescapeJson(m.group(1));
                String snippet = unescapeJson(m.group(2)).replaceAll("<[^>]*>|&quot;|&amp;", " ");
                String articleUrl = "https://" + lang + ".wikipedia.org/wiki/" + URLEncoder.encode(title.replace(" ", "_"), StandardCharsets.UTF_8);
                addDocument(title, snippet, articleUrl);
            }
        } catch (Exception ignored) {}
    }

    private void fetchFromDuckDuckGo(String query) {
        try {
            String url = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(query.trim(), StandardCharsets.UTF_8);
            HttpResponse<String> res = sendGet(url, "Mozilla/5.0");
            if (res.statusCode() != 200) return;

            Matcher linkM = Pattern.compile("<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", Pattern.DOTALL).matcher(res.body());
            Matcher snipM = Pattern.compile("<a[^>]*class=\"result__snippet\"[^>]*>(.*?)</a>", Pattern.DOTALL).matcher(res.body());
            int count = 0;
            while (linkM.find() && count < 5) {
                String rawUrl = linkM.group(1);
                String title = linkM.group(2).replaceAll("<[^>]*>", "").trim();
                String snippet = snipM.find() ? snipM.group(1).replaceAll("<[^>]*>", "").trim() : title;
                if (rawUrl.contains("uddg=")) {
                    int idx = rawUrl.indexOf("uddg=") + 5, end = rawUrl.indexOf('&', idx);
                    rawUrl = URLDecoder.decode(end == -1 ? rawUrl.substring(idx) : rawUrl.substring(idx, end), StandardCharsets.UTF_8);
                } else if (rawUrl.startsWith("//")) rawUrl = "https:" + rawUrl;

                if (!title.isBlank() && rawUrl.startsWith("http")) {
                    addDocument(title, snippet, rawUrl);
                    count++;
                }
            }
        } catch (Exception ignored) {}
    }

    private HttpResponse<String> sendGet(String url, String agent) throws Exception {
        return httpClient.send(HttpRequest.newBuilder().uri(URI.create(url)).header("User-Agent", agent).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private String unescapeJson(String text) {
        return Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(text)
                .replaceAll(m -> String.valueOf((char) Integer.parseInt(m.group(1), 16)))
                .replace("\\\"", "\"").replace("\\\\", "\\");
    }

    public void saveAllNewDocumentsToFiles() {
        if (newlyAddedDocs.isEmpty()) return;
        new File(folderPath).mkdirs();
        for (Document doc : newlyAddedDocs) {
            try {
                String safeName = doc.title.replaceAll("[^\\p{L}\\p{N}_-]", "_") + ".txt";
                Files.writeString(Path.of(folderPath, safeName), "URL: " + doc.url + "\n" + doc.content);
            } catch (IOException ignored) {}
        }
        System.out.println("Saved " + newlyAddedDocs.size() + " new documents.");
        newlyAddedDocs.clear();
    }

    private void indexInMemory(Document doc) {
        documents.put(doc.id, doc);
        Map<String, Integer> freq = new HashMap<>();
        tokenize(doc.content).forEach(w -> freq.merge(w, 1, Integer::sum));
        tokenize(doc.title).forEach(w -> freq.merge(w, 3, Integer::sum));
        freq.forEach((word, count) -> invertedIndex.computeIfAbsent(word, k -> new LinkedList<>()).add(new Posting(doc.id, count)));
    }

    public static List<String> tokenize(String text) {
        String[] raw = text.toLowerCase().replaceAll("[^\\p{L}\\p{N}\\s]", "").split("\\s+");
        List<String> clean = Arrays.stream(raw).filter(w -> !w.isEmpty() && !STOP_WORDS.contains(w)).toList();
        return clean.isEmpty() ? Arrays.stream(raw).filter(w -> !w.isEmpty()).toList() : clean;
    }

    private void createSampleFiles() {
        try {
            Files.writeString(Path.of(folderPath, "Java_Basics.txt"), "URL: https://docs.oracle.com/javase/tutorial/\nJava is an object oriented programming language.");
            Files.writeString(Path.of(folderPath, "Data_Structures.txt"), "URL: https://en.wikipedia.org/wiki/Data_structure\nHash tables, stacks, queues, linked lists, and heaps.");
        } catch (IOException ignored) {}
    }

    public Map<String, LinkedList<Posting>> getInvertedIndex() { return invertedIndex; }
    public Map<Integer, String> getDocTitles() {
        Map<Integer, String> titles = new HashMap<>();
        documents.values().forEach(d -> titles.put(d.id, d.title));
        return titles;
    }
    public String getDocContent(int docId) { return documents.containsKey(docId) ? documents.get(docId).content : ""; }
    public String getDocUrl(int docId) { return documents.containsKey(docId) ? documents.get(docId).url : "#"; }
}