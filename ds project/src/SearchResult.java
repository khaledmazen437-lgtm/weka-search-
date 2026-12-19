public class SearchResult {
    public final int docId;
    public final String title;
    public final int score;

    public SearchResult(int docId, String title, int score) {
        this.docId = docId;
        this.title = title;
        this.score = score;
    }

    @Override
    public String toString() 
    {
        return "Doc#" + docId + " (" + title + ") - Score: " + score;
    }
}