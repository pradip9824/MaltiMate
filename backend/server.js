import express from 'express';
import cors from 'cors';
import msEdgeTts from 'msedge-tts';

const { MsEdgeTTS, OUTPUT_FORMAT } = msEdgeTts;

const app = express();
app.set('trust proxy', 1);
app.use(cors());
// 8mb so /transcribe can accept ~5mb of audio as base64 (~6.7mb).
app.use(express.json({ limit: '8mb' }));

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

// --- Daily AI quota protection (shared free quota) ---
// Mina's server is built into the app, so everyone who installs it
// shares one free Gemini quota (~500 AI messages/day in total).
// Cap each IP at 150 AI requests/day (chat + transcribe combined)
// so one heavy user can't use up everyone's day. In-memory by
// date+IP; resets on restart, which is fine for a soft cap.
const DAILY_AI_LIMIT_PER_IP = Number(process.env.DAILY_AI_LIMIT_PER_IP || 150);
const dailyHits = new Map();
function dailyAiLimitReached(ip) {
  const today = new Date().toISOString().slice(0, 10);
  if (dailyHits.size > 10_000) {
    for (const key of dailyHits.keys()) {
      if (!key.startsWith(today)) dailyHits.delete(key);
    }
  }
  const key = `${today}|${ip}`;
  const count = (dailyHits.get(key) || 0) + 1;
  dailyHits.set(key, count);
  return count > DAILY_AI_LIMIT_PER_IP;
}
function dailyLimitResponse(res) {
  return res.status(429).json({
    error: 'Daily limit reached — Mina will be back tomorrow. Lessons and offline Mina still work!',
    dailyLimit: true
  });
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

// The model tags SAY segments [mt]/[en], but it sometimes mis-tags:
// Maltese uses the Latin alphabet, borrows English words, and short
// phrases are ambiguous, so e.g. an English correction sentence can
// arrive tagged [mt] and get read by the Maltese voice. Re-check each
// sentence with simple language signals and override clear mistakes.
// Maltese signals: ċ ġ ħ ż, common Maltese words, il-/l- prefixes,
// x'/t'/n' clitics. English signals: common English function words.
const MT_WORDS = new Set(('bonġu grazzi jekk jogħġbok jogħġobkom kif int inti jien huwa hija aħna intom huma fejn meta għaliex kemm iva le tajjeb tajba ħafna illum għada ilbieraħ merħba nixtieq tixtieq jixtieq mhux għandi għandek trid irrid irid qed kien ikun dan din dak dik hawn hemm fuq taħt quddiem wara qabel issa dejjem qatt ukoll imma għax biex li tal tas tat taz fil bil lil minn sa u ma fi ta għal għall dwar bejn mingħajr kuljum filgħodu filgħaxija llejla xejn kollox xi ħadd ħaġa bħal aktar inqas ħafna ftit wisq biżżejjed ejja mur ara isma\' tkellem għid tgħid jgħid ngħid naħseb taf jaf naf nemmen nispera skużi jiddispjaċini prosit saħħa ċaw').split(' '));
const EN_WORDS = new Set(('the you your yours means mean how what when where why which who please thank thanks good morning afternoon evening night welcome correction make sure use using exact spelling pronunciation right very easy and is are was were to say says said in maltese english would could should try again today tomorrow yesterday now then this that these those with without for from about into like just also more most much many some any all each other another first next last new word words phrase sentence question answer practice learn learning speak speaking listen repeat remember notice careful note example try let lets don\'t cant can\'t it\'s that\'s here there yes no ok okay well done great excellent perfect nice job work works going want wants need needs get gets go goes come comes see sees look looks know knows think thinks feel feels').split(' '));

function languageScore(text) {
  let mt = 0, en = 0;
  const words = String(text).toLowerCase().match(/[\p{L}]+(?:['’][\p{L}]+)?/gu) || [];
  for (const w of words) {
    if (/[ċġħż]/.test(w)) mt += 3;
    if (MT_WORDS.has(w)) mt += 2;
    if (EN_WORDS.has(w)) en += 2;
    if (/^(il|l|tal|tas|tat|taz|fil|bil)-/.test(w)) mt += 2;
    if (/^(x|t|n|j|s)['’]/.test(w)) mt += 2;
  }
  return { mt, en };
}

// Split segments into sentences, re-tag clear mistakes, re-merge.
function retagSegments(segments) {
  const out = [];
  const push = (lang, text) => {
    const t = text.trim();
    if (!t) return;
    const last = out[out.length - 1];
    if (last && last.lang === lang) last.text += ' ' + t;
    else out.push({ lang, text: t });
  };
  for (const seg of segments) {
    const sentences = seg.text.match(/[^.!?]+[.!?]*\s*/g) || [seg.text];
    for (const sentence of sentences) {
      const { mt, en } = languageScore(sentence);
      let lang = seg.lang;
      // Override only on a clear signal, so short/ambiguous phrases
      // keep the model's tag.
      if (seg.lang === 'mt' && en >= 4 && en > mt + 2) lang = 'en';
      if (seg.lang === 'en' && mt >= 4 && mt > en + 2) lang = 'mt';
      // Very short sentences: a single known word decides
      // (e.g. "Correction:" alone, or "Grazzi!").
      const wordCount = (sentence.match(/[\p{L}]+/gu) || []).length;
      if (wordCount <= 2 && en > mt) lang = 'en';
      if (wordCount <= 2 && mt > en) lang = 'mt';
      push(lang, sentence);
    }
  }
  return out;
}

// Parse a SAY line into language-tagged segments the app speaks in
// order, e.g. "[mt]Bonġu! [en]Good morning!" ->
// [{lang:'mt',text:'Bonġu!'}, {lang:'en',text:'Good morning!'}].
// Robust to a model that forgets tags (single Maltese segment),
// drops empty segments, merges neighbours in the same language and
// caps the total spoken length.
function parseSpeakSegments(sayText) {
  // Learner's marker system, if the model copies it into the SAY
  // line: "Maltese" in double quotes, (English) in parentheses,
  // [pronunciation] in square brackets (silent, stripped in push).
  const cleaned = stripMarkdown(String(sayText || ''))
    .replace(/"([^"]+)"/g, ' [mt]$1 ')
    .replace(/\(([^)]+)\)/g, ' [en]$1 ');
  const parts = cleaned.split(/\[(mt|en)\]/i);
  // split() with a capture group gives [prefix, lang, text, lang, text, ...]
  const segments = [];
  const push = (lang, text) => {
    // Never speak bracketed text: pronunciation guides live in
    // brackets in the visible reply, e.g. "Grazzi (grat-see)".
    // The model sometimes copies them into the SAY line despite
    // instructions, so strip (...) and [...] here deterministically.
    const t = String(text || '')
      // Also drop any "Pronunciation: ..." guide the model writes
      // outside brackets, plus spelled-out/pronounced respellings.
      .replace(/pronunciation\s*:[^.!?]*/gi, ' ')
      .replace(/,?\s*(spelled|pronounced)\s+[^,.!?]*/gi, ' ')
      .replace(/\bmeaning\s*:/gi, ' ')
      .replace(/\([^)]*\)/g, ' ')
      .replace(/\[[^\]]*\]/g, ' ')
      .replace(/\s+([,.!?;:])/g, '$1')
      .replace(/\s+/g, ' ')
      .trim();
    if (!t) return;
    const last = segments[segments.length - 1];
    if (last && last.lang === lang) last.text += ' ' + t;
    else segments.push({ lang, text: t });
  };
  if (parts.length === 1) {
    push('mt', parts[0]);
  } else {
    push('mt', parts[0]); // any untagged prefix: assume Maltese
    for (let i = 1; i + 1 < parts.length; i += 2) {
      push(parts[i].toLowerCase(), parts[i + 1]);
    }
  }
  // Cap total spoken length at ~1200 characters.
  let budget = 1200;
  const capped = [];
  for (const seg of retagSegments(segments)) {
    if (budget <= 0) break;
    const text = seg.text.slice(0, budget).trim();
    if (text) capped.push({ lang: seg.lang, text });
    budget -= seg.text.length + 1;
  }
  return capped;
}

// Build spoken segments directly from the visible reply's markers,
// in display order: "Maltese" -> mt, (English) -> en, [pronunciation]
// -> silent, unmarked text -> language-scored. This preserves the
// interleaving ("Wieħed" (One), "tnejn" (Two), ...) whereas the
// model's SAY line sometimes groups all Maltese first and all
// English last.
function parseMarkedReply(reply) {
  const segments = [];
  const push = (lang, text) => {
    const t = String(text || '')
      .replace(/pronunciation\s*:[^.!?]*/gi, ' ')
      .replace(/\s+/g, ' ')
      .trim();
    if (!t || !/[\p{L}\p{N}]/u.test(t)) return;
    const last = segments[segments.length - 1];
    if (last && last.lang === lang) last.text += ' ' + t;
    else segments.push({ lang, text: t });
  };
  const tokenRe = /"([^"]+)"|\(([^)]+)\)|\[([^\]]+)\]|([^"()\[\]]+)/g;
  let m;
  while ((m = tokenRe.exec(reply)) !== null) {
    if (m[1] !== undefined) push('mt', m[1]);
    else if (m[2] !== undefined) push('en', m[2]);
    else if (m[3] !== undefined) continue; // [pronunciation] silent
    else if (m[4] !== undefined) {
      const { mt, en } = languageScore(m[4]);
      push(en >= mt ? 'en' : 'mt', m[4]);
    }
  }
  // Re-tag clear mistakes (e.g. English the model put in quotes),
  // then cap total spoken length.
  let budget = 1200;
  const capped = [];
  for (const seg of retagSegments(segments)) {
    if (budget <= 0) break;
    const text = seg.text.slice(0, budget).trim();
    if (text) capped.push({ lang: seg.lang, text });
    budget -= seg.text.length + 1;
  }
  return capped;
}

// Split the model's reply into the visible text and the spoken
// version (Maltese + English segments). `speak` stays as plain joined
// text for older app versions; `speakSegments` carries the languages.
function splitSpeak(raw) {
  const text = String(raw || '').trim();
  const lines = text.split('\n');
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].trim().match(/^SAY:\s*(.*)$/i);
    if (m) {
      // Join any wrapped continuation lines into the SAY text.
      const sayText = [m[1], ...lines.slice(i + 1)].join(' ');
      const reply = lines.slice(0, i).join('\n').replace(/\[(mt|en)\]/gi, '').trim();
      // Prefer segments parsed from the visible markers (correct
      // interleaving); fall back to the SAY line if unmarked.
      const marked = /"[^"]+"|\([^)]+\)/.test(reply) ? parseMarkedReply(reply) : [];
      const speakSegments = marked.length ? marked : parseSpeakSegments(sayText);
      const speak = speakSegments.map(seg => seg.text).join(' ');
      return { reply: reply || speak, speak, speakSegments };
    }
  }
  const speakSegments = parseSpeakSegments(text);
  const reply = text.replace(/\[(mt|en)\]/gi, '').trim();
  return { reply, speak: speakSegments.map(seg => seg.text).join(' '), speakSegments };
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
    { temperature: 0.5, maxOutputTokens: 1000, thinkingConfig: { thinkingBudget: 0 } },
    { temperature: 0.5, maxOutputTokens: 1000 }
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

// --- Speech transcription (Gemini audio understanding) ---
// The phone's built-in recognizer falls back to English on some
// devices and hears Maltese as English gibberish ("ilma" -> "Elma").
// Gemini transcribes Maltese properly, so the app records audio and
// sends it here instead.
const lastWorkingTranscribeModel = { current: null };
const TRANSCRIBE_MIME_TYPES = new Set(['audio/mp4', 'audio/mpeg', 'audio/wav', 'audio/x-wav', 'audio/ogg', 'audio/aac', 'audio/flac', 'audio/webm']);

async function geminiTranscribe(apiKey, model, audioBase64, mimeType, hint) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
  const prompt = [
    'Transcribe exactly what the speaker said in this audio.',
    'The speaker is learning Maltese and may speak Maltese, English, or a mix of both.',
    'Write Maltese words with correct Maltese spelling, including ċ, ġ, ħ and ż (for example: ilma, jekk jogħġbok, grazzi ħafna, xogħol).',
    'Do not translate. Do not correct grammar or pronunciation. Do not add explanations, labels or quotes.',
    'Use natural punctuation only. Output ONLY the transcript.',
    'If the audio is unintelligible or contains no speech, output nothing at all.',
    hint ? `Context hint (use only to disambiguate sounds; still transcribe what was actually said): ${hint}` : ''
  ].filter(Boolean).join(' ');
  const configs = [
    { temperature: 0, maxOutputTokens: 500, thinkingConfig: { thinkingBudget: 0 } },
    { temperature: 0, maxOutputTokens: 500 }
  ];
  let last = { ok: false, status: 0, text: '', data: {} };
  for (const generationConfig of configs) {
    const upstream = await fetch(url, {
      method: 'POST',
      headers: { 'x-goog-api-key': apiKey, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        contents: [{
          role: 'user',
          parts: [
            { text: prompt },
            { inlineData: { mimeType, data: audioBase64 } }
          ]
        }],
        generationConfig
      })
    });
    const data = await upstream.json().catch(() => ({}));
    const text = (data.candidates?.[0]?.content?.parts || [])
      .map(part => part.text || '').join('').trim()
      .replace(/^["“]|["”]$/g, '').trim();
    // Empty text is a valid result (unintelligible audio), not a failure.
    last = { ok: upstream.ok, status: upstream.status, text, data };
    if (last.ok || upstream.status !== 400) return last;
    console.error('Gemini transcribe config rejected, retrying plain', model, upstream.status,
      String(data?.error?.message || '').slice(0, 200));
  }
  return last;
}

app.post('/transcribe', async (req, res) => {
  try {
    if (rateLimited(req.ip || 'unknown')) {
      return res.status(429).json({ error: 'Too many requests — please wait a minute and try again.' });
    }
    if (dailyAiLimitReached(req.ip || 'unknown')) return dailyLimitResponse(res);
    const apiKey = process.env.GEMINI_API_KEY;
    if (!apiKey) return res.status(503).json({ error: 'Transcription is not configured on the server.' });
    const audioBase64 = String(req.body?.audioBase64 ?? '').replace(/\s/g, '');
    const mimeType = String(req.body?.mimeType ?? 'audio/mp4').toLowerCase().split(';')[0].trim();
    const hint = String(req.body?.hint ?? '').slice(0, 500);
    if (!audioBase64) return res.status(400).json({ error: 'Audio is required.' });
    if (!TRANSCRIBE_MIME_TYPES.has(mimeType)) {
      return res.status(400).json({ error: `Unsupported audio type: ${mimeType}` });
    }
    if (!/^[A-Za-z0-9+/]+={0,2}$/.test(audioBase64)) {
      return res.status(400).json({ error: 'Audio must be base64.' });
    }
    const decodedBytes = Math.floor(audioBase64.length * 3 / 4);
    if (decodedBytes > 5_000_000) {
      return res.status(413).json({ error: 'Audio is too large (max about 5 MB).' });
    }
    let models = modelsToTryFor('gemini', PROVIDERS.gemini);
    const remembered = lastWorkingTranscribeModel.current;
    if (remembered && models.includes(remembered)) {
      models = [remembered, ...models.filter(model => model !== remembered)];
    }
    let failure = null;
    for (const model of models) {
      const result = await geminiTranscribe(apiKey, model, audioBase64, mimeType, hint);
      if (result.ok) {
        lastWorkingTranscribeModel.current = model;
        return res.json({ text: result.text, model });
      }
      failure = { ...result, model };
      if (result.status !== 404 && result.status !== 429) break;
      if (lastWorkingTranscribeModel.current === model) lastWorkingTranscribeModel.current = null;
      console.error('Transcribe model unavailable, trying next', model, result.status);
    }
    const detail = String(failure?.data?.error?.message || '').slice(0, 300);
    console.error('Transcribe upstream error', failure?.model, failure?.status, detail);
    return res.status(502).json({
      error: 'Transcription failed. Please try again.',
      model: failure?.model || null,
      status: failure?.status || 0,
      detail
    });
  } catch (err) {
    console.error('Transcribe error', err);
    return res.status(500).json({ error: 'Unexpected server error.' });
  }
});

app.get('/health', (_req, res) => {
  const provider = pickProvider();
  res.json({ ok: true, service: 'MaltiMate AI', version: '1.9.0', provider: provider || 'none', model: provider ? (lastWorkingModel.get(provider) || null) : null });
});

app.post('/chat', async (req, res) => {
  try {
    if (rateLimited(req.ip || 'unknown')) {
      return res.status(429).json({ error: 'Too many requests — please wait a minute and try again.' });
    }
    if (dailyAiLimitReached(req.ip || 'unknown')) return dailyLimitResponse(res);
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

    const scenarioLine = mode.includes('Normal day')
      ? 'The learner chose the "Normal day" conversation. Have a friendly everyday conversation walking through a normal day in Malta — waking up, breakfast, work, the bus, lunch, evening, and plans for tomorrow. Ask simple questions about the learner\'s real day (what time they woke up, what they ate, how work was, what they will do tomorrow) and teach everyday routine phrases as they come up, e.g. "Inqum fis-sitta" (I wake up at six), "Sejjer għax-xogħol" (I\'m going to work), "X\'għamilt illum?" (What did you do today?), "Il-lejl it-tajjeb" (Good night). Move through the day in order, one small step at a time.'
      : mode && mode !== 'Free chat'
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
      'LANGUAGE MARKERS (very important): In the visible reply, put every Maltese word or phrase inside double quotes, and every English word or explanation inside parentheses. This is how the learner and the voices tell the languages apart. Example: "Bonġu!" (Good morning!) "Kif int illum?" (How are you today?) Never put English inside double quotes and never put Maltese inside parentheses.',
      'When the learner makes a mistake in Maltese, add a correction like: (Correction:) "corrected Maltese phrase" (one-line English explanation), then continue the conversation.',
      'For new phrases, use exactly this format: "Maltese phrase" [pronunciation guide] (English meaning). Example: "Grazzi" [grat-see] (Thank you). Pronunciation guides go only in square brackets, are for reading only, and are never spoken. Never write separate "Pronunciation:" or "Meaning:" lines, and never give a pronunciation guide for English words.',
      'End the visible reply with exactly one question or prompt that invites the learner to answer, ideally in Maltese.',
      'Distinguish Maltese spelling (including ċ, ġ, ħ, ż) carefully. Never pretend uncertain translations are certain; say when a phrase may vary by context.',
      'Finally, after the visible reply, add one last line starting exactly with "SAY: " containing the full spoken version of your reply: everything a tutor would say aloud, in the same natural order as the visible reply, including the Maltese phrases AND the English explanations, meanings and corrections, so the learner hears every word pronounced. Tag every segment with its language: [mt] before Maltese text and [en] before English text, switching tags whenever the language switches, with no untagged text. Example: SAY: [mt]Bonġu! Kif int illum? [en]Good morning! How are you today? [mt]X\'għamilt illum? In the SAY line use only the [mt]/[en] tags: no double quotes, no parentheses, no pronunciation guides, no markdown. The visible reply itself must be plain text with NO [mt] or [en] tags — tags belong only in the SAY line. It will be spoken aloud segment by segment by Maltese and English voices and hidden from the learner.'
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
    const { reply, speak, speakSegments } = splitSpeak(replyText || 'Ejja nippruvaw mill-ġdid. Let us try that again.');
    res.json({ reply, speak, speakSegments });
  } catch (err) {
    console.error(err);
    res.status(500).json({ error: 'Unexpected server error.' });
  }
});

// --- Natural voices (Microsoft Edge neural TTS) ---
// Mina pronounces everything: Maltese segments with a Maltese voice,
// English segments with a British English voice, keeping the same
// female (grace) / male (joseph) persona across both languages.
const TTS_VOICES = {
  mt: { grace: 'mt-MT-GraceNeural', joseph: 'mt-MT-JosephNeural' },
  en: { grace: 'en-GB-SoniaNeural', joseph: 'en-GB-RyanNeural' }
};

app.post('/tts', async (req, res) => {
  let tts;
  try {
    if (rateLimited(req.ip || 'unknown')) {
      return res.status(429).json({ error: 'Too many requests — please wait a minute and try again.' });
    }
    // Final guard: never pronounce bracketed pronunciation guides,
    // even when an older app/history sends them.
    const text = stripMarkdown(String(req.body?.text ?? ''))
      .replace(/pronunciation\s*:[^.!?]*/gi, ' ')
      .replace(/\([^)]*\)/g, ' ')
      .replace(/\[[^\]]*\]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim()
      .slice(0, 1000);
    if (!text) return res.status(400).json({ error: 'Text is required.' });
    const lang = String(req.body?.lang ?? 'mt').toLowerCase().startsWith('en') ? 'en' : 'mt';
    const persona = String(req.body?.voice ?? 'grace').toLowerCase().includes('joseph') ? 'joseph' : 'grace';
    const voice = TTS_VOICES[lang][persona];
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
