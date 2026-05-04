# COMP4321 TA3 One-Page Demo Sheet

## 1) Quick Setup Before TA Arrives

```bash
cd "/Users/alvinkei/Downloads/Phase1 2/comp4321-phase1/comp4321-phase1"
mvn tomcat7:run
```

Open:
- `http://localhost:8080/index.jsp`
- `http://localhost:8080/inspector.jsp` (only if TA asks indexing/stemming proof)

---

## 2) Valid Set (Bring This in Writing)

Top-5 titles below are filled from the current local index run.

1. **Single keyword**
   - Query: `university`
   - Expected top-5:
     1) Missing in Action 2: The Beginning / Missing in Action 3: Braddock (1985)
     2) Dragonheart (1996)
     3) UG
     4) Airplane II: The Sequel (1982)
     5) Invader Zim (2004)

2. **Multi-keyword**
   - Query: `hong kong universities`
   - Expected top-5:
     1) Dragonheart (1996)
     2) UG
     3) Cannibal Women in the Avocado Jungle of Death (1988)
     4) Missing in Action 2: The Beginning / Missing in Action 3: Braddock (1985)
     5) Airplane II: The Sequel (1982)

3. **Phrase query**
   - Query: `"hong kong"`
   - Expected top-5:
     1) Sex and the Beauties (2003)
     2) The Tricky Master (2000)
     3) Taking Lives (2004)
     4) X2: X-Men United (2003)
     5) Dinner Rush (2001)

4. **Zero results**
   - Query: `qwertyuiopnotfound`
   - Expected: no results

5. **Title boost demonstration**
   - Query: `movie index page`
   - Expected top-5:
     1) Movie Index Page
     2) Test page
     3) PG
     4) Led Zeppelin: The Song Remains the Same (1976)
     5) Pitcher and the Pin-Up (2004)
   - Note: title matches are boosted by alpha.

---

## 3) Live Walkthrough Script (2-3 minutes)

1. Enter `university` (single keyword).
2. Enter `hong kong universities` (multi-keyword).
3. Enter `"hong kong"` (exact phrase query).
4. Enter `the of a` (all stop-words): show no crash.
5. Enter `qwertyuiopnotfound`: show no crash, zero results.
6. Enter `book` then `books`: explain same stem, similar result set.

Say while showing one result card:
- "Each result shows score, clickable title, clickable URL, last-modified date and size, top 5 stemmed keywords with frequencies, parent links, and child links."

---

## 4) Ranking Math (What to Say)

"We use vector-space ranking with tf-idf and cosine similarity."

- `idf(t) = log2(N / df_t)`
- Body weight:
  - `w_body(d,t) = (tf_body(d,t) / max_tf_body(d)) * idf(t)`
- Title weight:
  - `w_title(d,t) = alpha * (tf_title(d,t) / max_tf_title(d)) * idf(t)`
- Combined document term weight:
  - `w(d,t) = w_body(d,t) + w_title(d,t)`
- Query weight:
  - `w(q,t) = tf_q(t) * idf(t)`
- Score:
  - `cosine(d,q) = dot(w_d, w_q) / (||w_d|| * ||w_q||)`
- Return top K where `K <= 50`.

**Title boost value used:** `alpha = 2.5`

---

## 5) If TA Asks Phrase Logic

"Quoted phrases are matched using positional postings.  
A phrase matches only if terms appear in consecutive positions in body or title."

---

## 6) If TA Asks Why Results Are Stable

- Stop-word removal at indexing and query time
- Porter stemming at indexing and query time
- Separate body/title inverted indexes
- Exact phrase positional check
- Deterministic descending sort by score
