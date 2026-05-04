package comp4321;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SearchEngine {
    private static final int MAX_RESULTS = 50;
    private static final double TITLE_BOOST = 2.5;
    private static final double PHRASE_BOOST = 1.5;

    private final Indexer indexer;
    private final StopStem stopStem;

    public SearchEngine(String dbPath, String stopWordsFile) throws IOException {
        this.indexer = new Indexer(dbPath);
        this.stopStem = new StopStem(stopWordsFile);
    }

    public List<SearchResult> search(String query) throws IOException {
        QueryParts queryParts = parseQuery(query);
        if (queryParts.terms.isEmpty() && queryParts.phrases.isEmpty()) {
            return Collections.emptyList();
        }

        int totalDocs = Math.max(1, indexer.getNumPages());
        Map<Integer, Double> scores = new HashMap<>();
        Map<Integer, Double> docNormSq = new HashMap<>();
        double queryNormSq = 0.0;

        for (Map.Entry<Integer, Integer> qTerm : queryParts.terms.entrySet()) {
            int wordId = qTerm.getKey();
            int qtf = qTerm.getValue();

            HashMap<Integer, Vector<Integer>> bodyPostings = indexer.getBodyPostings(wordId);
            HashMap<Integer, Vector<Integer>> titlePostings = indexer.getTitlePostings(wordId);
            int df = unionDocFrequency(bodyPostings, titlePostings);
            if (df == 0) continue;

            double idf = Math.log((double) totalDocs / df) / Math.log(2);
            double queryWeight = qtf * idf;
            queryNormSq += queryWeight * queryWeight;

            Set<Integer> docs = new HashSet<>();
            docs.addAll(bodyPostings.keySet());
            docs.addAll(titlePostings.keySet());

            for (int pageId : docs) {
                HashMap<Integer, Integer> bodyFwd = indexer.getBodyForwardIndex(pageId);
                HashMap<Integer, Integer> titleFwd = indexer.getTitleForwardIndex(pageId);

                int bodyTf = bodyFwd.getOrDefault(wordId, 0);
                int titleTf = titleFwd.getOrDefault(wordId, 0);
                int bodyMaxTf = getMaxTf(bodyFwd);
                int titleMaxTf = getMaxTf(titleFwd);

                double bodyWeight = bodyMaxTf > 0 ? ((double) bodyTf / bodyMaxTf) * idf : 0.0;
                double titleWeight = titleMaxTf > 0 ? ((double) titleTf / titleMaxTf) * idf * TITLE_BOOST : 0.0;
                double docWeight = bodyWeight + titleWeight;

                if (docWeight > 0) {
                    scores.put(pageId, scores.getOrDefault(pageId, 0.0) + (docWeight * queryWeight));
                    docNormSq.put(pageId, docNormSq.getOrDefault(pageId, 0.0) + (docWeight * docWeight));
                }
            }
        }

        for (List<Integer> phrase : queryParts.phrases) {
            if (phrase.isEmpty()) continue;
            applyPhraseBoost(phrase, scores, docNormSq, totalDocs);
        }

        double queryNorm = Math.sqrt(queryNormSq);
        List<SearchResult> results = new ArrayList<>();
        for (Map.Entry<Integer, Double> e : scores.entrySet()) {
            int pageId = e.getKey();
            if (shouldExclude(pageId, queryParts.excludedTerms)) {
                continue;
            }
            if (!matchesAllPhrases(pageId, queryParts.phrases)) {
                continue;
            }
            double denom = Math.sqrt(docNormSq.getOrDefault(pageId, 0.0)) * (queryNorm > 0 ? queryNorm : 1.0);
            double cosine = denom > 0 ? (e.getValue() / denom) : 0.0;
            if (cosine <= 0) continue;
            results.add(buildResult(pageId, cosine));
        }

        results.sort((a, b) -> Double.compare(b.score, a.score));
        if (results.size() > MAX_RESULTS) {
            return results.subList(0, MAX_RESULTS);
        }
        return results;
    }

    private SearchResult buildResult(int pageId, double score) throws IOException {
        PageInfo info = indexer.getPageInfo(pageId);
        Vector<String> parents = indexer.getParentLinks(pageId);
        Vector<String> children = indexer.getChildLinks(pageId);
        LinkedHashMap<String, Integer> topKeywords = getTopKeywords(pageId, 5);
        return new SearchResult(score, info, parents, children, topKeywords);
    }

    private LinkedHashMap<String, Integer> getTopKeywords(int pageId, int limit) throws IOException {
        HashMap<Integer, Integer> bodyFwd = indexer.getBodyForwardIndex(pageId);
        List<Map.Entry<Integer, Integer>> entries = new ArrayList<>(bodyFwd.entrySet());
        entries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        LinkedHashMap<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> e : entries) {
            if (result.size() >= limit) break;
            String word = indexer.getWord(e.getKey());
            if (word != null) {
                result.put(word, e.getValue());
            }
        }
        return result;
    }

    private void applyPhraseBoost(List<Integer> phrase, Map<Integer, Double> scores,
                                  Map<Integer, Double> docNormSq, int totalDocs) throws IOException {
        HashMap<Integer, Vector<Integer>> firstBodyPostings = indexer.getBodyPostings(phrase.get(0));
        HashMap<Integer, Vector<Integer>> firstTitlePostings = indexer.getTitlePostings(phrase.get(0));
        Set<Integer> candidateDocs = new HashSet<>();
        candidateDocs.addAll(firstBodyPostings.keySet());
        candidateDocs.addAll(firstTitlePostings.keySet());

        int df = 0;
        for (int pageId : candidateDocs) {
            boolean inBody = hasPhraseInBody(pageId, phrase);
            boolean inTitle = hasPhraseInTitle(pageId, phrase);
            if (!inBody && !inTitle) continue;
            df++;
        }

        if (df == 0) return;
        double phraseIdf = Math.log((double) totalDocs / df) / Math.log(2);

        for (int pageId : candidateDocs) {
            boolean inBody = hasPhraseInBody(pageId, phrase);
            boolean inTitle = hasPhraseInTitle(pageId, phrase);
            if (!inBody && !inTitle) continue;

            double phraseWeight = phraseIdf * PHRASE_BOOST;
            if (inTitle) phraseWeight *= TITLE_BOOST;

            scores.put(pageId, scores.getOrDefault(pageId, 0.0) + phraseWeight);
            docNormSq.put(pageId, docNormSq.getOrDefault(pageId, 0.0) + phraseWeight * phraseWeight);
        }
    }

    private boolean hasPhraseInBody(int pageId, List<Integer> phraseWordIds) throws IOException {
        return hasPhrase(pageId, phraseWordIds, true);
    }

    private boolean hasPhraseInTitle(int pageId, List<Integer> phraseWordIds) throws IOException {
        return hasPhrase(pageId, phraseWordIds, false);
    }

    private boolean hasPhrase(int pageId, List<Integer> phraseWordIds, boolean body) throws IOException {
        List<Set<Integer>> allPositions = new ArrayList<>();
        for (int wordId : phraseWordIds) {
            HashMap<Integer, Vector<Integer>> postings = body ? indexer.getBodyPostings(wordId) : indexer.getTitlePostings(wordId);
            Vector<Integer> positions = postings.get(pageId);
            if (positions == null || positions.isEmpty()) return false;
            allPositions.add(new HashSet<>(positions));
        }

        for (int startPos : allPositions.get(0)) {
            boolean match = true;
            for (int i = 1; i < allPositions.size(); i++) {
                if (!allPositions.get(i).contains(startPos + i)) {
                    match = false;
                    break;
                }
            }
            if (match) return true;
        }
        return false;
    }

    private int getMaxTf(HashMap<Integer, Integer> forward) {
        int max = 0;
        for (int tf : forward.values()) {
            if (tf > max) max = tf;
        }
        return max;
    }

    private int unionDocFrequency(HashMap<Integer, Vector<Integer>> body, HashMap<Integer, Vector<Integer>> title) {
        HashSet<Integer> docs = new HashSet<>();
        docs.addAll(body.keySet());
        docs.addAll(title.keySet());
        return docs.size();
    }

    private boolean shouldExclude(int pageId, Set<Integer> excludedTerms) throws IOException {
        if (excludedTerms == null || excludedTerms.isEmpty()) {
            return false;
        }
        HashMap<Integer, Integer> bodyFwd = indexer.getBodyForwardIndex(pageId);
        HashMap<Integer, Integer> titleFwd = indexer.getTitleForwardIndex(pageId);
        for (int wid : excludedTerms) {
            if (bodyFwd.containsKey(wid) || titleFwd.containsKey(wid)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesAllPhrases(int pageId, List<List<Integer>> phrases) throws IOException {
        if (phrases == null || phrases.isEmpty()) {
            return true;
        }
        for (List<Integer> phrase : phrases) {
            boolean found = hasPhraseInBody(pageId, phrase) || hasPhraseInTitle(pageId, phrase);
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private QueryParts parseQuery(String rawQuery) throws IOException {
        QueryParts parts = new QueryParts();
        if (rawQuery == null) return parts;

        Pattern phrasePattern = Pattern.compile("\"([^\"]+)\"");
        Matcher phraseMatcher = phrasePattern.matcher(rawQuery);
        StringBuilder noPhrase = new StringBuilder(rawQuery);

        while (phraseMatcher.find()) {
            String phraseText = phraseMatcher.group(1);
            List<Integer> phraseIds = tokenizeToWordIds(phraseText, false);
            if (!phraseIds.isEmpty()) {
                parts.phrases.add(phraseIds);
                for (int wid : phraseIds) {
                    parts.terms.put(wid, parts.terms.getOrDefault(wid, 0) + 1);
                }
            }
            for (int i = phraseMatcher.start(); i < phraseMatcher.end(); i++) {
                noPhrase.setCharAt(i, ' ');
            }
        }

        String[] residualTokens = noPhrase.toString().split("\\s+");
        for (String token : residualTokens) {
            if (token == null || token.trim().isEmpty()) continue;
            String t = token.trim();
            boolean excluded = t.startsWith("-");
            if (excluded && t.length() == 1) continue;
            if (excluded) t = t.substring(1);
            List<Integer> ids = tokenizeToWordIds(t, false);
            for (int wid : ids) {
                if (excluded) {
                    parts.excludedTerms.add(wid);
                } else {
                    parts.terms.put(wid, parts.terms.getOrDefault(wid, 0) + 1);
                }
            }
        }

        return parts;
    }

    private List<Integer> tokenizeToWordIds(String text, boolean createWordIdIfMissing) throws IOException {
        List<Integer> ids = new ArrayList<>();
        if (text == null || text.isEmpty()) return ids;
        String[] tokens = text.split("[^a-zA-Z0-9]+");
        for (String token : tokens) {
            if (token.isEmpty()) continue;
            String normalized = token.toLowerCase();
            if (stopStem.isStopWord(normalized)) continue;
            String stem = stopStem.stem(normalized);
            if (stem == null || stem.length() < 2) continue;
            int wid = createWordIdIfMissing ? indexer.getOrAddWordId(stem) : indexer.getWordId(stem);
            if (wid >= 0) {
                ids.add(wid);
            }
        }
        return ids;
    }

    public void close() throws IOException {
        indexer.close();
    }

    public int getIndexedPageCount() {
        return indexer.getNumPages();
    }

    public int getIndexedWordCount() {
        return indexer.getNumWords();
    }

    public double getTitleBoostValue() {
        return TITLE_BOOST;
    }

    public PostingInspectResult inspectStem(String rawInput) throws IOException {
        PostingInspectResult result = new PostingInspectResult();
        result.input = rawInput == null ? "" : rawInput.trim();
        if (result.input.isEmpty()) {
            result.message = "Please enter a word.";
            return result;
        }

        String normalized = result.input.toLowerCase();
        result.normalized = normalized;
        result.stem = normalized;
        if (stopStem.isStopWord(normalized)) {
            result.stopWord = true;
            result.message = "The term is a stop-word and is not indexed.";
            return result;
        }

        if (normalized.length() < 2) {
            result.message = "Term is too short.";
            return result;
        }

        // Inspector behavior is strict: input is treated as an exact stem key.
        int wordId = indexer.getWordId(normalized);
        if (wordId < 0) {
            result.message = "Stem not found in index.";
            return result;
        }

        HashMap<Integer, Vector<Integer>> bodyPostings = indexer.getBodyPostings(wordId);
        HashMap<Integer, Vector<Integer>> titlePostings = indexer.getTitlePostings(wordId);
        Set<Integer> docs = new HashSet<>();
        docs.addAll(bodyPostings.keySet());
        docs.addAll(titlePostings.keySet());

        List<Integer> sortedDocs = new ArrayList<>(docs);
        Collections.sort(sortedDocs);
        for (int pageId : sortedDocs) {
            PageInfo info = indexer.getPageInfo(pageId);
            PostingInspectResult.DocPosting posting = new PostingInspectResult.DocPosting();
            posting.pageId = pageId;
            posting.url = info != null ? info.url : "";
            posting.title = info != null ? info.title : "";
            posting.bodyTf = bodyPostings.containsKey(pageId) ? bodyPostings.get(pageId).size() : 0;
            posting.titleTf = titlePostings.containsKey(pageId) ? titlePostings.get(pageId).size() : 0;
            result.docs.add(posting);
        }
        result.bodyDf = bodyPostings.size();
        result.titleDf = titlePostings.size();
        result.found = !result.docs.isEmpty();
        if (!result.found) {
            result.message = "No postings found.";
        }
        return result;
    }

    public static class SearchResult {
        public final double score;
        public final PageInfo pageInfo;
        public final Vector<String> parentLinks;
        public final Vector<String> childLinks;
        public final LinkedHashMap<String, Integer> topKeywords;

        public SearchResult(double score, PageInfo pageInfo, Vector<String> parentLinks,
                            Vector<String> childLinks, LinkedHashMap<String, Integer> topKeywords) {
            this.score = score;
            this.pageInfo = pageInfo;
            this.parentLinks = parentLinks;
            this.childLinks = childLinks;
            this.topKeywords = topKeywords;
        }
    }

    public static class PostingInspectResult {
        public String input = "";
        public String normalized = "";
        public String stem = "";
        public boolean stopWord = false;
        public boolean found = false;
        public int bodyDf = 0;
        public int titleDf = 0;
        public String message = "";
        public List<DocPosting> docs = new ArrayList<>();

        public static class DocPosting {
            public int pageId;
            public String title;
            public String url;
            public int bodyTf;
            public int titleTf;
        }
    }

    private static class QueryParts {
        Map<Integer, Integer> terms = new HashMap<>();
        List<List<Integer>> phrases = new ArrayList<>();
        Set<Integer> excludedTerms = new HashSet<>();
    }
}
