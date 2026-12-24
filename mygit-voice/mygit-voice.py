#!/usr/bin/env python3
"""mygit-voice: voice commit helper for the mygit Data Structures project.

Usage:
    python mygit-voice.py <request_file> [--model MODEL] [--port PORT] [--no-browser]
    python mygit-voice.py            (demo: sample staged changes, to try the tool)

The request file holds the staged changes as plain text. The tool opens a page in
the browser, the user talks with a Gemini Live model, and the confirmed commit
message is printed to stdout.

Exit codes:
    0  confirmed - the whole stdout is the commit message
    1  cancelled by the user (or the page was closed)
    2  error - details on stderr

Environment variables:
    GEMINI_API_KEY        Gemini API key from Google AI Studio (asked on the page if missing)
    MYGIT_VOICE_MODEL     Live model id (default: gemini-3.8-live)
    MYGIT_VOICE_DRY_RUN   test mode without browser: a message -> exit 0, "cancel" -> exit 1

Only the Python standard library is used.
"""
import argparse
import http.server
import json
import os
import secrets
import sys
import threading
import time
import webbrowser
from urllib.parse import parse_qs, urlparse

DEFAULT_MODEL = "gemini-3.8-live"
MAX_REQUEST_CHARS = 60000
OPEN_TIMEOUT = 300
IDLE_TIMEOUT = 40
TOTAL_TIMEOUT = 30 * 60

DEMO_REQUEST = """ADDED src/datastructures/MyTrie.java
--- content ---
public class MyTrie {
    private final TrieNode root = new TrieNode();

    public void insert(String word, String commitId) {
        TrieNode node = root;
        for (char c : word.toLowerCase().toCharArray()) {
            node = node.children.computeIfAbsent(c, k -> new TrieNode());
        }
        node.commitIds.add(commitId);
    }

    public java.util.List<String> startsWith(String prefix) { ... }
}

MODIFIED src/service/SearchService.java
--- content ---
public class SearchService {
    private final MyTrie trie;

    public java.util.List<String> searchPrefix(String prefix) {
        return trie.startsWith(prefix.toLowerCase());
    }
}

DELETED src/service/LinearSearch.java
"""


def err(msg):
    print(f"mygit-voice: {msg}", file=sys.stderr, flush=True)


class State:
    token = ""
    config = {}
    status = None
    message = ""
    last_ping = None
    done = threading.Event()
    lock = threading.Lock()


class Handler(http.server.BaseHTTPRequestHandler):
    server_version = "mygit-voice"

    def log_message(self, *args):
        pass

    def _allowed(self):
        host = (self.headers.get("Host") or "").split(":")[0]
        if host not in ("127.0.0.1", "localhost"):
            return False
        token = parse_qs(urlparse(self.path).query).get("t", [""])[0]
        return secrets.compare_digest(token, State.token)

    def _send(self, code, body, ctype):
        data = body.encode("utf-8") if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Referrer-Policy", "no-referrer")
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if not self._allowed():
            return self._send(403, "forbidden", "text/plain; charset=utf-8")
        route = urlparse(self.path).path
        if route == "/":
            return self._send(200, PAGE, "text/html; charset=utf-8")
        if route == "/config":
            return self._send(200, json.dumps(State.config), "application/json; charset=utf-8")
        return self._send(404, "not found", "text/plain; charset=utf-8")

    def do_POST(self):
        if not self._allowed():
            return self._send(403, "forbidden", "text/plain; charset=utf-8")
        route = urlparse(self.path).path
        length = min(int(self.headers.get("Content-Length") or 0), 100000)
        raw = self.rfile.read(length) if length else b""
        if route == "/ping":
            State.last_ping = time.time()
            return self._send(200, "{}", "application/json")
        if route == "/result":
            try:
                body = json.loads(raw.decode("utf-8") or "{}")
            except ValueError:
                return self._send(400, "bad json", "text/plain; charset=utf-8")
            with State.lock:
                if not State.done.is_set():
                    status = body.get("status")
                    message = str(body.get("message") or "").strip()
                    if status == "ok" and message:
                        State.status, State.message = "ok", message
                    elif status == "error":
                        State.status, State.message = "error", message or "unknown error on the page"
                    else:
                        State.status = "cancel"
                    State.done.set()
            return self._send(200, "{}", "application/json")
        return self._send(404, "not found", "text/plain; charset=utf-8")


def main():
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8")
        except (AttributeError, ValueError):
            pass

    parser = argparse.ArgumentParser(description="Voice commit helper for mygit")
    parser.add_argument("request_file", nargs="?", help="text file with the staged changes (omit for demo)")
    parser.add_argument("--model", default=os.environ.get("MYGIT_VOICE_MODEL", DEFAULT_MODEL))
    parser.add_argument("--port", type=int, default=0, help="local port (default: random)")
    parser.add_argument("--no-browser", action="store_true", help="only print the page address")
    args = parser.parse_args()

    demo = args.request_file is None
    if demo:
        request = DEMO_REQUEST
        err("demo mode: using sample staged changes")
    else:
        try:
            with open(args.request_file, encoding="utf-8", errors="replace") as f:
                request = f.read()
        except OSError as e:
            err(f"cannot read request file: {e}")
            return 2
    if not request.strip():
        err("request file is empty (nothing is staged)")
        return 2

    dry = os.environ.get("MYGIT_VOICE_DRY_RUN")
    if dry is not None:
        if dry.strip().lower() == "cancel" or not dry.strip():
            return 1
        sys.stdout.write(dry.strip())
        sys.stdout.flush()
        return 0

    truncated = len(request) > MAX_REQUEST_CHARS
    State.token = secrets.token_urlsafe(24)
    State.config = {
        "model": args.model,
        "key": os.environ.get("GEMINI_API_KEY", "").strip(),
        "request": request[:MAX_REQUEST_CHARS],
        "truncated": truncated,
    }

    try:
        server = http.server.ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    except OSError as e:
        err(f"cannot start local server: {e}")
        return 2
    server.daemon_threads = True
    port = server.server_address[1]
    url = f"http://127.0.0.1:{port}/?t={State.token}"
    threading.Thread(target=server.serve_forever, daemon=True).start()

    err(f"page: {url}")
    if not args.no_browser:
        try:
            webbrowser.open(url)
        except Exception:
            err("could not open the browser; open the address above manually")

    start = time.time()
    code = 2
    try:
        while not State.done.wait(1):
            now = time.time()
            if State.last_ping is None and now - start > OPEN_TIMEOUT:
                err("the page was not opened in time")
                break
            if State.last_ping is not None and now - State.last_ping > IDLE_TIMEOUT:
                State.status = "cancel"
                err("the page was closed")
                break
            if now - start > TOTAL_TIMEOUT:
                err("session timed out")
                break
    except KeyboardInterrupt:
        State.status = "cancel"
        err("interrupted")

    if State.status == "ok":
        if demo:
            err("confirmed commit message (stdout):")
        sys.stdout.write(State.message)
        if demo:
            sys.stdout.write("\n")
        sys.stdout.flush()
        code = 0
    elif State.status == "cancel":
        code = 1
    elif State.status == "error":
        err(State.message)
        code = 2

    time.sleep(0.3)
    server.shutdown()
    if demo:
        err(f"exit code: {code}  (0 = confirmed, 1 = cancelled, 2 = error)")
    return code


PAGE = r"""<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>mygit · کامیت صوتی</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@400;600&family=Vazirmatn:wght@400;600;800&display=swap" rel="stylesheet">
<style>
:root{--navy:#0b1730;--navy2:#12264b;--line:#2a3b63;--orange:#f05032;--orange2:#ff8a3d;--ink:#e8eef9;--muted:#9fb0cf;--green:#2da44e;--red:#ff6b5e;--card:#101f3f;--fa:'Vazirmatn',Tahoma,sans-serif;--mono:'JetBrains Mono',Consolas,monospace}
*{box-sizing:border-box}
[hidden]{display:none !important}
body{margin:0;min-height:100vh;font-family:var(--fa);color:var(--ink);background:radial-gradient(ellipse at 20% 0%,#1b2f5c 0,transparent 55%),linear-gradient(160deg,#0b1730,#0d1d3d);line-height:1.9}
.wrap{max-width:980px;margin:0 auto;padding:28px 18px 40px}
header{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:20px}
.brand{display:flex;align-items:center;gap:12px}
.logo{width:44px;height:44px;border-radius:12px;background:linear-gradient(135deg,var(--orange),#d93e22);display:grid;place-items:center;box-shadow:0 8px 24px rgba(240,80,50,.35)}
.brand h1{margin:0;font-size:1.25rem;font-weight:800}
.brand small{display:block;color:var(--muted);font-family:var(--mono);font-size:.72rem;direction:ltr;text-align:right}
.pill{display:inline-flex;align-items:center;gap:8px;padding:6px 14px;border-radius:999px;border:1px solid var(--line);background:rgba(255,255,255,.05);font-size:.86rem;font-weight:600}
.pill i{width:9px;height:9px;border-radius:50%;background:#5a6b8c}
.pill.listen i{background:var(--green);animation:pulse 1.6s infinite}
.pill.speak i{background:var(--orange2);animation:pulse 1s infinite}
.pill.busy i{background:#d4a72c}
.pill.bad i{background:var(--red)}
@keyframes pulse{0%{box-shadow:0 0 0 0 rgba(255,255,255,.4)}70%{box-shadow:0 0 0 9px rgba(255,255,255,0)}100%{box-shadow:0 0 0 0 rgba(255,255,255,0)}}
.grid{display:grid;grid-template-columns:minmax(0,1.35fr) minmax(0,1fr);gap:16px}
.card{background:var(--card);border:1px solid var(--line);border-radius:18px;padding:16px 18px;min-width:0}
.card h2{margin:0 0 10px;font-size:1rem;font-weight:800;display:flex;align-items:center;gap:8px}
.card h2 span{font-family:var(--mono);font-size:.7rem;color:var(--muted);font-weight:400}
#setup label{display:block;font-size:.86rem;color:var(--muted);margin:8px 0 4px}
input,textarea{width:100%;font:inherit;color:var(--ink);background:#081227;border:1px solid var(--line);border-radius:12px;padding:10px 12px;outline:none}
input:focus,textarea:focus{border-color:var(--orange)}
.ltr{direction:ltr;text-align:left;font-family:var(--mono)}
button{font:inherit;font-weight:800;border:0;border-radius:12px;padding:11px 18px;cursor:pointer;color:#fff;transition:transform .15s,opacity .2s}
button:hover:not(:disabled){transform:translateY(-1px)}
button:disabled{opacity:.45;cursor:default}
.primary{background:linear-gradient(135deg,var(--orange),#d93e22);box-shadow:0 8px 20px rgba(240,80,50,.3)}
.ghost{background:rgba(255,255,255,.07);border:1px solid var(--line)}
.ok{background:linear-gradient(135deg,#2da44e,#1f883d)}
.row{display:flex;gap:10px;flex-wrap:wrap;align-items:center}
#chat{height:340px;overflow-y:auto;display:flex;flex-direction:column;gap:8px;padding:4px 2px}
.b{max-width:86%;padding:8px 13px;border-radius:14px;font-size:.93rem;white-space:pre-wrap;word-break:break-word}
.b.user{align-self:flex-start;background:#1d3566;border-bottom-right-radius:4px}
.b.model{align-self:flex-end;background:#2a1d27;border:1px solid rgba(240,80,50,.35);border-bottom-left-radius:4px}
.b.note{align-self:center;background:transparent;color:var(--muted);font-size:.8rem;text-align:center}
.mic{display:flex;align-items:center;gap:12px;margin-top:12px}
.meter{flex:1;height:8px;border-radius:5px;background:#081227;overflow:hidden;border:1px solid var(--line)}
.meter span{display:block;height:100%;width:0;background:linear-gradient(90deg,var(--green),var(--orange2));transition:width .08s}
#proposal{border-color:rgba(240,80,50,.5)}
#proposal.flash{animation:flash 1.2s}
@keyframes flash{0%{box-shadow:0 0 0 4px rgba(255,138,61,.6)}100%{box-shadow:0 0 0 0 rgba(255,138,61,0)}}
#msg{min-height:110px;resize:vertical;font-size:.95rem}
.hint{color:var(--muted);font-size:.82rem;margin:6px 0 0}
details{margin-top:14px}
summary{cursor:pointer;color:var(--muted);font-size:.86rem}
pre{margin:8px 0 0;max-height:220px;overflow:auto;background:#081227;border:1px solid var(--line);border-radius:12px;padding:10px;font-family:var(--mono);font-size:.74rem;direction:ltr;text-align:left;white-space:pre-wrap}
.err{color:var(--red);font-size:.88rem;margin-top:8px;min-height:1em}
#done{display:none;text-align:center;padding:60px 20px}
#done h2{font-size:1.4rem;margin:0 0 6px}
#count{font-family:var(--mono);color:var(--orange2)}
footer{margin-top:22px;text-align:center;color:#6a7da3;font-size:.76rem;font-family:var(--mono);direction:ltr}
@media (max-width:820px){.grid{grid-template-columns:1fr}#chat{height:260px}}
</style>
</head>
<body>
<div class="wrap">
  <header>
    <div class="brand">
      <div class="logo"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round"><rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/></svg></div>
      <div><h1>کامیت صوتی mygit</h1><small>git commit --voice</small></div>
    </div>
    <div class="pill" id="pill"><i></i><span id="pilltext">آماده</span></div>
  </header>

  <div id="main">
    <div class="grid">
      <section class="card">
        <h2>گفتگو <span>Gemini Live</span></h2>
        <div id="setup">
          <div id="keybox">
            <label for="key">کلید Gemini (از aistudio.google.com)</label>
            <input id="key" type="password" class="ltr" autocomplete="off" placeholder="AIza...">
          </div>
          <label for="model">مدل</label>
          <input id="model" class="ltr">
          <div class="row" style="margin-top:12px">
            <button class="primary" id="start">شروع گفتگو</button>
            <span class="hint">بعد از شروع، اجازه‌ی دسترسی به میکروفون را بدهید. هدفون توصیه می‌شود.</span>
          </div>
        </div>
        <div id="chat" hidden></div>
        <div class="mic" id="microw" hidden>
          <button class="ghost" id="mute">قطع میکروفون</button>
          <div class="meter"><span id="lvl"></span></div>
        </div>
        <div class="row" id="textrow" hidden style="margin-top:10px">
          <input id="text" placeholder="یا اینجا بنویسید و Enter بزنید...">
        </div>
        <div class="err" id="err"></div>
      </section>

      <section class="card" id="proposal">
        <h2>پیام کامیت <span>commit message</span></h2>
        <textarea id="msg" class="ltr" placeholder="type: summary"></textarea>
        <p class="hint">پیام پیشنهادی هوش مصنوعی اینجا نمایش داده می‌شود و قابل ویرایش است. برای ثبت، روی دکمه بزنید یا بگویید «تأیید».</p>
        <div class="row" style="margin-top:10px">
          <button class="ok" id="confirm" disabled>ثبت کامیت</button>
          <button class="ghost" id="cancel">لغو</button>
          <span id="count"></span>
        </div>
        <details>
          <summary>تغییرات staged ارسال‌شده به مدل</summary>
          <pre id="req"></pre>
        </details>
      </section>
    </div>
  </div>

  <div id="done" class="card">
    <h2 id="donetitle"></h2>
    <p class="hint" id="donetext"></p>
  </div>

  <footer>mygit · voice commit helper</footer>
</div>

<script>
{
const T = new URLSearchParams(location.search).get('t') || '';
const WS_URL = 'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent';
const $ = (id) => document.getElementById(id);
const SYSTEM = [
  'You are the voice commit assistant of "mygit", a version control system built by students in a Data Structures course.',
  'Your only job: help the user agree on ONE commit message for the staged changes listed below, then finish.',
  'Conversation rules:',
  '- Speak in the user\'s language (usually Persian). Keep every reply short: one or two sentences.',
  '- At the start, greet briefly, summarize what changed in one sentence, and immediately call propose_commit_message with your best message.',
  '- If the user explains what they did or asks for changes, call propose_commit_message again with the revised message.',
  '- When the user clearly confirms (for example "تأیید", "ثبت کن", "yes", "confirm"), call confirm_commit and then say a very short goodbye.',
  '- Never say the commit is saved unless you called confirm_commit. Do not discuss unrelated topics.',
  'Commit message rules:',
  '- English, Conventional Commits style: "<type>: <summary>", type is one of feat, fix, docs, style, refactor, test, chore.',
  '- Summary in imperative mood, starts lowercase, no trailing period, at most 72 characters.',
  '- Add a body after one empty line only if the user asks for more detail.',
  '- Describe only changes that appear in the staged list. Never invent changes.'
].join('\n');

const TOOLS = [{ functionDeclarations: [
  { name: 'propose_commit_message',
    description: 'Show a proposed commit message on the user\'s screen. Call it again with a revised message whenever the user asks for changes.',
    parameters: { type: 'OBJECT', properties: { message: { type: 'STRING', description: 'The full commit message in English.' } }, required: ['message'] } },
  { name: 'confirm_commit',
    description: 'Save the commit with the message currently shown on screen. Call only when the user clearly confirms.' }
] }];

let cfg = null, ws = null, setupDone = false, variant = 0, finished = false;
let micCtx = null, micStream = null, micNode = null, muted = false;
let playCtx = null, playTime = 0, sources = [];
let bubble = null, bubbleRole = '';
let countdown = null;

function status(cls, text) { $('pill').className = 'pill ' + cls; $('pilltext').textContent = text; }
function showErr(t) { $('err').textContent = t || ''; }

function say(role, text, append) {
  const chat = $('chat');
  if (append && bubble && bubbleRole === role) bubble.textContent += text;
  else {
    bubble = document.createElement('div');
    bubble.className = 'b ' + role;
    bubble.textContent = text;
    bubbleRole = role;
    chat.appendChild(bubble);
  }
  if (role === 'note') { bubble = null; bubbleRole = ''; }
  chat.scrollTop = chat.scrollHeight;
}

async function post(path, body) {
  return fetch(path + '?t=' + encodeURIComponent(T), {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body || {}), keepalive: true
  });
}

function toB64(buf) {
  const u = new Uint8Array(buf); let s = '';
  for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode.apply(null, u.subarray(i, i + 0x8000));
  return btoa(s);
}

function send(obj) { if (ws && ws.readyState === 1) ws.send(JSON.stringify(obj)); }

const WORKLET = `
class Capture extends AudioWorkletProcessor {
  constructor() { super(); this.ratio = sampleRate / 16000; this.buf = new Int16Array(1600); this.n = 0; this.pos = 0; }
  process(inputs) {
    const ch = inputs[0] && inputs[0][0];
    if (!ch) return true;
    let t = this.pos;
    while (t < ch.length) {
      const i = Math.floor(t), f = t - i;
      const a = ch[i], b = i + 1 < ch.length ? ch[i + 1] : a;
      let v = Math.max(-1, Math.min(1, a + (b - a) * f));
      this.buf[this.n++] = v < 0 ? v * 0x8000 : v * 0x7fff;
      if (this.n === this.buf.length) { this.port.postMessage(this.buf.buffer.slice(0)); this.n = 0; }
      t += this.ratio;
    }
    this.pos = t - ch.length;
    return true;
  }
}
registerProcessor('pcm-capture', Capture);`;

async function startMic() {
  try {
    micStream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true, autoGainControl: true } });
  } catch (e) {
    say('note', 'دسترسی به میکروفون ممکن نشد. می‌توانید با نوشتن ادامه دهید.');
    $('microw').hidden = true;
    return;
  }
  micCtx = new AudioContext();
  const url = URL.createObjectURL(new Blob([WORKLET], { type: 'application/javascript' }));
  await micCtx.audioWorklet.addModule(url);
  const src = micCtx.createMediaStreamSource(micStream);
  micNode = new AudioWorkletNode(micCtx, 'pcm-capture');
  const sink = micCtx.createGain(); sink.gain.value = 0;
  src.connect(micNode); micNode.connect(sink); sink.connect(micCtx.destination);
  if (!ws || ws.readyState > 1) { stopMic(); return; }
  micNode.port.onmessage = (e) => {
    const pcm = new Int16Array(e.data);
    let sum = 0; for (let i = 0; i < pcm.length; i += 4) sum += pcm[i] * pcm[i];
    $('lvl').style.width = muted ? '0%' : Math.min(100, Math.sqrt(sum / (pcm.length / 4)) / 60) + '%';
    if (muted || !setupDone) return;
    send({ realtimeInput: { audio: { data: toB64(e.data), mimeType: 'audio/pcm;rate=16000' } } });
  };
  $('microw').hidden = false;
}

function stopMic() {
  if (micStream) micStream.getTracks().forEach((t) => t.stop());
  if (micCtx) micCtx.close().catch(() => {});
  micStream = null; micCtx = null; micNode = null;
}

function play(b64) {
  if (!playCtx) return;
  const bin = atob(b64);
  const n = bin.length >> 1;
  if (!n) return;
  const bytes = new Uint8Array(n * 2);
  for (let i = 0; i < n * 2; i++) bytes[i] = bin.charCodeAt(i);
  const view = new DataView(bytes.buffer);
  const buf = playCtx.createBuffer(1, n, 24000);
  const ch = buf.getChannelData(0);
  for (let i = 0; i < n; i++) ch[i] = view.getInt16(i * 2, true) / 32768;
  const src = playCtx.createBufferSource();
  src.buffer = buf; src.connect(playCtx.destination);
  const now = playCtx.currentTime;
  if (playTime < now + 0.03) playTime = now + 0.05;
  src.start(playTime);
  playTime += buf.duration;
  sources.push(src);
  status('speak', 'در حال صحبت');
  src.onended = () => {
    sources = sources.filter((s) => s !== src);
    if (!sources.length && !finished) status('listen', 'در حال گوش دادن');
  };
}

function stopPlayback() {
  sources.forEach((s) => { try { s.stop(); } catch (_) {} });
  sources = []; playTime = 0;
}

function setupMessage() {
  const setup = {
    model: 'models/' + $('model').value.trim(),
    systemInstruction: { parts: [{ text: SYSTEM + '\n\n--- STAGED CHANGES ---\n' + cfg.request }] },
    tools: TOOLS,
    inputAudioTranscription: {},
    outputAudioTranscription: {}
  };
  if (variant === 0) setup.generationConfig = { responseModalities: ['AUDIO'] };
  else setup.responseModalities = ['AUDIO'];
  return { setup };
}

function connect(key) {
  setupDone = false;
  status('busy', 'در حال اتصال');
  ws = new WebSocket(WS_URL + '?key=' + encodeURIComponent(key));
  ws.onopen = () => send(setupMessage());
  ws.onmessage = async (ev) => {
    const text = typeof ev.data === 'string' ? ev.data : await ev.data.text();
    let msg; try { msg = JSON.parse(text); } catch (_) { return; }
    handle(msg);
  };
  ws.onclose = (ev) => {
    if (finished) return;
    const reason = ev.reason || '';
    if (!setupDone && variant === 0 && !/key|permission|not found|quota|exhausted|location|region/i.test(reason)) {
      variant = 1;
      connect(key);
      return;
    }
    stopMic(); stopPlayback();
    $('microw').hidden = true;
    $('textrow').hidden = true;
    $('chat').hidden = !$('chat').children.length;
    status('bad', 'قطع شد');
    let hint = 'اتصال قطع شد.';
    if (/key/i.test(reason)) hint = 'کلید Gemini معتبر نیست.';
    else if (/not found|model/i.test(reason)) hint = 'نام مدل معتبر نیست. نام مدل را بررسی کنید.';
    else if (/quota|exhausted|rate/i.test(reason)) hint = 'سقف استفاده‌ی رایگان پر شده است. کمی بعد دوباره امتحان کنید.';
    showErr(hint + (reason ? ' (' + reason + ')' : '') + ' می‌توانید پیام را دستی بنویسید و ثبت کنید.');
    $('start').disabled = false;
    $('setup').hidden = false;
  };
}

function handle(msg) {
  if (msg.setupComplete) {
    setupDone = true;
    status('listen', 'در حال گوش دادن');
    say('note', 'متصل شد. صحبت کنید.');
    send({ realtimeInput: { text: 'Start the session now.' } });
    return;
  }
  if (msg.serverContent) {
    const sc = msg.serverContent;
    if (sc.interrupted) stopPlayback();
    if (sc.inputTranscription && sc.inputTranscription.text) say('user', sc.inputTranscription.text, true);
    if (sc.outputTranscription && sc.outputTranscription.text) say('model', sc.outputTranscription.text, true);
    const parts = (sc.modelTurn && sc.modelTurn.parts) || [];
    parts.forEach((p) => { if (p.inlineData && p.inlineData.data) play(p.inlineData.data); });
    if (sc.turnComplete) { bubble = null; bubbleRole = ''; }
  }
  if (msg.toolCall && msg.toolCall.functionCalls) {
    const responses = msg.toolCall.functionCalls.map((fc) => ({ id: fc.id, name: fc.name, response: { result: runTool(fc) } }));
    send({ toolResponse: { functionResponses: responses } });
  }
  if (msg.goAway) say('note', 'جلسه به‌زودی تمام می‌شود.');
}

function runTool(fc) {
  if (fc.name === 'propose_commit_message') {
    const m = String((fc.args && fc.args.message) || '').trim();
    if (!m) return 'The message was empty. Propose a real message.';
    propose(m);
    return 'The message is now shown on screen. Ask the user to confirm it or request changes.';
  }
  if (fc.name === 'confirm_commit') {
    if (!$('msg').value.trim()) return 'No message is on screen yet. Propose one first.';
    autoConfirm();
    return 'The commit is being saved. Say a very short goodbye.';
  }
  return 'Unknown function.';
}

function propose(m) {
  clearCountdown();
  $('msg').value = m;
  $('confirm').disabled = false;
  const p = $('proposal');
  p.classList.remove('flash'); void p.offsetWidth; p.classList.add('flash');
}

function clearCountdown() {
  if (countdown) { clearInterval(countdown); countdown = null; }
  $('count').textContent = '';
}

function autoConfirm() {
  clearCountdown();
  let n = 3;
  $('count').textContent = 'ثبت خودکار تا ' + n + ' ثانیه';
  countdown = setInterval(() => {
    n -= 1;
    if (n <= 0) { clearCountdown(); finish('ok'); }
    else $('count').textContent = 'ثبت خودکار تا ' + n + ' ثانیه';
  }, 1000);
}

async function finish(kind) {
  if (finished) return;
  const message = $('msg').value.trim();
  if (kind === 'ok' && !message) { showErr('پیام کامیت خالی است.'); return; }
  finished = true;
  clearCountdown();
  try { await post('/result', { status: kind, message }); } catch (_) {}
  setTimeout(() => { if (ws) ws.close(); stopMic(); stopPlayback(); }, kind === 'ok' ? 1500 : 0);
  $('main').hidden = true;
  $('done').style.display = 'block';
  status(kind === 'ok' ? 'listen' : 'bad', kind === 'ok' ? 'ثبت شد' : 'لغو شد');
  $('donetitle').textContent = kind === 'ok' ? 'پیام کامیت ارسال شد ✓' : 'کامیت لغو شد';
  $('donetext').textContent = 'می‌توانید این صفحه را ببندید و به برنامه برگردید.';
}

async function begin() {
  showErr('');
  const key = cfg.key || $('key').value.trim();
  if (!key) { showErr('کلید Gemini را وارد کنید.'); return; }
  if (!$('model').value.trim()) { showErr('نام مدل را وارد کنید.'); return; }
  $('start').disabled = true;
  $('setup').hidden = true;
  $('chat').hidden = false;
  $('textrow').hidden = false;
  try { playCtx = playCtx || new AudioContext(); await playCtx.resume(); } catch (_) { playCtx = null; }
  variant = 0;
  connect(key);
  startMic();
}

$('start').onclick = begin;
$('confirm').onclick = () => finish('ok');
$('cancel').onclick = () => finish('cancel');
$('msg').addEventListener('input', () => { $('confirm').disabled = !$('msg').value.trim(); clearCountdown(); });
$('mute').onclick = () => {
  muted = !muted;
  $('mute').textContent = muted ? 'وصل میکروفون' : 'قطع میکروفون';
  if (muted) send({ realtimeInput: { audioStreamEnd: true } });
};
$('text').addEventListener('keydown', (e) => {
  if (e.key !== 'Enter') return;
  const v = $('text').value.trim();
  if (!v || !setupDone) return;
  say('user', v);
  bubble = null;
  send({ realtimeInput: { text: v } });
  $('text').value = '';
});

fetch('/config?t=' + encodeURIComponent(T)).then((r) => r.json()).then((c) => {
  cfg = c;
  $('model').value = c.model || '';
  $('keybox').hidden = !!c.key;
  $('req').textContent = c.request + (c.truncated ? '\n\n[... truncated ...]' : '');
  $('confirm').disabled = true;
}).catch(() => showErr('ارتباط با برنامه برقرار نشد. صفحه را از نشانی چاپ‌شده در ترمینال باز کنید.'));

setInterval(() => { if (!finished) post('/ping').catch(() => {}); }, 5000);
post('/ping').catch(() => {});

window.__mygitVoice = { propose, autoConfirm, finish };
}
</script>
</body>
</html>
"""

if __name__ == "__main__":
    sys.exit(main())
