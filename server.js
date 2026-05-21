// ─────────────────────────────────────────────────────────────────────────────
// server.js  —  Local Gemma bridge + DuckDuckGo full-scrape search
//
// Endpoints:
//   POST /chat                — forwards to LM Studio (OpenAI-compatible)
//   POST /search/duckduckgo  — DDGS search + page scraping + Gemma synthesis
//
// LM Studio must be running with the OpenAI-compatible server enabled on
// port 1234 (default).  Context window is 4096 tokens for gemma-2b, so
// all synthesis prompts are capped well below that limit.
// ─────────────────────────────────────────────────────────────────────────────

const express = require('express');
const axios   = require('axios');
const cheerio = require('cheerio');

// duckduckgo-search is an ESM-only module — load it once at startup
let ddgsSearch;
(async () => {
    const { search } = await import('duckduckgo-search');
    ddgsSearch = search;
})();

const app  = express();
const PORT = 3000;

// ── LM Studio — OpenAI-compatible endpoint ────────────────────────────────────
const LM_STUDIO_URL   = 'http://localhost:1234/v1/chat/completions';
const LM_STUDIO_MODEL = 'gemma-2b';   // must match the model loaded in LM Studio

// Context budget (chars).  gemma-2b has 4096 tokens ≈ ~16 000 chars total.
// We reserve ~3500 chars for the prompt template + question, leaving 2500
// chars for scraped / retrieved context.  This keeps us safely under the limit.
const MAX_CONTEXT_CHARS = 2500;

// ── Scraping headers (mimic a real browser) ───────────────────────────────────
const SCRAPE_HEADERS = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 ' +
                  '(KHTML, like Gecko) Chrome/124.0 Safari/537.36'
};

app.use(express.json());

// ─────────────────────────────────────────────────────────────────────────────
// Helper: call LM Studio (OpenAI-compatible API) — STATELESS, no history kept
// ─────────────────────────────────────────────────────────────────────────────
async function callLMStudio(messages) {
    const res = await axios.post(LM_STUDIO_URL, {
        model:       LM_STUDIO_MODEL,
        messages,
        temperature: 0.7,
        max_tokens:  512      // short answers only — keeps output predictable
    }, { timeout: 180000 });   // 3 min max — gemma-2b is slow on CPU

    return res.data?.choices?.[0]?.message?.content?.trim() ?? '';
}

// ─────────────────────────────────────────────────────────────────────────────
// Helper: scrape plain text from a URL
// ─────────────────────────────────────────────────────────────────────────────
async function scrapePage(url) {
    try {
        const res = await axios.get(url, {
            headers:      SCRAPE_HEADERS,
            timeout:      20000,
            maxRedirects: 5
        });
        const $ = cheerio.load(res.data);
        $('script, style, nav, footer, header, noscript').remove();
        const text = $('body').text().replace(/\s+/g, ' ').trim();
        console.log(`  SCRAPED (${text.length} chars): ${url}`);
        return text;
    } catch (err) {
        console.log(`  FAILED: ${url} — ${err.message}`);
        return '';
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// POST /chat  —  Forward a fresh messages array to LM Studio (no history kept)
// ─────────────────────────────────────────────────────────────────────────────
app.post('/chat', async (req, res) => {
    const { messages } = req.body;
    if (!messages || !Array.isArray(messages)) {
        return res.status(400).json({ error: 'messages array required' });
    }
    try {
        const reply = await callLMStudio(messages);
        return res.json({ reply, source: 'Gemma (Local)' });
    } catch (err) {
        console.error('/chat error:', err.message);
        return res.status(500).json({ reply: `Error: ${err.message}`, source: 'Gemma (Local)' });
    }
});

// ─────────────────────────────────────────────────────────────────────────────
// POST /search/duckduckgo
//
// Body: { "query": "your search query" }
//
// Pipeline:
//   1. DDGS text search → top URLs
//   2. Scrape each URL with axios + cheerio
//   3. Combine up to MAX_CONTEXT_CHARS of scraped text   ← KEY safety cap
//   4. Send to LM Studio with a tight synthesis prompt
//   5. Return { reply, source }
// ─────────────────────────────────────────────────────────────────────────────
app.post('/search/duckduckgo', async (req, res) => {
    const { query } = req.body;
    if (!query) {
        return res.status(400).json({ error: 'query is required' });
    }

    console.log(`\n[DDG] Query: "${query}"`);

    // ── Step 1: Search ─────────────────────────────────────────────────────────
    if (!ddgsSearch) {
        return res.status(503).json({ reply: 'Search module not ready, please retry.', source: 'DuckDuckGo' });
    }
    let urls = [];
    try {
        // duckduckgo-search v3+ returns an async generator — collect all results
        const results = [];
        for await (const r of ddgsSearch(query, { maxResults: 5 })) {
            results.push(r);
        }
        urls = results.map(r => r.url || r.href || r.link).filter(Boolean);
        console.log(`[DDG] Found ${urls.length} URLs:`);
        urls.forEach(u => console.log('  ', u));
    } catch (err) {
        console.error('[DDG] Search failed:', err.message);
        return res.status(500).json({
            reply: `DuckDuckGo search failed: ${err.message}`,
            source: 'DuckDuckGo'
        });
    }

    if (urls.length === 0) {
        return res.json({ reply: 'No search results found.', source: 'DuckDuckGo' });
    }

    // ── Step 2: Scrape pages (parallel, up to 5) ──────────────────────────────
    const scraped = await Promise.all(urls.map(scrapePage));

    // ── Step 3: Build context — hard-capped at MAX_CONTEXT_CHARS ─────────────
    // Take up to 600 chars per page so no single result dominates.
    let allText = '';
    for (const text of scraped) {
        if (!text) continue;
        allText += text.slice(0, 600) + '\n\n';
        if (allText.length >= MAX_CONTEXT_CHARS) break;
    }
    allText = allText.slice(0, MAX_CONTEXT_CHARS).trim();

    console.log(`[DDG] Context: ${allText.length} chars (cap: ${MAX_CONTEXT_CHARS}) — sending to LM Studio...`);

    if (!allText) {
        return res.json({
            reply: 'Could not scrape any content from search results.',
            source: 'DuckDuckGo'
        });
    }

    // ── Step 4: Synthesise with LM Studio ─────────────────────────────────────
    const synthesisPrompt =
`Answer the question using ONLY the information below.
Rules: give a concise 1-2 sentence answer. No bullet points.

Information:
${allText}

Question: ${query}
Answer:`;

    try {
        const reply = await callLMStudio([
            { role: 'system', content: 'You are a concise assistant. Answer from the provided text only.' },
            { role: 'user',   content: synthesisPrompt }
        ]);
        console.log(`[DDG] Synthesis complete.`);
        return res.json({ reply, source: 'DuckDuckGo + Gemma' });
    } catch (err) {
        console.error('[DDG] Synthesis failed:', err.message);
        const fallback = allText.split(/[.!?]/)[0]?.trim() || 'No results.';
        return res.json({ reply: fallback, source: 'DuckDuckGo' });
    }
});

// ─────────────────────────────────────────────────────────────────────────────
app.listen(PORT, () => {
    console.log(`\nServer running on http://localhost:${PORT}`);
    console.log(`  POST /chat               → LM Studio (${LM_STUDIO_MODEL})`);
    console.log(`  POST /search/duckduckgo  → DDGS search + scrape + LM Studio`);
    console.log(`  Context cap: ${MAX_CONTEXT_CHARS} chars  (model limit: 4096 tokens)\n`);
});
