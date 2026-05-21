const data = {
    messages: [
        { role: 'user', content: 'What is the capital of France?' }
    ]
};

fetch('https://unglue-raking-osmosis.ngrok-free.dev/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data)
})
.then(res => res.json())
.then(json => console.log(JSON.stringify(json)))
.catch(err => console.error(err));
