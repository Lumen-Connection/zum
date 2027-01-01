// Lê a fala de um balão em inglês, ou em outro idioma baixado, e devolve em português, tudo no aparelho.
// Leitura: Tesseract (Apache 2.0). Tradução: OPUS-MT, de Helsinki-NLP (Apache 2.0).
const Tradutor = (() => {
  const base = window.TRADUCAO || './';
  let olho, lingua, processos = { olho: [], lingua: [] };
  // Idioma do balão. Inglês vem no app; os outros são pacotes que a pessoa baixa (Pacotes.java) e passam pelo inglês no caminho.
  // de: modelo que leva até o inglês. letras: o que o Tesseract usa. Japonês tem leitor próprio, que entende coluna em pé.
  const IDIOMAS = { en: { letras: 'eng' }, es: { letras: 'spa', de: 'romance' }, fr: { letras: 'fra', de: 'romance' }, it: { letras: 'ita', de: 'romance' }, de: { letras: 'deu', de: 'deen' }, ja: { de: 'jaen' } };
  const MODELO = ['config.json', 'generation_config.json', 'tokenizer.json', 'tokenizer_config.json', 'encoder_model_quantized.onnx', 'decoder_model_merged_quantized.onnx'];
  let qual = 'en';
  // Tudo passa por uma fila: trocar de idioma ou soltar a memória só acontece entre um balão e outro.
  let vez = 0, fila = Promise.resolve();
  const emFila = f => some(fila = fila.catch(() => {}).then(f));
  function larga(soOlho) { olho = null; processos.olho.splice(0).forEach(w => w.terminate()); if (!soOlho) { lingua = null; processos.lingua.splice(0).forEach(w => w.terminate()); } }
  function usa(id) { if (!IDIOMAS[id]) throw Error('idioma ' + id); if (id !== qual) { larga(IDIOMAS[id].de === IDIOMAS[qual].de); qual = id; } } // espanhol, francês e italiano dividem o modelo
  // Voltou para a estante: devolve a memória ao celular, a não ser que a pessoa já tenha aberto outro quadrinho.
  function solta() { const eu = ++vez; return emFila(() => { if (eu === vez) larga(); }); }
  const some = p => { p.catch(() => {}); return p; };
  // No Android, só a página consegue abrir os arquivos do app: ela carrega e entrega aos processos de trás.
  const pega = async f => { const r = await fetch(base + f); if (!r.ok) throw Error('falta ' + f); return r.blob(); };
  // Processo de trás que recebe { id, ... } e responde { id, r } ou { id, erro }.
  function processo(nome, papel, caiu) {
    const w = new Worker(base + nome, { type: 'module' }), esp = new Map(); let n = 0; processos[papel].push(w);
    w.onmessage = ({ data: d }) => { const p = esp.get(d.id); esp.delete(d.id); d.erro ? p[1](Error(d.erro)) : p[0](d.r); };
    w.onerror = e => { for (const p of esp.values()) p[1](Error(e.message || nome)); esp.clear(); caiu(); };
    return m => new Promise((a, b) => { esp.set(++n, [a, b]); w.postMessage({ id: n, ...m }); });
  }
  const junta = async fs => Object.fromEntries(await Promise.all(fs.map(async ([k, f]) => [k, await pega(f)])));
  const ORT = ['ort.wasm.bundle.min.mjs', 'ort-wasm-simd-threaded.wasm'].map(f => [f, f]);
  function abreOlho() {
    if (qual === 'ja') return olho ??= some((async () => {
      const pede = processo('manga-worker.js', 'olho', () => olho = null);
      await pede({ arquivos: await junta([...ORT, ...['encoder_model_quantized.onnx', 'decoder_model_quantized.onnx', 'vocab.txt'].map(f => [f, 'pacote/manga-' + f])]) });
      return { recognize: async cv => ({ data: await pede({ img: cv.getContext('2d').getImageData(0, 0, cv.width, cv.height) }) }) };
    })().catch(e => { olho = null; throw e; }));
    return olho ??= some((async () => {
      const cod = IDIOMAS[qual].letras;
      if (!window.Tesseract) await new Promise((a, b) => { const e = document.createElement('script'); e.src = base + 'tesseract.min.js'; e.onload = a; e.onerror = () => b(Error('leitor')); document.head.append(e); });
      let nucleoUrl; const [nucleo, letras] = await Promise.all(['tesseract-core-simd-lstm.wasm.js', (qual === 'en' ? '' : 'pacote/') + cod + '.traineddata'].map(pega));
      const w = await Tesseract.createWorker([{ code: cod, data: new Uint8Array(await letras.arrayBuffer()) }], 1, { workerPath: base + 'tesseract-worker.min.js', corePath: (nucleoUrl = URL.createObjectURL(nucleo)) + '#.js', gzip: false, workerBlobURL: false, cacheMethod: 'none' });
      processos.olho.push(w); URL.revokeObjectURL(nucleoUrl); await w.setParameters({ tessedit_pageseg_mode: '6', user_defined_dpi: '300' }); return w;
    })().catch(e => { olho = null; throw e; }));
  }
  function abreLingua() {
    return lingua ??= some((async () => {
      const de = IDIOMAS[qual].de, pede = processo('tradutor-worker.js', 'lingua', () => lingua = null);
      await pede({ ts: ['Hi.'], arquivos: await junta([['transformers.web.min.js', 'transformers.web.min.js'], ...ORT, ...MODELO.map(f => ['enpt/' + f, f]), ...(de ? MODELO.map(f => ['de/' + f, `pacote/${de}-${f}`]) : [])]) });
      return (ts, de) => pede({ ts, de });
    })().catch(e => { lingua = null; throw e; }));
  }
  // Uma frase por vez: em falas com duas frases o modelo às vezes esquece a segunda.
  const frases = t => qual === 'ja' ? t.match(/[^。！？!?]+[。！？!?]*|[。！？!?]+/gu) || [] : frasesDe(t);
  const frasesDe = t => t.split(/(?<=[!?]["']?|[^.]\.["']?|\.{2,}["']?(?=\s+\p{Lu}))\s+/u).filter(Boolean);
  // Interjeição solta faz o modelo inventar frase: estas têm resposta fixa.
  const soltas = { huh: 'Hã', hey: 'Ei', wow: 'Uau', oh: 'Oh', ah: 'Ah', aah: 'Aah', uh: 'Hã', um: 'Hum', er: 'Hum', hm: 'Hum', hmm: 'Hmm', ugh: 'Argh', argh: 'Argh', ouch: 'Ai', ow: 'Ai', whoa: 'Opa', oops: 'Ops', phew: 'Ufa', yikes: 'Caramba', gosh: 'Nossa', shh: 'Shh', psst: 'Psiu', eek: 'Aaai', yay: 'Eba', yep: 'Sim', yes: 'Sim', yeah: 'Sim', nope: 'Não', no: 'Não', hi: 'Oi', hello: 'Olá', bye: 'Tchau', ok: 'Tá bom', okay: 'Tá bom', 'uh-huh': 'Aham', 'uh-oh': 'Ih', 'ha ha': 'Ha ha', haha: 'Haha', what: 'O quê', why: 'Por quê', damn: 'Droga', help: 'Socorro' };
  const fixa = f => { if (!/\p{L}/u.test(f)) return f; const m = f.match(/^(\P{L}*)([a-z][a-z -]*?)(\P{L}*)$/iu), v = m && soltas[m[2].toLowerCase()]; return v && m[1] + v + m[3]; };
  // Estas são iguais em todo idioma de alfabeto latino, e o modelo também se perde nelas.
  const RISO = /^\P{L}*(?:[ao]+h+|h[aeiou]+h*|(?:h[aeiou] ?){2,}|hm+|s?h{2,})\P{L}*$/iu;
  async function paraIngles(ts) {
    const p = ts.map(frases), vai = f => /\p{L}/u.test(f) && !RISO.test(f), falta = p.flat().filter(vai), r = falta.length ? await (await abreLingua())(falta, true) : []; let i = 0;
    return p.map(fs => fs.map(f => vai(f) ? r[i++].trim() : f).join(' '));
  }
  async function traduz(ts) {
    if (qual !== 'en') ts = await paraIngles(ts);
    const p = ts.map(frasesDe), falta = p.flat().filter(f => !fixa(f)), r = falta.length ? await (await abreLingua())(falta) : []; let i = 0;
    return p.map(fs => fs.map(f => fixa(f) || r[i++].trim()).join(' '));
  }

  // Separa o balão em: fora, papel e tinta das letras. O contorno é tinta que encosta no lado de fora.
  function separa(cv) {
    const w = cv.width, h = cv.height, d = cv.getContext('2d', { willReadFrequently: true }).getImageData(0, 0, w, h).data, N = w * h;
    const lum = new Uint8Array(N), hist = new Uint32Array(256);
    for (let i = 0; i < N; i++) { lum[i] = .3 * d[i * 4] + .59 * d[i * 4 + 1] + .11 * d[i * 4 + 2]; if (d[i * 4 + 3] > 200) hist[lum[i]]++; }
    let papel = 255, m = 0; for (let v = 120; v < 256; v++) { const s = hist[v] + (hist[v - 1] || 0) + (hist[v + 1] || 0); if (s > m) { m = s; papel = v; } }
    let r = 0, g = 0, b = 0, n = 0; for (let i = 0; i < N; i++) if (d[i * 4 + 3] > 200 && Math.abs(lum[i] - papel) < 6) { r += d[i * 4]; g += d[i * 4 + 1]; b += d[i * 4 + 2]; n++; }
    const fora = new Uint8Array(N), q = [], corte = papel - 45;
    const poe = i => { if (!fora[i] && (d[i * 4 + 3] < 200 || lum[i] < corte)) { fora[i] = 1; q.push(i); } };
    for (let i = 0; i < N; i++) if (d[i * 4 + 3] < 200) { fora[i] = 1; q.push(i); }
    for (let x = 0; x < w; x++) { poe(x); poe(N - 1 - x); } for (let y = 0; y < h; y++) { poe(y * w); poe(y * w + w - 1); }
    while (q.length) { const i = q.pop(), x = i % w; if (x) poe(i - 1); if (x < w - 1) poe(i + 1); if (i >= w) poe(i - w); if (i < N - w) poe(i + w); }
    return { w, h, lum, fora, papel, corte, cor: n ? [r / n, g / n, b / n].map(Math.round) : [255, 255, 255] };
  }
  // Só as letras, preto no branco, com folga em volta e na altura em que o leitor acerta mais.
  function limpa(s, emPe) {
    const { w, h, lum, fora, papel, corte } = s; let x0 = w, x1 = 0, y0 = h, y1 = 0; const linhas = new Uint32Array(h);
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const i = y * w + x; if (!fora[i] && lum[i] < corte) { linhas[y]++; if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; } }
    if (x1 <= x0) return null;
    const alt = [];
    if (emPe) { for (let x = x0, a = -1; x <= x1 + 1; x++) { let tem = false; if (x <= x1) for (let y = y0; y <= y1 && !tem; y++) tem = !fora[y * w + x] && lum[y * w + x] < corte; if (tem) { if (a < 0) a = x; } else if (a >= 0) { alt.push(x - a); a = -1; } } }
    else for (let y = y0, a = -1; y <= y1 + 1; y++) { if (y <= y1 && linhas[y]) { if (a < 0) a = y; } else if (a >= 0) { alt.push(y - a); a = -1; } }
    alt.sort((a, b) => a - b); const altura = alt[alt.length >> 1], k = emPe ? 1 : Math.max(.3, Math.min(3, 42 / altura)), f = 24;
    const t = document.createElement('canvas'); t.width = x1 - x0 + 1; t.height = y1 - y0 + 1; const c = t.getContext('2d'), im = c.createImageData(t.width, t.height);
    for (let y = 0; y < t.height; y++) for (let x = 0; x < t.width; x++) { const i = (y + y0) * w + x + x0, j = (y * t.width + x) * 4, v = fora[i] ? 255 : Math.min(255, lum[i] * 255 / papel); im.data[j] = im.data[j + 1] = im.data[j + 2] = v; im.data[j + 3] = 255; }
    c.putImageData(im, 0, 0);
    const o = document.createElement('canvas'); o.width = t.width * k + f * 2; o.height = t.height * k + f * 2; const oc = o.getContext('2d'); oc.fillStyle = '#fff'; oc.fillRect(0, 0, o.width, o.height); oc.imageSmoothingQuality = 'high'; oc.drawImage(t, f, f, t.width * k, t.height * k);
    return { cv: o, x: (x0 + x1) / 2, y: (y0 + y1) / 2, altura };
  }
  // Deslizes comuns da leitura: número no meio da palavra, apóstrofo perdido, "I" lido como "T".
  const semApostrofo = { dont: "don't", didnt: "didn't", doesnt: "doesn't", cant: "can't", couldnt: "couldn't", wouldnt: "wouldn't", shouldnt: "shouldn't", isnt: "isn't", arent: "aren't", wasnt: "wasn't", werent: "weren't", havent: "haven't", hasnt: "hasn't", hadnt: "hadn't", aint: "ain't", im: "I'm", ive: "I've", youre: "you're", youve: "you've", youll: "you'll", theyre: "they're", theyve: "they've", theyll: "they'll", weve: "we've", thats: "that's", whats: "what's", theres: "there's", hes: "he's", shes: "she's", wheres: "where's" };
  const nomes = new Set('adam alex alice amy andrew anna anne arthur barbara ben betty bob brian bruce carl carol charles charlie chris clark dan daniel david diana donna doug eddie edward ellen emily emma eric frank fred gary george greg hank harold harry helen henry howard jack jacob james jane janet jason jean jeff jennifer jenny jerry jessica jim jimmy joe john johnny jonathan joseph julia karen kate kevin larry laura lee linda lisa louis lucy luke maria marie martin mary matt michael mike nancy nathan nick oliver oscar pamela patrick paul peter philip rachel ralph richard robert robin roger ron sam samantha sandra sarah scott sean sharon simon sophia stan stephen steve steven susan ted thomas tim tom tommy tony victor vincent walter wendy william'.split(' '));
  function conserta(t) {
    return t.replace(/\b(?=\w*[a-z])(?=\w*\d)[a-z\d]{2,}\b(?!:)/gi, m => /^\d+(st|nd|rd|th|s|am|pm|km|m)$/i.test(m) ? m : m.replace(/[60158]/g, d => ({ 6: 'g', 0: 'o', 1: 'i', 5: 's', 8: 'b' })[d]))
      .replace(/^T (?=[a-z])/, 'I ').replace(/^Ts (?=[a-z])/, 'Is ').replace(/^Tt('s|'ll)?(?= )/, 'It$1')
      .replace(/\b[a-z]+\b(?!')/gi, m => { const k = m.toLowerCase(), c = semApostrofo[k]; if (c) return /^[A-Z]/.test(m) ? c[0].toUpperCase() + c.slice(1) : c; return m === k && nomes.has(k) ? m[0].toUpperCase() + m.slice(1) : m; });
  }
  // Gibi escreve tudo em maiúsculas, e o tradutor se perde nelas: volta para a escrita comum.
  function arruma(t) {
    if (qual === 'ja') return t.replace(/\s+/g, '').replace(/[．.]{2,}|…+/g, '…');
    const en = qual === 'en';
    t = t.replace(/[‘’`´]/g, "'").replace(/[“”]/g, '"').replace(/(\p{L})[-‐]\s*\n\s*(\p{L})/gu, '$1$2').replace(/\s+/g, ' ').replace(/[|\\_~<>{}\[\]=*]/g, m => m === '|' ? 'I' : '').trim();
    const mai = (t.match(/\p{Lu}/gu) || []).length, min = (t.match(/\p{Ll}/gu) || []).length;
    if (mai > min) t = t.toLowerCase();
    t = t.replace(/(^|[.!?…]["']?\s+|^["'¿¡.\-… ]+)(\p{Ll})/gu, (m, a, b) => a + b.toUpperCase()).replace(/\s+([,.!?…])/g, '$1').trim();
    return en ? conserta(t.replace(/\bi\b(?=['\s,.!?…-]|$)/g, 'I')) : t;
  }
  async function le(cv) {
    const s = separa(cv), l = limpa(s, qual === 'ja'); if (!l) return null;
    const r = (await (await abreOlho()).recognize(l.cv)).data;
    return { s, l, cru: r.text, certeza: r.confidence, texto: arruma(r.text) };
  }

  // Escreve o português dentro do próprio balão, com a maior letra que couber no formato dele.
  let letra; const abreLetra = () => letra ??= new FontFace('Fala', 'url(' + base + 'comic-neue-latin-700-normal.woff2)', { weight: '700' }).load().then(f => document.fonts.add(f)).catch(() => {});
  function escreve(cv, { s, l }, txt) {
    const { w, h, fora, cor } = s, o = document.createElement('canvas'); o.width = w; o.height = h; const c = o.getContext('2d'); c.drawImage(cv, 0, 0);
    const im = c.getImageData(0, 0, w, h); for (let i = 0; i < w * h; i++) if (!fora[i]) { im.data[i * 4] = cor[0]; im.data[i * 4 + 1] = cor[1]; im.data[i * 4 + 2] = cor[2]; im.data[i * 4 + 3] = 255; } c.putImageData(im, 0, 0);
    // vão livre de cada linha, a partir do centro do texto original: assim o rabicho não conta
    const cx = Math.round(l.x), e = new Int32Array(h), d = new Int32Array(h);
    for (let y = 0; y < h; y++) { if (fora[y * w + cx]) continue; let a = cx, b = cx; while (a > 0 && !fora[y * w + a - 1]) a--; while (b < w - 1 && !fora[y * w + b + 1]) b++; e[y] = a; d[y] = b; }
    const fonte = f => `700 ${f}px Fala, "Comic Neue", "Comic Sans MS", casual, sans-serif`, ps = txt.split(' ');
    const tenta = f => {
      c.font = fonte(f); const lh = f * 1.14, folga = f * .32;
      for (let n = 1; n <= ps.length; n++) {
        const y0 = l.y - n * lh / 2, ls = []; let i = 0; if (y0 < 0 || y0 + n * lh > h) break;
        for (let k = 0; k < n && i < ps.length; k++) {
          let a = 0, b = w; for (let y = Math.floor(y0 + k * lh + lh * .1); y <= y0 + (k + 1) * lh - lh * .08; y++) { a = Math.max(a, d[y] ? e[y] : w); b = Math.min(b, d[y]); }
          const meio = cx, larg = 2 * Math.min(meio - a, b - meio) - folga * 2; let t = '';
          while (i < ps.length && c.measureText(t ? t + ' ' + ps[i] : ps[i]).width <= larg) t = t ? t + ' ' + ps[i++] : ps[i++];
          ls.push(t);
        }
        if (i === ps.length && ls.length === n && ls.every(Boolean)) return { ls, y0, lh };
      }
    };
    let f = Math.min(h * .5, l.altura * 1.8), r; while (f > 10 && !(r = tenta(f))) f *= .94;
    if (!r) return null;
    c.font = fonte(f); c.fillStyle = '#16121c'; c.textAlign = 'center'; c.textBaseline = 'middle'; r.ls.forEach((t, k) => c.fillText(t, cx, r.y0 + r.lh * (k + .54)));
    return { cv: o, letra: f / l.altura };
  }
  const balao = (cv, id = 'en') => { vez++; return emFila(() => { usa(id); return fala(cv); }); };
  async function fala(cv) {
    const r = await le(cv); if (!r || !/\p{L}/u.test(r.texto)) throw Error('nada para ler');
    await abreLetra(); const pt = (await traduz([r.texto]))[0].trim(), e = escreve(cv, r, pt);
    return { original: r.texto, pt, certeza: r.certeza, cv: e?.cv, letra: e?.letra };
  }
  return { tem: !!window.TRADUCAO, solta, balao, le, traduz, arruma, escreve, usa, prepara: (id = 'en') => { vez++; return emFila(() => { usa(id); return Promise.all([abreOlho(), abreLingua()]); }); } };
})();
