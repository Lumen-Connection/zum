package com.lumenconnection.zum;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * O que a pessoa leu, a nota que deu e as listas que montou. A nota é da edição, de 1 a 10 meias estrelas; a do quadrinho é a média delas.
 * De cada obra citada aqui fica uma ficha com título e capa: apagar o arquivo do celular não apaga a história.
 */
class Diario {
  /** Todas as edições conhecidas de um quadrinho. A chave começa com "q " ou "e " na coleção e com "o " na edição avulsa. */
  static class Quadrinho {
    String chave; final List<Obra> eds = new ArrayList<>(); double media; int notas;
    String nome() { return eds.size() == 1 ? eds.get(0).titulo : eds.get(0).ed.nome; }
  }
  static final Locale BR = new Locale("pt", "BR");
  private final Tela t; private List<Obra> de; private final Map<String, Obra> aqui = new HashMap<>();
  Diario(Tela t) { this.t = t; }

  // ---- Obras e quadrinhos ----
  private JSONObject fichas() { return t.estado.gaveta("fichas"); }
  /** A obra do celular ou, se o arquivo saiu dele, a lembrança dela. Nulo se nunca foi citada. */
  Obra obra(String id) { if (de != t.obras) { de = t.obras; aqui.clear(); for (Obra o : de) aqui.put(o.id, o); } Obra o = aqui.get(id); return o != null ? o : lembranca(id); }
  private Obra lembranca(String id) {
    JSONObject f = fichas().optJSONObject(id); if (f == null) return null; Obra o = new Obra(); o.id = id; o.sumiu = true; o.titulo = o.arq = f.optString("t"); o.tipo = f.optString("tipo"); o.n = f.optInt("n", 1); o.epub = f.optInt("epub") == 1; o.pdf = f.optInt("pdf") == 1;
    JSONArray n = f.optJSONArray("ed"); if (n != null) { o.ed = new Series.Edicao(); o.ed.nome = f.optString("serie"); o.ed.chave = f.optString("chave"); o.ed.n = new double[n.length()]; for (int i = 0; i < o.ed.n.length; i++) o.ed.n[i] = n.optDouble(i); } return o;
  }
  private static JSONObject ficha(Obra o) {
    JSONObject f = new JSONObject(); Estado.poe(f, "t", o.titulo); Estado.poe(f, "tipo", o.tipo); Estado.poe(f, "n", o.n); if (o.epub) Estado.poe(f, "epub", 1); if (o.pdf) Estado.poe(f, "pdf", 1);
    if (o.ed != null) { JSONArray n = new JSONArray(); for (double x : o.ed.n) n.put((Object) x); Estado.poe(f, "ed", n); Estado.poe(f, "serie", o.ed.nome); Estado.poe(f, "chave", o.ed.chave); } return f;
  }
  private void guarda(Obra o) { if (o.sumiu) return; Estado.poe(fichas(), o.id, ficha(o)); if (!o.exemplo) t.ja(() -> t.acervo.lembraCapa(o.id)); }
  /** O arquivo pode ter mudado de nome desde a última vez. */
  void atualiza() { boolean mudou = false; for (Obra o : t.obras) { JSONObject f = fichas().optJSONObject(o.id); if (f == null) continue; JSONObject n = ficha(o); if (!n.toString().equals(f.toString())) { Estado.poe(fichas(), o.id, n); mudou = true; } } if (mudou) t.estado.salva(); }

  static String so(Obra o) { return "o " + o.id; }
  static String chave(Obra o) { return o.exemplo || o.pdf || o.ed == null ? so(o) : (o.epub ? "e " : "q ") + o.ed.chave; }
  /** Tudo que está na estante ou já foi citado, por quadrinho. */
  Map<String, Quadrinho> quadrinhos() {
    Map<String, Quadrinho> m = new LinkedHashMap<>(); obra(""); List<Obra> os = new ArrayList<>(); boolean ex = t.estado.n("exemplos", 1) == 1;
    for (Obra o : t.obras) if (fichas().has(o.id) || !t.estado.oculto(o.id) && (o.exemplo ? ex : t.filtro.leitura(o))) os.add(o);
    for (Iterator<String> i = fichas().keys(); i.hasNext();) { String id = i.next(); if (!aqui.containsKey(id)) os.add(lembranca(id)); }
    for (Obra o : os) { String k = chave(o); Quadrinho q = m.get(k); if (q == null) { m.put(k, q = new Quadrinho()); q.chave = k; } q.eds.add(o); }
    for (Quadrinho q : m.values()) soma(q); return m;
  }
  private Quadrinho soma(Quadrinho q) {
    q.eds.sort((a, b) -> { int d = a.ed == null || b.ed == null ? 0 : Series.compara(a.ed, b.ed); return d != 0 ? d : Acervo.natural(a.arq, b.arq); });
    int s = 0; for (Obra o : q.eds) { int n = nota(o.id); if (n > 0) { s += n; q.notas++; } } q.media = q.notas == 0 ? 0 : s / 2. / q.notas; return q;
  }
  /** O quadrinho desta chave, ou nulo. "o " traz só a edição, mesmo que ela seja de uma coleção. */
  Quadrinho acha(String k, Map<String, Quadrinho> todos) { if (!k.startsWith("o ")) return todos.get(k); Obra o = obra(k.substring(2)); if (o == null) return null; Quadrinho q = new Quadrinho(); q.chave = k; q.eds.add(o); return soma(q); }

  // ---- Notas ----
  private JSONObject notas() { return t.estado.gaveta("notas"); }
  int nota(String id) { return notas().optInt(id); }
  private void anota(String id, int n) { if (n > 0) Estado.poe(notas(), id, n); else notas().remove(id); }
  /** A nota da edição. A última leitura no diário acompanha. */
  void nota(Obra o, int n) { guarda(o); anota(o.id, n); List<JSONObject> l = leituras(o.id); if (!l.isEmpty()) Estado.poe(l.get(0), "nota", n); t.estado.salva(); }
  /** Média da coleção em estrelas; 0 se nenhuma edição tem nota. */
  double media(String chave) { int s = 0, n = 0; for (Iterator<String> i = notas().keys(); i.hasNext();) { String id = i.next(); Obra o = obra(id); if (o != null && chave(o).equals(chave)) { s += nota(id); n++; } } return n == 0 ? 0 : s / 2. / n; }
  static String escreve(double v) { return String.format(BR, "%.1f", v); }

  // ---- Leituras ----
  private JSONArray gaveta(String k) { JSONArray a = t.estado.d.optJSONArray(k); if (a == null) Estado.poe(t.estado.d, k, a = new JSONArray()); return a; }
  private static List<JSONObject> itens(JSONArray a) { List<JSONObject> r = new ArrayList<>(); for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null) r.add(a.optJSONObject(i)); return r; }
  private static void tira(JSONArray a, Object x) { for (int i = a.length() - 1; i >= 0; i--) if (a.opt(i) == x) a.remove(i); }
  /** Da mais nova para a mais antiga. Cada uma tem a obra `o`, o `dia`, a `nota` e o texto `txt`. */
  List<JSONObject> leituras() { List<JSONObject> r = itens(gaveta("diario")); r.removeIf(l -> obra(l.optString("o")) == null); r.sort((a, b) -> { int d = b.optString("dia").compareTo(a.optString("dia")); return d != 0 ? d : Long.compare(b.optLong("k"), a.optLong("k")); }); return r; }
  List<JSONObject> leituras(String id) { List<JSONObject> r = leituras(); r.removeIf(l -> !l.optString("o").equals(id)); return r; }
  JSONObject registra(Obra o, LocalDate dia, int nota, String txt) {
    guarda(o); JSONObject l = new JSONObject(); Estado.poe(l, "k", System.currentTimeMillis()); Estado.poe(l, "o", o.id); gaveta("diario").put(l); muda(l, dia, nota, txt); return l;
  }
  void muda(JSONObject l, LocalDate dia, int nota, String txt) {
    boolean mexeu = nota != l.optInt("nota") || l.has("dia") && !dia.toString().equals(l.optString("dia")); Estado.poe(l, "dia", dia.toString()); Estado.poe(l, "nota", nota); Estado.poe(l, "txt", txt); if (mexeu) acerta(l.optString("o"), nota == 0); t.estado.salva();
  }
  void tira(JSONObject l) { tira(gaveta("diario"), l); acerta(l.optString("o"), false); t.estado.salva(); }
  /** A nota que vale é a da leitura mais nova que tem uma. */
  private void acerta(String id, boolean apaga) { for (JSONObject l : leituras(id)) if (l.optInt("nota") > 0) { anota(id, l.optInt("nota")); return; } if (apaga) anota(id, 0); }
  /** Terminou de ler: entra no diário de hoje, uma vez por dia. Devolve a leitura só se ela nasceu agora. */
  JSONObject terminou(Obra o) { LocalDate h = LocalDate.now(); return deHoje(o) != null ? null : registra(o, h, 0, ""); }
  JSONObject deHoje(Obra o) { String h = LocalDate.now().toString(); for (JSONObject l : leituras(o.id)) if (l.optString("dia").equals(h)) return l; return null; }
  static boolean vazia(JSONObject l) { return l.optInt("nota") == 0 && l.optString("txt").isEmpty(); }
  static LocalDate dia(JSONObject l) { try { return LocalDate.parse(l.optString("dia")); } catch (java.time.DateTimeException e) { return LocalDate.now(); } }
  static String porExtenso(LocalDate d) { LocalDate h = LocalDate.now(); return d.equals(h) ? "hoje" : d.equals(h.minusDays(1)) ? "ontem" : d.format(DateTimeFormatter.ofPattern(d.getYear() == h.getYear() ? "d 'de' MMMM" : "d 'de' MMM 'de' yyyy", BR)).replace(".", ""); }
  /** Terminados antes de haver diário: dá para avaliar e pôr a data. */
  List<Obra> semData() { Set<String> tem = new HashSet<>(); for (JSONObject l : leituras()) tem.add(l.optString("o")); List<Obra> r = new ArrayList<>(); for (Obra o : t.obras) if (t.estado.terminou(o.id) && !tem.contains(o.id) && !t.estado.oculto(o.id)) r.add(o); return r; }

  // ---- Listas ----
  /** Cada uma tem `nome`, `txt` e as chaves dos quadrinhos em `itens`, na ordem da pessoa. */
  List<JSONObject> listas() { return itens(gaveta("listas")); }
  JSONObject novaLista(String nome, String txt) { JSONObject l = new JSONObject(); Estado.poe(l, "nome", nome); Estado.poe(l, "txt", txt); Estado.poe(l, "itens", new JSONArray()); gaveta("listas").put(l); t.estado.salva(); return l; }
  void tiraLista(JSONObject l) { tira(gaveta("listas"), l); t.estado.salva(); }
  List<Quadrinho> daLista(JSONObject l) { Map<String, Quadrinho> m = quadrinhos(); List<Quadrinho> r = new ArrayList<>(); for (String k : chaves(l)) { Quadrinho q = acha(k, m); if (q != null) r.add(q); } return r; }
  private static List<String> chaves(JSONObject l) { List<String> r = new ArrayList<>(); JSONArray a = l.optJSONArray("itens"); if (a != null) for (int i = 0; i < a.length(); i++) r.add(a.optString(i)); return r; }
  boolean naLista(JSONObject l, String k) { return chaves(l).contains(k); }
  void alterna(JSONObject l, String k) { List<String> c = chaves(l); if (!c.remove(k)) { c.add(k); Quadrinho q = acha(k, quadrinhos()); if (q != null) for (Obra o : q.eds) guarda(o); } ordena(l, c); }
  /** Troca de lugar com o vizinho que aparece na lista. */
  void move(JSONObject l, String k, String vizinho) { List<String> c = chaves(l); int a = c.indexOf(k), b = c.indexOf(vizinho); if (a < 0 || b < 0) return; Collections.swap(c, a, b); ordena(l, c); }
  private void ordena(JSONObject l, List<String> c) { Estado.poe(l, "itens", new JSONArray(c)); t.estado.salva(); }
}
