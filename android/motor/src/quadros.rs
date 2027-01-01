use crate::{longe, vizinhos, Caixa, Pagina};

#[derive(Clone, Copy)]
struct Ilha {
    x: usize,
    y: usize,
    w: usize,
    h: usize,
}

impl Ilha {
    fn area(&self) -> f32 {
        (self.w * self.h) as f32
    }
    fn une(&self, b: &Ilha) -> Ilha {
        let (x, y) = (self.x.min(b.x), self.y.min(b.y));
        Ilha { x, y, w: (self.x + self.w).max(b.x + b.w) - x, h: (self.y + self.h).max(b.y + b.h) - y }
    }
    fn comum(&self, b: &Ilha) -> f32 {
        let l = (self.x + self.w).min(b.x + b.w).saturating_sub(self.x.max(b.x));
        let a = (self.y + self.h).min(b.y + b.h).saturating_sub(self.y.max(b.y));
        (l * a) as f32
    }
    fn distancia(&self, b: &Ilha) -> f32 {
        let vao = |a: usize, al: usize, b: usize, bl: usize| b.saturating_sub(a + al).max(a.saturating_sub(b + bl)) as f32;
        vao(self.x, self.w, b.x, b.w).hypot(vao(self.y, self.h, b.y, b.h))
    }
}

/// Quanto das caixas precisa ser desenho, e não papel, para o corte valer. Quadro de verdade enche a caixa dele.
const PEDACO: f32 = 0.8;
const PAGINA: f32 = 0.7;

fn cheio(bs: &[Ilha], calha: &[bool], w: usize) -> f32 {
    let tinta = |b: &Ilha| (b.y..b.y + b.h).map(|y| calha[y * w + b.x..][..b.w].iter().filter(|c| !**c).count()).sum::<usize>();
    bs.iter().map(tinta).sum::<usize>() as f32 / bs.iter().map(Ilha::area).sum::<f32>()
}

/// Os quadros da página, ou a página inteira quando ela é de desenhos soltos.
pub fn quadros(p: Pagina) -> Vec<Caixa> {
    acha(p, false)
}
/// O mesmo, para quem pediu quadro a quadro: desenhos soltos também viram quadros.
pub fn divide(p: Pagina) -> Vec<Caixa> {
    acha(p, true)
}

/// Pinta a partir da borda tudo que tem a cor do papel; o que sobra são os quadros.
fn acha(p: Pagina, divide: bool) -> Vec<Caixa> {
    let k = (720. / p.w.max(p.h) as f32).min(1.);
    let m = p.reduz(k);
    let (w, h, n) = (m.w, m.h, m.w * m.h);

    let borda: Vec<usize> = (0..w).flat_map(|x| [x, (h - 1) * w + x]).chain((1..h.saturating_sub(1)).flat_map(|y| [y * w, y * w + w - 1])).collect();
    let meio = |c: usize| {
        let mut v: Vec<u8> = borda.iter().map(|&i| m.d[i][c]).collect();
        v.sort_unstable();
        v[v.len() / 2]
    };
    let papel = [meio(0), meio(1), meio(2)];
    let eh_papel = |i: usize| longe(m.d[i], papel) < 84;

    let mut calha = vec![false; n];
    let mut pilha = Vec::new();
    for &i in &borda {
        if !calha[i] && eh_papel(i) {
            calha[i] = true;
            pilha.push(i);
        }
    }
    while let Some(i) = pilha.pop() {
        for j in vizinhos(i, w, n) {
            if !calha[j] && eh_papel(j) {
                calha[j] = true;
                pilha.push(j);
            }
        }
    }

    let mut visto = calha.clone();
    let mut ilhas = Vec::new();
    for s in 0..n {
        if visto[s] {
            continue;
        }
        visto[s] = true;
        pilha.push(s);
        let (mut x0, mut x1, mut y0, mut y1) = (w, 0, h, 0);
        while let Some(i) = pilha.pop() {
            let (x, y) = (i % w, i / w);
            (x0, x1, y0, y1) = (x0.min(x), x1.max(x), y0.min(y), y1.max(y));
            for j in vizinhos(i, w, n) {
                if !visto[j] {
                    visto[j] = true;
                    pilha.push(j);
                }
            }
        }
        ilhas.push(Ilha { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 });
    }

    let nf = n as f32;
    let mut bs = Vec::new();
    let claro = papel.iter().all(|&c| c > 160); // em papel escuro, sombra do desenho passa por papel: ali não dá para desconfiar
    let mut rasgou = false;
    for b in ilhas.iter().filter(|b| b.area() > nf * 0.018 && b.w as f32 > w as f32 * 0.07 && b.h as f32 > h as f32 * 0.04) {
        let de = bs.len();
        let reto = corta(*b, 0, &calha, w, h, &mut bs);
        // Pedaços cheios de papel, sem nenhuma borda reta no corte, não são quadros grudados: é um desenho solto, e ele fica inteiro.
        if claro && bs.len() > de + 1 && !reto && cheio(&bs[de..], &calha, w) < PEDACO {
            bs.truncate(de);
            bs.push(*b);
            rasgou = true;
        }
    }
    // Junta caixas que praticamente se contêm.
    let mut i = 0;
    while i < bs.len() {
        match (i + 1..bs.len()).rev().find(|&j| bs[i].comum(&bs[j]) > 0.6 * bs[i].area().min(bs[j].area())) {
            Some(j) => {
                let b = bs.remove(j);
                bs[i] = bs[i].une(&b);
            }
            None => i += 1,
        }
    }
    // Textos soltos perto de um quadro vão com ele.
    for s in ilhas.iter().filter(|b| b.area() > nf * 0.002 && b.area() <= nf * 0.018) {
        let mut perto = (h as f32 * 0.035, None);
        for (i, b) in bs.iter().enumerate() {
            let d = b.distancia(s);
            if d < perto.0 {
                perto = (d, Some(i));
            }
        }
        if let Some(i) = perto.1 {
            bs[i] = bs[i].une(s);
        }
    }
    let solta = !divide && rasgou && bs.len() > 1 && cheio(&bs, &calha, w) < PAGINA;
    if solta || bs.is_empty() || bs.iter().map(Ilha::area).sum::<f32>() < nf * 0.25 {
        return vec![Caixa { x: 0., y: 0., w: p.w as f32, h: p.h as f32 }];
    }
    bs.iter().map(|b| apara(p, Caixa { x: b.x as f32 / k, y: b.y as f32 / k, w: b.w as f32 / k, h: b.h as f32 / k }, papel, k)).collect()
}

/// A cópia reduzida erra a borda em até uma célula. Aqui a página inteira tira as linhas que são só papel.
fn apara(p: Pagina, c: Caixa, papel: [u8; 3], k: f32) -> Caixa {
    let (mut x0, mut y0) = (c.x.floor() as usize, c.y.floor() as usize);
    let (mut x1, mut y1) = (((c.x + c.w).ceil() as usize).min(p.w), ((c.y + c.h).ceil() as usize).min(p.h));
    let vazio = |x: usize, y: usize| {
        let i = y * p.passo + x * 4;
        longe([p.px[i], p.px[i + 1], p.px[i + 2]], papel) < 84
    };
    let quase = |sujos: usize, de: usize| sujos * 50 <= de; // sujeira de scan não conta
    let coluna = |x: usize, y0: usize, y1: usize| quase((y0..y1).filter(|&y| !vazio(x, y)).count(), y1 - y0);
    let linha = |y: usize, x0: usize, x1: usize| quase((x0..x1).filter(|&x| !vazio(x, y)).count(), x1 - x0);
    for _ in 0..(2. / k).ceil() as usize {
        if x1 - x0 < 5 || y1 - y0 < 5 {
            break;
        }
        x0 += coluna(x0, y0, y1) as usize;
        x1 -= coluna(x1 - 1, y0, y1) as usize;
        y0 += linha(y0, x0, x1) as usize;
        y1 -= linha(y1 - 1, x0, x1) as usize;
    }
    // Mais um pixel para dentro: é a mistura de tinta e papel, que aparece como um fio cinza.
    Caixa { x: x0 as f32 + 1., y: y0 as f32 + 1., w: (x1 - x0) as f32 - 2., h: (y1 - y0) as f32 - 2. }
}

/// Um balão que atravessa a calha gruda dois quadros: corta onde a ligação é fina. Diz se algum corte passou rente a uma borda reta.
fn corta(b: Ilha, prof: u8, calha: &[bool], w: usize, h: usize, sai: &mut Vec<Ilha>) -> bool {
    if prof <= 5 {
        for deitado in [false, true] {
            let (len, larg) = if deitado { (b.w, b.h) } else { (b.h, b.w) };
            let min = 0.12 * if deitado { w } else { h } as f32;
            let mut ini = None;
            for p in 0..=len {
                let tinta = |p: usize| (0..larg).filter(|&q| !calha[if deitado { (b.y + q) * w + b.x + p } else { (b.y + p) * w + b.x + q }]).count() as f32 / larg as f32;
                let vazio = p < len && tinta(p) < 0.4;
                match ini {
                    None if vazio => ini = Some(p),
                    Some(i) if !vazio => {
                        if i as f32 >= min && (len - p) as f32 >= min && p - i >= 2 {
                            let (a, z) = if deitado {
                                (Ilha { w: i, ..b }, Ilha { x: b.x + p, w: len - p, ..b })
                            } else {
                                (Ilha { h: i, ..b }, Ilha { y: b.y + p, h: len - p, ..b })
                            };
                            let reto = (i.saturating_sub(4)..i).chain(p..(p + 4).min(len)).any(|p| tinta(p) > 0.85);
                            let (a, z) = (corta(a, prof + 1, calha, w, h, sai), corta(z, prof + 1, calha, w, h, sai));
                            return reto || a || z;
                        }
                        ini = None;
                    }
                    _ => {}
                }
            }
        }
    }
    sai.push(b);
    false
}
