const data = {
    messages: [
        { role: 'user', content: "Answer the question using ONLY the information provided below.\nRules:\n- Provide a concise and direct answer (1-2 sentences maximum).\n- Do NOT just repeat the titles of the search results.\n- If the exact answer (like a specific temperature or time) is not in the text, provide a brief summary of what IS available, or state that the exact information is missing.\n\nInformation:\nSystem Context - Current Date & Time: 5/8/2026, 12:49:39 PM\nSpeedtest by Ookla - The Global Broadband Speed Test: Test your internet speed on any device with Speedtest by Ookla, available for free on desktop and mobile apps.\nInternet Speed Test | Fast.com: How fast is your download speed? In seconds, FAST.com's simple Internet speed test will estimate your ISP speed.\n\nQuestion: test\nAnswer:" }
    ]
};

fetch('https://unglue-raking-osmosis.ngrok-free.dev/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
})
.then(res => res.text())
.then(text => console.log(text))
.catch(err => console.error(err));
