//! Página de livro vira texto corrido: acha blocos, linhas, palavras e parágrafos olhando só a imagem.
//! Serve para PDF digital e para livro escaneado. A palavra continua sendo imagem; só muda de lugar e de tamanho.
use crate::Pagina;

#[derive(Clone, Debug, PartialEq)]
pub struct Palavra {
    pub x: usize,
    pub y: usize,
    pub w: usize,
    pub h: usize,
    /// Quanto da altura fica abaixo da linha de base.
    pub d: usize,
    /// Termina em hífen de fim de linha: a próxima palavra é a outra metade.
    pub cola: bool,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Paragrafo {
    pub centro: bool,
    pub grande: bool,
    pub recuo: bool,
    pub esc: f64,
    pub ws: Vec<Palavra>,
}

#[derive(Clone, Debug, PartialEq)]
pub enum Item {
    Paragrafo(Paragrafo),
    Figura { x: usize, y: usize, w: usize, h: usize },
    Fio,
}

pub struct Analise {
    /// Parece página de livro, e não de quadrinho.
    pub texto: bool,
    pub papel: u8,
    /// Altura comum de uma linha.
    pub med: f64,
    pub itens: Vec<Item>,
}

#[derive(Clone, Copy)]
struct R {
    x: usize,
    y: usize,
    w: usize,
    h: usize,
}

struct Grade {
    t: Vec<bool>,
    w: usize,
    h: usize,
}

impl Grade {
    /// Tinta em cada linha do retângulo.
    fn linhas(&self, r: R) -> Vec<u32> {
        (r.y..r.y + r.h).map(|y| self.t[y * self.w + r.x..][..r.w].iter().filter(|&&v| v).count() as u32).collect()
    }
    /// Tinta em cada coluna do retângulo.
    fn colunas(&self, r: R) -> Vec<u32> {
        let mut o = vec![0; r.w];
        for y in r.y..r.y + r.h {
            for (s, &v) in o.iter_mut().zip(&self.t[y * self.w + r.x..][..r.w]) {
                *s += v as u32;
            }
        }
        o
    }
}

/// Faixas seguidas com pelo menos `min`, como (começo, fim).
fn trechos(v: &[u32], min: u32) -> Vec<(usize, usize)> {
    let (mut o, mut ini) = (Vec::new(), None);
    for (k, on) in v.iter().map(|&x| x >= min).chain([false]).enumerate() {
        match ini {
            None if on => ini = Some(k),
            Some(i) if !on => {
                o.push((i, k));
                ini = None;
            }
            _ => {}
        }
    }
    o
}

fn mediana<T: Copy + PartialOrd + Default>(mut v: Vec<T>) -> T {
    v.sort_by(|a, b| a.partial_cmp(b).unwrap_or(std::cmp::Ordering::Equal));
    v.get(v.len() / 2).copied().unwrap_or_default()
}

fn luz(p: &[u8]) -> u8 {
    ((p[0] as u32 * 77 + p[1] as u32 * 151 + p[2] as u32 * 28) >> 8) as u8
}

/// Separa tinta de papel. O papel é o tom que mais aparece.
fn tinta(p: Pagina) -> (Grade, u8) {
    let mut l = Vec::with_capacity(p.w * p.h);
    let mut hist = [0u32; 256];
    for y in 0..p.h {
        l.extend(p.px[y * p.passo..][..p.w * 4].as_chunks::<4>().0.iter().map(|c| luz(c)));
    }
    l.iter().for_each(|&v| hist[v as usize] += 1);
    let (mut papel, mut m) = (255, 0);
    for v in 0..254 {
        let s = hist[v] + hist[v + 1] + hist[v + 2];
        if s > m {
            (m, papel) = (s, v + 1);
        }
    }
    let lim = papel as i32 - 60;
    (Grade { t: l.iter().map(|&v| (v as i32) < lim).collect(), w: p.w, h: p.h }, papel as u8)
}

/// Inclinação da página escaneada, em graus: fica a que deixa as linhas mais nítidas. Zero se não compensa girar.
pub fn angulo(p: Pagina) -> f32 {
    let (g, papel) = tinta(p);
    if papel < 140 {
        return 0.;
    }
    let mut pts = Vec::new();
    for y in 0..g.h {
        for x in (y * 5 % 13..g.w).step_by(13) {
            if g.t[y * g.w + x] {
                pts.push((x as f64, y as f64));
            }
        }
    }
    let (mut melhor, mut max, mut zero) = (0., 0u64, 1u64);
    let mut b = vec![0u32; g.h + g.w];
    let mut a = -3f64;
    while a <= 3. {
        let t = a.to_radians().tan();
        b.fill(0);
        for (x, y) in &pts {
            if let Some(v) = b.get_mut((y - x * t + g.w as f64 / 2.).round() as usize) {
                *v += 1;
            }
        }
        let s = b.iter().map(|&v| v as u64 * v as u64).sum();
        if a.abs() < 0.05 {
            zero = s;
        }
        if s > max {
            (max, melhor) = (s, a);
        }
        a += 0.2;
    }
    if max as f64 > zero as f64 * 1.08 {
        melhor as f32
    } else {
        0.
    }
}

/// Colunas: corta no vão vertical. Se um título atravessa a página, separa o título primeiro.
fn blocos(g: &Grade) -> Vec<R> {
    const F: usize = 4;
    let (w, h) = (g.w / F, g.h / F);
    let mut t = vec![false; w * h];
    for y in 0..h * F {
        for x in 0..w * F {
            t[y / F * w + x / F] |= g.t[y * g.w + x];
        }
    }
    let m = Grade { t, w, h };
    let mut sai = Vec::new();
    if w > 0 && h > 0 {
        corta(&m, R { x: 0, y: 0, w, h }, 0, &mut sai);
    }
    sai.iter()
        .map(|r| {
            let (x, y) = ((r.x * F).saturating_sub(2), (r.y * F).saturating_sub(2));
            R { x, y, w: (g.w - x).min(r.w * F + 4), h: (g.h - y).min(r.h * F + 4) }
        })
        .collect()
}
fn apara(m: &Grade, r: R) -> Option<R> {
    let a = trechos(&m.linhas(r), 1);
    let (y0, y1) = (a.first()?.0, a.last()?.1);
    let q = R { y: r.y + y0, h: y1 - y0, ..r };
    let b = trechos(&m.colunas(q), 1);
    Some(R { x: q.x + b.first()?.0, w: b.last()?.1 - b.first()?.0, ..q })
}
fn vao(m: &Grade, r: Option<R>) -> usize {
    let Some(r) = r.filter(|r| r.h as f64 >= m.h as f64 * 0.05) else { return 0 };
    let t = trechos(&m.colunas(r), 1);
    let (w, mut maior, mut onde) = (m.w as f64, 0, 0);
    for p in t.windows(2) {
        let (fim, x) = (p[0].1, p[1].0);
        let g = x - fim;
        if g as f64 > w * 0.018 && g > maior && fim as f64 > w * 0.2 && (r.w - x) as f64 > w * 0.2 {
            (maior, onde) = (g, (fim + x) / 2);
        }
    }
    onde
}
fn corta(m: &Grade, r: R, fundo: u8, sai: &mut Vec<R>) {
    let Some(r) = apara(m, r) else { return };
    let v = vao(m, Some(r));
    if v > 0 {
        corta(m, R { w: v, ..r }, fundo + 1, sai);
        return corta(m, R { x: r.x + v, w: r.w - v, ..r }, fundo + 1, sai);
    }
    if fundo < 8 {
        let t = trechos(&m.linhas(r), 1);
        let mut vs: Vec<_> = t.windows(2).map(|p| (p[1].0 - p[0].1, (p[1].0 + p[0].1) / 2)).collect();
        vs.sort_by_key(|v| std::cmp::Reverse(v.0));
        for &(_, y) in vs.iter().take(14) {
            let (a, b) = (R { h: y, ..r }, R { y: r.y + y, h: r.h - y, ..r });
            if vao(m, apara(m, a)) > 0 || vao(m, apara(m, b)) > 0 {
                corta(m, a, fundo + 1, sai);
                return corta(m, b, fundo + 1, sai);
            }
        }
    }
    sai.push(r);
}

/// Linhas de um bloco: junta acentos soltos e separa as que se encostam.
fn linhas(g: &Grade, r: R, p: &[u32], mut ts: Vec<(usize, usize)>, med: f64) -> Vec<(usize, usize)> {
    let mut ls: Vec<(usize, usize)> = Vec::new();
    for i in 0..ts.len() {
        let (y0, y1) = ts[i];
        let h = y1 - y0;
        // acentos, pingos e cedilhas soltos voltam para a linha deles
        if (h as f64) < med * 0.42 {
            if let Some(prox) = ts.get_mut(i + 1).filter(|q| ((q.0 - y1) as f64) < med * 0.3 && q.1 - q.0 > h) {
                prox.0 = y0;
                continue;
            }
        }
        if (h as f64) < med * 0.3 {
            if let Some(ant) = ls.last_mut().filter(|a| ((y0 - a.1) as f64) < med * 0.15) {
                ant.1 = y1;
                continue;
            }
        }
        ls.push((y0, y1));
    }
    ls.into_iter()
        .flat_map(|(y0, y1)| {
            let h = y1 - y0;
            if (h as f64) < med * 1.8 || grade(g, r, y0, y1, med) {
                return vec![(y0, y1)];
            }
            let m = p[y0..y1].iter().sum::<u32>() as f64 / h as f64;
            let (mut sai, mut y) = (Vec::new(), y0);
            while (y1 - y) as f64 > med * 1.7 {
                let fim = (y1 as f64 - med * 0.7).min(y as f64 + med * 1.6);
                let mut c: Option<usize> = None;
                let mut k = y + (med * 0.75).round() as usize;
                while (k as f64) < fim {
                    if c.is_none_or(|c| p[k] < p[c]) {
                        c = Some(k);
                    }
                    k += 1;
                }
                match c.filter(|&c| p[c] as f64 <= m * 0.3) {
                    Some(c) => {
                        sai.push((y, c));
                        y = c;
                    }
                    None => return vec![(y0, y1)],
                }
            }
            sai.push((y, y1));
            sai
        })
        .collect()
}
/// Traço vertical de cima a baixo: tabela com bordas ou letra capitular, que fica inteira.
fn grade(g: &Grade, r: R, y0: usize, y1: usize, med: f64) -> bool {
    let h = (y1 - y0) as f64;
    h > med * 1.8 && g.colunas(R { y: r.y + y0, h: y1 - y0, ..r }).iter().any(|&v| v as f64 > h * 0.97)
}
/// Onde começa o hífen no fim da palavra, se houver um.
fn hifen(g: &Grade, u: &Palavra, med: f64) -> Option<usize> {
    let z = u.w.min((med * 0.55).round() as usize);
    let x = u.x + u.w - z;
    let k = *trechos(&g.colunas(R { x, y: u.y, w: z, h: u.h }), 1).last()?;
    if (u.w as f64) < med * 0.8 {
        return None;
    }
    let w = (k.1 - k.0) as f64;
    let v = trechos(&g.linhas(R { x: x + k.0, y: u.y, w: k.1 - k.0, h: u.h }), 1);
    let (a, b) = (v.first()?.0, v.last()?.1);
    let meio = u.h as f64 - u.d as f64 - b as f64;
    (v.len() == 1 && w > med * 0.14 && w < med * 0.5 && ((b - a) as f64) < med * 0.16 && meio > med * 0.08 && meio < med * 0.45).then_some(x + k.0)
}

pub fn analisa(pg: Pagina) -> Analise {
    let (g, papel) = tinta(pg);
    if papel < 140 {
        return Analise { texto: false, papel, med: 0., itens: Vec::new() };
    }
    let (w, h) = (g.w as f64, g.h as f64);
    let bs: Vec<_> = blocos(&g)
        .into_iter()
        .map(|r| {
            let p = g.linhas(r);
            let ts = trechos(&p, 2);
            (r, p, ts)
        })
        .collect();
    let comum = mediana(bs.iter().flat_map(|b| b.2.iter().map(|x| x.1 - x.0)).filter(|&v| v as f64 > h * 0.006 && (v as f64) < h * 0.05).collect());
    let med = if comum > 0 { comum as f64 } else { h * 0.015 };
    let mut itens: Vec<Item> = Vec::new();
    let (mut nl, mut np, mut figs) = (0, 0, 0);

    for (r, p, ts) in bs {
        let ls = linhas(&g, r, &p, ts, med);
        let gap = mediana(ls.windows(2).map(|l| l[1].0 - l[0].1).collect::<Vec<_>>()) as f64;
        let recuadas = ls
            .iter()
            .filter(|&&(y0, y1)| trechos(&g.colunas(R { y: r.y + y0, h: y1 - y0, ..r }), 1).first().is_some_and(|t| t.0 as f64 > med * 0.55))
            .count();
        // recuo só na primeira linha do parágrafo
        let marca = (recuadas as f64) < ls.len() as f64 * 0.5;
        let fim_r = r.x + r.w;
        let mut aberto = false;
        // última linha do parágrafo: fim à direita, base e se tinha recuo
        let mut ant: Option<(usize, usize, bool)> = None;

        for (y0, y1) in ls {
            let (alt, ly) = (y1 - y0, r.y + y0);
            let hf = alt as f64;
            let t1 = trechos(&g.colunas(R { y: ly, h: alt, ..r }), 1);
            let (Some(a), Some(z)) = (t1.first(), t1.last()) else { continue };
            let (x0, x1) = (r.x + a.0, r.x + z.1);
            let larg = (x1 - x0) as f64;
            let soma = p[y0..y1].iter().sum::<u32>() as f64;
            if hf < med * 0.25 {
                if larg > med * 4. {
                    itens.push(Item::Fio);
                    (aberto, ant) = (false, None);
                }
                if larg > med * 4. || hf < med * 0.12 {
                    continue;
                }
            }
            if hf > med * 3. || grade(&g, r, y0, y1, med) || soma / (hf * larg) > 0.55 {
                figs += alt * (x1 - x0);
                match itens.last_mut() {
                    Some(Item::Figura { x, y, w, h }) if (ly as f64 - (*y + *h) as f64) < med => {
                        let fim = (*x + *w).max(x1);
                        *x = (*x).min(x0);
                        *w = fim - *x;
                        *h = (ly + alt).saturating_sub(*y);
                    }
                    _ => itens.push(Item::Figura { x: x0, y: ly, w: x1 - x0, h: alt }),
                }
                (aberto, ant) = (false, None);
                continue;
            }
            let grande = hf > med * 1.45;
            let base_h = if grande { hf } else { med };
            let vaos: Vec<_> = t1.windows(2).map(|t| t[1].0 - t[0].1).filter(|&v| v as f64 > base_h * 0.17).collect();
            let corte = (mediana(vaos) as f64 * 0.62).min(base_h * 0.27).max(base_h * 0.17);
            let mut ws: Vec<(usize, usize)> = Vec::new();
            for &(a, b) in &t1 {
                match ws.last_mut() {
                    Some(q) if (a - q.1) as f64 <= corte => q.1 = b,
                    _ => ws.push((a, b)),
                }
            }
            // base das letras: onde a tinta cai de repente
            let (mut base, mut queda) = (alt, 0i64);
            for y in ((hf * 0.45).floor() as usize).max(1)..alt {
                let v = p[y0 + y - 1] as i64 - if y + 1 < alt { p[y0 + y + 1] as i64 } else { 0 };
                if v > queda {
                    (queda, base) = (v, y + 1);
                }
            }
            let pal: Vec<_> = ws.iter().map(|&(a, b)| Palavra { x: r.x + a, y: ly, w: b - a, h: alt, d: alt - base, cola: false }).collect();
            let (esq, dir) = ((x0 - r.x) as f64, (fim_r - x1) as f64);
            let centro = esq > r.w as f64 * 0.08 && (esq - dir).abs() < r.w as f64 * 0.06;
            let recuo = esq > med * 0.55;
            let cabia = ant.is_some_and(|a| fim_r as f64 - a.0 as f64 > pal[0].w as f64 + base_h * 0.6);
            let longe = ant.is_some_and(|a| ly as f64 - a.1 as f64 > gap + med * 0.55);
            let novo = match itens.last_mut() {
                Some(Item::Paragrafo(par)) if aberto => {
                    // hífen de fim de linha: a palavra continua na linha seguinte, então o parágrafo também
                    let hif = par.ws.last().filter(|_| !grande && !centro).and_then(|u| hifen(&g, u, med));
                    let solta = hif.is_none() && (longe || (!centro && (cabia || (recuo && (marca || !ant.is_some_and(|a| a.2))))));
                    if centro != par.centro || grande != par.grande || solta {
                        true
                    } else {
                        if let (Some(x), Some(u)) = (hif, par.ws.last_mut()) {
                            u.w = x.saturating_sub(u.x + 3).max(1);
                            u.cola = true;
                        }
                        false
                    }
                }
                _ => true,
            };
            nl += 1;
            np += pal.len();
            if novo {
                itens.push(Item::Paragrafo(Paragrafo { centro, grande, recuo: recuo && !centro, esc: if grande { hf / med } else { 1. }, ws: pal }));
                aberto = true;
            } else if let Some(Item::Paragrafo(par)) = itens.last_mut() {
                par.ws.extend(pal);
            }
            ant = Some((x1, ly + alt, recuo));
        }
    }
    Analise { texto: nl >= 8 && np >= 40 && (figs as f64) < w * h * 0.3, papel, med, itens }
}

/// Só a tinta, um byte por pixel: o app pinta com a cor que combina com o papel escolhido.
pub fn mascara(p: Pagina, papel: u8, sai: &mut [u8], passo: usize) {
    let k = 255. / (papel as f32 - 20.).max(1.) * 1.1;
    let tab: Vec<u8> = (0..256).map(|l| ((papel as f32 - 12. - l as f32) * k).clamp(0., 255.).round() as u8).collect();
    for y in 0..p.h {
        for (o, c) in sai[y * passo..][..p.w].iter_mut().zip(p.px[y * p.passo..][..p.w * 4].as_chunks::<4>().0) {
            *o = tab[luz(c) as usize];
        }
    }
}

/// Tudo em números, para atravessar a ponte com o app numa chamada só.
pub fn em_numeros(a: &Analise) -> Vec<f32> {
    let mut v = vec![a.texto as u8 as f32, a.papel as f32, a.med as f32];
    for i in &a.itens {
        match i {
            Item::Fio => v.push(3.),
            Item::Figura { x, y, w, h } => v.extend([2., *x as f32, *y as f32, *w as f32, *h as f32]),
            Item::Paragrafo(p) => {
                v.extend([1., p.centro as u8 as f32, p.grande as u8 as f32, p.recuo as u8 as f32, p.esc as f32, p.ws.len() as f32]);
                v.extend(p.ws.iter().flat_map(|w| [w.x as f32, w.y as f32, w.w as f32, w.h as f32, w.d as f32, w.cola as u8 as f32]));
            }
        }
    }
    v
}
