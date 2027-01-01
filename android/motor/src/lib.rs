//! Motor da Zum. Da página já aberta na memória tira os quadros, o balão sob o dedo ou o texto corrido do livro.
//! Também lê os capítulos de EPUB.
//! Não guarda nada entre chamadas e não faz cópia da página inteira.

#[cfg(target_os = "android")]
mod android;
mod balao;
pub mod capitulo;
mod ordem;
mod quadros;
pub mod texto;

pub use balao::{balao, Balao};
pub use ordem::ordena;
pub use quadros::{divide, quadros};

/// Página em RGBA, com `passo` bytes por linha.
#[derive(Clone, Copy)]
pub struct Pagina<'a> {
    pub px: &'a [u8],
    pub w: usize,
    pub h: usize,
    pub passo: usize,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Caixa {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
}

/// Cópia reduzida em RGB, pela média dos pixels de cada célula.
pub(crate) struct Mini {
    pub d: Vec<[u8; 3]>,
    pub w: usize,
    pub h: usize,
}

impl Pagina<'_> {
    pub(crate) fn reduz(&self, k: f32) -> Mini {
        let w = ((self.w as f32 * k).round() as usize).max(1);
        let h = ((self.h as f32 * k).round() as usize).max(1);
        let faixa = |i: usize, n: usize, t: usize| (i * t / n, ((i + 1) * t / n).max(i * t / n + 1).min(t));
        let cols: Vec<_> = (0..w).map(|x| faixa(x, w, self.w)).collect();
        let mut d = Vec::with_capacity(w * h);
        let mut soma = vec![[0u32; 3]; w];
        for y in 0..h {
            let (y0, y1) = faixa(y, h, self.h);
            soma.fill([0; 3]);
            for v in y0..y1 {
                let linha = &self.px[v * self.passo..][..self.w * 4];
                for (s, &(x0, x1)) in soma.iter_mut().zip(&cols) {
                    for p in linha[x0 * 4..x1 * 4].as_chunks::<4>().0 {
                        s[0] += p[0] as u32;
                        s[1] += p[1] as u32;
                        s[2] += p[2] as u32;
                    }
                }
            }
            d.extend(soma.iter().zip(&cols).map(|(s, &(x0, x1))| {
                let n = ((x1 - x0) * (y1 - y0)) as u32;
                [(s[0] / n) as u8, (s[1] / n) as u8, (s[2] / n) as u8]
            }));
        }
        Mini { d, w, h }
    }
}

pub(crate) fn longe(a: [u8; 3], b: [u8; 3]) -> i32 {
    (0..3).map(|i| (a[i] as i32 - b[i] as i32).abs()).sum()
}

/// Vizinhos de cima, de baixo e dos lados que existem na grade.
pub(crate) fn vizinhos(i: usize, w: usize, n: usize) -> impl Iterator<Item = usize> {
    let x = i % w;
    [
        (x > 0).then(|| i - 1),
        (x + 1 < w).then_some(i + 1),
        i.checked_sub(w),
        (i + w < n).then_some(i + w),
    ]
    .into_iter()
    .flatten()
}

#[cfg(test)]
mod testes {
    use super::*;

    fn folha(w: usize, h: usize) -> Vec<u8> {
        vec![255; w * h * 4]
    }
    fn pinta(p: &mut [u8], w: usize, (x, y, l, a): (usize, usize, usize, usize), c: u8) {
        for v in y..y + a {
            for u in x..x + l {
                p[(v * w + u) * 4..][..3].fill(c);
            }
        }
    }

    #[test]
    fn acha_tres_quadros() {
        let (w, h) = (1000, 1500);
        let mut p = folha(w, h);
        let qs = [(50, 50, 900, 600), (50, 700, 430, 750), (520, 700, 430, 750)];
        for q in qs {
            pinta(&mut p, w, q, 60);
        }
        let r = quadros(Pagina { px: &p, w, h, passo: w * 4 });
        assert_eq!(r.len(), 3);
        for (c, q) in r.iter().zip(qs) {
            assert_eq!(*c, Caixa { x: q.0 as f32 + 1., y: q.1 as f32 + 1., w: q.2 as f32 - 2., h: q.3 as f32 - 2. });
        }
    }

    /// Ampulheta: a cintura fina parece balão ligando dois quadros, mas nenhum lado dela é reto.
    fn ampulheta(p: &mut [u8], w: usize, (cx, y0, a): (usize, usize, usize)) {
        for y in 0..a {
            let l = y.abs_diff(a / 2) * 7 / 10 + 8;
            pinta(p, w, (cx - l, y0 + y, l * 2, 1), 60);
        }
    }
    #[test]
    fn desenho_solto_nao_e_rasgado() {
        let (w, h) = (1000, 1500);
        let mut p = folha(w, h);
        ampulheta(&mut p, w, (500, 50, 1000));
        assert_eq!(quadros(Pagina { px: &p, w, h, passo: w * 4 }).len(), 1);
        // com outro desenho solto embaixo, lê a página inteira; quem pede quadro a quadro recebe os dois
        ampulheta(&mut p, w, (500, 1150, 300));
        let g = Pagina { px: &p, w, h, passo: w * 4 };
        assert_eq!(quadros(g), [Caixa { x: 0., y: 0., w: 1000., h: 1500. }]);
        assert_eq!(divide(g).len(), 2);
    }
    #[test]
    fn balao_entre_quadros_ainda_separa() {
        let (w, h) = (1000, 1500);
        let mut p = folha(w, h);
        pinta(&mut p, w, (50, 50, 900, 650), 60);
        pinta(&mut p, w, (50, 740, 900, 700), 60);
        pinta(&mut p, w, (400, 600, 200, 300), 120);
        assert_eq!(quadros(Pagina { px: &p, w, h, passo: w * 4 }).len(), 2);
    }

    #[test]
    fn pagina_lisa_vira_um_quadro_so() {
        let p = folha(300, 400);
        assert_eq!(quadros(Pagina { px: &p, w: 300, h: 400, passo: 1200 }), [Caixa { x: 0., y: 0., w: 300., h: 400. }]);
    }

    #[test]
    fn balao_precisa_de_letras() {
        let (w, h) = (1000, 1400);
        let mut p = folha(w, h);
        pinta(&mut p, w, (20, 20, 960, 1360), 90);
        pinta(&mut p, w, (300, 300, 300, 120), 255);
        fn pag(px: &[u8]) -> Pagina<'_> {
            Pagina { px, w: 1000, h: 1400, passo: 4000 }
        }
        assert!(balao(pag(&p), 450., 400.).is_none());
        for i in 0..8 {
            pinta(&mut p, w, (340 + i * 28, 345, 14, 26), 0);
        }
        let b = balao(pag(&p), 450., 400.).expect("balão");
        assert!((b.caixa.x - 295.).abs() < 3. && (b.caixa.w - 310.).abs() < 4., "{:?}", b.caixa);
        assert_eq!(b.px.len(), b.w * b.h * 4);
        assert!(balao(pag(&p), 100., 900.).is_none());
    }

    #[test]
    fn texto_em_linhas_e_paragrafos() {
        let (w, h) = (1000, 1400);
        let mut p = folha(w, h);
        // dez linhas de oito palavras; a sexta começa recuada, então abre outro parágrafo
        for l in 0..10 {
            for c in 0..8 {
                let x = 100 + c * 100 + if l == 5 && c == 0 { 40 } else { 0 };
                pinta(&mut p, w, (x, 200 + l * 40, if c == 0 && l == 5 { 46 } else { 86 }, 4), 0);
                pinta(&mut p, w, (x, 212 + l * 40, if c == 0 && l == 5 { 46 } else { 86 }, 6), 0);
                pinta(&mut p, w, (x, 200 + l * 40, 5, 18), 0);
            }
        }
        let g = Pagina { px: &p, w, h, passo: w * 4 };
        let a = texto::analisa(g);
        assert!(a.texto && a.med == 18., "{}", a.med);
        let ns: Vec<_> = a.itens.iter().map(|i| if let texto::Item::Paragrafo(p) = i { p.ws.len() } else { 0 }).collect();
        assert_eq!(ns, [40, 40]);
        assert_eq!(texto::angulo(g), 0.);
        let mut m = vec![0; w * h];
        texto::mascara(g, a.papel, &mut m, w);
        assert_eq!((m[0], m[200 * w + 102]), (0, 255));
    }

    #[test]
    fn tamanhos_estranhos_nao_quebram() {
        for (w, h) in [(1, 1), (2, 3), (1, 900), (900, 1), (7, 7)] {
            let p = folha(w, h);
            let g = Pagina { px: &p, w, h, passo: w * 4 };
            assert_eq!(quadros(g).len(), 1);
            assert!(texto::analisa(g).itens.is_empty() && texto::angulo(g) == 0.);
            for (x, y) in [(0., 0.), (-50., 9999.), (f32::NAN, 1.)] {
                assert!(balao(g, x, y).is_none());
            }
        }
    }
}
