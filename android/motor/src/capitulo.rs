//! Capítulo de EPUB vira texto com marcas. EPUB é página de terceiros: só passam as marcas de texto daqui,
//! sem script, estilo ou link. Aceita marcação quebrada, que é comum.

/// Marca sobre um pedaço do texto, com posições em UTF-16, que é como o Android conta.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Marca {
    pub tipo: u8,
    pub ini: usize,
    pub fim: usize,
    pub extra: usize,
}

// 1 a 6 são os títulos.
pub const NEGRITO: u8 = 7;
pub const ITALICO: u8 = 8;
pub const SOBE: u8 = 9;
pub const DESCE: u8 = 10;
pub const MIUDO: u8 = 11;
pub const CITACAO: u8 = 12;
pub const LISTA: u8 = 13;
pub const MAQUINA: u8 = 14;
pub const FIO: u8 = 16;
pub const IMAGEM: u8 = 17;
pub const SUBLINHA: u8 = 19;
pub const RISCA: u8 = 20;

#[derive(Default)]
pub struct Capitulo {
    pub texto: Vec<u16>,
    pub marcas: Vec<Marca>,
    pub imagens: Vec<String>,
}

const MUDAS: [&str; 9] = ["head", "title", "template", "noscript", "iframe", "object", "link", "meta", "math"];
const VAZIAS: [&str; 11] = ["br", "hr", "img", "image", "meta", "link", "input", "col", "wbr", "source", "base"];
const BLOCOS: [&str; 32] = [
    "p", "div", "section", "article", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "ul", "ol", "li", "dl", "dt", "dd", "pre", "table", "thead", "tbody", "tfoot", "tr", "figure", "figcaption", "header",
    "footer", "aside", "nav", "main", "address", "caption",
];

struct Aberta {
    nome: String,
    ini: usize,
    /// Número do próximo item, nas listas numeradas; 0 nas outras.
    conta: usize,
}

#[derive(Default)]
struct Mesa {
    c: Capitulo,
    pilha: Vec<Aberta>,
    espaco: bool,
    /// Logo depois do marcador de lista: o parágrafo de dentro continua na mesma linha.
    marcador: Option<usize>,
}

impl Mesa {
    fn tem(&self, n: &str) -> bool {
        self.pilha.iter().any(|a| a.nome == n)
    }
    fn mudo(&self) -> bool {
        self.pilha.iter().any(|a| MUDAS.contains(&a.nome.as_str()))
    }
    fn bloco(&mut self) {
        self.espaco = false;
        if self.marcador == Some(self.c.texto.len()) {
            return;
        }
        if self.c.texto.last().is_some_and(|&u| u != 10) {
            self.c.texto.push(10);
        }
    }
    /// Quebra dentro do parágrafo. O sinal invisível diz ao app para não dar o espaço de fim de parágrafo.
    fn quebra(&mut self) {
        self.espaco = false;
        self.c.texto.extend([0x200b, 10]);
    }
    fn poe(&mut self, s: &str) {
        let pre = self.tem("pre");
        for ch in s.chars() {
            match ch {
                '\n' if pre => self.quebra(),
                '\t' if pre => self.c.texto.extend([32; 4]),
                ' ' | '\n' | '\t' | '\r' | '\x0c' if !pre => self.espaco = true,
                '\0' | '\u{fffc}' | '\r' => {}
                _ => {
                    if self.espaco && self.c.texto.last().is_some_and(|&u| u != 10 && u != 32) && self.marcador != Some(self.c.texto.len()) {
                        self.c.texto.push(32);
                    }
                    self.espaco = false;
                    self.c.texto.extend(ch.encode_utf16(&mut [0; 2]).iter());
                }
            }
        }
    }
    fn marca(&mut self, tipo: u8, ini: usize, extra: usize) {
        let fim = self.c.texto.len();
        if fim > ini {
            self.c.marcas.push(Marca { tipo, ini, fim, extra });
        }
    }
    fn fecha_topo(&mut self) {
        let Some(a) = self.pilha.pop() else { return };
        let prof = self.pilha.iter().filter(|a| a.nome == "ul" || a.nome == "ol").count();
        let (tipo, extra) = match a.nome.as_str() {
            "h1" => (1, 0),
            "h2" => (2, 0),
            "h3" => (3, 0),
            "h4" => (4, 0),
            "h5" => (5, 0),
            "h6" => (6, 0),
            "b" | "strong" | "dt" | "th" => (NEGRITO, 0),
            "i" | "em" | "cite" | "dfn" | "var" => (ITALICO, 0),
            "sup" => (SOBE, 0),
            "sub" => (DESCE, 0),
            "small" => (MIUDO, 0),
            "u" | "ins" => (SUBLINHA, 0),
            "s" | "del" | "strike" => (RISCA, 0),
            "blockquote" | "dd" => (CITACAO, 0),
            "li" => (LISTA, prof.max(1)),
            "pre" | "code" | "tt" | "kbd" | "samp" => (MAQUINA, 0),
            _ => (0, 0),
        };
        if tipo > 0 {
            self.marca(tipo, a.ini.min(self.c.texto.len()), extra);
        }
        if BLOCOS.contains(&a.nome.as_str()) {
            self.bloco();
        }
    }
    fn fecha(&mut self, nome: &str) {
        if let Some(i) = self.pilha.iter().rposition(|a| a.nome == nome) {
            while self.pilha.len() > i {
                self.fecha_topo();
            }
        } else if nome == "p" && !self.mudo() {
            self.bloco();
        }
    }
    fn abre(&mut self, nome: &str, atributos: &str, fechada: bool) {
        if nome == "body" {
            self.pilha.clear();
            return;
        }
        if self.mudo() {
            if !fechada && !VAZIAS.contains(&nome) {
                self.pilha.push(Aberta { nome: nome.into(), ini: self.c.texto.len(), conta: 0 });
            }
            return;
        }
        if BLOCOS.contains(&nome) {
            if self.tem("p") {
                self.fecha("p");
            }
            if nome == "li" {
                let lista = self.pilha.iter().rposition(|a| a.nome == "ul" || a.nome == "ol");
                if self.pilha.iter().rposition(|a| a.nome == "li") > lista {
                    self.fecha("li");
                }
            }
            self.bloco();
        }
        match nome {
            "br" => return self.quebra(),
            "hr" => {
                self.bloco();
                let ini = self.c.texto.len();
                self.c.texto.push(0xfffc);
                self.marca(FIO, ini, 0);
                return self.bloco();
            }
            "img" | "image" => {
                let src = atributo(atributos, "src").or_else(|| atributo(atributos, "xlink:href")).or_else(|| atributo(atributos, "href"));
                // endereço completo sairia para a internet
                if let Some(s) = src.filter(|s| !s.is_empty() && !s.split(['/', '?', '#']).next().unwrap_or("").contains(':')) {
                    self.bloco();
                    let ini = self.c.texto.len();
                    self.c.texto.push(0xfffc);
                    self.marca(IMAGEM, ini, self.c.imagens.len());
                    self.c.imagens.push(s.replace(['\n', '\0'], ""));
                    self.bloco();
                }
                return;
            }
            "td" | "th" => {
                if self.c.texto.last().is_some_and(|&u| u != 10) {
                    self.espaco = false;
                    self.c.texto.extend(" | ".encode_utf16());
                }
            }
            _ if VAZIAS.contains(&nome) => return,
            _ => {}
        }
        let mut conta = 0;
        if nome == "ol" {
            conta = atributo(atributos, "start").and_then(|s| s.trim().parse().ok()).unwrap_or(1);
        }
        let espera = self.espaco && !BLOCOS.contains(&nome);
        if espera && self.c.texto.last().is_some_and(|&u| u != 10 && u != 32) {
            self.c.texto.push(32);
            self.espaco = false;
        }
        let ini = self.c.texto.len();
        if nome == "li" {
            let m = match self.pilha.iter_mut().rev().find(|a| a.nome == "ul" || a.nome == "ol") {
                Some(l) if l.nome == "ol" => {
                    l.conta += 1;
                    format!("{}.\u{a0}", l.conta - 1)
                }
                _ => "•\u{a0}".into(),
            };
            self.c.texto.extend(m.encode_utf16());
            self.marcador = Some(self.c.texto.len());
        }
        self.pilha.push(Aberta { nome: nome.into(), ini, conta });
        if fechada {
            self.fecha_topo();
        }
    }
}

fn atributo(s: &str, nome: &str) -> Option<String> {
    let b = s.as_bytes();
    let mut i = 0;
    while i < b.len() {
        while i < b.len() && (b[i].is_ascii_whitespace() || b[i] == b'/') {
            i += 1;
        }
        let a = i;
        while i < b.len() && !b[i].is_ascii_whitespace() && b[i] != b'=' {
            i += 1;
        }
        let n = &s[a..i];
        while i < b.len() && b[i].is_ascii_whitespace() {
            i += 1;
        }
        if i >= b.len() || b[i] != b'=' {
            i = i.max(a + 1);
            continue;
        }
        i += 1;
        while i < b.len() && b[i].is_ascii_whitespace() {
            i += 1;
        }
        let v = if i < b.len() && (b[i] == b'"' || b[i] == b'\'') {
            let (q, a) = (b[i], i + 1);
            i = a;
            while i < b.len() && b[i] != q {
                i += 1;
            }
            i += 1;
            &s[a..(i - 1).min(s.len())]
        } else {
            let a = i;
            while i < b.len() && !b[i].is_ascii_whitespace() {
                i += 1;
            }
            &s[a..i]
        };
        if n.eq_ignore_ascii_case(nome) {
            return Some(solta(v));
        }
    }
    None
}

const LATIN: &str = "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml";
const OUTRAS: [(&str, char); 31] = [
    ("amp", '&'), ("lt", '<'), ("gt", '>'), ("quot", '"'), ("apos", '\''), ("ndash", '–'), ("mdash", '—'), ("lsquo", '‘'), ("rsquo", '’'), ("sbquo", '‚'), ("ldquo", '“'), ("rdquo", '”'), ("bdquo", '„'),
    ("hellip", '…'), ("bull", '•'), ("dagger", '†'), ("Dagger", '‡'), ("permil", '‰'), ("lsaquo", '‹'), ("rsaquo", '›'), ("euro", '€'), ("trade", '™'), ("OElig", 'Œ'), ("oelig", 'œ'), ("Scaron", 'Š'),
    ("scaron", 'š'), ("minus", '−'), ("ensp", '\u{2002}'), ("emsp", '\u{2003}'), ("thinsp", '\u{2009}'), ("larr", '←'),
];

/// Troca `&eacute;`, `&#233;` e `&#xE9;` pela letra. O que não conhece fica como está.
fn solta(s: &str) -> String {
    let mut o = String::with_capacity(s.len());
    let mut r = s;
    while let Some(i) = r.find('&') {
        o.push_str(&r[..i]);
        r = &r[i..];
        let fim = r.bytes().take(12).position(|b| b == b';');
        let ch = fim.and_then(|f| {
            let n = &r[1..f];
            if let Some(x) = n.strip_prefix("#x").or_else(|| n.strip_prefix("#X")) {
                return u32::from_str_radix(x, 16).ok().and_then(char::from_u32);
            }
            if let Some(d) = n.strip_prefix('#') {
                return d.parse().ok().and_then(char::from_u32);
            }
            OUTRAS.iter().find(|e| e.0 == n).map(|e| e.1).or_else(|| LATIN.split(' ').position(|l| l == n).and_then(|p| char::from_u32(160 + p as u32)))
        });
        match (ch, fim) {
            (Some(c), Some(f)) => {
                o.push(c);
                r = &r[f + 1..];
            }
            _ => {
                o.push('&');
                r = &r[1..];
            }
        }
    }
    o + r
}

/// UTF-8 quase sempre; UTF-16 e Latin-1 quando o arquivo avisa.
fn decodifica(b: &[u8]) -> String {
    let u16s = |f: fn([u8; 2]) -> u16| String::from_utf16_lossy(&b[2..].as_chunks::<2>().0.iter().map(|c| f(*c)).collect::<Vec<_>>());
    match b {
        [0xff, 0xfe, ..] => return u16s(u16::from_le_bytes),
        [0xfe, 0xff, ..] => return u16s(u16::from_be_bytes),
        _ => {}
    }
    let inicio = String::from_utf8_lossy(&b[..b.len().min(600)]).to_ascii_lowercase();
    if (inicio.contains("iso-8859-1") || inicio.contains("windows-1252")) && std::str::from_utf8(b).is_err() {
        return b.iter().map(|&c| c as char).collect();
    }
    String::from_utf8_lossy(b.strip_prefix(&[0xef, 0xbb, 0xbf]).unwrap_or(b)).into_owned()
}

fn depois(s: &str, fim: &str) -> usize {
    s.find(fim).map_or(s.len(), |i| i + fim.len())
}

pub fn capitulo(b: &[u8]) -> Capitulo {
    let s = decodifica(b);
    let mut m = Mesa::default();
    let mut r = s.as_str();
    while !r.is_empty() {
        let i = r.find('<').unwrap_or(r.len());
        if i > 0 && !m.mudo() {
            m.poe(&solta(&r[..i]));
        }
        r = &r[i..];
        if r.is_empty() {
            break;
        }
        if r.starts_with("<!--") {
            r = &r[depois(r, "-->")..];
        } else if let Some(x) = r.strip_prefix("<![CDATA[") {
            let f = x.find("]]>").unwrap_or(x.len());
            if !m.mudo() {
                m.poe(&x[..f]);
            }
            r = &r[depois(r, "]]>")..];
        } else if r.starts_with("<!") || r.starts_with("<?") {
            r = &r[depois(r, ">")..];
        } else {
            let fecha = r[1..].starts_with('/');
            let corpo = &r[1 + fecha as usize..];
            if !corpo.starts_with(|c: char| c.is_ascii_alphabetic()) {
                if !m.mudo() {
                    m.poe("<");
                }
                r = &r[1..];
                continue;
            }
            // o ">" dentro de aspas não fecha a marca
            let (mut aspas, mut f) = (0u8, corpo.len());
            for (j, c) in corpo.bytes().enumerate() {
                match c {
                    b'"' | b'\'' if aspas == 0 => aspas = c,
                    c if c == aspas => aspas = 0,
                    b'>' if aspas == 0 => {
                        f = j;
                        break;
                    }
                    _ => {}
                }
            }
            let dentro = &corpo[..f];
            r = &corpo[(f + 1).min(corpo.len())..];
            let t = dentro.find(|c: char| c.is_ascii_whitespace() || c == '/').unwrap_or(dentro.len());
            let nome = dentro[..t].to_ascii_lowercase();
            let nome = nome.rsplit(':').next().unwrap_or("");
            let fechada = dentro.ends_with('/');
            if fecha {
                m.fecha(nome);
            } else if nome == "script" || nome == "style" {
                if !fechada {
                    let fim = format!("</{nome}");
                    let p = r.to_ascii_lowercase().find(&fim).unwrap_or(r.len());
                    r = &r[p..];
                }
            } else {
                m.abre(nome, &dentro[t..], fechada);
            }
        }
    }
    while !m.pilha.is_empty() {
        m.fecha_topo();
    }
    let mut c = m.c;
    while c.texto.last().is_some_and(|&u| u == 10 || u == 32 || u == 0x200b) {
        c.texto.pop();
    }
    let n = c.texto.len();
    c.marcas.retain_mut(|k| {
        k.fim = k.fim.min(n);
        k.ini < k.fim
    });
    c
}

/// Marcas, imagens e texto numa linha só, separados pelo caractere zero.
pub fn em_texto(c: &Capitulo) -> Vec<u16> {
    let m: Vec<_> = c.marcas.iter().map(|m| format!("{},{},{},{}", m.tipo, m.ini, m.fim, m.extra)).collect();
    let mut v: Vec<u16> = format!("{}\0{}\0", m.join(";"), c.imagens.join("\n")).encode_utf16().collect();
    v.extend(&c.texto);
    v
}

#[cfg(test)]
mod testes {
    use super::*;
    fn le(s: &str) -> (String, Vec<(u8, String)>, Vec<String>) {
        let c = capitulo(s.as_bytes());
        let m = c.marcas.iter().map(|m| (m.tipo, String::from_utf16_lossy(&c.texto[m.ini..m.fim]))).collect();
        (String::from_utf16(&c.texto).unwrap(), m, c.imagens)
    }

    #[test]
    fn texto_comum() {
        let (t, m, _) = le("<?xml version='1.0'?><html><head><title>Fora</title></head><body><h1>Cap&iacute;tulo 1</h1>\n<p>Era   uma <b>vez</b>, \n disse &#8220;ela&#x201D;.</p><p>Fim</p></body></html>");
        assert_eq!(t, "Capítulo 1\nEra uma vez, disse “ela”.\nFim");
        assert_eq!(m, [(1, "Capítulo 1".into()), (NEGRITO, "vez".into())]);
    }
    #[test]
    fn espaco_antes_da_marca_fica() {
        assert_eq!(le("<p>um <i>dois</i> tres<i> quatro</i></p>").0, "um dois tres quatro");
    }
    #[test]
    fn nada_de_script_nem_de_fora() {
        let (t, _, i) = le("<body><script>if(a<b){x()}</script><style>p>b{}</style><p>Oi<img src='http://x.y/a.png'/><img src=\"../im/a%20b.png\"/></p><svg><image xlink:href='c.jpg'/></svg></body>");
        assert_eq!(i, ["../im/a%20b.png", "c.jpg"]);
        assert_eq!(t, "Oi\n\u{fffc}\n\u{fffc}");
    }
    #[test]
    fn listas_e_quebras() {
        let (t, m, _) = le("<ol><li><p>um</p></li><li>dois<ul><li>x</li></ul></li></ol><p>a<br/>b</p><hr/><p>c</p>");
        assert_eq!(t, "1.\u{a0}um\n2.\u{a0}dois\n•\u{a0}x\na\u{200b}\nb\n\u{fffc}\nc");
        assert!(m.iter().any(|m| m.0 == FIO));
    }
    #[test]
    fn marcacao_quebrada() {
        assert_eq!(le("<p>um<p>dois <b>tres<p>4 < 5 & 6").0, "um\ndois tres\n4 < 5 & 6");
        for s in ["<", "<p", "</", "<!--", "<![CDATA[x", "&", "&#xFFFFFFFF;", "<a b='", "</p></p>", "é<", "<p é='ã>"] {
            capitulo(s.as_bytes());
        }
    }
    #[test]
    fn posicoes_em_utf16() {
        let c = capitulo("<p>😀 <b>ok</b></p>".as_bytes());
        assert_eq!((c.marcas[0].ini, c.marcas[0].fim), (3, 5));
    }
    #[test]
    fn latin1_quando_avisa() {
        let mut b = b"<?xml version='1.0' encoding='ISO-8859-1'?><p>".to_vec();
        b.extend([0xe9, b'<', b'/', b'p', b'>']);
        assert_eq!(capitulo(&b).texto, [0xe9]);
    }
}
