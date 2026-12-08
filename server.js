import express from 'express';
import cors from 'cors';

const app = express();
app.use(cors());
app.use(express.json({ limit: '1mb' }));

app.get('/health', (_req, res) => res.json({ ok: true, service: 'MaltiMate AI' }));
app.post('/chat', async (req, res) => {
  try {
    const apiKey = process.env.OPENAI_API_KEY;
    if (!apiKey) return res.status(503).json({ error: 'AI is not configured on the server.' });
    const message = String(req.body?.message ?? '').slice(0, 4000);
    if (!message.trim()) return res.status(400).json({ error: 'Message is required.' });
    const history = Array.isArray(req.body?.history) ? req.body.history.slice(-12).map(m => ({
      role: m.role === 'assistant' ? 'assistant' : 'user',
      content: String(m.content ?? '').slice(0, 3000)
    })) : [];
    const upstream = await fetch('https://api.openai.com/v1/chat/completions', {
      method: 'POST',
      headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: process.env.OPENAI_MODEL || 'gpt-4o-mini',
        temperature: 0.5,
        messages: [
          { role: 'system', content: `You are Mina, a friendly, patient Maltese-language tutor inside MaltiMate. Teach modern everyday Maltese as used in Malta. The learner is a beginner and speaks English. Keep replies concise and practical. When useful, show: Maltese phrase, simple pronunciation guide, English meaning. Correct mistakes kindly and explain briefly. Ask one question at a time and encourage the learner to answer in Maltese. Distinguish Maltese spelling (including ċ, ġ, ħ, ż) carefully. Never pretend uncertain translations are certain; say when a phrase may vary by context. Adapt difficulty gradually. The learner wants daily 10-minute lessons and real-life practice for shops, work, transport and social conversations.` },
          ...history,
          { role: 'user', content: message }
        ]
      })
    });
    const data = await upstream.json();
    if (!upstream.ok) return res.status(502).json({ error: data?.error?.message || 'AI provider request failed.' });
    res.json({ reply: data.choices?.[0]?.message?.content || 'Let us try that again.' });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Unexpected server error.' });
  }
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`MaltiMate AI backend listening on ${port}`));
