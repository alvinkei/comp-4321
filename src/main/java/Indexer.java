package comp4321;

import jdbm.RecordManager;
import jdbm.RecordManagerFactory;
import jdbm.htree.HTree;
import jdbm.helper.FastIterator;

import java.io.IOException;
import java.util.*;

public class Indexer {
    private RecordManager recman;

    private HTree urlToPageId;
    private HTree pageIdToUrl;
    private HTree wordToWordId;
    private HTree wordIdToWord;
    private HTree pageInfo;
    private HTree bodyInvIndex;
    private HTree titleInvIndex;
    private HTree bodyForwardIdx;
    private HTree titleForwardIdx;
    private HTree childLinksTable;
    private HTree parentLinksTable;
    private HTree metaData;

    private int nextPageId;
    private int nextWordId;

    public Indexer(String dbPath) throws IOException {
        recman = RecordManagerFactory.createRecordManager(dbPath);

        urlToPageId      = loadOrCreate("urlToPageId");
        pageIdToUrl      = loadOrCreate("pageIdToUrl");
        wordToWordId     = loadOrCreate("wordToWordId");
        wordIdToWord     = loadOrCreate("wordIdToWord");
        pageInfo         = loadOrCreate("pageInfo");
        bodyInvIndex     = loadOrCreate("bodyInvIndex");
        titleInvIndex    = loadOrCreate("titleInvIndex");
        bodyForwardIdx   = loadOrCreate("bodyForwardIdx");
        titleForwardIdx  = loadOrCreate("titleForwardIdx");
        childLinksTable  = loadOrCreate("childLinksTable");
        parentLinksTable = loadOrCreate("parentLinksTable");
        metaData         = loadOrCreate("metaData");

        Integer npid = (Integer) metaData.get("nextPageId");
        Integer nwid = (Integer) metaData.get("nextWordId");
        nextPageId = (npid != null) ? npid : 0;
        nextWordId = (nwid != null) ? nwid : 0;
    }

    private HTree loadOrCreate(String name) throws IOException {
        long recid = recman.getNamedObject(name);
        if (recid != 0) {
            return HTree.load(recman, recid);
        } else {
            HTree tree = HTree.createInstance(recman);
            recman.setNamedObject(name, tree.getRecid());
            return tree;
        }
    }

    public boolean hasPage(String url) throws IOException {
        return urlToPageId.get(url) != null;
    }

    public int getPageId(String url) throws IOException {
        Integer id = (Integer) urlToPageId.get(url);
        return (id != null) ? id : -1;
    }

    public String getUrl(int pageId) throws IOException {
        return (String) pageIdToUrl.get(pageId);
    }

    public int addPage(String url) throws IOException {
        Integer existing = (Integer) urlToPageId.get(url);
        if (existing != null) return existing;

        int id = nextPageId++;
        urlToPageId.put(url, id);
        pageIdToUrl.put(id, url);
        metaData.put("nextPageId", nextPageId);
        return id;
    }

    public int getOrAddWordId(String word) throws IOException {
        Integer existing = (Integer) wordToWordId.get(word);
        if (existing != null) return existing;

        int id = nextWordId++;
        wordToWordId.put(word, id);
        wordIdToWord.put(id, word);
        metaData.put("nextWordId", nextWordId);
        return id;
    }

    public int getWordId(String word) throws IOException {
        Integer id = (Integer) wordToWordId.get(word);
        return (id != null) ? id : -1;
    }

    public String getWord(int wordId) throws IOException {
        return (String) wordIdToWord.get(wordId);
    }

    public void setPageInfo(int pageId, PageInfo info) throws IOException {
        pageInfo.put(pageId, info);
    }

    public PageInfo getPageInfo(int pageId) throws IOException {
        return (PageInfo) pageInfo.get(pageId);
    }

    public long getStoredLastModified(String url) throws IOException {
        Integer pid = (Integer) urlToPageId.get(url);
        if (pid == null) return -1;
        PageInfo info = (PageInfo) pageInfo.get(pid);
        if (info == null) return -1;
        return info.lastModified;
    }

    @SuppressWarnings("unchecked")
    public void updateBodyIndex(int pageId,
                                HashMap<Integer, Integer> wordFreqs,
                                HashMap<Integer, Vector<Integer>> wordPositions) throws IOException {
        HashMap<Integer, Integer> oldFwd = (HashMap<Integer, Integer>) bodyForwardIdx.get(pageId);
        if (oldFwd != null) {
            for (Integer wid : oldFwd.keySet()) {
                HashMap<Integer, Vector<Integer>> postings =
                        (HashMap<Integer, Vector<Integer>>) bodyInvIndex.get(wid);
                if (postings != null) {
                    postings.remove(pageId);
                    if (postings.isEmpty()) {
                        bodyInvIndex.remove(wid);
                    } else {
                        bodyInvIndex.put(wid, postings);
                    }
                }
            }
        }

        for (Map.Entry<Integer, Integer> entry : wordFreqs.entrySet()) {
            int wid = entry.getKey();
            HashMap<Integer, Vector<Integer>> postings =
                    (HashMap<Integer, Vector<Integer>>) bodyInvIndex.get(wid);
            if (postings == null) postings = new HashMap<>();
            postings.put(pageId, wordPositions.getOrDefault(wid, new Vector<>()));
            bodyInvIndex.put(wid, postings);
        }

        bodyForwardIdx.put(pageId, wordFreqs);
    }

    @SuppressWarnings("unchecked")
    public void updateTitleIndex(int pageId,
                                 HashMap<Integer, Integer> wordFreqs,
                                 HashMap<Integer, Vector<Integer>> wordPositions) throws IOException {
        HashMap<Integer, Integer> oldFwd = (HashMap<Integer, Integer>) titleForwardIdx.get(pageId);
        if (oldFwd != null) {
            for (Integer wid : oldFwd.keySet()) {
                HashMap<Integer, Vector<Integer>> postings =
                        (HashMap<Integer, Vector<Integer>>) titleInvIndex.get(wid);
                if (postings != null) {
                    postings.remove(pageId);
                    if (postings.isEmpty()) {
                        titleInvIndex.remove(wid);
                    } else {
                        titleInvIndex.put(wid, postings);
                    }
                }
            }
        }

        for (Map.Entry<Integer, Integer> entry : wordFreqs.entrySet()) {
            int wid = entry.getKey();
            HashMap<Integer, Vector<Integer>> postings =
                    (HashMap<Integer, Vector<Integer>>) titleInvIndex.get(wid);
            if (postings == null) postings = new HashMap<>();
            postings.put(pageId, wordPositions.getOrDefault(wid, new Vector<>()));
            titleInvIndex.put(wid, postings);
        }

        titleForwardIdx.put(pageId, wordFreqs);
    }

    public void setChildLinks(int pageId, Vector<String> childUrls) throws IOException {
        childLinksTable.put(pageId, childUrls);
    }

    @SuppressWarnings("unchecked")
    public Vector<String> getChildLinks(int pageId) throws IOException {
        Vector<String> v = (Vector<String>) childLinksTable.get(pageId);
        return (v != null) ? v : new Vector<>();
    }

    @SuppressWarnings("unchecked")
    public void addParentLink(int childPageId, String parentUrl) throws IOException {
        Vector<String> parents = (Vector<String>) parentLinksTable.get(childPageId);
        if (parents == null) parents = new Vector<>();
        if (!parents.contains(parentUrl)) {
            parents.add(parentUrl);
        }
        parentLinksTable.put(childPageId, parents);
    }

    @SuppressWarnings("unchecked")
    public Vector<String> getParentLinks(int pageId) throws IOException {
        Vector<String> v = (Vector<String>) parentLinksTable.get(pageId);
        return (v != null) ? v : new Vector<>();
    }

    @SuppressWarnings("unchecked")
    public HashMap<Integer, Integer> getBodyForwardIndex(int pageId) throws IOException {
        HashMap<Integer, Integer> fwd = (HashMap<Integer, Integer>) bodyForwardIdx.get(pageId);
        return (fwd != null) ? fwd : new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    public HashMap<Integer, Integer> getTitleForwardIndex(int pageId) throws IOException {
        HashMap<Integer, Integer> fwd = (HashMap<Integer, Integer>) titleForwardIdx.get(pageId);
        return (fwd != null) ? fwd : new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    public HashMap<Integer, Vector<Integer>> getBodyPostings(int wordId) throws IOException {
        HashMap<Integer, Vector<Integer>> postings =
                (HashMap<Integer, Vector<Integer>>) bodyInvIndex.get(wordId);
        return (postings != null) ? postings : new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    public HashMap<Integer, Vector<Integer>> getTitlePostings(int wordId) throws IOException {
        HashMap<Integer, Vector<Integer>> postings =
                (HashMap<Integer, Vector<Integer>>) titleInvIndex.get(wordId);
        return (postings != null) ? postings : new HashMap<>();
    }

    public Vector<Integer> getAllPageIds() throws IOException {
        Vector<Integer> ids = new Vector<>();
        FastIterator iter = pageIdToUrl.keys();
        Integer key;
        while ((key = (Integer) iter.next()) != null) {
            ids.add(key);
        }
        Collections.sort(ids);
        return ids;
    }

    public int getNumPages() {
        return nextPageId;
    }

    public int getNumWords() {
        return nextWordId;
    }

    public void commit() throws IOException {
        recman.commit();
    }

    public void close() throws IOException {
        recman.commit();
        recman.close();
    }
}