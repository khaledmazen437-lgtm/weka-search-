public class Posting {
    public final int docId;
    public int frequency;

    public Posting(int docId, int frequency) {
        this.docId = docId;
        this.frequency = frequency;
    }
}