import express from 'express';
import cors from 'cors';
import msEdgeTts from 'msedge-tts';

const { MsEdgeTTS, OUTPUT_FORMAT } = msEdgeTts;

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

// Remember the last model that actually worked for each provider.
// Some Gemini keys 404 on the first model in the fallback list;
// without this cache every single chat would waste time (and a
// request) rediscovering that before reaching the working model.
const lastWorkingModel = new Map();

function modelsToTryFor(providerName, provider) {
  // Flash-Lite first: its free-tier daily quota (~500 requests/day) is
  // far larger than Flash's (~20/day), and quotas are per model, so
  // falling through this list also routes around an exhausted model.
  const configured = providerName === 'gemini' && !process.env.GEMINI_MODEL
    ? ['gemini-3.5-flash-lite', 'gemini-3.1-flash-lite', 'gemini-2.5-flash-lite', 'gemini-flash-latest', 'gemini-2.5-flash', 'gemini-2.0-flash']
    : [provider.model()];
  const remembered = lastWorkingModel.get(providerName);
  if (!remembered) return configured;
  // Working model first; keep the rest as fallback if it later breaks.
  return [remembered, ...configured.filter(model => model !== remembered)];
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

function stripMarkdown(text) {
  return String(text || '')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/\*([^*]+)\*/g, '$1')
    .replace(/[*_`#]/g, '')
    .replace(/\s+/g, ' ')
    .trim();
}

// Split the model's reply into the visible text and the spoken Maltese line.
function splitSpeak(raw) {
  const text = String(raw || '').trim();
  const lines = text.split('\n');
  for (let i = lines.length - 1; i >= 0; i--) {
    const m = lines[i].trim().match(/^SAY:\s*(.+)$/i);
    if (m) {
      const reply = lines.slice(0, i).join('\n').trim() || stripMarkdown(m[1]);
      return { reply, speak: stripMarkdown(m[1]).slice(0, 1000) };
    }
  }
  return { reply: text, speak: stripMarkdown(text).slice(0, 1000) };
}


// Gemini via its native API so we can turn thinking off: Flash is a
// thinking model and was spending ~a minute reasoning before short
// tutor replies through the OpenAI-compatible endpoint. Returns
// {ok, status, text, data}. Tries thinkingBudget:0 first, then plain.
async function geminiChat(apiKey, model, system, history, message) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
  const contents = [
    ...history.map(m => ({ role: m.role === 'assistant' ? 'model' : 'user', parts: [{ text: m.content }] })),
    { role: 'user', parts: [{ text: message }] }
  ];
  const base = {
    systemInstruction: { parts: [{ text: system }] },
    contents
  };
  const configs = [
    { temperature: 0.5, maxOutputTokens: 700, thinkingConfig: { thinkingBudget: 0 } },
    { temperature: 0.5, maxOutputTokens: 700 }
  ];
  let last = { ok: false, status: 0, text: '', data: {} };
  for (const generationConfig of configs) {
    const upstream = await fetch(url, {
      method: 'POST',
      headers: { 'x-goog-api-key': apiKey, 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...base, generationConfig })
    });
    const data = await upstream.json().catch(() => ({}));
    const text = (data.candidates?.[0]?.content?.parts || [])
      .map(part => part.text || '').join('').trim();
    last = { ok: upstream.ok && Boolean(text), status: upstream.status, text, data };
    if (last.ok || upstream.status !== 400) return last;
    console.error('Gemini config rejected, retrying plain', model, upstream.status,
      String(data?.error?.message || '').slice(0, 200));
  }
  return last;
}

app.get('/health', (_req, res) => {
  const provider = pickProvider();
  res.json({ ok: true, service: 'MaltiMate AI', version: '1.3.0', provider: provider || 'none', model: provider ? (lastWorkingModel.get(provider) || null) : null });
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
      'Teach modern everyday Maltese as used in Malta. Keep replies concise and practical (usually under 80 words).',
      scenarioLine,
      levelLine,
      'When the learner makes a mistake in Maltese, add a short line starting with "Correction:" showing the corrected phrase and a one-line explanation, then continue the conversation.',
      'For new phrases, show: Maltese phrase, simple pronunciation guide, English meaning.',
      'End the visible reply with exactly one question or prompt that invites the learner to answer, ideally in Maltese.',
      'Distinguish Maltese spelling (including ċ, ġ, ħ, ż) carefully. Never pretend uncertain translations are certain; say when a phrase may vary by context.',
      'Finally, after the visible reply, add one last line starting exactly with "SAY: " followed only by the natural Maltese sentence or two you would speak aloud to the learner, like a real person talking. The SAY line must contain Maltese only: no English, no pronunciation guide, no markdown, no labels. It will be spoken by a Maltese voice and hidden from the learner.'
    ].join(' ');

    const modelsToTry = modelsToTryFor(providerName, provider);
    let usedModel = modelsToTry[0];
    let replyText = '';
    let failure = null;
    for (const model of modelsToTry) {
      usedModel = model;
      let result;
      if (providerName === 'gemini') {
        result = await geminiChat(apiKey, model, system, history, message);
      } else {
        const upstream = await fetch(provider.url, {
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
        const data = await upstream.json().catch(() => ({}));
        result = {
          ok: upstream.ok,
          status: upstream.status,
          text: data.choices?.[0]?.message?.content || '',
          data
        };
      }
      if (result.ok && result.text) {
        lastWorkingModel.set(providerName, model);
        replyText = result.text;
        failure = null;
        break;
      }
      failure = result;
      // 404 (model gone for this key) and 429 (this model's free quota
      // exhausted; quotas are per model) both move to the next model.
      if (result.status !== 404 && result.status !== 429) break;
      if (lastWorkingModel.get(providerName) === model) lastWorkingModel.delete(providerName);
      console.error('Model unavailable, trying next', providerName, model, result.status);
    }
    if (!replyText) {
      const data = failure?.data || {};
      console.error('Upstream error', providerName, usedModel, failure?.status, JSON.stringify(data).slice(0, 500));
      const detail = String(data?.error?.message || data?.error?.status || '').slice(0, 300);
      return res.status(502).json({ error: 'AI provider request failed. Please try again.', provider: providerName, model: usedModel, status: failure?.status || 0, detail });
    }
    const { reply, speak } = splitSpeak(replyText || 'Ejja nippruvaw mill-ġdid. Let us try that again.');
    res.json({ reply, speak });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Unexpected server error.' });
  }
});

// --- Natural Maltese voice (Microsoft Edge neural TTS) ---
const TTS_VOICES = {
  grace: 'mt-MT-GraceNeural',
  joseph: 'mt-MT-JosephNeural',
  'mt-mt-graceneural': 'mt-MT-GraceNeural',
  'mt-mt-josephneural': 'mt-MT-JosephNeural'
};

app.post('/tts', async (req, res) => {
  let tts;
  try {
    if (rateLimited(req.ip || 'unknown')) {
      return res.status(429).json({ error: 'Too many requests — please wait a minute and try again.' });
    }
    const text = stripMarkdown(String(req.body?.text ?? '')).slice(0, 1000);
    if (!text) return res.status(400).json({ error: 'Text is required.' });
    const voice = TTS_VOICES[String(req.body?.voice ?? 'grace').toLowerCase()] || TTS_VOICES.grace;
    // Escape XML so the text can't break (or inject) SSML.
    const safeText = text
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&apos;');

    tts = new MsEdgeTTS({ connectionTimeoutMs: 20000, synthesisTimeoutMs: 60000 });
    await tts.setMetadata(voice, OUTPUT_FORMAT.AUDIO_24KHZ_96KBITRATE_MONO_MP3);
    const { audioStream } = tts.toStream(safeText, { rate: '-10%' });
    const chunks = [];
    let total = 0;
    for await (const chunk of audioStream) {
      chunks.push(chunk);
      total += chunk.length;
      if (total > 5_000_000) throw new Error('TTS audio too large');
    }
    const audio = Buffer.concat(chunks);
    if (!audio.length) throw new Error('TTS returned no audio');
    res.set('Content-Type', 'audio/mpeg');
    res.set('Content-Length', String(audio.length));
    res.set('Cache-Control', 'no-store');
    return res.send(audio);
  } catch (err) {
    console.error('TTS error', err?.message || err);
    if (!res.headersSent) return res.status(502).json({ error: 'Voice synthesis failed. Please try again.' });
    return res.end();
  } finally {
    try { tts?.close(); } catch { /* already closed */ }
  }
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`MaltiMate AI backend listening on ${port} (provider: ${pickProvider() || 'none'})`));
