// BUI node driver shim: line-delimited EDN over stdio, Playwright verbs.
// Verbs: :goto :click :fill :type :press :screenshot. Targets are
// {:sel :css|:test-id|:role|:name :value ...}; :test-id maps to
// [data-test-id="..."], :role/:name to a role-based selector.
"use strict";
const { chromium } = require("playwright");
const readline = require("readline");

function parse(s) {
  let i = 0;
  function ws() { while (i < s.length && /[\s,]/.test(s[i])) i++; }
  function atom() {
    ws();
    if (s[i] === '"') { i++; let v = ""; while (s[i] !== '"') { if (s[i] === "\\") i++; v += s[i++]; } i++; return v; }
    if (s[i] === ":") { i++; let v = ""; while (i < s.length && /[^ \]},")]/.test(s[i])) v += s[i++]; return ":" + v; }
    let v = ""; while (i < s.length && /[^ \]},")]/.test(s[i])) v += s[i++];
    if (/^-?\\d+(\\.\\d+)?$/.test(v)) return parseFloat(v);
    return v === "true" ? true : v === "false" ? false : v;
  }
  function val() {
    ws();
    if (s[i] === "{") { i++; const m = {}; ws();
      while (s[i] !== "}") { const k = atom(); ws(); m[k] = val(); ws(); }
      i++; return m; }
    if (s[i] === "[") { i++; const a = []; ws();
      while (s[i] !== "]") { a.push(val()); ws(); }
      i++; return a; }
    return atom();
  }
  return val();
}

function selOf(t) {
  if (!t) return null;
  if (t[":test-id"]) return `[data-test-id="${t[":test-id"]}"]`;
  if (t[":css"]) return t[":css"];
  if (t[":role"]) return `[role="${t[":role"]}"]`;
  switch (t[":sel"]) {
    case ":css": return t[":value"];
    case ":test-id": return `[data-test-id="${t[":value"]}"]`;
    case ":role": return `[role="${t[":value"]}"]`;
    default: return t[":value"];
  }
}

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  const out = (m) => process.stdout.write(JSON.stringify(ednOut(m)) + "\n");
  function ednOut(m) { return m; }
  const rl = readline.createInterface({ input: process.stdin });
  rl.on("close", async () => { await browser.close(); process.exit(0); });
  rl.on("line", async (line) => {
    if (!line.trim()) return;
    let msg; try { msg = parse(line); } catch (e) { return; }
    try {
      const tgt = msg[":args"][":target"] || msg[":target"];
      let r = true;
      switch (msg[":verb"]) {
        case ":goto": await page.goto(msg[":args"][":url"]); break;
        case ":click": await page.click(selOf(tgt)); break;
        case ":fill": await page.fill(selOf(tgt), msg[":args"][":text"]); break;
        case ":type": await page.type(selOf(tgt), msg[":args"][":text"]); break;
        case ":press": await page.keyboard.press(msg[":args"][":key"]); break;
        case ":screenshot": r = (await page.screenshot()).toString("base64"); break;
        case ":title": r = await page.title(); break;
        case ":text": r = await page.textContent(selOf(tgt)); break;
        case ":count": r = await page.locator(selOf(tgt)).count(); break;
        case ":value": r = await page.inputValue(selOf(tgt)); break;
        case ":visible": r = await page.isVisible(selOf(tgt)); break;
        case ":attr": r = await page.getAttribute(selOf(tgt), msg[":args"][":name"]); break;
        case ":sem": {
          const a = msg[":args"];
          r = await page.evaluate(([id, action, text]) => {
            if (!window.__cui) return false;
            if (action === 0) return window.__cui.click(id);
            if (action === 3) return window.__cui.fill(id, text);
            return true;
          }, [a[":id"], a[":action"], a[":text"]]);
          break;
        }
        case ":sem-tree": r = await page.evaluate(() => (window.__cui ? window.__cui.tree() : null)); break;
        default: throw new Error("unknown verb " + msg[":verb"]);
      }
      process.stdout.write("{:id " + msg[":id"] + " :result " + (typeof r === "string" ? JSON.stringify(r) : r) + "}\n");
    } catch (e) {
      process.stdout.write("{:id " + msg[":id"] + " :error " + JSON.stringify(String(e.message || e)) + "}\n");
    }
  });
})();
