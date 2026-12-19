import express from 'express';
import cors from 'cors';

const app = express();
app.set('trust proxy', 1);
app.use(cors());
app.use(express.json({ limit: '1mb' }));

// --- AI providers (all OpenAI-compatible chat-completions APIs) ---
const PROVIDERS = {
  gemini: {
    keyEnv: 'GEMINI_API_KEY',
    url: 'https://generativelanguage.googleapis.com/v1beta/openai/chat/completions',
    model: () => process.env.GEMINI_MODEL || 'gemini-2.5-flash'
  },
  groq: {
    keyEnv: 'GROQ_API_KEY',
    url: 'https://api.groq.com/openai/v1/chat/completions',
    model: () => process.env.GROQ_MODEL || 'llama-3.3-70b-versatile'
  },
  openai: {
    keyEnv: 'OPENAI_API_KEY',
    url: 'https://api.openai.com/v1/chat/completions',
    model: () => process.env.OPENAI_MODEL || 'gpt-4o-mini'
  }
};

function pickProvider() {
  const forced = (process.env.AI_PROVIDER || '').toLowerCase();
  if (forced && PROVIDERS[forced] && process.env[PROVIDERS[forced].keyEnv]) return forced;
  for (const name of ['gemini', 'groq', 'openai']) {
    if (process.env[PROVIDERS[name].keyEnv]) return name;
  }
  return null;
}

// --- Simple per-IP rate limit: 30 requests/minute ---
const hits = new Map();
function rateLimited(ip) {
  const now = Date.now();
  const windowStart = now - 60_000;
  const list = (hits.get(ip) || []).filter(t => t > windowStart);
  list.push(now);
  hits.set(ip, list);
  if (hits.size > 10_000) hits.clear();
  return list.length > 30;
}

app.get('/health', (_req, res) => {
  res.json({ ok: true, service: 'MaltiMate AI', provider: pickProvider() || 'none' });
});

app.post('/chat', async (req, res) => {
  try {
    if (rateLimited(req.ip || 'unknown')) {
      return res.status(429).json({ error: 'Too many requests — please wait a minute and try again.' });
    }
    const providerName = pickProvider();
    if (!providerName) return res.status(503).json({ error: 'AI is not configured on the server.' });
    const provider = PROVIDERS[providerName];
    const apiKey = process.env[provider.keyEnv];

    const message = String(req.body?.message ?? '').slice(0, 4000);
    if (!message.trim()) return res.status(400).json({ error: 'Message is required.' });
    const mode = String(req.body?.mode ?? 'Free chat').slice(0, 60);
    const level = String(req.body?.level ?? 'Beginner').slice(0, 30);
    const history = Array.isArray(req.body?.history) ? req.body.history.slice(-12).map(m => ({
      role: m.role === 'assistant' ? 'assistant' : 'user',
      content: String(m.content ?? '').slice(0, 3000)
    })) : [];

    const scenarioLine = mode && mode !== 'Free chat'
      ? `The learner chose the "${mode}" roleplay scenario. Stay in character for that scenario (e.g. waitress in a café, bus driver, shopkeeper, doctor, work colleague) while still teaching. Keep the roleplay moving like a real conversation in Malta.`
      : 'This is free conversation practice. Follow the learner\'s topics and steer gently toward everyday life in Malta (shops, work, transport, social).';
    const levelLine = level === 'Intermediate'
      ? 'The learner is intermediate: reply mostly in Maltese, use English only for brief explanations of new words or corrections, and introduce slightly richer vocabulary.'
      : 'The learner is a beginner who speaks English: reply in simple Maltese with generous English support and translations, short sentences, and lots of encouragement.';

    const system = [
      'You are Mina, a friendly, patient Maltese-language tutor inside MaltiMate, in the style of a TalkPal conversation partner.',
      'Teach modern everyday Maltese as used in Malta. Keep replies concise and practical (usually under 120 words).',
      scenarioLine,
      levelLine,
      'When the learner makes a mistake in Maltese, add a short line starting with "Correction:" showing the corrected phrase and a one-line explanation, then continue the conversation.',
      'For new phrases, show: Maltese phrase, simple pronunciation guide, English meaning.',
      'End every reply with exactly one question or prompt that invites the learner to answer, ideally in Maltese.',
      'Distinguish Maltese spelling (including ċ, ġ, ħ, ż) carefully. Never pretend uncertain translations are certain; say when a phrase may vary by context.'
    ].join(' ');

    const modelsToTry = providerName === 'gemini' && !process.env.GEMINI_MODEL
      ? ['gemini-2.5-flash', 'gemini-2.5-flash-lite', 'gemini-flash-latest', 'gemini-2.0-flash']
      : [provider.model()];
    let upstream;
    let data = {};
    let usedModel = modelsToTry[0];
    for (const model of modelsToTry) {
      usedModel = model;
      upstream = await fetch(provider.url, {
        method: 'POST',
        headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          model,
          temperature: 0.5,
          messages: [
            { role: 'system', content: system },
            ...history,
            { role: 'user', content: message }
          ]
        })
      });
      data = await upstream.json().catch(() => ({}));
      if (upstream.ok || upstream.status !== 404) break;
      console.error('Model not available, trying next', providerName, model, upstream.status);
    }
    if (!upstream.ok) {
      console.error('Upstream error', providerName, usedModel, upstream.status, JSON.stringify(data).slice(0, 500));
      const detail = String(data?.error?.message || data?.error?.status || '').slice(0, 300);
      return res.status(502).json({ error: 'AI provider request failed. Please try again.', provider: providerName, model: usedModel, status: upstream.status, detail });
    }
    res.json({ reply: data.choices?.[0]?.message?.content || 'Ejja nippruvaw mill-ġdid. Let us try that again.' });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Unexpected server error.' });
  }
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`MaltiMate AI backend listening on ${port} (provider: ${pickProvider() || 'none'})`));
