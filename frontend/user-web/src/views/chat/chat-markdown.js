/**
 * Small, dependency-free Markdown-lite renderer for chat answers.
 *
 * SAFETY: every piece of model text is HTML-escaped BEFORE the tiny set of
 * formatting replacements below. Raw HTML and links are never passed through.
 * Supports paragraphs, H1–H3, ordered/unordered lists, bold/italic, inline
 * code, fenced code blocks, blockquotes, and a plain-text fallback.
 */
export function escapeHtml(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function inlineMd(text) {
  let s = escapeHtml(text)
  s = s.replace(/`([^`]+)`/g, '<code>$1</code>')
  s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  s = s.replace(/(^|[^*])\*([^*]+)\*(?!\*)/g, '$1<em>$2</em>')
  return s
}

function codeBlockHtml(lang, code) {
  const label = lang ? escapeHtml(lang) : 'text'
  return `<div class="codeblock"><div class="codeblock__bar"><span>${label}</span><button type="button" class="codeblock__copy" data-copy-code>复制</button></div><pre><code>${escapeHtml(code)}</code></pre></div>`
}

export function mdToHtml(source) {
  const lines = String(source == null ? '' : source).replace(/\r\n?/g, '\n').split('\n')
  const out = []
  let para = []
  let list = null
  let code = null

  function flushPara() {
    if (!para.length) return
    out.push(`<p>${inlineMd(para.join(' '))}</p>`)
    para = []
  }
  function closeList() {
    if (!list) return
    out.push(`</${list}>`)
    list = null
  }
  function flushCode() {
    if (!code) return
    out.push(codeBlockHtml(code.lang, code.lines.join('\n')))
    code = null
  }

  for (const raw of lines) {
    const line = raw.replace(/\s+$/, '')
    if (code) {
      if (/^\s*```/.test(line)) flushCode()
      else code.lines.push(raw)
      continue
    }
    if (/^\s*```/.test(line)) {
      flushPara(); closeList()
      code = { lang: line.replace(/^\s*```/, '').trim(), lines: [] }
      continue
    }
    if (!line.trim()) {
      flushPara(); closeList()
      continue
    }
    const heading = line.match(/^\s{0,3}(#{1,3})\s+(.+)$/)
    if (heading) {
      flushPara(); closeList()
      const level = heading[1].length
      out.push(`<h${level}>${inlineMd(heading[2])}</h${level}>`)
      continue
    }
    const ul = line.match(/^\s{0,3}[-*]\s+(.+)$/)
    if (ul) {
      flushPara()
      if (list !== 'ul') { closeList(); out.push('<ul>'); list = 'ul' }
      out.push(`<li>${inlineMd(ul[1])}</li>`)
      continue
    }
    const ol = line.match(/^\s{0,3}\d+[.)]\s+(.+)$/)
    if (ol) {
      flushPara()
      if (list !== 'ol') { closeList(); out.push('<ol>'); list = 'ol' }
      out.push(`<li>${inlineMd(ol[1])}</li>`)
      continue
    }
    if (/^\s{0,3}>\s?/.test(line)) {
      flushPara(); closeList()
      out.push(`<blockquote>${inlineMd(line.replace(/^\s{0,3}>\s?/, ''))}</blockquote>`)
      continue
    }
    closeList()
    para.push(line.trim())
  }
  flushPara(); closeList(); flushCode()
  return out.join('')
}
