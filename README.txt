COMP4321 Final Submission
Spider + Indexer + Search Engine + JSP Web Interface

========================================================================
1) Prerequisites
========================================================================
- Java JDK 17 or later
- Apache Maven 3.6+

========================================================================
2) Build
========================================================================
From the project directory:

  cd "/Users/alvinkei/Downloads/Phase1 2/comp4321-phase1/comp4321-phase1"
  mvn clean compile

========================================================================
3) Crawl and Index Pages (BFS)
========================================================================
Run crawler (final setting: 300 pages):

  mvn exec:java -Dexec.mainClass="comp4321.Spider" -Dexec.args="https://hitcslj.github.io/TestPages/testpage.htm 300"

Backup seed URL:
  https://www.cse.ust.hk/~kwtleung/COMP4321/testpage.htm

Crawler arguments:
  1) seed URL
  2) max pages

If arguments are omitted, defaults are:
  - seed URL: https://hitcslj.github.io/TestPages/testpage.htm
  - max pages: 300

Indexed database files generated:
  spider_db.db
  spider_db.lg

========================================================================
4) Generate spider_result.txt (for verification)
========================================================================

  mvn exec:java -Dexec.mainClass="comp4321.TestProgram"

This generates:
  spider_result.txt

========================================================================
5) Run Web Search Interface (JSP)
========================================================================

  mvn tomcat7:run

Then open:
  http://localhost:8080/index.jsp

TA tools:
- Posting inspector: http://localhost:8080/inspector.jsp

========================================================================
6) Query Format and Examples
========================================================================
Supported query format:
- Normal keywords:
    hong kong universities
- Phrase query in double quotes:
    "hong kong" universities
- Excluded-term filtering (bonus):
    "hong kong" universities -research

Suggested test queries:
- hong kong
- university
- computer science
- "hong kong"
- "computer science" university
- "hong kong" university -research

Posting-list inspector (for TA Station 2):
- Open http://localhost:8080/inspector.jsp
- Enter raw term and inspect normalized term, stem, body/title DF, and per-document TF
- Check "the", "of", "a" => stop-word not found
- Check "running" and "run" => stemmed posting results

========================================================================
7) Expected Behavior
========================================================================
- Results are ranked by vector-space similarity score
- Maximum 50 results are returned
- Phrase matching is supported in body/title
- Title matches receive higher weight (boost)
- For each result item, page title/URL/date/size/top keywords/parent links/child links are displayed
- Search page shows indexed page and word counters
- Excluded terms remove pages containing those terms

========================================================================
8) Important Notes
========================================================================
- stopwords.txt must stay in the project root directory
- Run crawler before using TestProgram or web search
- If class/package structure changes, old db files may become incompatible

To rebuild index from scratch:
  rm -f spider_db.db spider_db.lg
  mvn exec:java -Dexec.mainClass="comp4321.Spider" -Dexec.args="https://hitcslj.github.io/TestPages/testpage.htm 300"

========================================================================
9) Final Submission Reminder
========================================================================
According to project instructions:
- Submit source code, report, and README
- DO NOT submit db files (spider_db.db / spider_db.lg)