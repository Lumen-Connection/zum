{
  const $ = id => document.getElementById(id);
  const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

  // ---- Guardar no aparelho (se o navegador deixar) ----
  let estado = { livros: {}, partes: 1, luz: 0, dica: 0, ultimo: '', oculto: {}, letra: 24, papel: 0, tema: 'capa', cores: null, vidro: 0, net: 0, dados: {}, avisos: 1, calar: null, calaLig: 0 };
  const Nativo = window.Nativo; // só existe dentro do app Android
  try { Object.assign(estado, JSON.parse(localStorage.getItem('zum') || '{}')); } catch {}
  const salva = () => { try { localStorage.setItem('zum', JSON.stringify(estado)); } catch {} };
  const doLivro = id => estado.livros[id] ??= { pag: 0, passo: 0, edit: {} };
  const banco = new Promise(ok => {
    try { const r = indexedDB.open('zum', 1); r.onupgradeneeded = () => r.result.createObjectStore('arquivos', { keyPath: 'id' }); r.onsuccess = () => ok(r.result); r.onerror = () => ok(null); } catch { ok(null); }
  });
  const loja = async (modo, f) => { const b = await banco; if (!b) throw Error('sem banco'); return new Promise((ok, ruim) => { const t = b.transaction('arquivos', modo), q = f(t.objectStore('arquivos')); t.oncomplete = () => ok(q.result); t.onerror = t.onabort = () => ruim(t.error); }); };

  // ---- CBZ / ZIP: lê o índice e só extrai a página pedida ----
  const natural = new Intl.Collator('pt-BR', { numeric: true, sensitivity: 'base' });
  const ehImg = n => /\.(jpe?g|png|webp|gif|bmp|avif)$/i.test(n) && !/(^|\/)(__MACOSX|\._)/.test(n);
  async function abreZip(f) {
    const ini = Math.max(0, f.size - 65557), v = new DataView(await f.slice(ini).arrayBuffer());
    let e = v.byteLength - 22; while (e >= 0 && v.getUint32(e, true) !== 0x06054b50) e--;
    if (e < 0) throw Error('O arquivo não é um CBZ ou ZIP válido.');
    const tam = v.getUint32(e + 12, true), off = v.getUint32(e + 16, true), c = new DataView(await f.slice(off, off + tam).arrayBuffer()), out = [];
    for (let p = 0; p + 46 <= c.byteLength && c.getUint32(p, true) === 0x02014b50;) {
      const n = c.getUint16(p + 28, true), nome = new TextDecoder().decode(new Uint8Array(c.buffer, p + 46, n));
      if (ehImg(nome)) out.push({ nome, met: c.getUint16(p + 10, true), cifra: c.getUint16(p + 8, true) & 1, tam: c.getUint32(p + 20, true), off: c.getUint32(p + 42, true) });
      p += 46 + n + c.getUint16(p + 30, true) + c.getUint16(p + 32, true);
    }
    if (!out.length) throw Error('Não achei imagens dentro desse arquivo.');
    if (out[0].cifra) throw Error('Esse arquivo tem senha e não pode ser aberto.');
    return out.sort((a, b) => natural.compare(a.nome, b.nome));
  }
  async function extrai(f, z) {
    const h = new DataView(await f.slice(z.off, z.off + 30).arrayBuffer()), i = z.off + 30 + h.getUint16(26, true) + h.getUint16(28, true), b = f.slice(i, i + z.tam);
    if (z.met === 0) return b;
    if (z.met !== 8) throw Error('Compressão não suportada.');
    return new Response(b.stream().pipeThrough(new DecompressionStream('deflate-raw'))).blob();
  }

  // ---- Tema ----
  const vista = () => { const t = Temas.usa(estado.tema, estado.cores); fundoNativo(t); document.documentElement.dataset.vidro = +estado.vidro; Nativo?.cor?.(t.base, t.claro); };
  const colore = async l => { if (estado.coresDe === l.id) return; try { const cv = estado.dados[l.id]?.img ? await emTela(await (await fetch(l.capa)).blob()) : (await inteiro(await pagina(l, 0))).cv; estado.cores = Temas.daCapa(cv); estado.coresDe = l.id; salva(); if (estado.tema === 'capa') vista(); } catch {} };
  vista();

  // ---- Livros ----
  let livros = Arte.livros.map(l => ({ id: l.id, titulo: l.titulo, tipo: l.tipo, rtl: l.rtl, n: l.paginas.length, pega: i => Arte.pagina(l, i) }));
  async function deArquivo(r) {
    const zip = r.zip ? await abreZip(r.zip) : null;
    return { id: r.id, titulo: r.titulo, tipo: 'Seu arquivo', rtl: false, meu: true, n: zip ? zip.length : r.imgs.length, async pega(i) {
      return emTela(zip ? await extrai(r.zip, zip[i]) : r.imgs[i]);
    } };
  }
  async function emTela(b) {
    const bm = await createImageBitmap(b), k = Math.min(1, 2600 / Math.max(bm.width, bm.height)), cv = document.createElement('canvas');
    cv.width = Math.round(bm.width * k); cv.height = Math.round(bm.height * k); cv.getContext('2d', { willReadFrequently: true }).drawImage(bm, 0, 0, cv.width, cv.height); bm.close(); return cv;
  }
  const cache = new Map();
  // No app, quadrinho e PDF são desenhados pelo Android (Folha.java) e os quadros vêm do motor em Rust. O HTML fica só com os botões.
  const temFolha = !!window.Nativo?.camera, nativa = l => temFolha && !!l.achado && !l.epub;
  async function daFolha(l, i) {
    const r = await fetch(`motor/pagina/${l.id}/${i}`); if (!r.ok) throw Error('página'); const j = await r.json(), achados = [];
    for (let k = 0; k < j.q.length; k += 4) achados.push({ x: j.q[k], y: j.q[k + 1], w: j.q[k + 2], h: j.q[k + 3] });
    return { cv: { width: j.w, height: j.h, style: {} }, achados, folha: () => l.pega(i) };
  }
  // Capas, texto de PDF e cores do tema ainda precisam dos pixels no HTML: só nesses casos a página é aberta aqui também.
  const inteiro = async p => { if (p.folha) { p.cv = await p.folha(); p.folha = null; } return p; };
  function fundoNativo(t) {
    if (!window.Nativo?.fundo) return; const g = t.fundo.slice(t.fundo.lastIndexOf('linear-gradient(')), cs = [...g.matchAll(/(#[0-9a-f]{6})(?:\s+([\d.]+)%)?/gi)].map(m => [m[1], m[2] == null ? null : m[2] / 100]);
    cs[0][1] ??= 0; cs.at(-1)[1] ??= 1;
    for (let i = 1; i < cs.length; i++) if (cs[i][1] == null) { const f = cs.findIndex((c, k) => k > i && c[1] != null); cs[i][1] = cs[i - 1][1] + (cs[f][1] - cs[i - 1][1]) / (f - i + 1); }
    Nativo.fundo(+(g.match(/\((\d+)deg/)?.[1] ?? 180), cs.map(c => c[0]).join(), cs.map(c => c[1]).join());
  }
  const pagina = (l, i) => {
    const k = l.id + '/' + i;
    if (!cache.has(k)) { const p = nativa(l) ? daFolha(l, i) : l.pega(i).then(cv => ({ cv, achados: Detector.quadros(cv) })); p.catch(() => cache.delete(k)); cache.set(k, p); if (cache.size > 6) { const v = cache.keys().next().value; cache.get(v).then(o => o.mask && URL.revokeObjectURL(o.mask)).catch(() => {}); cache.delete(v); } }
    return cache.get(k);
  };
  const sentido = l => !!(doLivro(l.id).rtl ?? l.rtl);
  const quadrosDe = (l, i, pg) => doLivro(l.id).edit[i]?.map(([x, y, w, h]) => ({ x, y, w, h })) || Detector.ordena(pg.achados, sentido(l), pg.cv.width, pg.cv.height);

  // ---- Estante ----
  const recorte = (cv, orig, q) => { const c = cv.getContext('2d'), k = Math.max(cv.width / q.w, cv.height / q.h), w = cv.width / k, h = cv.height / k; c.drawImage(orig, q.x + (q.w - w) / 2, q.y + (q.h - h) / 2, w, h, 0, 0, cv.width, cv.height); };
  function capaTexto(t) {
    const cv = document.createElement('canvas'), g = cv.getContext('2d', { willReadFrequently: true }); cv.width = 720; cv.height = 1080; g.fillStyle = `hsl(${[...t].reduce((s, c) => (s * 31 + c.charCodeAt()) % 360, 7)},38%,28%)`; g.fillRect(0, 0, 720, 1080); g.fillStyle = '#fff'; g.font = '600 64px Lexend, sans-serif';
    let l = '', y = 330; for (const w of t.split(/\s+/)) { if (l && g.measureText(l + ' ' + w).width > 600) { g.fillText(l, 60, y, 600); y += 82; l = w; if (y > 1000) break; } else l = l ? l + ' ' + w : w; } g.fillText(l, 60, y, 600); return cv;
  }
  // ---- Séries: duas ou mais edições do mesmo nome viram uma pilha ----
  // PDF fica de fora: "Conta 01" e "Conta 02" não são uma coleção.
  const antesDe = (a, b) => { for (let i = 0; i < Math.max(a.n.length, b.n.length); i++) { const d = (a.n[i] ?? 0) - (b.n[i] ?? 0); if (d) return d; } return 0; };
  function series() {
    const m = new Map();
    for (const l of livros) {
      if (!l.achado || l.pdf || estado.oculto[l.id]) continue;
      l.ed ??= Capas.serie(l.arq, l.pasta) || 0; if (!l.ed) continue;
      const k = (l.epub ? 'e ' : 'q ') + l.ed.chave; if (!m.has(k)) m.set(k, { chave: k, nome: l.ed.nome, ls: [] }); m.get(k).ls.push(l);
    }
    for (const [k, s] of m) { s.ls.sort((a, b) => antesDe(a.ed, b.ed) || natural.compare(a.arq, b.arq)); if (!antesDe(s.ls[0].ed, s.ls.at(-1).ed)) m.delete(k); }
    return [...m.values()];
  }
  const serieDe = l => series().find(s => s.ls.some(o => o.id === l.id));
  const proxima = l => serieDe(l)?.ls.find(o => antesDe(o.ed, l.ed) > 0);
  const comecou = l => { const e = doLivro(l.id); return !!(e.pag || e.passo || e.frac); };
  // Onde a pessoa está na série: a última que ela abriu, ou a seguinte se já terminou.
  function daVez(s) {
    const u = s.ls.find(l => l.id === estado.ultimo) || s.ls.findLast(l => !doLivro(l.id).fim && comecou(l)) || s.ls.findLast(l => doLivro(l.id).fim);
    return u ? doLivro(u.id).fim ? s.ls.find(o => antesDe(o.ed, u.ed) > 0) || u : u : s.ls[0];
  }
  // Edição nova começa com o sentido e a tradução que a pessoa já escolheu em outra da mesma série.
  function herda(l) {
    const e = doLivro(l.id), ls = serieDe(l)?.ls; if (!ls) return;
    const i = ls.findIndex(o => o.id === l.id), perto = [...ls.slice(0, i).reverse(), ...ls.slice(i + 1)];
    for (const k of ['rtl', 'trad']) if (e[k] == null) { const o = perto.find(o => estado.livros[o.id]?.[k] != null); if (o) e[k] = estado.livros[o.id][k]; }
  }
  const pct = l => { const e = doLivro(l.id); return e.fim ? 100 : Math.round(e.pag / l.n * 100); };
  let vezE = 0, serieAberta = '';
  async function estante() {
    const eu = ++vezE;
    let alvo = livros.find(l => l.id === estado.ultimo && !estado.oculto[l.id]); if (alvo && doLivro(alvo.id).fim) alvo = proxima(alvo) || alvo;
    alvo ||= livros.find(l => l.achado && !l.pdf && !estado.oculto[l.id]) || livros[0]; const e = doLivro(alvo.id);
    $('htit').textContent = alvo.titulo; $('hacao').textContent = e.fim ? 'Ler de novo' : e.pag || e.passo || e.frac ? 'Continuar' : 'Começar a ler';
    $('hsub').textContent = `${alvo.epub ? 'Parte' : 'Página'} ${e.fim ? 1 : e.pag + 1} de ${alvo.n}`; $('hero').onclick = $('mini').onclick = () => abre(alvo);
    $('mini').querySelector('b').textContent = alvo.titulo; $('mini').querySelector('small').textContent = $('hsub').textContent; $('mini').setAttribute('aria-label', `${$('hacao').textContent}: ${alvo.titulo}`);
    const pilhas = series(), pilhaDe = new Map(pilhas.flatMap(s => s.ls.map(l => [l, s])));
    const pilha = s => {
      const l = daVez(s), d = cartao(l), lidas = s.ls.filter(o => doLivro(o.id).fim).length, p = Math.round(s.ls.reduce((t, o) => t + pct(o), 0) / s.ls.length);
      d.classList.add('pilha'); d.querySelector('.x')?.remove(); d.querySelector('b').textContent = s.nome; d.querySelector('small').textContent = `${s.ls.length} edições` + (lidas ? `, ${lidas} ${lidas > 1 ? 'lidas' : 'lida'}` : '');
      d.querySelector('i').style.width = p + '%'; d.querySelector('.barra').hidden = !p; d.firstChild.onclick = () => abreSerie(s.chave); return d;
    };
    const emPilhas = ls => { const ja = new Set(); return ls.flatMap(l => { const s = pilhaDe.get(l); if (!s) return [cartao(l)]; if (ja.has(s)) return []; ja.add(s); return [pilha(s)]; }); };
    const cartao = l => {
      const d = document.createElement('div'); d.className = 'livro';
      d.innerHTML = '<button>' + (l.capa ? '<img alt="" loading="lazy">' : '<canvas width="360" height="540"></canvas>') + '<b></b><small></small><div class="barra"><i></i></div></button>';
      const autor = estado.dados[l.id]?.autor; d.querySelector('b').textContent = l.titulo; d.querySelector('small').textContent = autor || (l.epub ? 'EPUB' : `${l.tipo}, ${l.n} ${l.n > 1 ? 'páginas' : 'página'}`); d.querySelector('i').style.width = pct(l) + '%'; d.querySelector('.barra').hidden = !pct(l);
      d.firstChild.onclick = () => abre(l);
      if (l.capa) { const im = d.querySelector('img'); im.onerror = () => im.replaceWith(capaTexto(l.titulo)); im.src = l.capa; }
      else pagina(l, 0).then(inteiro).then(p => recorte(d.querySelector('canvas'), p.cv, { x: 0, y: 0, w: p.cv.width, h: Math.min(p.cv.height, p.cv.width * 1.5) })).catch(() => {});
      if (l.achado) {
        const x = document.createElement('button'); x.className = 'x mais'; x.setAttribute('aria-label', 'Opções de ' + l.titulo); x.innerHTML = '<svg class="i" viewBox="0 0 24 24"><circle cx="5" cy="12" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19" cy="12" r="2"/></svg>'; x.onclick = () => ficha(l); d.append(x);
      } else if (l.meu) {
        const x = document.createElement('button'); x.className = 'x'; x.setAttribute('aria-label', 'Remover ' + l.titulo); x.innerHTML = '<svg class="i" viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18"/></svg>';
        x.onclick = async () => { if (!x.dataset.ok) { x.dataset.ok = 1; x.textContent = 'Remover?'; x.style.width = 'auto'; x.style.padding = '0 14px'; setTimeout(() => x.isConnected && estante(), 4000); return; } livros = livros.filter(o => o !== l); delete estado.livros[l.id]; salva(); try { await loja('readwrite', s => s.delete(l.id)); } catch {} estante(); };
        d.append(x);
      }
      return d;
    };
    // A tela da série usa os mesmos cartões e se refaz junto com a estante.
    pintaSerie = () => {
      const s = series().find(s => s.chave === serieAberta); if (!s) return $('serie').close();
      const l = daVez(s), lidas = s.ls.filter(o => doLivro(o.id).fim).length; $('stit').textContent = s.nome; $('ssub').textContent = `${s.ls.length} edições neste celular` + (lidas ? `, ${lidas} ${lidas > 1 ? 'lidas' : 'lida'}.` : '.');
      $('sgrade').replaceChildren(...s.ls.map(cartao)); $('sler').textContent = `${doLivro(l.id).fim ? 'Ler de novo' : comecou(l) ? 'Continuar' : 'Ler'}: ${l.titulo}`; $('sler').onclick = () => abre(l);
    };
    if ($('serie').open) pintaSerie();
    const visiveis = livros.filter(l => !estado.oculto[l.id]), livrosEpub = visiveis.filter(l => l.epub), seus = visiveis.filter(l => !l.pdf && !l.epub && (l.meu || l.achado)), pdfs = visiveis.filter(l => l.pdf), ex = visiveis.filter(l => !l.meu && !l.achado);
    const grupos = Nativo ? [['Seus quadrinhos', seus], ['Seus livros', livrosEpub], ['Seus PDFs', pdfs], ['Exemplos', ex]] : [['Sua estante', visiveis]];
    $('livros').replaceChildren(...grupos.filter(g => g[1].length).flatMap(([t, ls]) => { const h = document.createElement('h2'), g = document.createElement('div'); h.textContent = t; g.className = 'grade'; g.append(...emPilhas(ls)); return [h, g]; }));
    const nOc = livros.filter(l => estado.oculto[l.id]).length; $('ocultos').hidden = !nOc; $('ocultos').textContent = `Mostrar ${nOc} ${nOc > 1 ? 'escondidos' : 'escondido'}`;
    try { const p = await inteiro(await pagina(alvo, alvo.epub ? 0 : e.pag)); if (eu !== vezE) return; const qs = quadrosDe(alvo, e.pag, p); $('heroi').height = 1100 / clamp(qs[0].w / qs[0].h, .9, 1.15); recorte($('heroi'), p.cv, qs[0]); recorte($('mini').querySelector('canvas'), p.cv, qs[0]); colore(alvo); } catch {}
  }
  let pintaSerie = () => {};
  function abreSerie(k) { serieAberta = k; if (!$('serie').open) $('serie').showModal(); pintaSerie(); $('serie').scrollTop = 0; }
  $('sfecha').onclick = () => $('serie').close(); $('serie').onclick = e => { if (e.target === $('serie')) $('serie').close(); };
  $('arq').onchange = async ev => {
    const fs = [...ev.target.files]; ev.target.value = ''; if (!fs.length) return;
    $('msg').textContent = 'Abrindo...';
    try {
      const imgs = fs.filter(f => f.type.startsWith('image/') || ehImg(f.name)).sort((a, b) => natural.compare(a.name, b.name)), regs = [];
      for (const f of fs) if (!imgs.includes(f)) {
        const m = new Uint8Array(await f.slice(0, 4).arrayBuffer()), t = String.fromCharCode(...m);
        if (t === 'Rar!') throw Error(Nativo ? 'Para ler CBR, permita a busca no celular: ele aparece sozinho na estante.' : 'CBR só abre no app Android. Aqui, use CBZ, ZIP ou imagens.');
        if (t === '%PDF') throw Error(Nativo ? 'Para ler PDF, permita a busca no celular: ele aparece sozinho na estante.' : 'PDF só abre no app Android. Aqui, use CBZ, ZIP ou imagens.');
        regs.push({ zip: f, titulo: f.name.replace(/\.[^.]+$/, '') });
      }
      if (imgs.length) regs.push({ imgs, titulo: imgs.length > 1 ? `${imgs.length} imagens` : imgs[0].name.replace(/\.[^.]+$/, '') });
      let guardou = true, l;
      for (const r of regs) { r.id = 'a' + Date.now().toString(36) + Math.random().toString(36).slice(2, 6); l = await deArquivo(r); await l.pega(0); livros.push(l); try { await loja('readwrite', s => s.put(r)); } catch { guardou = false; } }
      $('msg').textContent = guardou ? 'Pronto, já está na estante.' : 'Aberto, mas este navegador não deixou guardar. Você vai precisar escolher o arquivo de novo depois.';
      abre(l);
    } catch (e) { $('msg').textContent = /[À-ú.]/.test(e.message) && e.name === 'Error' ? e.message : 'Não consegui abrir esse arquivo. Ele pode estar danificado.'; }
  };

  // ---- Leitor ----
  let livro, pag = 0, passo = 0, pg = null, qs = [], passos = [], inteira = false, editando = false, vez = 0, texto = false, original = false, telas = 1, tela = 0;
  const palco = $('palco'), mundo = $('mundo');

  // Quadro largo em tela em pé vira 2 ou 3 passos com sobra entre eles, para a letra crescer.
  function monta() {
    const W = palco.clientWidth, H = palco.clientHeight; passos = [];
    qs.forEach((q, i) => {
      const alt = q.h * W / q.w, ideal = Math.max(.62 * Math.min(pg.cv.width, pg.cv.height), q.h * W / H);
      if (estado.partes && W < H && q.w > ideal * 1.25 && alt < H * .55) {
        const n = Math.ceil((q.w - ideal * .22) / (ideal * .78)), ps = Array.from({ length: n }, (_, j) => ({ q, i, v: { x: q.x + (q.w - ideal) * j / (n - 1), y: q.y, w: ideal, h: q.h } }));
        passos.push(...(sentido(livro) ? ps.reverse() : ps));
      } else passos.push({ q, i, v: q });
    });
  }
  function camera(anima = true) {
    if (!pg) return;
    const W = palco.clientWidth, H = palco.clientHeight, tudo = { x: 0, y: 0, w: pg.cv.width, h: pg.cv.height }, p = passos[passo], v = inteira ? tudo : p.v, q = inteira ? tudo : p.q, m = 8;
    const s = Math.min((W - m * 2) / v.w, (H - m * 2) / v.h, inteira ? 9 : 3.4 * W / pg.cv.width);
    palco.classList.toggle('anda', anima);
    mundo.style.transform = `translate(${W / 2 - (v.x + v.w / 2) * s}px,${H / 2 - (v.y + v.h / 2) * s}px) scale(${s})`;
    if (nativa(livro)) {
      const r = palco.getBoundingClientRect(), D = devicePixelRatio; document.documentElement.classList.add('nativa');
      Nativo.camera(livro.id, pag, r.left * D, r.top * D, r.right * D, r.bottom * D, s * D, (W / 2 - (v.x + v.w / 2) * s) * D, (H / 2 - (v.y + v.h / 2) * s) * D, q.x, q.y, q.x + q.w, q.y + q.h, anima);
    }
    pg.cv.style.clipPath = `inset(${q.y}px ${tudo.w - q.x - q.w}px ${tudo.h - q.y - q.h}px ${q.x}px)`; // só o quadro da vez aparece
    mundo._s = s; mundo._x = W / 2 - (v.x + v.w / 2) * s; mundo._y = H / 2 - (v.y + v.h / 2) * s;
    caixas(); rotulo();
  }
  const parte = () => { const g = passos.filter(p => p.i === passos[passo].i); return g.length > 1 ? `Parte ${g.indexOf(passos[passo]) + 1}, página ` : 'Página '; };
  function rotulo() {
    const o = $('onde'); o.replaceChildren(); const b = document.createElement('b');
    $('inteira').disabled = !!livro.epub; $('inteira').style.visibility = livro.epub ? 'hidden' : '';
    if (texto) { b.textContent = `${livro.epub ? 'Parte' : 'Página'} ${pag + 1} de ${livro.n}`; o.append(b, `Tela ${tela + 1} de ${telas}`); $('linha').firstChild.style.width = (pag + (tela + 1) / telas) / livro.n * 100 + '%'; $('inteira').setAttribute('aria-pressed', false); $('volta').disabled = false; return; }
    b.textContent = editando ? 'Corrigindo quadros' : original ? 'Página original' : inteira ? 'Toque num quadro' : `Quadro ${passos[passo].i + 1} de ${qs.length}`; o.append(b, `${editando || original || inteira ? 'Página ' : parte()}${pag + 1} de ${livro.n}`);
    $('linha').firstChild.style.width = (pag + (passo + 1) / passos.length) / livro.n * 100 + '%';
    $('inteira').setAttribute('aria-pressed', inteira); $('volta').disabled = editando;
  }
  const pt = (x, y) => { const r = palco.getBoundingClientRect(); return [(x - r.left - mundo._x) / mundo._s, (y - r.top - mundo._y) / mundo._s]; };
  const guarda = () => { const e = doLivro(livro.id); e.frac = texto ? tela / telas : e.pag === pag ? e.frac || 0 : 0; e.pag = pag; if (!texto) e.passo = passo; estado.ultimo = livro.id; salva(); };
  async function vaiPagina(i, onde = 0, pulos = 0) {
    if (texto) return vaiTexto(i, onde, pulos);
    const eu = ++vez; let p;
    try { p = await pagina(livro, i); } catch {
      if (eu !== vez) return false;
      const d = pg && i < pag ? -1 : 1, j = i + d; // página estragada não pode travar a leitura
      if (pulos < 5 && j >= 0 && j < livro.n && await vaiPagina(j, onde, pulos + 1)) { avisa(`A página ${i + 1} está danificada e foi pulada.`); return true; }
      if (!pulos) avisa('Não consegui abrir a página ' + (i + 1) + '.');
      return false;
    }
    if (eu !== vez) return false;
    pag = i; pg = p; mundo.querySelector('canvas')?.remove(); if (!nativa(livro)) mundo.prepend(pg.cv); refaz(onde);
    if (i + 1 < livro.n) pagina(livro, i + 1).catch(() => {}); return true;
  }
  function refaz(onde = 0) { qs = quadrosDe(livro, pag, pg); monta(); passo = onde < 0 ? passos.length - 1 : clamp(onde, 0, passos.length - 1); camera(false); guarda(); }
  // ---- Modo livro: texto em letra grande, em telas viradas a toque ----
  const PAPEL = [['#fffdf7', '#191714', [25, 23, 20]], ['#f1e2c4', '#3d2c18', [61, 44, 24]], ['#121214', '#d6d2ca', [214, 210, 202]]];
  const BONS = new Set('P H1 H2 H3 H4 H5 H6 EM I STRONG B U S SUP SUB SMALL BLOCKQUOTE UL OL LI DL DT DD PRE CODE BR HR TABLE THEAD TBODY TR TD TH DIV SPAN SECTION ARTICLE FIGURE FIGCAPTION CITE Q RUBY RT'.split(' '));
  // EPUB é página de terceiros: só passam as marcas de texto da lista, sem atributos, scripts ou links.
  function limpa(no, base, id) {
    const f = document.createDocumentFragment();
    for (const c of no.childNodes) {
      if (c.nodeType === 3 || c.nodeType === 4) { f.append(c.data); continue; } if (c.nodeType !== 1) continue;
      const T = c.localName.toUpperCase(), src = T === 'IMG' ? c.getAttribute('src') : T === 'IMAGE' ? c.getAttribute('href') || c.getAttribute('xlink:href') : '';
      if (src) { if (!/^[a-z]+:/i.test(src)) { const im = document.createElement('img'), u = new URL(src, 'https://x/' + base); im.alt = c.getAttribute('alt') || ''; im.src = `epub/${id}${u.pathname}`; f.append(im); } continue; }
      if (/^(SCRIPT|STYLE|LINK|HEAD|TITLE|IFRAME|OBJECT|TEMPLATE|NOSCRIPT)$/.test(T)) continue;
      const d = limpa(c, base, id); if (BONS.has(T)) { const n = document.createElement(T); n.append(d); f.append(n); } else f.append(d);
    }
    return f;
  }
  async function parteEpub(l, i) {
    const cam = l.ordem[i], r = await fetch(`epub/${l.id}/` + cam.split('/').map(encodeURIComponent).join('/')); if (!r.ok) throw Error('parte');
    const s = await r.text(); let d = new DOMParser().parseFromString(s, 'application/xhtml+xml'); if (d.querySelector('parsererror') || !d.querySelector('body')) d = new DOMParser().parseFromString(s, 'text/html');
    return limpa(d.querySelector('body'), cam.split('/').map(encodeURIComponent).join('/'), l.id);
  }
  async function partePagina(p, larg, alt) {
    const a = p.txt ??= Texto.analisa((await inteiro(p)).cv), cor = PAPEL[estado.papel][2], f = document.createDocumentFragment();
    if (!a.itens.length) { const c = document.createElement('canvas'); c.width = p.cv.width; c.height = p.cv.height; c.getContext('2d').drawImage(p.cv, 0, 0); f.append(c); return f; }
    if (p.tom !== estado.papel) { if (p.mask) URL.revokeObjectURL(p.mask); p.mask = await Texto.mascara(a, cor); p.tom = estado.papel; const im = new Image(); im.src = p.mask; await im.decode(); }
    const k0 = estado.letra * .92 / a.med;
    for (const it of a.itens) {
      if (it.t === 'hr') { f.append(document.createElement('hr')); continue; }
      if (it.t === 'f') { const c = document.createElement('canvas'), k = Math.min(1, larg * 3 / it.w); c.width = Math.max(1, it.w * k); c.height = Math.max(1, it.h * k); c.getContext('2d').drawImage(a.cv, it.x, it.y, it.w, it.h, 0, 0, c.width, c.height); c.style.width = Math.min(larg, it.w * k0) + 'px'; f.append(c); continue; }
      const q = document.createElement('p'); q.className = (it.centro ? 'c ' : '') + (it.grande ? 'g ' : '') + (it.recuo ? 'r' : ''); if (it.esc > 1) q.style.fontSize = Math.min(it.esc, 2.2) + 'em';
      let junto = null; // as duas metades de uma palavra partida não podem se separar de novo
      for (const w of it.ws) {
        const k = Math.min(k0, (larg - 2) / (w.w + 2), alt * .9 / w.h), n = document.createElement('i'); n.className = 'w';
        n.style.cssText = `width:${(w.w + 2) * k}px;height:${(w.h + 2) * k}px;vertical-align:${-(w.d + 1) * k}px;background-image:url(${p.mask});background-size:${a.cv.width * k}px ${a.cv.height * k}px;background-position:${-(w.x - 1) * k}px ${-(w.y - 1) * k}px`;
        if (junto) { junto.append(n); if (!w.cola) junto = null; } else if (w.cola) { junto = document.createElement('span'); junto.style.whiteSpace = 'nowrap'; junto.append(n); q.append(junto); } else q.append(n);
        if (!w.cola) q.append(' ');
      }
      f.append(q);
    }
    return f;
  }
  const folha = $('folha');
  function medidas() { const W = palco.clientWidth, H = palco.clientHeight, larg = Math.min(W - 40, 680); return { W, larg, alt: H - 40 }; }
  async function vaiTexto(i, onde = 0, pulos = 0) {
    const eu = ++vez, l = livro, { W, larg, alt } = medidas(); let f;
    try {
      f = l.epub ? await parteEpub(l, i) : await partePagina(await pagina(l, i), larg, alt);
      if (l.epub && !f.textContent.trim() && !f.querySelector('img')) throw Error('vazia');
    } catch (e) {
      if (eu !== vez) return false;
      const d = pg && i < pag ? -1 : 1, j = i + d, vazia = e.message === 'vazia';
      if (pulos < 8 && j >= 0 && j < l.n && await vaiTexto(j, onde, pulos + 1)) { if (!vazia) avisa(`A ${l.epub ? 'parte' : 'página'} ${i + 1} está danificada e foi pulada.`); return true; }
      if (!pulos && !vazia) avisa(`Não consegui abrir a ${l.epub ? 'parte' : 'página'} ${i + 1}.`); return false;
    }
    if (eu !== vez) return false;
    const [pp, tt] = PAPEL[estado.papel]; $('livro').style.cssText = `--pp:${pp};--tt:${tt};--alt:${alt}`;
    folha.style.cssText = `left:${(W - larg) / 2}px;width:${larg}px;column-width:${larg}px;column-gap:${W - larg}px;font-size:${estado.letra}px;visibility:hidden`; folha.replaceChildren(f);
    await Promise.race([Promise.all([...folha.querySelectorAll('img')].map(im => im.decode().catch(() => im.remove()))), new Promise(ok => setTimeout(ok, 5000))]);
    if (eu !== vez) return false;
    telas = Math.max(1, Math.round((folha.scrollWidth + W - larg) / W)); tela = onde < 0 ? telas - 1 : clamp(Math.floor(onde * telas + .001), 0, telas - 1);
    pag = i; pg = pg || {}; mostraTela(); folha.style.visibility = '';
    if (!l.epub && i + 1 < l.n) setTimeout(() => eu === vez && pagina(l, i + 1).then(inteiro).then(p => { if (eu === vez) p.txt ??= Texto.analisa(p.cv); }).catch(() => {}), 150);
    return true;
  }
  function mostraTela() { folha.style.transform = `translateX(${-tela * palco.clientWidth}px)`; rotulo(); guarda(); }
  const refazTexto = () => vaiTexto(pag, tela / telas);
  // PDF tanto pode ser HQ quanto livro: olha três páginas do meio e decide pela maioria.
  async function pareceLivro(l) {
    const is = [...new Set([.3, .5, .7].map(f => Math.floor(l.n * f)))]; let sim = 0, foi = 0;
    for (const i of is) try { const p = await inteiro(await pagina(l, i)); p.txt ??= Texto.analisa(p.cv); foi++; if (p.txt.texto) sim++; } catch {}
    return foi > 0 && sim * 2 > foi;
  }
  const someFolha = () => { if (temFolha) { document.documentElement.classList.remove('nativa'); Nativo.some(); } };
  function usaModo(on) { texto = on; if (on) someFolha(); original = false; inteira = false; $('livro').hidden = !on; if (!on) folha.replaceChildren(); else { mundo.querySelector('canvas')?.remove(); caixasLimpa(); } }
  const caixasLimpa = () => $('caixas').replaceChildren();
  function voltaTexto() { const e = doLivro(livro.id); usaModo(true); return vaiTexto(pag, e.frac || 0); }

  let relogio;
  function avisa(t, ms = 4200) { $('aviso').textContent = t; $('aviso').hidden = false; clearTimeout(relogio); relogio = setTimeout(() => $('aviso').hidden = true, ms); }
  async function abre(l) {
    if ($('serie').open) $('serie').close(); herda(l);
    Nativo?.lendo(true); livro = l; colore(l); inteira = editando = false; pg = null; $('estante').hidden = true; $('leitor').hidden = false; $('fim').hidden = $('fala').hidden = true; $('ferr').hidden = true; $('aviso').hidden = true;
    const e = doLivro(l.id); if (e.fim) { e.fim = 0; e.pag = e.passo = e.frac = 0; }
    usaModo(!!l.epub || e.modo === 1); aplica(); palco.focus({ preventScroll: true }); if (l.cbr || l.pdf) avisa(`Abrindo o ${l.tipo === 'PDF' ? 'PDF' : 'CBR'}...`, 120000);
    if (l.pdf && e.modo == null) { const eu = ++vez, sim = await pareceLivro(l); if (eu !== vez || livro !== l) return; e.modo = +sim; salva(); usaModo(sim); }
    const foi = await vaiPagina(clamp(e.pag, 0, l.n - 1), texto ? e.frac || 0 : e.passo); if (livro !== l || $('leitor').hidden) return; if (foi && $('aviso').textContent.startsWith('Abrindo')) $('aviso').hidden = true;
    if (!texto && e.trad && Tradutor.tem) Tradutor.prepara().catch(() => {}); // deixa pronto enquanto a pessoa lê
    if (temPaz && !estado.pazVista) { estado.pazVista = 1; salva(); if (!Nativo.podeCalar(estado.avisos)) abrePaz(); }
    if (texto && !estado.dicaL) { avisa('Toque para avançar, ou na borda esquerda para voltar. O tamanho da letra fica em Ajustes.', 7000); estado.dicaL = 1; salva(); }
    else if (!texto && !estado.dica) { avisa('Toque para avançar. Toque num balão para ampliar a fala.', 6000); estado.dica = 1; salva(); }
  }
  function fecha() { someFolha(); Tradutor.solta(); Nativo?.lendo(false); vez++; $('leitor').hidden = true; $('estante').hidden = false; $('msg').textContent = 'Escolha um CBZ, um ZIP ou várias imagens. Tudo fica só neste aparelho.'; estante(); }
  function anda(d) {
    if (!pg || editando) return;
    if (!$('fala').hidden) { $('fala').hidden = true; if (d > 0) return; }
    if (!$('fim').hidden) { if (d < 0) { $('fim').hidden = true; doLivro(livro.id).fim = 0; salva(); } return; }
    $('aviso').hidden = true;
    if (texto) { const n = tela + d; if (n >= 0 && n < telas) { tela = n; mostraTela(); } else if (n < 0) { if (pag) vaiPagina(pag - 1, -1); } else if (pag + 1 < livro.n) vaiPagina(pag + 1); else acabou(); return; }
    if (inteira) { const n = pag + d; if (n >= 0 && n < livro.n) vaiPagina(n); else if (d > 0) acabou(); return; }
    const n = passo + d;
    if (n >= 0 && n < passos.length) { passo = n; camera(); guarda(); }
    else if (n < 0) { if (pag) vaiPagina(pag - 1, -1); }
    else if (pag + 1 < livro.n) vaiPagina(pag + 1); else acabou();
  }
  function acabou() { doLivro(livro.id).fim = 1; salva(); const p = proxima(livro), a = livro.ed?.n, b = p?.ed.n, pulou = p && a.length === 1 && b.length === 1 && Math.floor(b[0]) - Math.floor(a[0]) > 1;
    $('fimt').textContent = `Você terminou “${livro.titulo}”.` + (pulou ? ` A edição ${Math.floor(a[0]) + 1} não está neste celular.` : '');
    $('prox').hidden = !p; $('fim').classList.toggle('tem', !!p); if (p) { $('prox').querySelector('b').textContent = p.titulo; const im = $('prox').querySelector('img'); im.hidden = false; im.onerror = () => im.hidden = true; im.src = p.capa; $('prox').onclick = () => { someFolha(); mundo.querySelector('canvas')?.remove(); abre(p); }; }
    $('fim').hidden = false; }
  function amplia(b) {
    const W = palco.clientWidth, H = palco.clientHeight, trad = Tradutor.tem, k = Math.min((W - 24) / b.w, (H - (trad ? 130 : 60)) / b.h, 5 * W / pg.cv.width); b.cv.style.width = b.w * k + 'px'; b.cv.style.height = b.h * k + 'px';
    $('fala').replaceChildren(b.cv); $('fala').hidden = false;
    if (trad) comTraducao(b);
  }
  // Balão em inglês: o botão traduz este e lembra a escolha, então os próximos do mesmo quadrinho já vêm traduzidos.
  function comTraducao(b) {
    const e = doLivro(livro.id), bt = document.createElement('button'), nota = document.createElement('p'), tela = $('fala'); let r = null, pt = false;
    const mostra = v => { pt = v; if (v && r.cv) { r.cv.style.width = b.cv.style.width; r.cv.style.height = b.cv.style.height; } const f = document.createElement('p'); f.className = 'pt'; f.textContent = r.pt; tela.replaceChildren(...(v ? [r.cv || f] : [b.cv]), ...(v && r.certeza < 60 ? [nota] : []), bt); bt.textContent = v ? 'Ver original' : 'Ver em português'; };
    nota.textContent = 'A letra está difícil de ler: a tradução pode ter erro.';
    const vai = async () => {
      bt.disabled = true; bt.textContent = 'Traduzindo...'; const t = setTimeout(() => bt.textContent = 'Preparando o tradutor...', 1500);
      try { r = await Tradutor.balao(b.cv); if (!bt.isConnected) return; mostra(true); }
      catch (x) { console.warn('tradução', x); if (bt.isConnected) { nota.textContent = 'Não consegui traduzir este balão.'; tela.replaceChildren(b.cv, nota, bt); bt.textContent = 'Tentar de novo'; } }
      finally { clearTimeout(t); bt.disabled = false; }
    };
    bt.textContent = 'Traduzir'; bt.onclick = () => { if (r) return mostra(!pt); e.trad = 1; salva(); vai(); };
    tela.append(bt); if (e.trad) vai();
  }
  const acha = (x, y) => qs.findIndex(q => x >= q.x && x <= q.x + q.w && y >= q.y && y <= q.y + q.h);
  async function balaoNativo(u, v) {
    const b = await (await fetch(`motor/balao/${livro.id}/${pag}?x=${u}&y=${v}`)).arrayBuffer(); if (b.byteLength < 24) return null;
    const [x, y, w, h, lw, lh] = new Float32Array(b, 0, 6), cv = document.createElement('canvas'); cv.width = lw; cv.height = lh;
    cv.getContext('2d').putImageData(new ImageData(new Uint8ClampedArray(b, 24), lw, lh), 0, 0); return { x, y, w, h, cv };
  }
  async function toque(x, y) {
    if (original) return voltaTexto();
    if (texto) { const r = palco.getBoundingClientRect(); return anda(x - r.left < r.width * .28 ? -1 : 1); }
    if (!$('fala').hidden) { $('fala').hidden = true; return; }
    const [u, v] = pt(x, y);
    if (inteira) { const i = acha(u, v); if (i >= 0) { inteira = false; passo = passos.findIndex(p => p.i === i); camera(); guarda(); } return; }
    const q = passos[passo].q;
    if (u > q.x && u < q.x + q.w && v > q.y && v < q.y + q.h) {
      const eu = vez, aqui = passo, b = nativa(livro) ? await balaoNativo(u, v).catch(() => null) : Detector.balao(pg.cv, u, v);
      if (eu !== vez || aqui !== passo || $('leitor').hidden) return; // a pessoa já foi adiante
      if (b) { $('aviso').hidden = true; return amplia(b); }
    }
    anda(1);
  }

  // ---- Corrigir quadros ----
  let sel = -1, modo = '', feitos = [], hist = [], arr = null;
  const copia = () => qs.map(q => ({ ...q }));
  const dica = () => { $('dica').textContent = modo === 'novo' ? 'Arraste sobre a página para desenhar o quadro.' : modo === 'ordem' ? `Toque nos quadros na ordem de leitura. Próximo: ${feitos.length + 1}.` : 'Toque num quadro para mover, ajustar pelo canto ou excluir.'; $('novo').setAttribute('aria-pressed', modo === 'novo'); $('ordem').setAttribute('aria-pressed', modo === 'ordem'); $('apaga').disabled = sel < 0 || qs.length < 2; $('desfaz').disabled = !hist.length; };
  function caixas() {
    const c = $('caixas'); if (!editando) return c.replaceChildren();
    c.replaceChildren(...qs.map((q, i) => { const d = document.createElement('div'), b = document.createElement('b'), s = mundo._s; d.className = 'num' + (i === sel ? ' sel' : ''); d.style.cssText = `left:${mundo._x + q.x * s}px;top:${mundo._y + q.y * s}px;width:${q.w * s}px;height:${q.h * s}px`; b.textContent = modo === 'ordem' ? (feitos.includes(i) ? feitos.indexOf(i) + 1 : '?') : i + 1; d.append(b); if (i === sel && !modo) d.append(document.createElement('i')); return d; })); dica();
  }
  const grava = () => { doLivro(livro.id).edit[pag] = qs.map(q => [q.x, q.y, q.w, q.h].map(Math.round)); salva(); caixas(); };
  const lembra = () => hist.push({ qs: copia(), auto: !doLivro(livro.id).edit[pag] });
  function edita(on) { editando = on; inteira = on; sel = -1; modo = ''; hist = []; $('ferr').hidden = !on; $('fala').hidden = true; if (!on) { qs = quadrosDe(livro, pag, pg); monta(); passo = 0; guarda(); } camera(); }
  $('corrige').onclick = () => { $('menu').close(); $('fim').hidden = true; if (pg) edita(true); };
  $('pronto').onclick = () => edita(false);
  $('novo').onclick = () => { modo = modo === 'novo' ? '' : 'novo'; sel = -1; caixas(); };
  $('ordem').onclick = () => { modo = modo === 'ordem' ? '' : 'ordem'; feitos = []; sel = -1; caixas(); };
  $('apaga').onclick = () => { lembra(); qs = copia(); qs.splice(sel, 1); sel = -1; grava(); };
  $('desfaz').onclick = () => { const h = hist.pop(); qs = h.qs; sel = -1; modo = ''; if (h.auto) { delete doLivro(livro.id).edit[pag]; salva(); caixas(); } else grava(); };
  $('auto').onclick = () => { lembra(); delete doLivro(livro.id).edit[pag]; qs = quadrosDe(livro, pag, pg); sel = -1; modo = ''; salva(); caixas(); };
  function editaBaixo(e) {
    const [x, y] = pt(e.clientX, e.clientY), i = acha(x, y);
    if (modo === 'ordem') { if (i >= 0 && !feitos.includes(i)) { feitos.push(i); if (feitos.length === qs.length) { lembra(); qs = feitos.map(j => qs[j]); modo = ''; return grava(); } } return caixas(); }
    if (modo === 'novo') { lembra(); qs = [...copia(), { x, y, w: 1, h: 1 }]; sel = qs.length - 1; arr = { t: 'canto', x, y, q: { ...qs[sel] }, novo: 1 }; return; }
    const a = qs[sel], r = 26 / mundo._s;
    if (a && Math.abs(x - a.x - a.w) < r && Math.abs(y - a.y - a.h) < r) arr = { t: 'canto', x, y, q: { ...a } };
    else { sel = i; if (i >= 0) arr = { t: 'move', x, y, q: { ...qs[i] } }; caixas(); }
  }
  function editaMove(e) {
    if (!arr) return; const [x, y] = pt(e.clientX, e.clientY), W = pg.cv.width, H = pg.cv.height, q = arr.q;
    if (!arr.mexeu) { if (Math.hypot(x - arr.x, y - arr.y) * mundo._s < 5) return; arr.mexeu = 1; if (!arr.novo) { lembra(); qs = copia(); } }
    if (arr.t === 'move') Object.assign(qs[sel], { x: clamp(q.x + x - arr.x, 0, W - q.w), y: clamp(q.y + y - arr.y, 0, H - q.h) });
    else if (arr.novo) { const a = clamp(x, 0, W), b = clamp(y, 0, H), c = clamp(arr.x, 0, W), d = clamp(arr.y, 0, H); Object.assign(qs[sel], { x: Math.min(a, c), y: Math.min(b, d), w: Math.abs(a - c), h: Math.abs(b - d) }); }
    else Object.assign(qs[sel], { w: clamp(q.w + x - arr.x, 60, W - q.x), h: clamp(q.h + y - arr.y, 60, H - q.y) });
    caixas();
  }
  function editaSobe() { if (!arr) return; const a = arr; arr = null; if (a.novo) { modo = ''; if (qs[sel].w < 60 || qs[sel].h < 60) { qs = hist.pop().qs; sel = -1; return caixas(); } } if (a.mexeu) grava(); }

  // ---- Gestos e teclas ----
  let ini = null;
  palco.addEventListener('pointerdown', e => { if (!pg || !e.isPrimary || e.target.closest('#fim, #fala button')) return; try { palco.setPointerCapture(e.pointerId); } catch {} if (editando) return editaBaixo(e); ini = [e.clientX, e.clientY]; });
  palco.addEventListener('pointermove', e => { if (editando && e.isPrimary) editaMove(e); });
  palco.addEventListener('pointerup', e => {
    if (editando) return editaSobe(); if (!ini) return;
    const dx = e.clientX - ini[0], dy = e.clientY - ini[1]; ini = null;
    if (Math.abs(dx) > 45 && Math.abs(dx) > Math.abs(dy)) anda((dx < 0) !== (!texto && sentido(livro)) ? 1 : -1); else if (Math.hypot(dx, dy) < 14) toque(e.clientX, e.clientY);
  });
  palco.addEventListener('pointercancel', () => { ini = null; editaSobe(); });
  addEventListener('keydown', e => {
    if ($('leitor').hidden || $('menu').open || $('temas').open || $('ficha').open || e.target.closest('button')) return;
    const inv = !texto && sentido(livro), f = inv ? 'ArrowLeft' : 'ArrowRight', t = inv ? 'ArrowRight' : 'ArrowLeft';
    if (e.key === f || e.key === ' ' || e.key === 'Enter') { e.preventDefault(); anda(1); } else if (e.key === t) anda(-1); else if (e.key === 'Escape') editando ? edita(false) : fecha();
  });
  $('volta').onclick = () => anda(-1); $('sair').onclick = $('sair2').onclick = fecha;
  $('denovo').onclick = () => { doLivro(livro.id).fim = 0; $('fim').hidden = true; inteira = false; if (original) usaModo(true); vaiPagina(0); };
  $('inteira').onclick = () => { if (!pg || editando || livro.epub) return; if (original) return void voltaTexto(); if (texto) { usaModo(false); original = inteira = true; pg = null; return void vaiPagina(pag); } inteira = !inteira; $('aviso').hidden = $('fala').hidden = true; camera(); };

  // ---- Ajustes ----
  function aplica() {
    $('noite').style.opacity = estado.luz / 100; $('luz').value = estado.luz;
    document.querySelectorAll('.seg[data-k] button').forEach(b => { const k = b.parentNode.dataset.k; b.setAttribute('aria-pressed', +b.dataset.v === +(k === 'rtl' ? livro && sentido(livro) : k === 'modo' ? texto || original : k === 'papel' ? estado.papel : k === 'vidro' ? estado.vidro : k === 'net' ? estado.net : k === 'trad' ? !!(livro && doLivro(livro.id).trad) : estado.partes)); });
    const lv = texto || original; document.querySelectorAll('[data-so]').forEach(n => n.hidden = n.dataset.so === 'modo' ? !!livro?.epub : (n.dataset.so === 'livro') !== lv); if (!Tradutor.tem) $('ftrad').hidden = true;
    $('tam').textContent = estado.letra; $('menor').disabled = estado.letra <= 16; $('maior').disabled = estado.letra >= 44;
    if (livro) { $('pula').max = livro.n; $('pula').value = pag + 1; $('pula').oninput(); }
  }
  $('pula').oninput = () => $('alvo').textContent = `${livro?.epub ? 'parte' : 'página'} ${$('pula').value}`;
  $('pula').onchange = () => { const i = $('pula').value - 1; if (i !== pag) { $('fim').hidden = true; vaiPagina(i); } };
  const letra = d => { estado.letra = clamp(estado.letra + d, 16, 44); salva(); aplica(); if (texto) refazTexto(); }; $('menor').onclick = () => letra(-2); $('maior').onclick = () => letra(2);
  document.querySelectorAll('.seg[data-k] button').forEach(b => b.onclick = async () => {
    const k = b.parentNode.dataset.k, v = +b.dataset.v;
    if (k === 'trad') { doLivro(livro.id).trad = v; $('fala').hidden = true; salva(); aplica(); if (v) Tradutor.prepara().catch(() => {}); return; }
    if (k === 'vidro') { estado.vidro = v; salva(); vista(); aplica(); return; }
    if (k === 'net') { liga(v); aplica(); return; }
    if (k === 'papel') { estado.papel = v; salva(); aplica(); if (texto) refazTexto(); return; }
    if (k === 'modo') { if (!!v === (texto || original)) return; doLivro(livro.id).modo = v; $('fim').hidden = true; pg = null; usaModo(!!v); salva(); await vaiPagina(pag); aplica(); return; }
    const i = passos[passo]?.i || 0; if (b.parentNode.dataset.k === 'rtl') { doLivro(livro.id).rtl = !!+b.dataset.v; refaz(0); } else { estado.partes = +b.dataset.v; monta(); passo = Math.max(0, passos.findIndex(p => p.i === i)); camera(false); } salva(); aplica(); });
  $('luz').oninput = e => { estado.luz = +e.target.value; salva(); aplica(); };
  $('ajustes').onclick = () => { if (pg && !editando) { aplica(); $('menu').showModal(); } };
  $('fecha').onclick = () => $('menu').close(); $('menu').onclick = e => { if (e.target === $('menu')) $('menu').close(); };
  // ---- Temas ----
  function amostras() {
    $('amostras').replaceChildren(...Temas.lista.map(t => { const b = document.createElement('button'), i = document.createElement('i'); b.className = 'tema'; b.setAttribute('role', 'radio'); b.setAttribute('aria-checked', t.id === estado.tema); i.style.background = t.fundo || estado.cores?.fundo; const s = document.createElement('span'); s.textContent = t.nome; b.append(i, s); b.onclick = () => { estado.tema = t.id; salva(); vista(); [...$('amostras').children].forEach(o => o.setAttribute('aria-checked', o === b)); }; return b; }));
  }
  const abreTemas = () => { $('menu').close(); aplica(); amostras(); $('temas').showModal(); $('amostras').querySelector('[aria-checked=true]')?.scrollIntoView({ block: 'nearest', inline: 'center' }); };
  $('abretemas').onclick = $('trocatema').onclick = abreTemas; $('fechatemas').onclick = () => $('temas').close(); $('temas').onclick = e => { if (e.target === $('temas')) $('temas').close(); };
  // ---- Avisos durante a leitura (só no app) ----
  const temPaz = !!Nativo?.silencio, JEITOS = [[1, 'Só o essencial', 'Passam ligações, mensagens, alarmes e agenda.'], [2, 'Eu escolho', 'Você marca os apps que ficam quietos.'], [3, 'Silêncio total', 'Nada passa, nem ligação nem alarme. Só a sua música.'], [0, 'Não mexer', 'Os avisos chegam como sempre.']];
  let apps = null;
  const mandaPaz = () => Nativo.silencio(estado.avisos, (estado.calar || []).join('\n'), !!estado.calaLig);
  function paz() {
    if (!temPaz) return;
    const falta = !Nativo.podeCalar(estado.avisos), m = estado.avisos;
    document.querySelectorAll('.abrepaz').forEach(b => { b.hidden = false; b.textContent = `Avisos ao ler: ${JEITOS.find(j => j[0] === m)[1].toLowerCase()}${falta ? ' (falta permitir)' : ''}`; });
    [...document.querySelector('.jeitos').children].forEach(b => b.setAttribute('aria-checked', +b.dataset.v === m));
    $('pazfalta').hidden = $('pazpede').hidden = !falta; $('pazok').textContent = falta ? 'Agora não' : 'Pronto'; $('pazok').classList.toggle('pri', !falta);
    $('pazfalta').textContent = m === 2 ? 'O Android pede sua permissão: ligue o Zum em “Acesso a notificações”. Se aparecer “configuração restrita”, abra as informações do app Zum, toque no menu ⋮ e em “Permitir configurações restritas”.' : 'O Android pede sua permissão: ligue o Zum em “Não perturbe”.';
    $('lista').hidden = m !== 2 || !apps || falta; document.querySelector('.jeitos').classList.toggle('curto', m === 2);
  }
  function pintaApps(r) {
    apps = r; estado.calar ??= r.filter(a => a.s).map(a => a.p); mandaPaz(); salva();
    const linha = (nome, img, on, f) => { const l = document.createElement('label'), s = document.createElement('span'), c = document.createElement('input'); s.textContent = nome; c.type = 'checkbox'; c.checked = on; c.onchange = () => { f(c.checked); salva(); mandaPaz(); }; l.append(img, s, c); return l; };
    const fone = document.createElement('i'); fone.innerHTML = '<svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="M6.6 3h3l1.6 4.4-2 1.7a12 12 0 0 0 5.7 5.7l1.7-2L21 14.4v3A3.6 3.6 0 0 1 17.4 21 14.4 14.4 0 0 1 3 6.6 3.6 3.6 0 0 1 6.6 3z"/></svg>';
    const tem = a => estado.calar.includes(a.p), ordem = [...r].sort((a, b) => tem(b) - tem(a) || natural.compare(a.n, b.n));
    $('lista').replaceChildren(linha('Toque das ligações', fone, !!estado.calaLig, v => estado.calaLig = +v), ...ordem.map(a => { const i = new Image(); i.alt = ''; i.loading = 'lazy'; i.src = 'icone/' + a.p; return linha(a.n, i, tem(a), v => estado.calar = v ? [...estado.calar, a.p] : estado.calar.filter(p => p !== a.p)); }));
    paz();
  }
  const abrePaz = () => { $('menu').close(); $('temas').close(); if (estado.avisos === 2) Nativo.apps(); paz(); if (!$('paz').open) $('paz').showModal(); };
  if (temPaz) {
    document.querySelector('.jeitos').append(...JEITOS.map(([v, n, d]) => { const b = document.createElement('button'), s = document.createElement('small'); b.dataset.v = v; b.setAttribute('role', 'radio'); s.textContent = d; b.append(n, s); b.onclick = () => { estado.avisos = v; salva(); mandaPaz(); if (v === 2 && !apps) Nativo.apps(); paz(); }; return b; }));
    document.querySelectorAll('.abrepaz').forEach(b => b.onclick = abrePaz); $('pazpede').onclick = () => Nativo.pedeCalar(estado.avisos);
    $('pazok').onclick = () => $('paz').close(); $('paz').onclick = e => { if (e.target === $('paz')) $('paz').close(); };
    mandaPaz(); paz();
  }
  // ---- Capas pela internet (só no app, desligado até a pessoa ligar) ----
  const rede = async (u, c) => { const r = await fetch('rede?u=' + encodeURIComponent(u) + (c ? '&c=' + encodeURIComponent(c) : '')); if (!r.ok) throw Error('rede'); return r.json(); };
  const temNet = !!Nativo?.rede; $('fnet').hidden = !temNet; if (temNet) Nativo.rede(!!estado.net);
  function liga(v) { estado.net = v; Nativo.rede(!!v); for (const [id, d] of Object.entries(estado.dados)) if (!d.img && !d.fixo) delete estado.dados[id]; salva(); if (v) ronda(); }
  async function poe(l, c, fixo) {
    const r = await fetch(`guardacapa/${l.id}?u=` + encodeURIComponent(c.img)); if (!r.ok) throw Error('capa');
    estado.dados[l.id] = { img: c.img, v: Date.now().toString(36), autor: /\p{Script=Latin}/u.test(c.autor) ? c.autor.replace(/\p{Lu}{2,}/gu, w => w[0] + w.slice(1).toLowerCase()) : '', fixo };
    l.capa = `capa/${l.id}?v=${estado.dados[l.id].v}`; if (estado.coresDe === l.id) estado.coresDe = ''; salva();
  }
  // Uma por vez e com pausa. PDF fica de fora: o nome dele pode ser de documento pessoal.
  let rodando = false;
  async function ronda() {
    if (rodando || !estado.net) return; rodando = true;
    try {
      for (let l; estado.net && (l = livros.find(o => o.achado && !o.pdf && !estado.oculto[o.id] && !estado.dados[o.id]));) {
        const [c] = await Capas.procura(l.arq, rede); if (!estado.net) break;
        if (c?.nota >= Capas.CERTA) try { await poe(l, c); if (!$('estante').hidden && !document.querySelector('dialog[open]')) estante(); } catch { estado.dados[l.id] = {}; } else estado.dados[l.id] = {};
        salva(); await new Promise(ok => setTimeout(ok, 1500));
      }
    } catch {} // sem internet: tenta de novo na próxima abertura
    rodando = false;
  }
  let vezF = 0;
  function ficha(l) {
    const eu = ++vezF, msg = t => { $('fmsg').textContent = t; $('fmsg').hidden = !t; }, mostra = () => { $('fimg').src = l.capa; $('fsub').textContent = [estado.dados[l.id]?.autor, `${l.tipo}, ${l.n} ${l.epub ? 'partes' : l.n > 1 ? 'páginas' : 'página'}`].filter(Boolean).join('. '); $('foriginal').hidden = !estado.dados[l.id]?.img; };
    $('ftit').textContent = l.titulo; mostra(); msg(''); $('opcoes').replaceChildren(); $('fbusca').hidden = !temNet; $('fbusca').disabled = false; $('fbusca').textContent = estado.net ? 'Procurar outra capa' : 'Ligar a internet e procurar capa';
    $('fbusca').onclick = async () => {
      if (!estado.net) liga(1); $('fbusca').disabled = true; $('fbusca').textContent = 'Procurando...'; msg('');
      let cs = []; try { cs = await Capas.procura(l.arq, rede); if (!cs.length) msg(`Nenhum catálogo tem “${l.titulo}”. Mudar o nome do arquivo para o título da HQ costuma resolver.`); } catch { msg('Não consegui falar com os catálogos. Confira a internet e tente de novo.'); }
      if (eu !== vezF) return; $('fbusca').disabled = false; $('fbusca').textContent = 'Procurar outra capa';
      $('opcoes').replaceChildren(...cs.map(c => { const b = document.createElement('button'), i = new Image(), s = document.createElement('span'); i.alt = ''; i.onerror = () => b.remove(); i.src = 'rede?u=' + encodeURIComponent(c.mini); s.textContent = c.titulo; b.append(i, s); b.setAttribute('aria-pressed', estado.dados[l.id]?.img === c.img); b.onclick = async () => { msg(''); try { await poe(l, c, 1); if (eu !== vezF) return; mostra(); [...$('opcoes').children].forEach(o => o.setAttribute('aria-pressed', o === b)); } catch { if (eu === vezF) msg('Essa imagem não serve de capa. Escolha outra.'); } }; return b; }));
    };
    $('foriginal').onclick = () => { Nativo.tiraCapa(l.id); estado.dados[l.id] = { fixo: 1 }; l.capa = `capa/${l.id}?v=${Date.now().toString(36)}`; if (estado.coresDe === l.id) estado.coresDe = ''; salva(); mostra(); [...$('opcoes').children].forEach(o => o.setAttribute('aria-pressed', false)); };
    $('fesconde').onclick = () => { estado.oculto[l.id] = 1; salva(); $('ficha').close(); };
    if (!$('ficha').open) $('ficha').showModal();
  }
  $('ffecha').onclick = () => $('ficha').close(); $('ficha').onclick = e => { if (e.target === $('ficha')) $('ficha').close(); }; $('ficha').onclose = () => { vezF++; estante(); }; $('temas').onclose = () => { if (!$('estante').hidden && estado.net) estante(); };
  // A barra de vidro com a leitura atual aparece quando o destaque do topo sai da tela.
  new IntersectionObserver(([e]) => $('mini').hidden = e.isIntersecting || !$('leitor').hidden).observe($('hacao'));
  const ro = new ResizeObserver(() => { if (!pg || $('leitor').hidden) return; if (texto) return void refazTexto(); const i = passos[passo]?.i || 0; monta(); passo = clamp(passos[passo]?.i === i ? passo : passos.findIndex(p => p.i === i), 0, passos.length - 1); camera(false); });
  ro.observe(palco);

  // ---- Busca no celular (app Android) ----
  if (Nativo) {
    let antes = '';
    // "01.cbz" na pasta Akira aparece como "Akira 01"
    const nomeia = i => { const t = Capas.limpa(i.titulo), s = !i.pdf && /^\d+$/.test(t) && Capas.serie(t, i.pasta); return s ? `${s.nome} ${t}` : t; };
    $('busca').hidden = $('credito').hidden = false;
    $('permite').onclick = () => Nativo.pedeAcesso();
    window.ZumApp = {
      anda,
      apps: pintaApps, voltou() { paz(); setTimeout(paz, 900); }, // o Android demora um instante para gravar a permissão
      volta() { if ($('paz').open) $('paz').close(); else if ($('ficha').open) $('ficha').close(); else if ($('serie').open) $('serie').close(); else if ($('temas').open) $('temas').close(); else if ($('menu').open) $('menu').close(); else if (!$('leitor').hidden && !$('fala').hidden) $('fala').hidden = true; else if (editando) edita(false); else if (!$('leitor').hidden) fecha(); else return false; return true; },
      achou(r) {
        $('permite').hidden = r.acesso; $('hacao').classList.toggle('pri', r.acesso); $('busca').classList.toggle('so', r.acesso); $('importar').hidden = r.acesso;
        const p = r.itens.filter(i => i.pdf).length, ep = r.itens.filter(i => i.epub).length, q = r.itens.length - p - ep, pl = (n, a, b) => `${n} ${n === 1 ? a : b}`;
        $('achados').textContent = !r.acesso ? 'Permita o acesso aos arquivos e o Zum acha sozinho os quadrinhos, PDFs e EPUBs do celular. Nenhum arquivo sai do aparelho.'
          : r.erro ? 'A busca falhou. Saia do app e volte para tentar de novo.'
          : (r.itens.length ? `Achei ${[q && pl(q, 'quadrinho', 'quadrinhos'), ep && pl(ep, 'livro', 'livros'), p && pl(p, 'PDF', 'PDFs')].filter(Boolean).join(', ').replace(/, ([^,]*)$/, ' e $1')} neste celular.` : 'Não achei nenhum CBZ, CBR, PDF ou EPUB. Baixe um e volte aqui: ele aparece sozinho.') + (r.fora.ruins ? ` ${pl(r.fora.ruins, 'arquivo está danificado ou com senha', 'arquivos estão danificados ou com senha')}.` : '');
        const agora = JSON.stringify(r.itens.map(i => i.id).sort()); if (agora === antes) return; antes = agora;
        const novos = r.itens.sort((a, b) => natural.compare(a.titulo, b.titulo)).map(i => ({ ...i, arq: i.titulo, titulo: nomeia(i), tipo: i.pdf ? 'PDF' : i.epub ? 'EPUB' : 'Quadrinho', rtl: false, achado: true, capa: 'capa/' + i.id + (estado.dados[i.id]?.v ? '?v=' + estado.dados[i.id].v : ''), async pega(k) { if (i.epub) { const x = await fetch('capa/' + i.id); return x.ok ? emTela(await x.blob()) : capaTexto(i.titulo); } const x = await fetch(`pag/${i.id}/${k}`); if (!x.ok) throw Error('página'); return emTela(await x.blob()); } }));
        livros = [...novos, ...livros.filter(l => !l.achado)]; if (!$('estante').hidden) estante(); ronda();
      },
    };
    Nativo.busca();
  }
  $('ocultos').onclick = () => { estado.oculto = {}; salva(); estante(); };

  estante();
  loja('readonly', s => s.getAll()).then(async rs => { for (const r of rs) try { livros.push(await deArquivo(r)); } catch {} if (rs.length && !$('estante').hidden) estante(); }).catch(() => {});
}
