import java.util.*;

public class TopResultsFilter {
    public List<SearchResult> getTop5(String query, Map<Integer, String> docTitles, Map<String, LinkedList<Posting>> invertedIndex) {
        if (query == null || query.isBlank()) return Collections.emptyList();

        Map<Integer, Integer> docScores = new HashMap<>();
        for (String w : IndexManager.tokenize(query)) {
            for (Posting p : invertedIndex.getOrDefault(w, new LinkedList<>())) {
                docScores.merge(p.docId, p.frequency, Integer::sum);
            }
        }

        PriorityQueue<SearchResult> minHeap = new PriorityQueue<>(Comparator.comparingInt(r -> r.score));
        docScores.forEach((docId, score) -> {
            if (score > 0) {
                minHeap.offer(new SearchResult(docId, docTitles.getOrDefault(docId, "Untitled"), score));
                if (minHeap.size() > 5) minHeap.poll();
            }
        });

        List<SearchResult> result = new ArrayList<>(minHeap);
        result.sort((a, b) -> Integer.compare(b.score, a.score));
        return result;
    }
}