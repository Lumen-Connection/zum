// Capas online (desligado por padrão). Sai daqui só o nome limpo do quadrinho; quem baixa é o app, e só destes três lugares.
window.Capas = (() => {
  const sem = s => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  // "Turma_da_Monica_-_Lacos_(2013)_[Scan-BR]" vira "Turma da Monica - Lacos"
  function limpa(nome) {
    let s = nome.replace(/_/g, ' '); if (!/ /.test(s.trim())) s = s.replace(/[.+]/g, ' ');
    s = s.replace(/[[{(][^\])}]*[\])}]/g, ' ').replace(/\b(scans?|digital|c2c|web-?rip|cbz|cbr|hq ?br|pt-?br)\b/gi, ' ').replace(/\s+/g, ' ').replace(/^[\s,.-]+|[\s,.-]+$/g, '');
    return s || nome;
  }
  const NUM = /(?:#|\bv(?:ol(?:ume)?)?\.?|\bn[ºo°.]|\bcap(?:[íi]tulo)?\.?|\bed(?:i[çc][ãa]o)?\.?|\btomo)\s*0*(\d{1,4})\b|\b0*(\d{1,3})$/i;
  function separa(t) { const m = t.match(NUM), base = m ? (t.slice(0, m.index) + t.slice(m.index + m[0].length)).replace(/\s+/g, ' ').replace(/[\s,-]+$/, '').trim() : t; return base ? { base, n: m ? +(m[1] || m[2]) : 0 } : { base: t, n: 0 }; }
  const VAZIAS = new Set('o a os as de da do das dos e the of and um uma em volume vol edicao'.split(' '));
  const palavras = s => [...new Set(sem(s).split(/[^\p{L}\p{N}]+/u).filter(w => w && !VAZIAS.has(w)))];
  // De 0 a 1: quanto o título achado é o mesmo do arquivo. Número de edição diferente derruba.
  function nota(pedido, achado) {
    const p = separa(pedido), a = separa(limpa(achado)), x = palavras(p.base), y = palavras(a.base); if (!x.length || !y.length) return 0;
    let k = 2 * x.filter(w => y.includes(w)).length / (x.length + y.length);
    if (p.n && a.n && p.n !== a.n) k *= .5; else if (!p.n !== !a.n && Math.max(p.n, a.n) > 1) k *= .8;
    return k;
  }
  // Série e edição pelo nome: "Sandman 03 - Terra dos Sonhos" é { nome: 'Sandman', n: [3] } e "Naruto v02 c010" é { nome: 'Naruto', n: [2, 10] }.
  const MARCA = /(?:#|(?<![\p{L}\p{N}])(?:v(?:ol(?:ume)?)?|n[ºo°]|c(?:h|ap(?:[íi]tulo)?)?|ed(?:i[çc][ãa]o)?|issue|tomo|livro|parte)[.\s]*)\s*(\d{1,4}(?:[.,]\d)?)(?![\p{L}\p{N}])/giu;
  // Sem marca, o número vale no fim, antes de um subtítulo, em "1 de 6" ou com zero na frente. Ano não é edição.
  const SOLTO = /^(.*?[^\d.,])??(?!(?:19|20)\d\d(?!\d))(?<!\d)(\d{1,4}(?:[.,]\d)?)(?=$|\s*[-–:]\s|\s+(?:de|of)\s+\d)|^(.*?[^\d.,])??(?<!\d)(0\d{1,3})(?=\s)/iu;
  function serie(titulo, pasta = '') {
    const t = limpa(titulo), ms = [...t.matchAll(MARCA)]; let nome, n;
    if (ms.length) { nome = t.slice(0, ms[0].index); n = ms.map(m => m[1]); }
    else { const m = t.match(SOLTO); if (!m) return null; nome = m[1] ?? m[3] ?? ''; n = [m[2] ?? m[4]]; }
    nome = nome.replace(/[\s,:–-]+$/, '').trim();
    // arquivo que só tem o número ("01.cbz") pega o nome da pasta dele
    if (!nome && !/^(downloads?|documents?|documentos|books|livros|comics|quadrinhos|hqs?|mang[áa]s?|\d*)$/i.test(pasta)) nome = limpa(pasta);
    const chave = sem(nome).replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
    return chave ? { nome, chave, n: n.map(x => +x.replace(',', '.')) } : null;
  }
  const q = encodeURIComponent;
  // rede(url, corpo) devolve o JSON; fonte fora do ar não derruba as outras
  async function procura(titulo, rede) {
    const t = limpa(titulo), { base } = separa(t); let falhas = 0;
    const tenta = async f => { try { return await f(); } catch { falhas++; return []; } };
    const [ol, al, wk] = await Promise.all([
      tenta(async () => ((await rede(`https://openlibrary.org/search.json?q=${q(t.replace(/[-:#]/g, ' '))}&limit=8&fields=title,author_name,first_publish_year,cover_i`)).docs || []).filter(d => d.cover_i > 0).map(d => ({ fonte: 'Open Library', titulo: d.title, autor: d.author_name?.[0] || '', ano: d.first_publish_year || 0, mini: `https://covers.openlibrary.org/b/id/${d.cover_i}-M.jpg`, img: `https://covers.openlibrary.org/b/id/${d.cover_i}-L.jpg` }))),
      tenta(async () => ((await rede('https://graphql.anilist.co', JSON.stringify({ query: 'query($s:String){Page(perPage:5){media(search:$s,type:MANGA,isAdult:false){title{romaji english}startDate{year}coverImage{large extraLarge}staff(perPage:1,sort:RELEVANCE){nodes{name{full}}}}}}', variables: { s: base } }))).data?.Page?.media || []).map(m => ({ fonte: 'AniList', titulo: [m.title.english, m.title.romaji].filter(Boolean).sort((a, b) => nota(base, b) - nota(base, a))[0], autor: m.staff?.nodes?.[0]?.name.full || '', ano: m.startDate?.year || 0, mini: m.coverImage.large, img: m.coverImage.extraLarge, serie: true }))),
      tenta(async () => Object.values((await rede(`https://pt.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrsearch=${q(t)}&gsrlimit=4&prop=pageimages&piprop=thumbnail&pithumbsize=500&pilicense=any`)).query?.pages || {}).filter(p => p.thumbnail && !/filme|s[ée]rie|anima|jogo|lista|personagem/i.test(p.title)).map(p => ({ fonte: 'Wikipédia', titulo: p.title.replace(/\s*\(.*\)$/, ''), autor: '', ano: 0, mini: p.thumbnail.source, img: p.thumbnail.source, forma: p.thumbnail.width / p.thumbnail.height, serie: true }))),
    ]);
    if (falhas === 3) throw Error('rede');
    const vistos = new Set();
    // capa de série serve para qualquer volume, então compara sem o número, mas perde para a capa do volume certo
    return [...ol, ...al, ...wk].filter(c => c.img && !(c.forma && (c.forma < .5 || c.forma > .9)) && !vistos.has(c.img) && vistos.add(c.img)).map(c => ({ ...c, nota: c.serie ? nota(base, c.titulo) * .97 : nota(t, c.titulo) })).filter(c => c.nota > .3).sort((a, b) => b.nota - a.nota).slice(0, 9);
  }
  return { limpa, separa, serie, nota, procura, CERTA: .85 };
})();
