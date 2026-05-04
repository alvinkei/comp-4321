<%@ page import="java.util.*" %>
<%@ page import="comp4321.SearchEngine" %>
<%@ page import="comp4321.SearchEngine.PostingInspectResult" %>
<%@ page import="comp4321.SearchEngine.PostingInspectResult.DocPosting" %>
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
    String term = request.getParameter("term");
    PostingInspectResult result = null;
    String error = null;
    if (term != null && !term.trim().isEmpty()) {
        SearchEngine engine = null;
        try {
            engine = new SearchEngine("spider_db", "stopwords.txt");
            result = engine.inspectStem(term.trim());
        } catch (Exception e) {
            error = e.getMessage();
        } finally {
            if (engine != null) {
                try { engine.close(); } catch (Exception ignored) {}
            }
        }
    }
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>Posting List Inspector</title>
    <style>
        :root {
            --bg: #0b1020;
            --card: #121a2f;
            --muted: #9fb0d0;
            --text: #e9efff;
            --border: #263456;
            --warn: #ffcc7a;
        }
        * { box-sizing: border-box; }
        body {
            margin: 0;
            font-family: "Inter", "Segoe UI", Arial, sans-serif;
            background: radial-gradient(circle at top, #17203b 0%, var(--bg) 55%);
            color: var(--text);
        }
        .container { max-width: 1100px; margin: 32px auto; padding: 0 16px 40px 16px; }
        .card {
            background: linear-gradient(180deg, #121a2f, #0f1629);
            border: 1px solid var(--border);
            border-radius: 14px;
            box-shadow: 0 8px 24px rgba(0, 0, 0, 0.28);
            padding: 16px;
            margin-bottom: 14px;
        }
        .muted { color: var(--muted); }
        .search-row { display: flex; gap: 10px; }
        .search-row input {
            flex: 1;
            background: #091225;
            color: #eaf0ff;
            border: 1px solid var(--border);
            border-radius: 10px;
            padding: 12px;
            font-size: 15px;
        }
        .search-row button {
            border: none;
            background: linear-gradient(90deg, #6aa6ff, #7f86ff);
            color: white;
            font-weight: 600;
            border-radius: 10px;
            padding: 12px 18px;
            cursor: pointer;
        }
        table { width: 100%; border-collapse: collapse; margin-top: 10px; }
        th, td { border-bottom: 1px solid var(--border); text-align: left; padding: 8px; font-size: 14px; }
        th { color: #cfe0ff; font-weight: 600; }
        a { color: #bfd4ff; text-decoration: none; word-break: break-all; }
        .warn { color: var(--warn); }
        .error { color: #ff9f9f; }
    </style>
</head>
<body>
<div class="container">
    <div class="card">
        <h2 style="margin:0 0 8px 0;">Posting List Inspector</h2>
        <div class="muted">
            Enter a stem term. The inspector performs exact stem lookup and shows body/title postings with term frequencies.
        </div>
        <div style="margin-top: 8px;">
            <a href="index.jsp">Back to Search</a>
        </div>
    </div>

    <div class="card">
        <form method="get" action="inspector.jsp">
            <div class="search-row">
                <input type="text" name="term" value="<%= esc(term) %>" placeholder="Try: run, running, the, of, a"/>
                <button type="submit">Inspect</button>
            </div>
        </form>
    </div>

    <% if (error != null) { %>
        <div class="card error">Error: <%= esc(error) %></div>
    <% } %>

    <% if (result != null) { %>
        <div class="card">
            <div>Input: <strong><%= esc(result.input) %></strong></div>
            <div>Normalized: <strong><%= esc(result.normalized) %></strong></div>
            <div>Stem: <strong><%= esc(result.stem) %></strong></div>
            <div>Body DF: <strong><%= result.bodyDf %></strong> | Title DF: <strong><%= result.titleDf %></strong></div>
            <% if (result.stopWord) { %>
                <div class="warn" style="margin-top:6px;">This term is a stop-word and should be absent from postings.</div>
            <% } %>
            <% if (!result.found && result.message != null && !result.message.isEmpty()) { %>
                <div class="muted" style="margin-top:6px;"><%= esc(result.message) %></div>
            <% } %>
        </div>

        <% if (result.found) { %>
            <div class="card">
                <table>
                    <thead>
                    <tr>
                        <th>Page ID</th>
                        <th>Title</th>
                        <th>URL</th>
                        <th>Body TF</th>
                        <th>Title TF</th>
                    </tr>
                    </thead>
                    <tbody>
                    <% for (DocPosting p : result.docs) { %>
                        <tr>
                            <td><%= p.pageId %></td>
                            <td><%= esc(p.title == null || p.title.isEmpty() ? "(no title)" : p.title) %></td>
                            <td><a href="<%= esc(p.url) %>" target="_blank"><%= esc(p.url) %></a></td>
                            <td><%= p.bodyTf %></td>
                            <td><%= p.titleTf %></td>
                        </tr>
                    <% } %>
                    </tbody>
                </table>
            </div>
        <% } %>
    <% } %>
</div>
</body>
</html>
