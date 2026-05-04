package comp4321;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class TestProgram {

    private static final String DB_PATH = "spider_db";

    public static void main(String[] args) {
        try {
            Indexer indexer = new Indexer(DB_PATH);
            PrintWriter out = new PrintWriter(new FileWriter("spider_result.txt"));

            Vector<Integer> pageIds = indexer.getAllPageIds();
            SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("GMT"));

            for (int idx = 0; idx < pageIds.size(); idx++) {
                int pageId = pageIds.get(idx);
                PageInfo info = indexer.getPageInfo(pageId);
                if (info == null) continue;

                out.println(info.title.isEmpty() ? "(no title)" : info.title);
                out.println(info.url);

                String dateStr = sdf.format(new Date(info.lastModified));
                out.println("last-modified date: " + dateStr + ", size: " + info.size);

                HashMap<Integer, Integer> bodyFwd = indexer.getBodyForwardIndex(pageId);
                List<Map.Entry<Integer, Integer>> sorted = new ArrayList<>(bodyFwd.entrySet());
                sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

                StringBuilder kwLine = new StringBuilder();
                int count = 0;
                for (Map.Entry<Integer, Integer> entry : sorted) {
                    if (count >= 10) break;
                    String word = indexer.getWord(entry.getKey());
                    if (word == null) continue;
                    if (count > 0) kwLine.append("; ");
                    kwLine.append(word).append(" ").append(entry.getValue());
                    count++;
                }
                out.println(kwLine.toString());

                Vector<String> children = indexer.getChildLinks(pageId);
                for (int j = 0; j < Math.min(10, children.size()); j++) {
                    out.println(children.get(j));
                }

                if (idx < pageIds.size() - 1) {
                    out.println("-------------------------------------------------------------------------------------------");
                }
            }

            out.close();
            indexer.close();

            System.out.println("spider_result.txt generated successfully (" + pageIds.size() + " pages).");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}