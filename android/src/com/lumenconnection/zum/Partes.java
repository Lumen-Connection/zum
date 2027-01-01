package com.lumenconnection.zum;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Onde cada parte de um EPUB começa. Os arquivos de dentro não servem de divisão: programas picam um ato longo em vários e põem
 * capa e rosto em arquivos próprios. Vale o sumário do livro; sem ele, os títulos do texto; sem eles, um arquivo por parte.
 */
class Partes {
  interface Fonte { byte[] le(String nome) throws IOException; }
  /** Começa no byte `pos` do arquivo `arq` da ordem de leitura e vai até a próxima. */
  static class Parte { final String titulo; final int arq, pos; Parte(String t, int a, int p) { titulo = t; arq = a; pos = p; } }
  /** Linha do sumário. */
  static class Entrada { final String titulo, arq, id; int nivel; Entrada(String t, String a, String i, int n) { titulo = t; arq = a; id = i; nivel = n; } }

  /** Acima disto, em bytes, não junta mais arquivos: montar a parte demoraria demais. */
  private static final long TETO = 1_000_000;
  private static final int I = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL;
  private static final Pattern CORPO = Pattern.compile("<(?:\\w+:)?body\\b[^>]*>", I), MUDO = Pattern.compile("<!--.*?-->|<(script|style|title)\\b.*?</\\1\\s*>", I), MARCA = Pattern.compile("<[^>]*>"), DESENHO = Pattern.compile("<(?:\\w+:)?(?:img|image|hr)\\b", I),
    BLOCO = Pattern.compile("<(/?)(?:\\w+:)?(h[1-6]|p|div|table|ul|ol|li|blockquote|section|article|body)\\b[^>]*>", I), LETRA = Pattern.compile("&(#x[0-9a-f]+|#\\d+|\\w+);", I);
  private static final String NUMERO = "(?:\\d{1,4}|[ivxlc]{1,8}|uma?|dois|duas|tr[êe]s|quatro|cinco|seis|sete|oito|nove|dez|onze|doze|treze|quatorze|catorze|quinze|dezesseis|dezessete|dezoito|dezenove|vinte|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|final|[úu]ltim[oa])";
  private static final Pattern NOME = Pattern.compile("(?:(?:ato|act|cap[íi]tulo|cap\\.?|chapter|parte|part|livro|book)\\s+" + NUMERO + "|(?:primeir|segund|terceir|quart|quint|sext|s[ée]tim|oitav|non|d[ée]cim|[úu]ltim)[oa](?:\\s\\p{L}+)?\\s+(?:ato|parte|cap[íi]tulo)|pr[óo]logo|ep[íi]logo|interl[úu]dio|prologue|epilogue|interlude)(?:\\s*$|\\s*[:.,|·()\\-–—].*)", I);

  static List<Parte> acha(List<String> ordem, long[] tam, List<Entrada> sumario, Fonte z) {
    List<Parte> r = doSumario(ordem, sumario, z); if (r.size() < 2) r = dosTitulos(ordem, z);
    if (r.size() < 2) { r = new ArrayList<>(); for (int i = 0; i < ordem.size(); i++) r.add(new Parte("", i, 0)); return r; }
    r.sort((a, b) -> a.arq != b.arq ? a.arq - b.arq : a.pos - b.pos); if (r.get(0).arq > 0 || r.get(0).pos > 0) r.add(0, new Parte("Início", 0, 0));
    List<Parte> s = new ArrayList<>();
    for (int i = 0; i < r.size(); i++) {
      Parte p = r.get(i); if (!s.isEmpty() && p.arq == r.get(i - 1).arq && p.pos == r.get(i - 1).pos) continue; s.add(p);
      int ate = i + 1 < r.size() ? r.get(i + 1).arq : ordem.size(); long soma = tam[p.arq] - p.pos;
      for (int a = p.arq + 1; a < ate; a++) { if (soma + tam[a] > TETO) { s.add(new Parte(p.titulo + " (continuação)", a, 0)); soma = 0; } soma += tam[a]; }
    }
    return s;
  }

  private static List<Parte> doSumario(List<String> ordem, List<Entrada> es, Fonte z) {
    // o nome do livro sozinho no topo, com os capítulos embaixo, não conta como nível
    int topo = 0; for (Entrada e : es) if (e.nivel == 0) topo++; if (topo == 1) for (Entrada e : es) if (e.nivel > 0) e.nivel--;
    List<Parte> r = new ArrayList<>(); Set<Integer> usados = new HashSet<>(); int ult = -1; String s = null;
    for (Entrada e : es) {
      int i = ordem.indexOf(e.arq); if (i < 0) continue; boolean novo = usados.add(i); if (e.nivel > 0 && !novo) continue; // seção de dentro do ato não separa
      int pos = 0; if (!e.id.isEmpty()) { if (ult != i) { s = bruto(z, e.arq); ult = i; } pos = ancora(s, e.id); } r.add(new Parte(e.titulo, i, pos));
    }
    if (topo == 1 && r.size() > 1 && r.get(0).arq == r.get(1).arq && r.get(0).pos == r.get(1).pos) r.remove(0); // e não toma o lugar do primeiro capítulo
    return r;
  }

  /** Sem sumário: linhas curtas do tipo "Ato 3" ou, se não há, o maior título que se repete. */
  private static List<Parte> dosTitulos(List<String> ordem, Fonte z) {
    List<Parte> nomes = new ArrayList<>(); List<List<Parte>> hs = new ArrayList<>(); for (int i = 0; i < 3; i++) hs.add(new ArrayList<>());
    for (int i = 0; i < ordem.size(); i++) {
      String s = bruto(z, ordem.get(i)); Matcher m = BLOCO.matcher(s); List<Parte> fila = new ArrayList<>(); int fim = -1; Matcher c = CORPO.matcher(s); int de = c.find() ? c.end() : 0; int ini = -1, abriu = 0; String qual = ""; m.region(de, s.length());
      while (m.find()) {
        // título é um bloco sem outro dentro: a marca seguinte à que abre é a que fecha
        if (m.group(1).isEmpty()) { ini = m.start(); abriu = m.end(); qual = m.group(2).toLowerCase(Locale.ROOT); continue; } if (ini < 0 || !qual.equals(m.group(2).toLowerCase(Locale.ROOT)) || !(qual.startsWith("h") || qual.equals("p") || qual.equals("div"))) { ini = -1; continue; }
        int aqui = ini; ini = -1; String dentro = s.substring(abriu, m.start()); if (dentro.length() > 2000) continue; String t = texto(dentro); if (t.isEmpty() || t.length() > 120) continue; int pos = recua(s, aqui);
        if (qual.startsWith("h")) { int n = qual.charAt(1) - '1'; if (n < 3) hs.get(n).add(new Parte(t, i, pos)); }
        if (t.length() > 80 || dentro.contains("href") || !NOME.matcher(t).matches()) continue;
        // três ou mais colados são uma lista de capítulos, não os capítulos
        if (fim >= 0 && texto(s.substring(fim, aqui)).length() > 40) { if (fila.size() < 3) nomes.addAll(fila); fila.clear(); } fila.add(new Parte(t, i, pos)); fim = m.end();
      }
      if (fila.size() < 3) nomes.addAll(fila);
    }
    if (nomes.size() > 1) return nomes; for (List<Parte> h : hs) if (h.size() > 1) return h; return nomes;
  }

  /** Um caractere por byte, para a posição no texto ser a posição no arquivo. */
  private static String bruto(Fonte z, String n) { try { return new String(z.le(n), StandardCharsets.ISO_8859_1); } catch (IOException e) { return ""; } }
  static int ancora(String s, String id) {
    String q = Pattern.quote(new String(id.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1)); Matcher m = Pattern.compile("<[A-Za-z][^<>]*\\s(?:id|name)\\s*=\\s*(?:\"" + q + "\"|'" + q + "')").matcher(s); return m.find() ? recua(s, m.start()) : 0;
  }
  /** A âncora costuma ficar dentro do título: o corte vem antes das marcas que só abrem. Se nada se vê antes, é o começo do arquivo. */
  private static int recua(String s, int p) {
    while (true) { int f = p; while (f > 0 && Character.isWhitespace(s.charAt(f - 1))) f--; if (f == 0 || s.charAt(f - 1) != '>') break; int a = s.lastIndexOf('<', f - 1); if (a < 0 || s.charAt(f - 2) == '/' || !Character.isLetter(s.charAt(a + 1)) || CORPO.matcher(s.substring(a, f)).matches()) break; p = a; }
    Matcher c = CORPO.matcher(s); int de = c.find() && c.end() <= p ? c.end() : 0; String antes = s.substring(de, p); return texto(antes).isEmpty() && !DESENHO.matcher(antes).find() ? 0 : p;
  }
  /** O que a pessoa lê num trecho, em letras de verdade. */
  private static String texto(String s) {
    s = MUDO.matcher(s).replaceAll(" "); s = s.replaceAll("(?i)<br\\b[^>]*>", "\u0001"); s = MARCA.matcher(s).replaceAll(""); byte[] b = s.getBytes(StandardCharsets.ISO_8859_1); String u = new String(b, StandardCharsets.UTF_8); if (u.indexOf('\ufffd') < 0) s = u; s = s.replace("\u0001", " · ");
    Matcher m = LETRA.matcher(s); StringBuffer o = new StringBuffer(); while (m.find()) m.appendReplacement(o, Matcher.quoteReplacement(letra(m.group(1)))); m.appendTail(o); return limpa(o.toString());
  }
  static String limpa(String s) { return s.replaceAll("[\\s\\u00a0\\u200b\\ufeff]+", " ").trim().replaceAll("^(?:· ?)+|(?: ?·)+$", ""); }
  private static String letra(String n) {
    try { if (n.startsWith("#x") || n.startsWith("#X")) return new String(Character.toChars(Integer.parseInt(n.substring(2), 16))); if (n.startsWith("#")) return new String(Character.toChars(Integer.parseInt(n.substring(1)))); } catch (IllegalArgumentException e) { return ""; }
    switch (n) { case "amp": return "&"; case "lt": return "<"; case "gt": return ">"; case "quot": return "\""; case "apos": return "'"; case "ndash": return "–"; case "mdash": return "—"; case "nbsp": return " "; case "ordm": return "º"; case "ordf": return "ª"; default: }
    String[] ac = {"acute", "\u0301", "grave", "\u0300", "circ", "\u0302", "tilde", "\u0303", "uml", "\u0308", "cedil", "\u0327"}; for (int i = 0; i < ac.length; i += 2) if (n.length() == ac[i].length() + 1 && n.endsWith(ac[i])) return Normalizer.normalize(n.charAt(0) + ac[i + 1], Normalizer.Form.NFC); return "";
  }

  /** O pedaço de um arquivo, com o cabeçalho junto, que é onde ele diz o alfabeto que usa. */
  static byte[] recorta(byte[] b, int de, int ate) {
    ate = Math.min(ate, b.length); de = Math.min(de, ate); if (de == 0) return ate == b.length ? b : Arrays.copyOf(b, ate); Matcher c = CORPO.matcher(new String(b, 0, de, StandardCharsets.ISO_8859_1)); int k = c.find() ? c.end() : 0;
    byte[] r = new byte[k + ate - de]; System.arraycopy(b, 0, r, 0, k); System.arraycopy(b, de, r, k, ate - de); return r;
  }

  // ---- Ler o sumário ----
  interface Caminho { String[] acha(String href); }
  /** EPUB 3: a página de navegação. */
  static List<Entrada> nav(Document d, Caminho c) {
    List<Entrada> r = new ArrayList<>(); NodeList ns = d.getElementsByTagNameNS("*", "nav");
    for (int i = 0; i < ns.getLength(); i++) { Element n = (Element) ns.item(i); String t = n.getAttributeNS("http://www.idpf.org/2007/ops", "type"); if (!(" " + t + " ").contains(" toc ")) continue; for (Element o : filhos(n, "ol")) lista(o, 0, c, r); break; }
    return r;
  }
  private static void lista(Element ol, int nivel, Caminho c, List<Entrada> r) {
    for (Element li : filhos(ol, "li")) { int dentro = nivel; for (Element a : filhos(li, "a")) if (poe(r, a.getTextContent(), a.getAttribute("href"), nivel, c)) dentro = nivel + 1; for (Element o : filhos(li, "ol")) lista(o, dentro, c, r); }
  }
  /** EPUB 2: o arquivo NCX. */
  static List<Entrada> ncx(Document d, Caminho c) { List<Entrada> r = new ArrayList<>(); NodeList ms = d.getElementsByTagNameNS("*", "navMap"); if (ms.getLength() > 0) pontos((Element) ms.item(0), 0, c, r); return r; }
  private static void pontos(Element e, int nivel, Caminho c, List<Entrada> r) {
    for (Element p : filhos(e, "navPoint")) { String t = "", h = ""; for (Element l : filhos(p, "navLabel")) t = l.getTextContent(); for (Element l : filhos(p, "content")) h = l.getAttribute("src"); pontos(p, poe(r, t, h, nivel, c) ? nivel + 1 : nivel, c, r); }
  }
  private static boolean poe(List<Entrada> r, String t, String href, int nivel, Caminho c) { t = limpa(t); String[] k = href.isEmpty() || t.isEmpty() ? null : c.acha(href); if (k == null) return false; r.add(new Entrada(t, k[0], k[1], nivel)); return true; }
  private static List<Element> filhos(Element e, String nome) { List<Element> r = new ArrayList<>(); for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element && nome.equals(n.getLocalName())) r.add((Element) n); return r; }
}
