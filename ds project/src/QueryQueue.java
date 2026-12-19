import java.util.*;

public class QueryQueue {
    private final Queue<String> queue = new LinkedList<>();

    public void addQuery(String query) {
        if (query != null && !query.isBlank()) queue.offer(query.trim().toLowerCase());
    }

    public String nextQuery() { return queue.poll(); }
    public boolean isEmpty() { return queue.isEmpty(); }
}