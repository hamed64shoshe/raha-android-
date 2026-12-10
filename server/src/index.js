import express from "express";
import helmet from "helmet";
import { initializeApp, cert, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";

const required = ["FIREBASE_SERVICE_ACCOUNT_JSON", "AI_API_KEY"];
for (const name of required) {
  if (!process.env[name]) {
    console.error(`Missing required environment variable: ${name}`);
    process.exit(1);
  }
}

const serviceAccount = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT_JSON);
if (getApps().length === 0) initializeApp({ credential: cert(serviceAccount) });
const firebaseAuth = getAuth();

const app = express();
app.disable("x-powered-by");
app.use(helmet());
app.use(express.json({ limit: "32kb" }));

const MODEL = process.env.AI_MODEL || "gpt-4.1-mini";
const AI_URL = process.env.AI_API_URL || "https://api.openai.com/v1/chat/completions";
const MAX_MESSAGES = 30;
const MAX_MESSAGE_CHARS = 8000;
const WINDOW_MS = 60_000;
const MAX_REQUESTS_PER_WINDOW = 20;
const requestWindows = new Map();

function rateLimit(uid) {
  const now = Date.now();
  const current = requestWindows.get(uid);
  if (!current || now - current.startedAt >= WINDOW_MS) {
    requestWindows.set(uid, { startedAt: now, count: 1 });
    return true;
  }
  current.count += 1;
  return current.count <= MAX_REQUESTS_PER_WINDOW;
}

async function requireFirebaseUser(req, res, next) {
  const header = req.get("authorization") || "";
  const match = header.match(/^Bearer\s+(.+)$/i);
  if (!match) return res.status(401).json({ error: "ورود معتبر لازم است." });
  try {
    const decoded = await firebaseAuth.verifyIdToken(match[1], true);
    req.user = decoded;
    next();
  } catch {
    return res.status(401).json({ error: "نشست معتبر نیست؛ دوباره وارد شو." });
  }
}

app.get("/health", (_req, res) => res.json({ status: "ok" }));

app.post("/v1/chat", requireFirebaseUser, async (req, res) => {
  if (!rateLimit(req.user.uid)) {
    return res.status(429).json({ error: "تعداد درخواست‌ها زیاد است؛ کمی بعد دوباره تلاش کن." });
  }

  const messages = req.body?.messages;
  if (!Array.isArray(messages) || messages.length < 1 || messages.length > MAX_MESSAGES) {
    return res.status(400).json({ error: "ساختار پیام‌ها معتبر نیست." });
  }

  const safeMessages = [];
  for (const item of messages) {
    if (!item || !["user", "assistant"].includes(item.role) ||
        typeof item.content !== "string" || item.content.length < 1 ||
        item.content.length > MAX_MESSAGE_CHARS) {
      return res.status(400).json({ error: "یکی از پیام‌ها معتبر نیست." });
    }
    safeMessages.push({ role: item.role, content: item.content });
  }

  try {
    const upstream = await fetch(AI_URL, {
      method: "POST",
      headers: {
        "authorization": `Bearer ${process.env.AI_API_KEY}`,
        "content-type": "application/json"
      },
      body: JSON.stringify({
        model: MODEL,
        messages: [
          { role: "system", content: "تو رها هستی؛ دستیار فارسی‌زبان. روشن، دقیق و محترمانه پاسخ بده. اگر چیزی را نمی‌دانی، صادقانه بگو." },
          ...safeMessages
        ],
        temperature: 0.7
      }),
      signal: AbortSignal.timeout(45_000)
    });

    if (!upstream.ok) {
      // Do not expose provider response bodies, credentials, or internal details.
      console.error("AI provider returned status:", upstream.status);
      return res.status(502).json({ error: "سرویس پاسخ‌گویی موقتاً در دسترس نیست." });
    }
    const data = await upstream.json();
    const reply = data?.choices?.[0]?.message?.content;
    if (typeof reply !== "string" || !reply.trim()) {
      return res.status(502).json({ error: "پاسخ معتبر از سرویس دریافت نشد." });
    }
    return res.json({ reply: reply.trim() });
  } catch (error) {
    console.error("AI request failed:", error?.name || "unknown");
    return res.status(502).json({ error: "ارتباط با سرویس پاسخ‌گویی برقرار نشد." });
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, "0.0.0.0", () => console.log(`Raha gateway listening on ${port}`));
