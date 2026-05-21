const fs = require('fs');
const data = fs.readFileSync('ddg_lite.html', 'utf-8');

const titleUrlRegex = /href="([^"]+)" class='result-link'>([^<]+)<\/a>/g;
const snippetRegex = /class='result-snippet'>([\s\S]*?)<\/td>/g;

let matchResult;
const results = [];
while ((matchResult = titleUrlRegex.exec(data)) !== null && results.length < 5) {
    const url = matchResult[1];
    let title = matchResult[2].trim();
    
    let snippet = "";
    const snippetMatch = snippetRegex.exec(data);
    if (snippetMatch) {
        snippet = snippetMatch[1].replace(/<[^>]+>/g, '').trim();
    }
    
    if (!url.startsWith('/')) { // Ignore internal links
        results.push({ url, title, snippet });
    }
}
console.log(results);
