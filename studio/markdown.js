// A small Markdown renderer for the character notes (content/characters/<id>/*.md): headings, paragraphs, quotes,
// lists, tables, rules, code, bold, italics and links. Everything is escaped first, so a note can't add markup of its
// own. Links to the web open in a new tab; links into the repository show as plain text.

export function esc(text) {
  return String(text ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

export function inline(text) {
  const codes = [];
  let s = String(text).replace(/`([^`]+)`/g, (_, code) => `\u0000${codes.push(code) - 1}\u0000`);
  s = esc(s);
  s = s.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_, label, url) =>
    /^https?:\/\//.test(url) ? `<a href="${url}" target="_blank" rel="noopener noreferrer">${label}</a>` : `<span class="ref">${label}</span>`);
  s = s.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
  s = s.replace(/(^|[^*\w])\*([^*\s](?:[^*]*[^*\s])?)\*(?!\w)/g, "$1<em>$2</em>");
  s = s.replace(/(^|[^\w])_([^_\s](?:[^_]*[^_\s])?)_(?!\w)/g, "$1<em>$2</em>");
  return s.replace(/\u0000(\d+)\u0000/g, (_, n) => `<code>${esc(codes[n])}</code>`);
}

const LIST = /^\s*([-*+]|\d+[.)])\s+(.*)$/;
const TABLE = /^\s*\|.*\|\s*$/;
const RULE = /^\s*(-{3,}|\*{3,}|_{3,})\s*$/;
const HEADING = /^(#{1,6})\s+(.*?)\s*#*\s*$/;

function cells(line) {
  return line.trim().replace(/^\|/, "").replace(/\|$/, "").split("|").map((c) => c.trim());
}

function startsBlock(line) {
  return HEADING.test(line) || RULE.test(line) || /^\s*>/.test(line) || /^```/.test(line) || LIST.test(line) || TABLE.test(line);
}

// `shift` moves headings down a level or more, to fit under the page's own.
export function markdown(source, shift = 2) {
  const lines = String(source).replace(/\r\n?/g, "\n").split("\n");
  let html = "";
  let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    let m;
    if (!line.trim()) { i++; continue; }
    if (/^```/.test(line)) {
      const code = [];
      for (i++; i < lines.length && !/^```/.test(lines[i]); i++) code.push(lines[i]);
      i++;
      html += `<pre><code>${esc(code.join("\n"))}</code></pre>`;
    } else if ((m = HEADING.exec(line))) {
      const level = Math.min(m[1].length + shift, 6);
      html += `<h${level}>${inline(m[2])}</h${level}>`;
      i++;
    } else if (RULE.test(line)) {
      html += "<hr>";
      i++;
    } else if (/^\s*>/.test(line)) {
      const quote = [];
      for (; i < lines.length && /^\s*>/.test(lines[i]); i++) quote.push(lines[i].replace(/^\s*>\s?/, ""));
      html += `<blockquote>${markdown(quote.join("\n"), shift)}</blockquote>`;
    } else if (TABLE.test(line) && /^\s*\|?\s*:?-{2,}/.test(lines[i + 1] ?? "")) {
      const head = cells(line);
      const rows = [];
      for (i += 2; i < lines.length && TABLE.test(lines[i]); i++) rows.push(cells(lines[i]));
      const blankHead = head.every((c) => !c);
      html += `<div class="table"><table>${blankHead ? "" : `<thead><tr>${head.map((c) => `<th>${inline(c)}</th>`).join("")}</tr></thead>`}` +
        `<tbody>${rows.map((r) => `<tr>${r.map((c) => `<td>${inline(c)}</td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
    } else if (LIST.test(line)) {
      const ordered = /\d/.test(LIST.exec(line)[1]);
      const items = [];
      for (; i < lines.length; i++) {
        const item = LIST.exec(lines[i]);
        if (item) items.push(item[2]);
        else if (lines[i].trim() && /^\s+/.test(lines[i]) && items.length) items[items.length - 1] += " " + lines[i].trim();
        else break;
      }
      const tag = ordered ? "ol" : "ul";
      html += `<${tag}>${items.map((t) => `<li>${inline(t)}</li>`).join("")}</${tag}>`;
    } else {
      const para = [];
      for (; i < lines.length && lines[i].trim() && !(para.length && startsBlock(lines[i])); i++) para.push(lines[i].trim());
      html += `<p>${inline(para.join(" "))}</p>`;
    }
  }
  return html;
}
