<%@ page import="java.util.*" %>
<%@ page import="java.text.SimpleDateFormat" %>
<%@ page import="comp4321.SearchEngine" %>
<%@ page import="comp4321.SearchEngine.SearchResult" %>
<%!
    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
%>
<%
    String q = request.getParameter("q");

    List<SearchResult> results = Collections.emptyList();
    String error = null;
    int indexedPages = 0;
    int indexedWords = 0;
    double titleBoost = 0.0;

    SearchEngine statusEngine = null;
    try {
        statusEngine = new SearchEngine("spider_db", "stopwords.txt");
        indexedPages = statusEngine.getIndexedPageCount();
        indexedWords = statusEngine.getIndexedWordCount();
        titleBoost = statusEngine.getTitleBoostValue();
    } catch (Exception e) {
        if (error == null) error = e.getMessage();
    } finally {
        if (statusEngine != null) {
            try { statusEngine.close(); } catch (Exception ignored) {}
        }
    }

    if (q != null && !q.trim().isEmpty()) {
        SearchEngine engine = null;
        try {
            engine = new SearchEngine("spider_db", "stopwords.txt");
            results = engine.search(q.trim());
        } catch (Exception e) {
            error = e.getMessage();
        } finally {
            if (engine != null) {
                try { engine.close(); } catch (Exception ignored) {}
            }
        }
    }
    SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
    sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>COMP4321 Search Engine</title>
    <style>
        :root {
            --bg: #0b1020;
            --card: #121a2f;
            --muted: #9fb0d0;
            --text: #e9efff;
            --accent: #6aa6ff;
            --accent2: #75e6c3;
            --danger: #ff8d8d;
            --border: #263456;
        }
        * { box-sizing: border-box; }
        body {
            margin: 0;
            font-family: "Inter", "Segoe UI", Arial, sans-serif;
            background: radial-gradient(circle at top, #17203b 0%, var(--bg) 55%);
            color: var(--text);
        }
        .container {
            max-width: 1100px;
            margin: 32px auto;
            padding: 0 16px 40px 16px;
        }
        .card {
            background: linear-gradient(180deg, #121a2f, #0f1629);
            border: 1px solid var(--border);
            border-radius: 14px;
            box-shadow: 0 8px 24px rgba(0, 0, 0, 0.28);
            padding: 16px;
            margin-bottom: 14px;
        }
        .header h1 { margin: 0 0 8px 0; font-size: 27px; }
        .muted { color: var(--muted); }
        .chips { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px; }
        .chip {
            font-size: 12px;
            color: #d3e1ff;
            padding: 6px 10px;
            border-radius: 999px;
            border: 1px solid var(--border);
            background: rgba(106, 166, 255, 0.08);
        }
        .chip strong { color: white; }
        .actions { margin-top: 10px; display: flex; gap: 10px; flex-wrap: wrap; }
        .link-btn {
            display: inline-block;
            color: #d9e8ff;
            text-decoration: none;
            border: 1px solid var(--border);
            background: #162240;
            padding: 8px 12px;
            border-radius: 10px;
            font-size: 14px;
        }
        .search-row { display: flex; gap: 10px; flex-wrap: wrap; }
        .search-row input {
            flex: 1 1 720px;
            min-width: 260px;
            background: #091225;
            color: #eaf0ff;
            border: 1px solid var(--border);
            border-radius: 10px;
            padding: 12px;
            font-size: 15px;
        }
        .search-row button {
            border: none;
            background: linear-gradient(90deg, var(--accent), #7f86ff);
            color: white;
            font-weight: 600;
            border-radius: 10px;
            padding: 12px 18px;
            cursor: pointer;
        }
        .alert {
            background: rgba(255, 80, 80, 0.08);
            color: var(--danger);
            border: 1px solid rgba(255, 80, 80, 0.32);
            border-radius: 10px;
            padding: 10px 12px;
        }
        .result-card { border-left: 4px solid #4d82ff; }
        .result-top {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 10px;
        }
        .result-title a {
            font-size: 19px;
            color: #d6e6ff;
            text-decoration: none;
        }
        .score {
            white-space: nowrap;
            background: rgba(117, 230, 195, 0.1);
            border: 1px solid rgba(117, 230, 195, 0.35);
            color: var(--accent2);
            border-radius: 999px;
            padding: 6px 10px;
            font-size: 12px;
            font-weight: 600;
        }
        .url-line a { color: #89f0bf; word-break: break-all; text-decoration: none; }
        .meta { margin-top: 6px; color: var(--muted); font-size: 13px; }
        .section-title { margin-top: 12px; margin-bottom: 6px; font-weight: 600; color: #dce8ff; }
        .list-links { margin: 0; padding-left: 18px; }
        .list-links li { margin: 2px 0; }
        .list-links a { color: #bfd4ff; text-decoration: none; word-break: break-all; }
    </style>
</head>
<body>
<div class="container">
    <div class="card header">
        <h1>COMP4321 Search Engine</h1>
        <div class="muted">Vector Space Retrieval with phrase search, title boost, and posting inspector.</div>
        <div class="chips">
            <div class="chip">Indexed pages: <strong><%= indexedPages %></strong></div>
            <div class="chip">Indexed stems: <strong><%= indexedWords %></strong></div>
            <div class="chip">Title boost alpha: <strong><%= String.format(Locale.US, "%.2f", titleBoost) %></strong></div>
            <div class="chip">Top-K cap: <strong>50</strong></div>
        </div>
        <div class="actions">
            <a class="link-btn" href="inspector.jsp">Posting List Inspector</a>
        </div>
    </div>

    <div class="card">
        <form method="get" action="index.jsp">
            <div class="search-row">
                <input type="text" name="q" value="<%= esc(q) %>"
                       placeholder="Try: &quot;hong kong&quot; universities -research"/>
                <button type="submit">Search</button>
            </div>
            <div class="muted" style="margin-top:8px;">
                Use double quotes for exact phrase. Prefix with '-' to exclude a term.
            </div>
        </form>
    </div>

    <% if (error != null) { %>
        <div class="alert card">Error: <%= esc(error) %></div>
    <% } %>

    <% if (q != null) { %>
        <div class="card">Query: <strong><%= esc(q) %></strong> | Results: <strong><%= results.size() %></strong></div>
    <% } %>

    <% if (q == null || q.trim().isEmpty()) { %>
        <div class="card muted">
            Suggested demo queries: <code>hong kong</code>, <code>"hong kong" universities</code>, <code>"hong kong" universities -research</code>
        </div>
    <% } %>

    <% for (SearchResult r : results) { %>
        <div class="card result-card">
            <div class="result-top">
                <div class="result-title">
                    <a href="<%= esc(r.pageInfo.url) %>" target="_blank">
                        <%= esc(r.pageInfo.title == null || r.pageInfo.title.isEmpty() ? "(no title)" : r.pageInfo.title) %>
                    </a>
                </div>
                <div class="score">score: <%= String.format(Locale.US, "%.6f", r.score) %></div>
            </div>

            <div class="url-line" style="margin-top:6px;">
                <a href="<%= esc(r.pageInfo.url) %>" target="_blank"><%= esc(r.pageInfo.url) %></a>
            </div>
            <div class="meta"><%= sdf.format(new Date(r.pageInfo.lastModified)) %>, size: <%= r.pageInfo.size %></div>

            <div class="section-title">Top Stemmed Keywords (up to 5)</div>
            <div>
                <%
                    int kwCount = 0;
                    for (Map.Entry<String, Integer> e : r.topKeywords.entrySet()) {
                        if (kwCount > 0) out.print("; ");
                        out.print(esc(e.getKey()) + " " + e.getValue());
                        kwCount++;
                    }
                %>
            </div>

            <div class="section-title">Parent Links</div>
            <ul class="list-links">
                <%
                    if (r.parentLinks.isEmpty()) {
                        out.print("<li class=\"muted\">(none)</li>");
                    } else {
                        for (String parent : r.parentLinks) {
                            out.print("<li><a href=\"" + esc(parent) + "\" target=\"_blank\">" + esc(parent) + "</a></li>");
                        }
                    }
                %>
            </ul>

            <div class="section-title">Child Links</div>
            <ul class="list-links">
                <%
                    if (r.childLinks.isEmpty()) {
                        out.print("<li class=\"muted\">(none)</li>");
                    } else {
                        for (String child : r.childLinks) {
                            out.print("<li><a href=\"" + esc(child) + "\" target=\"_blank\">" + esc(child) + "</a></li>");
                        }
                    }
                %>
            </ul>
        </div>
    <% } %>
</div>
</body>
</html>
