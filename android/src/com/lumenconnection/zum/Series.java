package com.lumenconnection.zum;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/** Edições do mesmo nome viram uma pilha. Aqui também mora a limpeza dos nomes de arquivo. */
class Series {
  static class Edicao { String nome, chave; double[] n; }
  static class Serie {
    String chave, nome; final List<Obra> ls = new ArrayList<>();
    int lidas(Estado e) { int r = 0; for (Obra o : ls) if (e.terminou(o.id)) r++; return r; }
    String resumo(Estado e) { int l = lidas(e); return ls.size() + " edições" + (l == 0 ? "" : l == 1 ? ", 1 lida" : ", " + l + " lidas"); }
  }
  private static final int I = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
  private static final Pattern SOBRA = Pattern.compile("\\b(scans?|digital|c2c|web-?rip|cbz|cbr|hq ?br|pt-?br)\\b", I);
  // "#3", "v02 c010", "Vol. 3", "nº 7": o número com marca é sempre edição.
  private static final Pattern MARCA = Pattern.compile("(?:#|(?<![\\p{L}\\p{N}])(?:v(?:ol(?:ume)?)?|n[ºo°]|c(?:h|ap(?:[íi]tulo)?)?|ed(?:i[çc][ãa]o)?|issue|tomo|livro|parte)[.\\s]*)\\s*(\\d{1,4}(?:[.,]\\d)?)(?![\\p{L}\\p{N}])", I);
  // Sem marca, o número vale no fim, antes de um subtítulo, em "1 de 6" ou com zero na frente. Ano não é edição.
  private static final Pattern SOLTO = Pattern.compile("^(.*?[^\\d.,])??(?!(?:19|20)\\d\\d(?!\\d))(?<!\\d)(\\d{1,4}(?:[.,]\\d)?)(?=$|\\s*[-–:]\\s|\\s+(?:de|of)\\s+\\d)|^(.*?[^\\d.,])??(?<!\\d)(0\\d{1,3})(?=\\s)", I);
  private static final Pattern COMUM = Pattern.compile("(downloads?|documents?|documentos|books|livros|comics|quadrinhos|hqs?|mang[áa]s?|\\d*)", I);

  static String sem(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase(Locale.ROOT); }
  /** "Turma_da_Monica_-_Lacos_(2013)_[Scan-BR]" vira "Turma da Monica - Lacos". */
  static String limpa(String nome) {
    String s = nome.replace('_', ' '); if (!s.trim().contains(" ")) s = s.replaceAll("[.+]", " ");
    s = SOBRA.matcher(s.replaceAll("[\\[{(][^\\])}]*[\\])}]", " ")).replaceAll(" ").replaceAll("\\s+", " ").replaceAll("^[\\s,.-]+|[\\s,.-]+$", "");
    return s.isEmpty() ? nome : s;
  }
  static Edicao edicao(String titulo, String pasta) {
    String t = limpa(titulo), nome; List<String> n = new ArrayList<>(); Matcher m = MARCA.matcher(t); int ini = -1;
    while (m.find()) { if (ini < 0) ini = m.start(); n.add(m.group(1)); }
    if (ini >= 0) nome = t.substring(0, ini);
    else {
      m = SOLTO.matcher(t); if (!m.find()) return null;
      nome = m.group(1) != null ? m.group(1) : m.group(3) != null ? m.group(3) : ""; n.add(m.group(2) != null ? m.group(2) : m.group(4));
    }
    nome = nome.replaceAll("[\\s,:–-]+$", "").trim();
    // arquivo que só tem o número ("01.cbz") pega o nome da pasta dele
    if (nome.isEmpty() && !COMUM.matcher(pasta).matches()) nome = limpa(pasta);
    Edicao e = new Edicao(); e.nome = nome; e.chave = sem(nome).replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); if (e.chave.isEmpty()) return null;
    e.n = new double[n.size()]; for (int i = 0; i < e.n.length; i++) e.n[i] = Double.parseDouble(n.get(i).replace(',', '.'));
    return e;
  }
  /** "01.cbz" na pasta Akira aparece como "Akira 01". */
  static String titulo(Obra o) { String t = limpa(o.arq); Edicao e = !o.pdf && t.matches("\\d+") ? edicao(t, o.pasta) : null; return e == null ? t : e.nome + " " + t; }

  static int compara(Edicao a, Edicao b) {
    for (int i = 0; i < Math.max(a.n.length, b.n.length); i++) { int d = Double.compare(i < a.n.length ? a.n[i] : 0, i < b.n.length ? b.n[i] : 0); if (d != 0) return d; }
    return 0;
  }
  /** PDF fica de fora: "Conta 01" e "Conta 02" não são uma coleção. */
  static List<Serie> todas(List<Obra> obras, Estado e) {
    Map<String, Serie> m = new LinkedHashMap<>();
    for (Obra o : obras) {
      if (o.exemplo || o.pdf || o.ed == null || e.oculto(o.id)) continue;
      String k = (o.epub ? "e " : "q ") + o.ed.chave; Serie s = m.get(k);
      if (s == null) { m.put(k, s = new Serie()); s.chave = k; s.nome = o.ed.nome; }
      s.ls.add(o);
    }
    for (Serie s : m.values()) s.ls.sort((a, b) -> { int d = compara(a.ed, b.ed); return d != 0 ? d : Acervo.natural(a.arq, b.arq); });
    m.values().removeIf(s -> compara(s.ls.get(0).ed, s.ls.get(s.ls.size() - 1).ed) == 0);
    return new ArrayList<>(m.values());
  }
  static Serie de(Obra o, List<Serie> ss) { for (Serie s : ss) for (Obra x : s.ls) if (x.id.equals(o.id)) return s; return null; }
  static Obra proxima(Obra o, List<Serie> ss) { Serie s = de(o, ss); if (s != null) for (Obra x : s.ls) if (compara(x.ed, o.ed) > 0) return x; return null; }
  /** Onde a pessoa está na série: a última que ela abriu, ou a seguinte se já terminou. */
  static Obra daVez(Serie s, Estado e) {
    Obra u = null, meio = null, fim = null; String ultimo = e.s("ultimo", "");
    for (Obra o : s.ls) { if (o.id.equals(ultimo)) u = o; if (e.terminou(o.id)) fim = o; else if (e.comecou(o.id)) meio = o; }
    if (u == null) u = meio != null ? meio : fim; if (u == null) return s.ls.get(0); if (!e.terminou(u.id)) return u;
    for (Obra o : s.ls) if (compara(o.ed, u.ed) > 0) return o;
    return u;
  }
  /** Edição nova começa com o sentido e a tradução que a pessoa já escolheu na mais próxima da mesma série. */
  static void herda(Obra o, List<Serie> ss, Estado e) {
    Serie s = de(o, ss); if (s == null) return;
    JSONObject eu = e.livro(o.id); int i = s.ls.indexOf(o); List<Obra> perto = new ArrayList<>(s.ls.subList(0, i)); Collections.reverse(perto); perto.addAll(s.ls.subList(i + 1, s.ls.size()));
    for (String k : new String[]{"rtl", "trad"}) if (!eu.has(k)) for (Obra p : perto) if (e.ve(p.id).has(k)) { Estado.poe(eu, k, e.ve(p.id).opt(k)); break; }
  }
  /** Edição que falta entre o que acabou e a próxima do celular; 0 se não falta. */
  static int falta(Obra a, Obra b) { return b != null && a.ed.n.length == 1 && b.ed.n.length == 1 && Math.floor(b.ed.n[0]) - Math.floor(a.ed.n[0]) > 1 ? (int) Math.floor(a.ed.n[0]) + 1 : 0; }
}
