import java.util.Stack;

public class SearchHistory {
    private final Stack<String> backStack = new Stack<>();
    private final Stack<String> forwardStack = new Stack<>();
    private String currentQuery = null;

    public void recordSearch(String query) {
        if (query == null || query.isBlank()) return;
        String clean = query.trim();
        if (currentQuery != null && !currentQuery.equalsIgnoreCase(clean)) {
            backStack.push(currentQuery);
        }
        currentQuery = clean;
        forwardStack.clear();
    }

    public String goBack() {
        if (backStack.isEmpty()) return null;
        forwardStack.push(currentQuery);
        return currentQuery = backStack.pop();
    }

    public String goForward() {
        if (forwardStack.isEmpty()) return null;
        backStack.push(currentQuery);
        return currentQuery = forwardStack.pop();
    }

    public String getCurrentQuery() { return currentQuery; }
    public boolean canGoBack() { return !backStack.isEmpty(); }
    public boolean canGoForward() { return !forwardStack.isEmpty(); }
}