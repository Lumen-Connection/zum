//! Ordem de leitura dos quadros: corta a página em faixas e colunas, como o olho faz.
use crate::Caixa;

pub fn ordena(bs: &[Caixa], manga: bool, w: f32, h: f32) -> Vec<Caixa> {
    if w > h * 1.1 {
        // folha dupla: uma página inteira antes da outra, se nenhum quadro atravessa a dobra
        let m = w / 2.;
        if !bs.iter().any(|b| b.x < m - w * 0.06 && b.x + b.w > m + w * 0.06) {
            let (e, d): (Vec<_>, Vec<_>) = bs.iter().partition(|b| b.x + b.w / 2. < m);
            return junta(e, d, manga, manga);
        }
    }
    faixa(bs.to_vec(), manga)
}
fn junta(a: Vec<Caixa>, b: Vec<Caixa>, troca: bool, manga: bool) -> Vec<Caixa> {
    let (mut a, mut b) = (faixa(a, manga), faixa(b, manga));
    if troca {
        std::mem::swap(&mut a, &mut b);
    }
    a.append(&mut b);
    a
}
fn faixa(mut bs: Vec<Caixa>, manga: bool) -> Vec<Caixa> {
    if bs.len() < 2 {
        return bs;
    }
    for deitado in [false, true] {
        let pos = |c: &Caixa| if deitado { (c.x, c.w) } else { (c.y, c.h) };
        bs.sort_by(|a, b| pos(a).0.total_cmp(&pos(b).0));
        let mut fim = pos(&bs[0]).0 + pos(&bs[0]).1;
        for i in 1..bs.len() {
            let ((p, s), (_, antes)) = (pos(&bs[i]), pos(&bs[i - 1]));
            if p >= fim - 0.12 * s.min(antes) {
                let z = bs.split_off(i);
                return junta(bs, z, deitado && manga, manga);
            }
            fim = fim.max(p + s);
        }
    }
    bs.sort_by(|a, b| a.y.total_cmp(&b.y).then(if manga { b.x.total_cmp(&a.x) } else { a.x.total_cmp(&b.x) }));
    bs
}

#[cfg(test)]
mod testes {
    use super::*;
    fn c(x: f32, y: f32, w: f32, h: f32) -> Caixa {
        Caixa { x, y, w, h }
    }
    #[test]
    fn hq_e_manga() {
        let (topo, e, d) = (c(0., 0., 100., 40.), c(0., 50., 45., 50.), c(55., 50., 45., 50.));
        assert_eq!(ordena(&[d, e, topo], false, 100., 150.), [topo, e, d]);
        assert_eq!(ordena(&[d, e, topo], true, 100., 150.), [topo, d, e]);
    }
    #[test]
    fn folha_dupla_le_uma_pagina_de_cada_vez() {
        let (a, b, x, y) = (c(5., 0., 90., 40.), c(5., 50., 90., 40.), c(105., 0., 90., 40.), c(105., 50., 90., 40.));
        assert_eq!(ordena(&[a, x, b, y], false, 200., 100.), [a, b, x, y]);
        assert_eq!(ordena(&[a, x, b, y], true, 200., 100.), [x, y, a, b]);
    }
}
