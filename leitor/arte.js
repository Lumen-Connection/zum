// Páginas de exemplo originais. Cada página é desenhada em 1200x1800 e entregue ao leitor
// como uma imagem comum: o leitor precisa descobrir os quadros sozinho.
const Arte = (() => {
  const L = '#1a1420';
  const g = (x, y, s, body, extra = '') => `<g transform="translate(${x} ${y}) scale(${s})" stroke="${L}" stroke-width="7" stroke-linejoin="round" stroke-linecap="round" ${extra}>${body}</g>`;
  const olhos = (m, dx = 32, y = 28) => m === 'feliz'
    ? `<path d="M${-dx - 14} ${y + 4}q14 -20 28 0M${dx - 14} ${y + 4}q14 -20 28 0" fill="none"/>`
    : m === 'susto'
      ? [-dx, dx].map(x => `<circle cx="${x}" cy="${y}" r="19" fill="#fff"/><circle cx="${x}" cy="${y}" r="6" fill="${L}" stroke="none"/>`).join('')
      : [-dx, dx].map(x => `<ellipse cx="${x}" cy="${y}" rx="9" ry="14" fill="${L}" stroke="none"/><circle cx="${x + 3}" cy="${y - 5}" r="4" fill="#fff" stroke="none"/>`).join('');
  const boca = (m, y = 62) => ({
    feliz: `<path d="M-22 ${y - 4}q22 34 44 0z" fill="#b8323f"/>`,
    susto: `<ellipse cx="0" cy="${y + 4}" rx="11" ry="14" fill="#7a2330"/>`,
    triste: `<path d="M-18 ${y + 8}q18 -18 36 0" fill="none"/>`,
    calmo: `<path d="M-14 ${y}q14 9 28 0" fill="none"/>`
  })[m];
  const nina = (x, y, s, m = 'calmo') => g(x, y, s, `
    <path d="M-150 330Q-150 120 0 96Q150 120 150 330Z" fill="#ffc629"/><path d="M60 118Q150 150 150 330H78Q104 210 60 118Z" fill="#e39a12" stroke="none"/>
    <path d="M0 112V330" fill="none"/><circle cx="20" cy="180" r="8" fill="#fff"/><circle cx="20" cy="250" r="8" fill="#fff"/>
    <path d="M-122 20Q-124 -124 0 -128Q124 -124 122 20Q112 122 0 126Q-112 122 -122 20Z" fill="#ffc629"/>
    <ellipse cx="0" cy="8" rx="92" ry="96" fill="#3a2150"/>
    <path d="M-76 14Q-72 98 0 100Q72 98 76 14Q50 -8 34 -40Q-10 2 -76 14Z" fill="#f2b48c"/>
    <circle cx="-50" cy="56" r="12" fill="#e97f6d" stroke="none"/><circle cx="50" cy="56" r="12" fill="#e97f6d" stroke="none"/>${olhos(m)}${boca(m, 66)}`);
  const lua = (x, y, r, m) => g(x, y, r / 100, `
    <circle r="150" fill="#fff3b0" opacity=".16" stroke="none"/><circle r="122" fill="#fff3b0" opacity=".25" stroke="none"/>
    <circle r="100" fill="#fff0a8"/><path d="M30 -95A100 100 0 0 1 20 98A120 120 0 0 0 30 -95Z" fill="#f0c95e" stroke="none"/>
    <circle cx="-52" cy="-46" r="15" fill="#f0c95e" stroke="none"/><circle cx="-14" cy="-72" r="8" fill="#f0c95e" stroke="none"/>
    <circle cx="-54" cy="34" r="11" fill="#f5a77a" stroke="none"/><circle cx="50" cy="34" r="11" fill="#f5a77a" stroke="none"/>${olhos(m, 30, 6)}${boca(m, 42)}`);
  const farol = (x, y, s, luz) => (luz || '') + g(x, y, s, `
    <path d="M-170 30Q-120 -40 -40 -34H60Q150 -30 190 30Z" fill="#2c2450"/>
    <path d="M-52 -30L-34 -330H34L52 -30Z" fill="#fff"/><path d="M-48 -95L-44 -160H44L48 -95ZM-39 -235L-36 -290H36L39 -235Z" fill="#e8433a"/>
    <path d="M14 -330H34L52 -30H26Z" fill="${L}" opacity=".2" stroke="none"/>
    <rect x="-50" y="-346" width="100" height="18" fill="#2c2450"/><rect x="-28" y="-400" width="56" height="54" fill="#ffe680"/><path d="M-42 -400L0 -444L42 -400Z" fill="#e8433a"/>`);
  const estrelas = (w, h, n) => Array.from({ length: n }, (_, i) => `<circle cx="${(i * 197 + 61) % w}" cy="${(i * 131 + 37) % h}" r="${2 + i % 4}" fill="#fff"/>`).join('');
  const ondas = (w, y, h, a, b) => `<rect y="${y}" width="${w}" height="${h}" fill="${a}"/>` + [0, 1, 2, 3].map(i =>
    `<path d="M0 ${y + 24 + i * h / 4.5}${Array.from({ length: Math.ceil(w / 120) }, () => 'q30 -22 60 0t60 0').join('')}" fill="none" stroke="${b}" stroke-width="8" opacity="${.9 - i * .15}"/>`).join('');
  const barco = (x, y, s) => g(x, y, s, `<path d="M-230 0H230Q200 110 120 116H-130Q-200 110 -230 0Z" fill="#e8433a"/><path d="M-222 34H222" fill="none" stroke="#fff" stroke-width="14"/>`);

  // Mangá: preto, branco e retícula
  const gato = (x, y, s, m = 'calmo', cap = true) => g(x, y, s, `
    <path d="M-120 330Q-130 130 0 104Q130 130 120 330Z" fill="#fff"/><path d="M50 120Q130 160 120 330H60Q90 220 50 120Z" fill="url(#t2)" stroke="none"/>
    <path d="M-100 -30L-112 -140L-34 -92M100 -30L112 -140L34 -92" fill="#fff"/><path d="M-92 -62L-98 -112L-60 -88ZM92 -62L98 -112L60 -88Z" fill="${L}" stroke="none"/>
    <path d="M-118 20Q-116 -96 0 -98Q116 -96 118 20Q110 112 0 114Q-110 112 -118 20Z" fill="#fff"/>
    <path d="M-150 44L-92 52M-148 78L-92 70M150 44L92 52M148 78L92 70" fill="none" stroke-width="5"/>
    ${olhos(m, 46, 24)}<path d="M-10 48H10L0 60Z" fill="${L}"/>${boca(m, 76)}
    ${cap ? `<path d="M-96 -44Q-90 -128 0 -130Q90 -128 96 -44Q0 -78 -96 -44Z" fill="${L}"/><path d="M-96 -44Q0 -78 96 -44L112 -26Q0 -60 -112 -26Z" fill="#fff"/><circle cy="-98" r="15" fill="#fff"/>` : ''}`);
  const cao = (x, y, s, m) => g(x, y, s, `
    <path d="M-130 330Q-140 130 0 110Q140 130 130 330Z" fill="url(#t1)"/><path d="M-116 10Q-110 -106 0 -108Q110 -106 116 10Q110 120 0 122Q-110 120 -116 10Z" fill="#fff"/>
    <path d="M-92 -76Q-170 -70 -160 60Q-120 76 -100 0ZM92 -76Q170 -70 160 60Q120 76 100 0Z" fill="${L}"/>
    ${olhos(m, 40, 10)}<ellipse cy="42" rx="20" ry="14" fill="${L}"/>${boca(m, 74)}
    <circle cx="-40" cy="10" r="30" fill="none"/><circle cx="40" cy="10" r="30" fill="none"/><path d="M-10 10H10" fill="none"/>`);
  const moto = (x, y, s) => g(x, y, s, `
    <circle cx="-130" cy="130" r="48" fill="${L}"/><circle cx="-130" cy="130" r="20" fill="#fff"/><circle cx="150" cy="130" r="48" fill="${L}"/><circle cx="150" cy="130" r="20" fill="#fff"/>
    <path d="M-190 96Q-180 30 -90 34L60 60L96 -90L150 -100" fill="none" stroke-width="22"/><path d="M-196 100Q-186 20 -80 28L-10 60Q50 96 96 84L112 10L146 24L180 100H60Q20 136 -60 118Z" fill="#fff"/>
    <rect x="-226" y="-76" width="116" height="104" fill="url(#t2)"/><path d="M-226 -42H-110" fill="none"/>`);
  const predios = (w, h) => [0, 1, 2, 3, 4, 5, 6, 7].map(i => { const a = 90 + (i * 83) % 190, x = i * w / 8; return `<rect x="${x}" y="${h - a - 90}" width="${w / 8 + 2}" height="${a + 90}" fill="${i % 2 ? L : 'url(#t3)'}" stroke="${L}" stroke-width="5"/>` + (i % 2 ? [0, 1, 2].map(j => `<rect x="${x + 28 + (j % 2) * 44}" y="${h - a - 58 + j * 42}" width="22" height="24" fill="#fff"/>`).join('') : ''); }).join('');
  const raios = (w, h, cor) => Array.from({ length: 30 }, (_, i) => { const a = i / 30 * 6.283, r = w + h, d = .035; return `<path d="M${w / 2 + Math.cos(a) * h * .42} ${h / 2 + Math.sin(a) * h * .42}L${w / 2 + Math.cos(a - d) * r} ${h / 2 + Math.sin(a - d) * r}L${w / 2 + Math.cos(a + d) * r} ${h / 2 + Math.sin(a + d) * r}Z" fill="${cor}"/>`; }).join('');
  const chao = (w, y, h, c) => `<rect y="${y}" width="${w}" height="${h}" fill="${c}" stroke="${L}" stroke-width="6"/>`;
  const fundo = (w, h, c) => `<rect width="${w}" height="${h}" fill="${c}"/>`;

  const livros = [{
    id: 'farol', titulo: 'O último farol', tipo: 'HQ', rtl: false, cor: '#fff', paginas: [
      [
        { r: [50, 50, 1100, 500], a: (w, h) => fundo(w, h, '#1c2a6b') + estrelas(w, 300, 34) + ondas(w, 340, 160, '#0f5f8c', '#4fc3d9') + farol(850, 400, .82, `<path d="M850 90L0 0V190Z" fill="#ffe680" opacity=".5"/>`),
          b: [['Naquela noite, a lua não apareceu.', 260, 78, 330, 0, 0, 'cap']] },
        { r: [50, 580, 535, 520], a: (w, h) => fundo(w, h, '#7a3b8f') + `<rect x="40" y="40" width="455" height="400" fill="#1c2a6b" stroke="${L}" stroke-width="12"/>` + `<g transform="translate(40 40)">${estrelas(440, 380, 12)}</g>` + nina(270, 330, .95, 'susto'),
          b: [['Ué... cadê ela?', 170, 98, 190, 220, 215]] },
        { r: [615, 580, 535, 520], a: (w, h) => fundo(w, h, '#12141f') + `<circle cx="267" cy="300" r="205" fill="#26398c" stroke="#4fc3d9" stroke-width="12"/><svg x="110" y="150" width="320" height="300">${estrelas(320, 300, 14)}</svg>`,
          b: [['Só tem estrela! Nem um pedacinho de lua.', 270, 76, 400, 380, 190]] },
        { r: [50, 1130, 700, 620], a: (w, h) => fundo(w, h, '#1c2a6b') + estrelas(w, 200, 16) + ondas(w, 240, 200, '#0f5f8c', '#4fc3d9') + `<ellipse cx="520" cy="330" rx="130" ry="44" fill="#fff0a8" opacity=".55"/><ellipse cx="520" cy="330" rx="70" ry="22" fill="#fff"/><path d="M0 430Q300 380 ${w} 470V${h}H0Z" fill="#d99a5b" stroke="${L}" stroke-width="7"/>` + nina(210, 400, .85, 'susto'),
          b: [['Tem uma luz dentro da água!', 470, 110, 290, 290, 270]] },
        { r: [780, 1130, 370, 620], a: (w, h) => fundo(w, h, '#ffc629') + nina(185, 330, 1.55, 'susto'),
          b: [['Não pode ser.', 185, 545, 250, 185, 470]] }
      ], [
        { r: [50, 50, 1100, 560], a: (w, h) => fundo(w, h, '#152158') + estrelas(w, 180, 20) + lua(660, 330, 170, 'triste') + ondas(w, 410, 150, '#0f5f8c', '#4fc3d9') + `<path d="M420 430q60 -20 120 0t120 0t120 0t120 0" fill="none" stroke="#fff0a8" stroke-width="12"/>`,
          b: [['Eu escorreguei. Que vergonha...', 270, 150, 300, 480, 290], ['Não conta pra ninguém?', 950, 120, 220, 830, 260]] },
        { r: [50, 640, 640, 510], a: (w, h) => fundo(w, h, '#1c2a6b') + ondas(w, 330, 180, '#0f5f8c', '#4fc3d9') + nina(230, 220, .85, 'feliz') + barco(250, 390, 1) + `<path d="M330 330Q480 220 640 300" fill="none" stroke="#f6e3c0" stroke-width="14"/>`,
          b: [['Segura a corda, eu te levo pra casa!', 465, 110, 270, 335, 200]] },
        { r: [720, 640, 430, 510], a: (w, h) => fundo(w, h, '#0f5f8c') + lua(215, 340, 175, 'calmo') + `<path d="M0 300Q100 400 60 510" fill="none" stroke="#f6e3c0" stroke-width="16"/>`,
          b: [['Eu peso bastante, viu?', 215, 78, 300, 215, 170]] },
        { r: [50, 1180, 420, 570], a: (w, h) => fundo(w, h, '#e8433a') + `<path d="M130 250L420 0V300Z" fill="#ffe680"/>` + farol(130, 580, .82) + lua(330, 130, 62, 'susto'),
          b: [['Farol, puxa!', 295, 470, 180, 180, 400]] },
        { r: [500, 1180, 650, 570], a: (w, h) => fundo(w, h, '#26398c') + estrelas(w, 330, 22) + lua(470, 180, 110, 'feliz') + `<path d="M0 480Q300 430 ${w} 500V${h}H0Z" fill="#0f5f8c"/>` + nina(170, 420, .7, 'feliz'),
          b: [['Amanhã eu desço pela escada.', 180, 120, 250, 350, 165], ['Combinado!', 420, 440, 220, 270, 430]] }
      ]]
  }, {
    id: 'entrega', titulo: 'Entrega às três', tipo: 'Mangá', rtl: true, cor: '#fff', paginas: [
      [
        { r: [50, 50, 1100, 520], a: (w, h) => fundo(w, h, '#fff') + `<rect width="${w}" height="300" fill="url(#t1)"/><circle cx="180" cy="120" r="60" fill="#fff" stroke="${L}" stroke-width="6"/>` + predios(w, 440) + chao(w, 430, 90, '#fff') + `<path d="M20 470H300M60 500H400" stroke="${L}" stroke-width="7"/>` + moto(620, 340, 1) + gato(610, 180, .62, 'calmo'),
          b: [['Última entrega da noite.', 910, 110, 260, 700, 170]] },
        { r: [640, 600, 510, 540], a: (w, h) => fundo(w, h, '#fff') + `<rect width="${w}" height="${h}" fill="url(#t1)"/>` + gato(255, 340, 1.1, 'feliz'),
          b: [['Que cheiro bom é esse?', 255, 92, 300, 255, 205]] },
        { r: [50, 600, 560, 540], a: (w, h) => fundo(w, h, '#fff') + raios(w, h, '#b9b6bd') + `<g stroke="${L}" stroke-width="9" stroke-linejoin="round"><path d="M130 260L280 200L430 260V430L280 500L130 430Z" fill="#fff"/><path d="M130 260L280 320L430 260M280 320V500" fill="none"/><path d="M280 320V500L430 430V260Z" fill="url(#t2)"/></g><path d="M200 170q-20 -30 0 -60M280 160q-20 -30 0 -60M360 170q-20 -30 0 -60" fill="none" stroke="${L}" stroke-width="9"/>`,
          b: [['A caixa. O cheiro vem da caixa.', 170, 70, 270, 0, 0, 'cap']] },
        { r: [490, 1170, 660, 580], a: (w, h) => fundo(w, h, '#fff') + raios(w, h, L) + gato(330, 330, 1.1, 'susto') + `<path d="M500 210q-22 40 0 48q22 -8 0 -48" fill="#fff" stroke="${L}" stroke-width="6"/>`,
          b: [['Não! Eu sou um profissional!', 330, 90, 380, 330, 200]] },
        { r: [50, 1170, 410, 580], a: (w, h) => fundo(w, h, L) + `<rect x="85" y="150" width="240" height="430" fill="#fff"/><rect x="110" y="178" width="190" height="402" fill="url(#t2)" stroke="${L}" stroke-width="7"/><circle cx="270" cy="390" r="14" fill="${L}"/>`,
          b: [['DING DONG', 205, 80, 340, 0, 0, 'sfx']] }
      ], [
        { r: [600, 50, 550, 640], a: (w, h) => fundo(w, h, '#fff') + `<rect width="${w}" height="${h}" fill="url(#t1)"/><rect x="60" y="40" width="430" height="620" fill="#fff" stroke="${L}" stroke-width="9"/>` + cao(275, 390, 1.15, 'feliz'),
          b: [['Meu atum chegou! Pode entrar!', 275, 120, 330, 275, 245]] },
        { r: [50, 50, 520, 640], a: (w, h) => fundo(w, h, '#fff') + raios(w, h, L) + gato(260, 380, 1.2, 'susto'),
          b: [['Atum?!', 260, 110, 300, 260, 220, 'grito']] },
        { r: [50, 720, 1100, 520], a: (w, h) => fundo(w, h, '#fff') + `<rect width="${w}" height="330" fill="url(#t1)"/>` + cao(850, 220, .85, 'feliz') + gato(280, 230, .85, 'calmo') + `<g stroke="${L}" stroke-width="8"><path d="M60 410H1040L1090 520H10Z" fill="#fff"/><ellipse cx="560" cy="440" rx="150" ry="34" fill="#fff"/><path d="M450 425Q560 330 660 415L720 380V450L660 435Q560 480 450 425Z" fill="url(#t2)"/><circle cx="500" cy="418" r="7" fill="${L}"/></g>`,
          b: [['É muito pra mim. Quer um pedaço?', 610, 110, 290, 745, 180], ['...Se você insiste.', 480, 270, 200, 385, 250]] },
        { r: [50, 1270, 1100, 480], a: (w, h) => fundo(w, h, L) + `<circle cx="850" cy="150" r="80" fill="#fff"/>` + estrelas(700, 260, 16) + `<rect y="380" width="${w}" height="100" fill="#fff"/>` + moto(330, 300, .8) + gato(330, 165, .55, 'feliz'),
          b: [['Melhor gorjeta da minha vida.', 780, 330, 330, 440, 200]] }
      ]]
  }];

  function linhas(c, txt, max) {
    const out = []; let l = '';
    for (const p of txt.split(' ')) { const t = l ? l + ' ' + p : p; if (c.measureText(t).width > max && l) { out.push(l); l = p; } else l = t; }
    return out.concat(l);
  }
  function balao(c, [txt, cx, cy, max, tx, ty, tipo], ox, oy, pb) {
    cx += ox; cy += oy; tx += ox; ty += oy;
    c.save(); c.textAlign = 'center'; c.textBaseline = 'middle'; c.lineJoin = 'round';
    if (tipo === 'sfx') {
      c.font = '76px Bangers, Impact, sans-serif'; c.translate(cx, cy); c.rotate(-.07);
      c.lineWidth = 20; c.strokeStyle = '#1a1420'; c.strokeText(txt, 0, 0); c.lineWidth = 10; c.strokeStyle = c.fillStyle = '#fff'; c.fillText(txt, 0, 0); c.restore(); return;
    }
    const grito = tipo === 'grito', f = grito ? 62 : 27, lh = f * 1.16;
    c.font = grito ? `${f}px Bangers, Impact, sans-serif` : `700 ${f}px "Comic Neue", "Comic Sans MS", sans-serif`;
    const ls = linhas(c, txt, tipo === 'cap' ? max : max * .8), w = Math.max(...ls.map(l => c.measureText(l).width)), h = ls.length * lh;
    c.lineWidth = 6; c.strokeStyle = '#1a1420'; c.fillStyle = tipo === 'cap' && !pb ? '#fff3b0' : '#fff';
    if (tipo === 'cap') { c.fillRect(cx - w / 2 - 20, cy - h / 2 - 14, w + 40, h + 28); c.strokeRect(cx - w / 2 - 20, cy - h / 2 - 14, w + 40, h + 28); }
    else {
      const rx = w / 2 * 1.24 + 16, ry = h / 2 * 1.32 + 18, a = Math.atan2((ty - cy) / ry, (tx - cx) / rx), P = t => [cx + Math.cos(t) * rx, cy + Math.sin(t) * ry];
      const d = grito ? .3 : Math.min(.24, 20 / Math.min(rx, ry));
      c.beginPath(); c.moveTo(...P(a + d)); c.ellipse(cx, cy, rx, ry, 0, a + d, a - d + Math.PI * 2); c.lineTo(tx, ty); c.closePath(); c.fill(); c.stroke();
    }
    c.fillStyle = '#1a1420'; ls.forEach((l, i) => c.fillText(l, cx, cy - h / 2 + lh * (i + .5) + 2)); c.restore();
  }
  const pontos = (id, passo, r) => `<pattern id="${id}" width="${passo}" height="${passo}" patternUnits="userSpaceOnUse" patternTransform="rotate(45)"><rect width="${passo}" height="${passo}" fill="#fff"/><circle cx="${passo / 2}" cy="${passo / 2}" r="${r}" fill="${L}"/></pattern>`;

  async function pagina(livro, i) {
    try { await Promise.all([document.fonts.load('700 27px "Comic Neue"', 'ãé'), document.fonts.load('60px Bangers')]); } catch {}
    const qs = livro.paginas[i];
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="1800" viewBox="0 0 1200 1800"><defs>${pontos('t1', 13, 2.4)}${pontos('t2', 11, 3.6)}${pontos('t3', 11, 2.8)}</defs><rect width="1200" height="1800" fill="${livro.cor}"/>` +
      qs.map(({ r: [x, y, w, h], a }) => `<svg x="${x}" y="${y}" width="${w}" height="${h}">${a(w, h)}</svg><rect x="${x}" y="${y}" width="${w}" height="${h}" fill="none" stroke="${L}" stroke-width="7"/>`).join('') + '</svg>';
    const img = new Image(); img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(livro.rtl ? svg.replace(/#b8323f|#7a2330/g, L) : svg); await img.decode();
    const cv = document.createElement('canvas'); cv.width = 1200; cv.height = 1800;
    const c = cv.getContext('2d', { willReadFrequently: true }); c.drawImage(img, 0, 0);
    for (const q of qs) for (const b of q.b) balao(c, b, q.r[0], q.r[1], livro.rtl);
    return cv;
  }
  return { livros, pagina };
})();
