// Acha linhas, palavras e parágrafos na imagem de uma página de livro, para remontar o texto em letra grande.
// Trabalha só com a imagem: serve para PDF digital e para livro escaneado.
const Texto = (() => {
  function tinta(cv) {
    const W = cv.width, H = cv.height, d = cv.getContext('2d', { willReadFrequently: true }).getImageData(0, 0, W, H).data, L = new Uint8Array(W * H), hist = new Uint32Array(256);
    for (let i = 0, p = 0; i < L.length; i++, p += 4) hist[L[i] = (d[p] * 77 + d[p + 1] * 151 + d[p + 2] * 28) >> 8]++;
    let papel = 255, m = 0; for (let v = 0; v < 254; v++) { const s = hist[v] + hist[v + 1] + hist[v + 2 > 255 ? 255 : v + 2]; if (s > m) { m = s; papel = v + 1; } }
    const T = new Uint8Array(W * H), lim = papel - 60; for (let i = 0; i < L.length; i++) T[i] = L[i] < lim ? 1 : 0;
    return { W, H, L, T, papel };
  }
  // Página escaneada torta: testa inclinações pequenas e fica com a que deixa as linhas mais nítidas.
  function angulo({ W, H, T }) {
    const xs = [], ys = []; for (let y = 0; y < H; y++) for (let x = y * 5 % 13; x < W; x += 13) if (T[y * W + x]) { xs.push(x); ys.push(y); }
    let melhor = 0, max = 0, zero = 1;
    for (let a = -3; a <= 3; a += .2) { const t = Math.tan(a * Math.PI / 180), b = new Uint32Array(H + W); let s = 0; for (let i = 0; i < xs.length; i++) b[Math.round(ys[i] - xs[i] * t + W / 2)]++; for (const v of b) s += v * v; if (Math.abs(a) < .05) zero = s; if (s > max) { max = s; melhor = a; } }
    return max > zero * 1.08 ? melhor : 0;
  }
  function gira(cv, a) { const c = document.createElement('canvas'); c.width = cv.width; c.height = cv.height; const g = c.getContext('2d', { willReadFrequently: true }); g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.translate(c.width / 2, c.height / 2); g.rotate(-a * Math.PI / 180); g.drawImage(cv, -c.width / 2, -c.height / 2); return c; }

  const linhasDe = (T, W, r) => { const o = new Uint32Array(r.h); for (let y = 0; y < r.h; y++) { let n = 0; for (let p = (r.y + y) * W + r.x, f = p + r.w; p < f; p++) n += T[p]; o[y] = n; } return o; };
  const colunasDe = (T, W, r) => { const o = new Uint32Array(r.w); for (let y = r.y; y < r.y + r.h; y++) for (let x = 0, p = y * W + r.x; x < r.w; x++) o[x] += T[p + x]; return o; };
  const trechos = (v, min) => { const o = []; let i = -1; for (let k = 0; k <= v.length; k++) { const on = k < v.length && v[k] >= min; if (on && i < 0) i = k; else if (!on && i >= 0) { o.push([i, k]); i = -1; } } return o; };
  const clampa = (v, a, b) => Math.max(a, Math.min(b, v));
  const mediana = a => a.length ? [...a].sort((x, y) => x - y)[a.length >> 1] : 0;

  // Colunas: corta no vão vertical; se um título atravessa, separa o título primeiro.
  function blocos({ W, H, T }) {
    const f = 4, w = Math.floor(W / f), h = Math.floor(H / f), M = new Uint8Array(w * h);
    for (let y = 0; y < h * f; y++) for (let x = 0; x < w * f; x++) if (T[y * W + x]) M[(y / f | 0) * w + (x / f | 0)] = 1;
    const apara = r => { const a = trechos(linhasDe(M, w, r), 1); if (!a.length) return null; const y0 = a[0][0], y1 = a.at(-1)[1], q = { x: r.x, y: r.y + y0, w: r.w, h: y1 - y0 }, b = trechos(colunasDe(M, w, q), 1); return { x: q.x + b[0][0], y: q.y, w: b.at(-1)[1] - b[0][0], h: q.h }; };
    const vao = r => { if (!r || r.h < h * .05) return 0; const t = trechos(colunasDe(M, w, r), 1); let m = 0, at = 0; for (let i = 1; i < t.length; i++) { const g = t[i][0] - t[i - 1][1], x = t[i][0]; if (g > w * .018 && g > m && t[i - 1][1] > w * .2 && r.w - x > w * .2) { m = g; at = (t[i - 1][1] + x) >> 1; } } return at; };
    const out = [];
    (function corta(r, fundo) {
      r = apara(r); if (!r) return;
      const v = vao(r); if (v) { corta({ ...r, w: v }, fundo + 1); corta({ ...r, x: r.x + v, w: r.w - v }, fundo + 1); return; }
      if (fundo < 8) {
        const t = trechos(linhasDe(M, w, r), 1), gs = []; for (let i = 1; i < t.length; i++) gs.push([t[i][0] - t[i - 1][1], (t[i][0] + t[i - 1][1]) >> 1]);
        for (const [, y] of gs.sort((a, b) => b[0] - a[0]).slice(0, 14)) { const a = { ...r, h: y }, b = { ...r, y: r.y + y, h: r.h - y }; if (vao(apara(a)) || vao(apara(b))) { corta(a, fundo + 1); corta(b, fundo + 1); return; } }
      }
      out.push({ x: Math.max(0, r.x * f - 2), y: Math.max(0, r.y * f - 2), w: Math.min(W - Math.max(0, r.x * f - 2), r.w * f + 4), h: Math.min(H - Math.max(0, r.y * f - 2), r.h * f + 4) });
    })({ x: 0, y: 0, w, h }, 0);
    return out;
  }

  function analisa(cv) {
    let t = tinta(cv); if (t.papel < 140) return { texto: false, itens: [], cv, papel: t.papel };
    const a = angulo(t); if (a) { cv = gira(cv, a); t = tinta(cv); }
    const { W, H, T } = t, bs = blocos(t).map(r => ({ r, p: linhasDe(T, W, r) }));
    for (const b of bs) b.ts = trechos(b.p, 2);
    const med = mediana(bs.flatMap(b => b.ts.map(x => x[1] - x[0]).filter(h => h > H * .006 && h < H * .05))) || H * .015;
    const itens = []; let nl = 0, np = 0, figs = 0;
    for (const { r, p, ts } of bs) {
      // acentos, pingos e cedilhas soltos voltam para a linha deles
      let ls = []; for (let i = 0; i < ts.length; i++) { const [y0, y1] = ts[i], prox = ts[i + 1], ant = ls.at(-1), h = y1 - y0; if (h < med * .42 && prox && prox[0] - y1 < med * .3 && prox[1] - prox[0] > h) { prox[0] = y0; continue; } if (h < med * .3 && ant && y0 - ant[1] < med * .15) { ant[1] = y1; continue; } ls.push([y0, y1]); }
      // traço vertical de cima a baixo: tabela com bordas ou letra capitular, fica inteira
      const grade = (y0, y1) => y1 - y0 > med * 1.8 && colunasDe(T, W, { x: r.x, y: r.y + y0, w: r.w, h: y1 - y0 }).some(v => v > (y1 - y0) * .97);
      // linhas que se encostam: separa no ponto mais vazio
      ls = ls.flatMap(([y0, y1]) => { const h = y1 - y0; if (h < med * 1.8 || grade(y0, y1)) return [[y0, y1]]; const out = [], m = p.slice(y0, y1).reduce((s, v) => s + v, 0) / h; let y = y0; while (y1 - y > med * 1.7) { let c = -1; for (let k = y + Math.round(med * .75); k < Math.min(y1 - med * .7, y + med * 1.6); k++) if (c < 0 || p[k] < p[c]) c = k; if (c < 0 || p[c] > m * .3) return [[y0, y1]]; out.push([y, c]); y = c; } out.push([y, y1]); return out; });
      const gap = mediana(ls.slice(1).map((l, i) => l[0] - ls[i][1])); let par = null, ant = null;
      const hifen = u => {
        const z = Math.min(u.w, Math.round(med * .55)), x = u.x + u.w - z, k = trechos(colunasDe(T, W, { x, y: u.y, w: z, h: u.h }), 1).at(-1); if (!k || u.w < med * .8) return 0;
        const w = k[1] - k[0], v = trechos(linhasDe(T, W, { x: x + k[0], y: u.y, w, h: u.h }), 1), alt = v.at(-1)[1] - v[0][0], meio = u.h - u.d - v.at(-1)[1];
        return v.length === 1 && w > med * .14 && w < med * .5 && alt < med * .16 && meio > med * .08 && meio < med * .45 ? x + k[0] : 0;
      };
      const esq = ls.map(([y0, y1]) => (trechos(colunasDe(T, W, { x: r.x, y: r.y + y0, w: r.w, h: y1 - y0 }), 1)[0]?.[0] || 0) > med * .55), marca = esq.filter(Boolean).length < esq.length * .5; // recuo só na primeira linha do parágrafo
      const R = r.x + r.w, fecha = () => { par = null; ant = null; };
      for (const [y0, y1] of ls) {
        const h = y1 - y0, l = { x: r.x, y: r.y + y0, w: r.w, h }, c = colunasDe(T, W, l), t1 = trechos(c, 1); if (!t1.length) continue;
        const x0 = r.x + t1[0][0], x1 = r.x + t1.at(-1)[1], soma = p.slice(y0, y1).reduce((s, v) => s + v, 0);
        if (h < med * .25) { if (x1 - x0 > med * 4) { itens.push({ t: 'hr' }); fecha(); } if (x1 - x0 > med * 4 || h < med * .12) continue; }
        if (h > med * 3 || grade(y0, y1) || soma / (h * (x1 - x0)) > .55) { const f = itens.at(-1), q = { t: 'f', x: x0, y: l.y, w: x1 - x0, h }; figs += h * (x1 - x0); if (f?.t === 'f' && l.y - f.y - f.h < med) { const X = Math.min(f.x, q.x), XX = Math.max(f.x + f.w, x1); Object.assign(f, { x: X, w: XX - X, h: l.y + h - f.y }); } else itens.push(q); fecha(); continue; }
        const ref = h > med * 1.45 ? h : med, vaos = t1.slice(1).map((x, i) => x[0] - t1[i][1]).filter(g => g > ref * .17), corte = clampa(mediana(vaos) * .62, ref * .17, ref * .27), ws = []; let q = null;
        for (const [a, b] of t1) { if (q && a - q[1] <= corte) q[1] = b; else ws.push(q = [a, b]); }
        // base das letras: onde a tinta cai de repente
        let base = h, queda = 0; for (let y = Math.floor(h * .45); y < h; y++) { const v = p[y0 + y - 1] - (y + 1 < h ? p[y0 + y + 1] : 0); if (v > queda) { queda = v; base = y + 1; } }
        const pal = ws.map(([a, b]) => ({ x: r.x + a, y: l.y, w: b - a, h, d: h - base })), centro = x0 - r.x > r.w * .08 && Math.abs((x0 - r.x) - (R - x1)) < r.w * .06, recuo = x0 - r.x > med * .55, grande = h > med * 1.45;
        const cabia = ant && R - ant.x1 > pal[0].w + ref * .6, longe = ant && l.y - ant.y1 > gap + med * .55;
        // hífen de fim de linha: a palavra continua na linha seguinte, então o parágrafo também
        const ult = par?.ws.at(-1), hif = ult && !grande && !centro ? hifen(ult) : 0;
        if (!par || centro !== par.centro || grande !== par.grande || (!hif && longe) || (!hif && !centro && (cabia || (recuo && (marca || !ant.recuo))))) itens.push(par = { t: 'p', centro, grande, esc: grande ? h / med : 1, recuo: recuo && !centro, ws: [] });
        else if (hif) { ult.w = Math.max(1, hif - ult.x - 3); ult.cola = true; }
        par.ws.push(...pal); ant = { x1, y1: l.y + h, recuo }; nl++; np += pal.length;
      }
    }
    return { texto: nl >= 8 && np >= 40 && figs < W * H * .3, itens, med, cv, papel: t.papel, L: t.L, nl, np };
  }
  // Só a tinta, na cor pedida e sem o papel, para combinar com qualquer fundo.
  async function mascara(a, [R, G, B]) {
    const { cv, L, papel } = a, c = document.createElement('canvas'); c.width = cv.width; c.height = cv.height; const g = c.getContext('2d'), im = g.createImageData(c.width, c.height), d = im.data, k = 255 / (papel - 20) * 1.1;
    for (let i = 0, p = 0; i < L.length; i++, p += 4) { const v = (papel - 12 - L[i]) * k; if (v > 0) { d[p] = R; d[p + 1] = G; d[p + 2] = B; d[p + 3] = v; } }
    g.putImageData(im, 0, 0); return URL.createObjectURL(await new Promise(ok => c.toBlob(ok, 'image/png')));
  }
  return { analisa, mascara };
})();
