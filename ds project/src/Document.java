public class Document {
    public final int id;
    public final String title;
    public final String content;
    public final String url;

    public Document(int id, String title, String content, String url) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.url = url;
    }
}