// Acha os quadros de uma página e os balões sob o dedo, só olhando os pixels.
const Detector = (() => {
  const area = b => b.w * b.h;
  const uniao = (a, b) => { const x = Math.min(a.x, b.x), y = Math.min(a.y, b.y); return { x, y, w: Math.max(a.x + a.w, b.x + b.w) - x, h: Math.max(a.y + a.h, b.y + b.h) - y }; };
  const inter = (a, b) => Math.max(0, Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x)) * Math.max(0, Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y));

  // Pinta a partir da borda tudo que tem a cor do papel; o que sobra são os quadros.
  function quadros(cv) {
    const k = Math.min(1, 480 / Math.max(cv.width, cv.height) * 1.5), W = Math.round(cv.width * k), H = Math.round(cv.height * k);
    const t = document.createElement('canvas'); t.width = W; t.height = H;
    const c = t.getContext('2d', { willReadFrequently: true }); c.imageSmoothingQuality = 'high'; c.drawImage(cv, 0, 0, W, H);
    const d = c.getImageData(0, 0, W, H).data, N = W * H;
    const borda = [];
    for (let x = 0; x < W; x++) borda.push(x, (H - 1) * W + x);
    for (let y = 1; y < H - 1; y++) borda.push(y * W, y * W + W - 1);
    const med = o => borda.map(i => d[i * 4 + o]).sort((a, b) => a - b)[borda.length >> 1], B = [med(0), med(1), med(2)];
    const papel = i => Math.abs(d[i * 4] - B[0]) + Math.abs(d[i * 4 + 1] - B[1]) + Math.abs(d[i * 4 + 2] - B[2]) < 84;
    const calha = new Uint8Array(N), pilha = [];
    for (const i of borda) if (!calha[i] && papel(i)) { calha[i] = 1; pilha.push(i); }
    while (pilha.length) {
      const i = pilha.pop(), x = i % W;
      for (const j of [x ? i - 1 : -1, x < W - 1 ? i + 1 : -1, i - W, i + W]) if (j >= 0 && j < N && !calha[j] && papel(j)) { calha[j] = 1; pilha.push(j); }
    }
    // Ilhas
    const id = new Int32Array(N); let n = 0; const ilhas = [];
    for (let s = 0; s < N; s++) {
      if (calha[s] || id[s]) continue;
      n++; id[s] = n; pilha.push(s); let x0 = W, x1 = 0, y0 = H, y1 = 0;
      while (pilha.length) {
        const i = pilha.pop(), x = i % W, y = (i / W) | 0;
        if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
        for (const j of [x ? i - 1 : -1, x < W - 1 ? i + 1 : -1, i - W, i + W]) if (j >= 0 && j < N && !calha[j] && !id[j]) { id[j] = n; pilha.push(j); }
      }
      ilhas.push({ x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1, n });
    }
    // Um balão que atravessa a calha gruda dois quadros: corta onde a ligação é fina.
    const corta = (b, prof = 0) => {
      if (prof > 5) return [b];
      for (const eixo of [0, 1]) {
        const len = eixo ? b.w : b.h, larg = eixo ? b.h : b.w, min = .12 * (eixo ? W : H);
        let ini = -1;
        for (let p = 0; p <= len; p++) {
          let cheio = 0;
          if (p < len) for (let q = 0; q < larg; q++) { const i = eixo ? (b.y + q) * W + b.x + p : (b.y + p) * W + b.x + q; if (!calha[i]) cheio++; }
          const vazio = p < len && cheio < larg * .4;
          if (vazio && ini < 0) ini = p;
          if (!vazio && ini >= 0) {
            if (ini >= min && len - p >= min && p - ini >= 2) {
              const a = eixo ? { ...b, w: ini } : { ...b, h: ini }, z = eixo ? { ...b, x: b.x + p, w: len - p } : { ...b, y: b.y + p, h: len - p };
              return [...corta(a, prof + 1), ...corta(z, prof + 1)];
            }
            ini = -1;
          }
        }
      }
      return [b];
    };
    let bs = ilhas.filter(b => area(b) > N * .018 && b.w > W * .07 && b.h > H * .04).flatMap(b => corta(b));
    // Junta caixas que praticamente se contêm
    for (let i = 0; i < bs.length; i++) for (let j = bs.length - 1; j > i; j--)
      if (inter(bs[i], bs[j]) > .6 * Math.min(area(bs[i]), area(bs[j]))) { bs[i] = uniao(bs[i], bs[j]); bs.splice(j, 1); j = bs.length; }
    // Textos soltos perto de um quadro vão com ele
    for (const s of ilhas.filter(b => area(b) > N * .002 && area(b) <= N * .018)) {
      let m = null, md = H * .035;
      for (const b of bs) { const dx = Math.max(b.x - s.x - s.w, s.x - b.x - b.w, 0), dy = Math.max(b.y - s.y - s.h, s.y - b.y - b.h, 0), q = Math.hypot(dx, dy); if (q < md) { md = q; m = b; } }
      if (m) Object.assign(m, uniao(m, s));
    }
    if (bs.reduce((s, b) => s + area(b), 0) < N * .25) bs = [];
    if (!bs.length) return [{ x: 0, y: 0, w: cv.width, h: cv.height }];
    return bs.map(b => ({ x: b.x / k, y: b.y / k, w: b.w / k, h: b.h / k }));
  }

  // Ordem de leitura: faixas de cima para baixo e, em cada faixa, no sentido escolhido.
  function ordena(bs, rtl, W, H) {
    if (W > H * 1.1) {
      const m = W / 2, cruza = bs.some(b => b.x < m - W * .06 && b.x + b.w > m + W * .06);
      if (!cruza) { const e = [], d = []; for (const b of bs) (b.x + b.w / 2 < m ? e : d).push(b); return (rtl ? [d, e] : [e, d]).flatMap(l => faixa(l, rtl)); }
    }
    return faixa(bs, rtl);
  }
  function faixa(bs, rtl) {
    if (bs.length < 2) return bs;
    for (const [p, s] of [['y', 'h'], ['x', 'w']]) {
      const o = [...bs].sort((a, b) => a[p] - b[p]); let fim = o[0][p] + o[0][s];
      for (let i = 1; i < o.length; i++) {
        const folga = .12 * Math.min(o[i][s], o[i - 1][s]);
        if (o[i][p] >= fim - folga) { const a = o.slice(0, i), z = o.slice(i); return (p === 'x' && rtl ? [z, a] : [a, z]).flatMap(l => faixa(l, rtl)); }
        fim = Math.max(fim, o[i][p] + o[i][s]);
      }
    }
    return [...bs].sort((a, b) => a.y - b.y || (rtl ? b.x - a.x : a.x - b.x));
  }

  // Balão: região clara e fechada, com letras dentro. Devolve o recorte já com fundo transparente.
  function balao(cv, px, py) {
    const k = Math.min(1, 1000 / cv.width), W = Math.round(cv.width * k), H = Math.round(cv.height * k);
    if (!cv._mini) { const t = document.createElement('canvas'); t.width = W; t.height = H; const c = t.getContext('2d', { willReadFrequently: true }); c.drawImage(cv, 0, 0, W, H); cv._mini = c.getImageData(0, 0, W, H).data; }
    const d = cv._mini, lum = i => .3 * d[i * 4] + .59 * d[i * 4 + 1] + .11 * d[i * 4 + 2];
    // O dedo pode cair numa letra ou no miolo de um "o": tenta pontos claros em volta até achar o balão.
    const x = Math.round(px * k), y = Math.round(py * k), visto = new Uint8Array(W * H); let testes = 0;
    for (let r = 0; r <= 24; r += 3) for (let a = 0; a < (r ? 12 : 1); a++) {
      const u = Math.round(x + r * Math.cos(a / 12 * 6.283)), v = Math.round(y + r * Math.sin(a / 12 * 6.283)), s = v * W + u;
      if (u < 0 || v < 0 || u >= W || v >= H || visto[s] || lum(s) < 175) continue;
      const b = regiao(cv, d, W, H, k, s, visto); if (b) return b; if (++testes > 9) return null;
    }
    return null;
  }
  function regiao(cv, d, W, H, k, s, visto) {
    const C = [d[s * 4], d[s * 4 + 1], d[s * 4 + 2]], ok = i => Math.abs(d[i * 4] - C[0]) + Math.abs(d[i * 4 + 1] - C[1]) + Math.abs(d[i * 4 + 2] - C[2]) < 75;
    const m = new Uint8Array(W * H), p = [s]; m[s] = visto[s] = 1; let n = 0, x0 = W, x1 = 0, y0 = H, y1 = 0;
    while (p.length) {
      const i = p.pop(), u = i % W, v = (i / W) | 0; n++;
      if (n > W * H * .12 || !u || !v || u === W - 1 || v === H - 1) return null;
      if (u < x0) x0 = u; if (u > x1) x1 = u; if (v < y0) y0 = v; if (v > y1) y1 = v;
      for (const j of [i - 1, i + 1, i - W, i + W]) if (!m[j] && ok(j)) { m[j] = visto[j] = 1; p.push(j); }
    }
    if (n < W * H * .0012) return null;
    x0 -= 5; y0 -= 5; x1 += 5; y1 += 5; if (x0 < 0 || y0 < 0 || x1 >= W || y1 >= H) return null;
    const w = x1 - x0 + 1, h = y1 - y0 + 1, fora = new Uint8Array(w * h), q = [0]; fora[0] = 1;
    while (q.length) { const i = q.pop(), u = i % w, v = (i / w) | 0; for (const [a, b] of [[u - 1, v], [u + 1, v], [u, v - 1], [u, v + 1]]) if (a >= 0 && b >= 0 && a < w && b < h) { const j = b * w + a; if (!fora[j] && !m[(b + y0) * W + a + x0]) { fora[j] = 1; q.push(j); } } }
    let dentro = 0; for (let i = 0; i < w * h; i++) if (!fora[i]) dentro++;
    const tinta = (dentro - n) / dentro; if (tinta < .04 || tinta > .6 || dentro / (w * h) < .25) return null;
    // Precisa ter uma linha de texto: 4 ou mais manchas de altura parecida, lado a lado.
    // Olhos, retícula e traços soltos não formam isso.
    const L0 = .3 * C[0] + .59 * C[1] + .11 * C[2], lt = new Uint8Array(w * h); const letras = [];
    for (let i = 0; i < w * h; i++) {
      const claro = j => { const g = (((j / w) | 0) + y0) * W + j % w + x0; return fora[j] || m[g] || .3 * d[g * 4] + .59 * d[g * 4 + 1] + .11 * d[g * 4 + 2] > L0 - 90; }; if (lt[i] || claro(i)) continue;
      let t = 0, a0 = h, a1 = 0, e0 = w, e1 = 0; lt[i] = 1; q.push(i);
      while (q.length) { const e = q.pop(), ex = e % w, ey = (e / w) | 0; t++; a0 = Math.min(a0, ey); a1 = Math.max(a1, ey); e0 = Math.min(e0, ex); e1 = Math.max(e1, ex); for (const j of [e - 1, e + 1, e - w, e + w]) if (j >= 0 && j < w * h && !lt[j] && !claro(j)) { lt[j] = 1; q.push(j); } }
      const al = a1 - a0 + 1; if (al >= 8 && al < h * .6 && e1 - e0 < al * 2.5 && t < dentro * .08) letras.push({ al, y: (a0 + a1) / 2, x: (e0 + e1) / 2 });
    }
    if (!letras.some(l => letras.filter(o => Math.abs(o.y - l.y) < l.al * .45 && o.al < l.al * 1.8 && o.al > l.al * .55 && Math.abs(o.x - l.x) < l.al * 9).length >= 4)) return null;
    const mk = document.createElement('canvas'); mk.width = w; mk.height = h; const mc = mk.getContext('2d'), im = mc.createImageData(w, h);
    for (let v = 0; v < h; v++) for (let u = 0; u < w; u++) { let f = 0; for (let b = -3; b <= 3 && !f; b++) for (let a = -3; a <= 3; a++) { const U = u + a, V = v + b; if (U >= 0 && V >= 0 && U < w && V < h && !fora[V * w + U]) { f = 1; break; } } im.data[(v * w + u) * 4 + 3] = f ? 255 : 0; }
    mc.putImageData(im, 0, 0);
    const r = { x: x0 / k, y: y0 / k, w: w / k, h: h / k }, e = Math.min(3, 1400 / r.w), o = document.createElement('canvas'); o.width = r.w * e; o.height = r.h * e;
    const oc = o.getContext('2d'); oc.imageSmoothingQuality = 'high'; oc.drawImage(mk, 0, 0, o.width, o.height); oc.globalCompositeOperation = 'source-in'; oc.drawImage(cv, r.x, r.y, r.w, r.h, 0, 0, o.width, o.height);
    return { ...r, cv: o };
  }
  return { quadros, ordena, balao };
})();
