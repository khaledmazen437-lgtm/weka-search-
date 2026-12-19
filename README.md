# Weka — Mini Search Engine (Data Structures Project)

**Weka** is a lightweight, bilingual (Arabic & English) search engine built in Java using core data structures, with an embedded HTTP server and an interactive web UI.

---

## Features

- **Full-Text Search (Arabic & English):** Tokenizes text, filters English and Arabic stop words, and weights title matches (`3×`) higher than body content (`1×`).
- **Top-K Ranking:** Returns the top 5 most relevant documents per query using a **Min-Heap** (`PriorityQueue`).
- **Query Buffering:** Normalizes and processes incoming search queries through a **FIFO Queue** (`LinkedList`).
- **Search History Navigation:** Supports **Back** and **Forward** query navigation using **two Stacks** (`backStack`, `forwardStack`), visualized live in the UI's *History Inspector*.
- **Live Web Search Augmentation:** Optional web toggle (`web=true`) that fetches live snippets from **Wikipedia** (English & Arabic APIs) and **DuckDuckGo** and indexes them on the fly.
- **Document Indexing & Persistence:** Loads `.txt` documents from `documents/` at startup, lets users index new documents via the UI (`/api/add`), and persists newly added documents to disk on JVM shutdown.

---

## Data Structures Used

| Component | Data Structure | Role |
|---|---|---|
| `IndexManager` | `HashMap<String, LinkedList<Posting>>` & `HashMap<Integer, Document>` | Inverted index mapping tokens to posting lists `(docId, frequency)` |
| `TopResultsFilter` | `PriorityQueue<SearchResult>` (Min-Heap of size 5) | Efficiently selects and sorts the top 5 matching documents |
| `QueryQueue` | `Queue<String>` (`LinkedList`) | FIFO buffer for incoming search queries |
| `SearchHistory` | Two `Stack<String>` (`backStack`, `forwardStack`) | Undo/Redo style query history navigation |

---

## Project Structure

```text
ds project/
├── index.html                  # Single-page Web UI + History Inspector
├── documents/                  # Local .txt corpus (loaded at startup)
└── src/
    ├── WekaServer.java         # Embedded HttpServer (:9090) & REST endpoints
    ├── IndexManager.java       # Inverted index, tokenizer, web fetcher, file persistence
    ├── TopResultsFilter.java   # Top-5 Min-Heap ranking
    ├── QueryQueue.java         # FIFO query queue
    ├── SearchHistory.java      # Dual-stack Back/Forward navigation
    ├── Document.java           # Document model (id, title, content, url)
    ├── Posting.java            # Posting entry (docId, frequency)
    └── SearchResult.java       # Ranked search result model
```

---

## API Endpoints

| Endpoint | Method | Description |
|---|---|---|
| `/` | `GET` | Serves `index.html` |
| `/api/search?q=<query>&web=<true\|false>` | `GET` | Searches indexed docs (and optionally Wikipedia/DuckDuckGo) |
| `/api/back` | `GET` | Navigates to the previous query in `SearchHistory` |
| `/api/forward` | `GET` | Navigates to the next query in `SearchHistory` |
| `/api/add?title=<t>&content=<c>` | `GET` | Adds and indexes a new document in memory |

---

## How to Run

1. Open a terminal inside the `ds project` directory:
   ```bash
   cd "ds project"
   ```
2. Compile the Java source files:
   ```bash
   javac src/*.java
   ```
3. Start the server:
   ```bash
   java -cp src WekaServer
   ```
4. Open your browser at:
   ```
   http://localhost:9090
   ```
