use crate::{longe, vizinhos, Caixa, Mini, Pagina};

/// Recorte ampliado do balão, em RGBA, com transparência em volta.
pub struct Balao {
    pub caixa: Caixa,
    pub w: usize,
    pub h: usize,
    pub px: Vec<u8>,
}

fn lum(c: [u8; 3]) -> f32 {
    0.3 * c[0] as f32 + 0.59 * c[1] as f32 + 0.11 * c[2] as f32
}

/// Balão: região clara e fechada, com letras dentro.
pub fn balao(p: Pagina, px: f32, py: f32) -> Option<Balao> {
    if !px.is_finite() || !py.is_finite() {
        return None;
    }
    let k = (1000. / p.w as f32).min(1.);
    let m = p.reduz(k);
    let mut visto = vec![false; m.w * m.h];
    let (x, y, mut testes) = ((px * k).round(), (py * k).round(), 0);
    // O dedo pode cair numa letra ou no miolo de um "o": tenta pontos claros em volta até achar o balão.
    for r in (0..=24).step_by(3) {
        for a in 0..if r > 0 { 12 } else { 1 } {
            let (sen, cos) = (a as f32 / 12. * std::f32::consts::TAU).sin_cos();
            let (u, v) = ((x + r as f32 * cos).round(), (y + r as f32 * sen).round());
            if u < 0. || v < 0. || u >= m.w as f32 || v >= m.h as f32 {
                continue;
            }
            let s = v as usize * m.w + u as usize;
            if visto[s] || lum(m.d[s]) < 175. {
                continue;
            }
            if let Some(b) = regiao(p, &m, k, s, &mut visto) {
                return Some(b);
            }
            testes += 1;
            if testes > 9 {
                return None;
            }
        }
    }
    None
}

fn regiao(p: Pagina, m: &Mini, k: f32, s: usize, visto: &mut [bool]) -> Option<Balao> {
    let (gw, gh, total) = (m.w, m.h, m.w * m.h);
    let cor = m.d[s];
    let mut dentro_de = vec![false; total];
    let mut pilha = vec![s];
    (dentro_de[s], visto[s]) = (true, true);
    let (mut n, mut x0, mut x1, mut y0, mut y1) = (0usize, gw, 0, gh, 0);
    while let Some(i) = pilha.pop() {
        let (u, v) = (i % gw, i / gw);
        n += 1;
        if n as f32 > total as f32 * 0.12 || u == 0 || v == 0 || u == gw - 1 || v == gh - 1 {
            return None;
        }
        (x0, x1, y0, y1) = (x0.min(u), x1.max(u), y0.min(v), y1.max(v));
        for j in [i - 1, i + 1, i - gw, i + gw] {
            if !dentro_de[j] && longe(m.d[j], cor) < 75 {
                (dentro_de[j], visto[j]) = (true, true);
                pilha.push(j);
            }
        }
    }
    if (n as f32) < total as f32 * 0.0012 || x0 < 5 || y0 < 5 || x1 + 5 >= gw || y1 + 5 >= gh {
        return None;
    }
    (x0, y0, x1, y1) = (x0 - 5, y0 - 5, x1 + 5, y1 + 5);
    let (w, h) = (x1 - x0 + 1, y1 - y0 + 1);
    let na_pagina = |j: usize| (j / w + y0) * gw + j % w + x0;

    let mut fora = vec![false; w * h];
    fora[0] = true;
    pilha.push(0);
    while let Some(i) = pilha.pop() {
        for j in vizinhos(i, w, w * h) {
            if !fora[j] && !dentro_de[na_pagina(j)] {
                fora[j] = true;
                pilha.push(j);
            }
        }
    }
    let dentro = fora.iter().filter(|f| !**f).count() as f32;
    let tinta = (dentro - n as f32) / dentro;
    if !(0.04..=0.6).contains(&tinta) || dentro / ((w * h) as f32) < 0.25 || !tem_texto(m, &fora, &dentro_de, w, h, dentro, lum(cor) - 90., na_pagina) {
        return None;
    }

    // Máscara com 3 pixels de folga, para levar o contorno do balão junto.
    let mascara: Vec<u8> = (0..w * h)
        .map(|i| {
            let (u, v) = (i % w, i / w);
            let cheio = (v.saturating_sub(3)..(v + 4).min(h)).any(|b| (u.saturating_sub(3)..(u + 4).min(w)).any(|a| !fora[b * w + a]));
            if cheio { 255 } else { 0 }
        })
        .collect();
    let caixa = Caixa { x: x0 as f32 / k, y: y0 as f32 / k, w: w as f32 / k, h: h as f32 / k };
    let e = (1400. / caixa.w).min(3.);
    let (lw, lh) = ((caixa.w * e) as usize, (caixa.h * e) as usize);
    let mut px = Vec::with_capacity(lw * lh * 4);
    for y in 0..lh {
        let (fy, my) = (caixa.y + (y as f32 + 0.5) / e - 0.5, (y as f32 + 0.5) / e * k - 0.5);
        for x in 0..lw {
            let (fx, mx) = (caixa.x + (x as f32 + 0.5) / e - 0.5, (x as f32 + 0.5) / e * k - 0.5);
            for c in 0..3 {
                px.push(mistura(fx, fy, p.w, p.h, |u, v| p.px[v * p.passo + u * 4 + c]));
            }
            px.push(mistura(mx, my, w, h, |u, v| mascara[v * w + u]));
        }
    }
    Some(Balao { caixa, w: lw, h: lh, px })
}

/// Precisa ter uma linha de texto: 4 ou mais manchas de altura parecida, lado a lado.
/// Olhos, retícula e traços soltos não formam isso.
#[allow(clippy::too_many_arguments)]
fn tem_texto(m: &Mini, fora: &[bool], dentro_de: &[bool], w: usize, h: usize, dentro: f32, limite: f32, na_pagina: impl Fn(usize) -> usize) -> bool {
    let mut claro: Vec<bool> = (0..w * h)
        .map(|j| {
            let g = na_pagina(j);
            fora[j] || dentro_de[g] || lum(m.d[g]) > limite
        })
        .collect();
    let mut letras: Vec<(f32, f32, f32)> = Vec::new();
    let mut pilha = Vec::new();
    for i in 0..w * h {
        if claro[i] {
            continue;
        }
        claro[i] = true;
        pilha.push(i);
        let (mut t, mut x0, mut x1, mut y0, mut y1) = (0, w, 0, h, 0);
        while let Some(e) = pilha.pop() {
            let (x, y) = (e % w, e / w);
            t += 1;
            (x0, x1, y0, y1) = (x0.min(x), x1.max(x), y0.min(y), y1.max(y));
            for j in vizinhos(e, w, w * h) {
                if !claro[j] {
                    claro[j] = true;
                    pilha.push(j);
                }
            }
        }
        let al = (y1 - y0 + 1) as f32;
        if al >= 8. && al < h as f32 * 0.6 && ((x1 - x0) as f32) < al * 2.5 && (t as f32) < dentro * 0.08 {
            letras.push((al, (x0 + x1) as f32 / 2., (y0 + y1) as f32 / 2.));
        }
    }
    letras.iter().any(|l| letras.iter().filter(|o| (o.2 - l.2).abs() < l.0 * 0.45 && o.0 < l.0 * 1.8 && o.0 > l.0 * 0.55 && (o.1 - l.1).abs() < l.0 * 9.).count() >= 4)
}

fn mistura(x: f32, y: f32, w: usize, h: usize, le: impl Fn(usize, usize) -> u8) -> u8 {
    let (x, y) = (x.clamp(0., (w - 1) as f32), y.clamp(0., (h - 1) as f32));
    let (x0, y0) = (x as usize, y as usize);
    let (x1, y1, fx, fy) = ((x0 + 1).min(w - 1), (y0 + 1).min(h - 1), x - x0 as f32, y - y0 as f32);
    let linha = |v| le(x0, v) as f32 * (1. - fx) + le(x1, v) as f32 * fx;
    (linha(y0) * (1. - fy) + linha(y1) * fy + 0.5) as u8
}
