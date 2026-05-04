package comp4321;

import org.htmlparser.beans.StringBean;
import org.htmlparser.beans.LinkBean;
import org.htmlparser.util.ParserException;
import org.htmlparser.Parser;
import org.htmlparser.NodeFilter;
import org.htmlparser.filters.NodeClassFilter;
import org.htmlparser.tags.TitleTag;
import org.htmlparser.util.NodeList;

import java.io.*;
import java.net.*;
import java.util.*;

public class Spider {

    private static final String SEED_URL =
            "https://hitcslj.github.io/TestPages/testpage.htm";
    private static final int DEFAULT_MAX_PAGES = 300;
    private static final String DB_PATH = "spider_db";

    private Indexer indexer;
    private StopStem stopStem;

    public Spider(String dbPath, String stopWordsFile) throws IOException {
        indexer = new Indexer(dbPath);
        stopStem = new StopStem(stopWordsFile);
    }

    public void crawl(String seedUrl, int maxPages) throws IOException {
        Queue<String> queue = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        int pagesProcessed = 0;

        queue.add(normalizeUrl(seedUrl));

        while (!queue.isEmpty() && pagesProcessed < maxPages) {
            String url = normalizeUrl(queue.poll());

            if (visited.contains(url)) continue;
            visited.add(url);

            boolean needFetch = true;
            if (indexer.hasPage(url)) {
                long storedMod = indexer.getStoredLastModified(url);
                long remoteMod = getRemoteLastModified(url);
                if (remoteMod > 0 && storedMod >= remoteMod) {
                    needFetch = false;
                    System.out.println("  Skipped (not modified): " + url);
                }
            }

            if (needFetch) {
                try {
                    System.out.println("[" + (pagesProcessed + 1) + "] Fetching: " + url);
                    fetchAndIndex(url);
                } catch (Exception e) {
                    System.err.println("  Error fetching " + url + ": " + e.getMessage());
                    continue;
                }
            }

            pagesProcessed++;

            int pageId = indexer.getPageId(url);
            if (pageId >= 0) {
                Vector<String> children = indexer.getChildLinks(pageId);
                for (String child : children) {
                    String nc = normalizeUrl(child);
                    if (!visited.contains(nc) && !queue.contains(nc)) {
                        queue.add(nc);
                    }
                }
            }

            indexer.commit();
        }

        buildParentLinks();
        indexer.commit();

        System.out.println("\nCrawling complete. Pages processed: " + pagesProcessed);
    }

    private void fetchAndIndex(String url) throws IOException, ParserException {
        long lastModified = 0;
        long contentLength = 0;
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            lastModified = conn.getLastModified();
            contentLength = conn.getContentLength();
            conn.disconnect();
        } catch (Exception e) {
            // use defaults
        }
        if (lastModified == 0) lastModified = System.currentTimeMillis();

        String title = extractTitle(url);

        StringBean sb = new StringBean();
        sb.setLinks(false);
        sb.setURL(url);
        String bodyText = sb.getStrings();
        if (bodyText == null) bodyText = "";

        if (contentLength <= 0) contentLength = bodyText.length();

        LinkBean lb = new LinkBean();
        lb.setURL(url);
        URL[] rawLinks = lb.getLinks();
        Vector<String> childLinks = new Vector<>();
        if (rawLinks != null) {
            for (URL link : rawLinks) {
                childLinks.add(link.toString());
            }
        }

        int pageId;
        if (indexer.hasPage(url)) {
            pageId = indexer.getPageId(url);
        } else {
            pageId = indexer.addPage(url);
        }

        indexer.setPageInfo(pageId, new PageInfo(title, url, lastModified, contentLength));

        IndexResult bodyResult = processText(bodyText);
        indexer.updateBodyIndex(pageId, bodyResult.wordFreqs, bodyResult.wordPositions);

        IndexResult titleResult = processText(title);
        indexer.updateTitleIndex(pageId, titleResult.wordFreqs, titleResult.wordPositions);

        indexer.setChildLinks(pageId, childLinks);
    }

    private String extractTitle(String url) {
        try {
            Parser parser = new Parser(url);
            parser.setEncoding(parser.getEncoding());
            NodeFilter filter = new NodeClassFilter(TitleTag.class);
            NodeList list = parser.parse(filter);
            if (list != null && list.size() > 0) {
                String t = list.elementAt(0).toPlainTextString().trim();
                if (!t.isEmpty()) return t;
            }
        } catch (Exception e) {
            // fall through
        }

        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder html = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) html.append(line).append(" ");
            reader.close();
            conn.disconnect();

            String h = html.toString();
            int s = h.toLowerCase().indexOf("<title>");
            int e = h.toLowerCase().indexOf("</title>");
            if (s >= 0 && e > s) {
                return h.substring(s + 7, e).trim();
            }
        } catch (Exception ex) {
            // ignore
        }

        return "";
    }

    private static class IndexResult {
        HashMap<Integer, Integer> wordFreqs;
        HashMap<Integer, Vector<Integer>> wordPositions;

        IndexResult() {
            wordFreqs = new HashMap<>();
            wordPositions = new HashMap<>();
        }
    }

    private IndexResult processText(String text) throws IOException {
        IndexResult result = new IndexResult();
        if (text == null || text.isEmpty()) return result;

        String[] tokens = text.split("[^a-zA-Z0-9]+");
        int position = 0;

        for (String token : tokens) {
            if (token.isEmpty()) continue;

            String lower = token.toLowerCase();
            int curPos = position;
            position++;

            if (stopStem.isStopWord(lower)) continue;

            String stem = stopStem.stem(lower);
            if (stem == null || stem.length() < 2) continue;

            int wordId = indexer.getOrAddWordId(stem);

            result.wordFreqs.put(wordId,
                    result.wordFreqs.getOrDefault(wordId, 0) + 1);

            result.wordPositions
                    .computeIfAbsent(wordId, k -> new Vector<>())
                    .add(curPos);
        }
        return result;
    }

    private void buildParentLinks() throws IOException {
        Vector<Integer> allIds = indexer.getAllPageIds();
        for (int parentId : allIds) {
            String parentUrl = indexer.getUrl(parentId);
            Vector<String> children = indexer.getChildLinks(parentId);
            for (String childUrl : children) {
                String nc = normalizeUrl(childUrl);
                if (indexer.hasPage(nc)) {
                    int childId = indexer.getPageId(nc);
                    indexer.addParentLink(childId, parentUrl);
                }
            }
        }
    }

    private long getRemoteLastModified(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            long lm = conn.getLastModified();
            conn.disconnect();
            return lm;
        } catch (Exception e) {
            return 0;
        }
    }

    private String normalizeUrl(String url) {
        if (url == null) return "";
        int hash = url.indexOf('#');
        if (hash >= 0) url = url.substring(0, hash);
        if (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }

    public static void main(String[] args) {
        try {
            String seedUrl = args.length > 0 ? args[0] : SEED_URL;
            int maxPages = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_MAX_PAGES;
            Spider spider = new Spider(DB_PATH, "stopwords.txt");
            spider.crawl(seedUrl, maxPages);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
