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
.then(res => res.text())
.then(text => console.log(text))
.catch(err => console.error(err));
