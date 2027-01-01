// Temas: cada um é um fundo de luz e as cores do vidro que vai por cima. "Da capa" tira tudo do quadrinho aberto.
window.Temas = (() => {
  const T = [
    ['capa', 'Da capa'],
    ['contafios', 'Conta-fios', '#15181e', '#ffd400', 'linear-gradient(#15181e 34%,#15181e00 92%),radial-gradient(circle,#0097d6 0 30%,#0097d600 33%) 0 0/15px 15px,linear-gradient(#15181e,#0b1a44)'],
    ['alvorada', 'Alvorada', '#0d1530', '#f6dfae', 'radial-gradient(170% 62% at 62% 122%,#0d1222 0 70%,#57302c 75%,#f7e7c400 80%),linear-gradient(176deg,#0b1430,#173a86 40%,#5b8bea 62%,#f5ead0 73%)'],
    ['seda', 'Seda', '#2a0738', '#e6c8ff', 'linear-gradient(167deg,#2c0638,#5e1178 13%,#c9aaff 21%,#3a0a4f 27%,#2a0536 35%,#d983c4 44%,#a24fb5 54%,#c772d8 63%,#35094a 73%,#2a0536 84%,#e07f9a)'],
    ['neon', 'Neon', '#1a0f4a', '#ffe75c', 'radial-gradient(75% 20% at 66% 38%,#120a2c 0 40%,#ff7ac0 74%,#ff7ac000),radial-gradient(70% 18% at 0 56%,#ffe75c,#ff8a3c 45%,#ff8a3c00),linear-gradient(170deg,#0c1fae,#1c2ef0 24%,#ff3a55 48%,#ff2a1a 70%,#ff5fa2 86%,#2a145e)'],
    ['aurora', 'Aurora', '#0f1c14', '#b6f07a', 'radial-gradient(130% 24% at 18% 12%,#79cf3f,#3b8a2c66 55%,#3b8a2c00),radial-gradient(150% 24% at 92% 78%,#9be35a,#3f9a3a77 50%,#3f9a3a00),linear-gradient(170deg,#1d5a1f,#11190f 35%,#0f1a16 62%,#2b6d2c)'],
    ['brasa', 'Brasa', '#1d0a2c', '#b7f7cf', 'radial-gradient(160% 50% at 46% 112%,#08060f 0 56%,#5a2bff 63%,#b7f7cf 69%,#ff5a2a 77%,#ff5a2a00),linear-gradient(192deg,#6d22ff,#9a3bdc 22%,#ff3b3f 46%,#ff8b2e 72%)'],
    ['mare', 'Maré', '#0b1626', '#8fd4f4', 'radial-gradient(170% 62% at 88% 118%,#2e8fcc,#1a659c 38%,#3a9bd4 52%,#1f74ae 58%,#86cdee 68%,#10263b 75%,#10263b00 79%),linear-gradient(#0a101c,#0d1a2c)'],
    ['prisma', 'Prisma', '#170a22', '#ffe04a', 'radial-gradient(105% 88% at 112% 108%,#17a7e0,#2ad39a 24%,#ffe04a 38%,#ff9b2e 48%,#ff2f6c 62%,#3a0a2a 78%,#3a0a2a00 88%),linear-gradient(100deg,#3b3bef,#150a28 26%)'],
    ['crepusculo', 'Crepúsculo', '#140f2c', '#ffd0d4', 'linear-gradient(#08091c,#1d1746 30%,#45306f 48%,#a8749f 61%,#ffd0d4 68%,#8a5570 73%,#3d2438 88%,#1a0d1c)'],
    ['nuvem', 'Nuvem', '#eaf0ff', '#2b3f9e', 'radial-gradient(95% 60% at 104% 30%,#e6edff,#e6edff00 70%),linear-gradient(185deg,#b4c5fb,#cddaff 35%,#f3f2fb 60%,#fbd5cd 84%,#f8c2b0)', 1],
    ['perola', 'Pérola', '#f5eff6', '#6a3f7c', 'linear-gradient(165deg,#c1b0e3,#d8cbee 22%,#f6f1f0 36%,#e6c6da 48%,#f3e8ee 60%,#c6b0dc 78%,#ecd9e0)', 1],
  ].map(([id, nome, base, acc, fundo, claro]) => ({ id, nome, base, acc, fundo, claro: !!claro }));
  const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
  const hsl = (h, s, l) => { const f = n => { const k = (n + h / 30) % 12; return Math.round(255 * (l - s * Math.min(l, 1 - l) * Math.max(-1, Math.min(k - 3, 9 - k, 1)))); }; return '#' + [0, 8, 4].map(n => f(n).toString(16).padStart(2, '0')).join(''); };
  const lum = h => rgb(h).map(v => (v /= 255) <= .03928 ? v / 12.92 : ((v + .055) / 1.055) ** 2.4).reduce((s, v, i) => s + v * [.2126, .7152, .0722][i], 0);
  const contraste = (a, b) => { const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p); return (x + .05) / (y + .05); };
  // Escurece a cor até o texto branco ficar folgado em cima dela.
  const sob = (h, s, l, c) => { while (l > .06 && contraste('#ffffff', hsl(h, s, l)) < c) l -= .01; return hsl(h, s, l); };

  // As duas cores que mais pesam no desenho; em preto e branco, um cinza-azulado.
  function daCapa(cv) {
    const n = 40, c = document.createElement('canvas'), g = c.getContext('2d', { willReadFrequently: true }); c.width = c.height = n; g.drawImage(cv, 0, 0, n, n);
    const d = g.getImageData(0, 0, n, n).data, p = Array(24).fill(0);
    for (let i = 0; i < d.length; i += 4) { const [r, G, b] = [d[i], d[i + 1], d[i + 2]], M = Math.max(r, G, b), m = Math.min(r, G, b), k = M - m; if (k < 36) continue; const h = ((M === r ? (G - b) / k : M === G ? 2 + (b - r) / k : 4 + (r - G) / k) * 60 + 360) % 360; p[Math.floor(h / 15)] += k / 255; }
    let a, b; const total = p.reduce((a, b) => a + b, 0), suave = p.map((v, i) => v + .5 * (p[(i + 1) % 24] + p[(i + 23) % 24])), dist = i => Math.min(Math.abs(i - a), 24 - Math.abs(i - a));
    a = suave.indexOf(Math.max(...suave));
    if (total < n * n * .02) return { base: '#1b2030', acc: '#e6eaf6', fundo: 'radial-gradient(120% 50% at 85% 8%,#66708f,#66708f00),linear-gradient(170deg,#39415a,#1b2030 60%,#2b3146)' };
    b = a; suave.forEach((v, i) => { if (dist(i) >= 4 && v > suave[a] * .12 && (b === a || v > suave[b])) b = i; });
    if (a >= 2 && a <= 5 && b !== a && suave[b] > suave[a] * .2) [a, b] = [b, a]; // amarelo escuro vira marrom: melhor de destaque que de fundo
    const h1 = a * 15 + 7, h2 = b * 15 + 7;
    return { base: sob(h1, .6, .3, 11), acc: hsl(h2, .9, .8), fundo: `radial-gradient(110% 42% at 92% 96%,${sob(h2, .7, .42, 4.6)},${sob(h2, .7, .42, 4.6)}00),radial-gradient(120% 55% at 0 40%,${sob(h1, .72, .46, 5)},${sob(h1, .72, .46, 5)}00),linear-gradient(170deg,${sob(h1, .66, .4, 7)},${sob(h1, .6, .3, 11)} 70%)` };
  }
  let grao = '';
  function graos() { const c = document.createElement('canvas'), g = c.getContext('2d'); c.width = c.height = 128; const im = g.createImageData(128, 128); for (let i = 0; i < im.data.length; i += 4) { im.data[i] = im.data[i + 1] = im.data[i + 2] = Math.random() * 255; im.data[i + 3] = 13; } g.putImageData(im, 0, 0); return `url(${c.toDataURL()})`; }
  function usa(id, cores) {
    const t0 = T.find(t => t.id === id) || T[0], t = t0.id === 'capa' ? { ...t0, ...(cores || daCapa(document.createElement('canvas'))) } : t0, r = document.documentElement, b = rgb(t.base), a = (k, c = b) => `rgba(${c},${k})`;
    r.dataset.claro = +t.claro; grao ||= graos();
    for (const [k, v] of Object.entries({ base: t.base, acc: t.acc, sobre: contraste(t.acc, '#ffffff') > 4.5 ? '#ffffff' : '#14101f', fundo: t.fundo, grao, realce: t.id === 'nuvem' ? '#c3cfff' : t.id === 'perola' ? '#ecd0f6' : t.acc, pele: a(t.claro ? .62 : .66), vidro: a(t.claro ? .58 : .5), painel: a(.84), veu: a(.9), nada: a(0), solido: t.claro ? '#ffffff' : t.base })) r.style.setProperty('--' + k, v);
    return t;
  }
  return { lista: T, usa, daCapa, contraste };
})();
