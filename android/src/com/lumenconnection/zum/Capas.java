package com.lumenconnection.zum;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Capas online (desligado por padrão). Sai daqui só o nome limpo do quadrinho, e só para os três catálogos da classe Rede. */
class Capas {
  static class Achada { String titulo, autor = "", mini, img; float forma; boolean serie; double nota; }
  static final double CERTA = .85;
  private static final Pattern NUM = Pattern.compile("(?:#|\\bv(?:ol(?:ume)?)?\\.?|\\bn[ºo°.]|\\bcap(?:[íi]tulo)?\\.?|\\bed(?:i[çc][ãa]o)?\\.?|\\btomo)\\s*0*(\\d{1,4})\\b|\\b0*(\\d{1,3})$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  private static final Set<String> VAZIAS = new HashSet<>(Arrays.asList("o a os as de da do das dos e the of and um uma em volume vol edicao".split(" ")));
  private static final Pattern OUTRA_COISA = Pattern.compile("filme|s[ée]rie|anima|jogo|lista|personagem", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  private final Tela t; private boolean rodando;
  Capas(Tela t) { this.t = t; }

  private static String base(String s) { Matcher m = NUM.matcher(s); if (!m.find()) return s; String b = (s.substring(0, m.start()) + s.substring(m.end())).replaceAll("\\s+", " ").replaceAll("[\\s,-]+$", "").trim(); return b.isEmpty() ? s : b; }
  private static int num(String s) { Matcher m = NUM.matcher(s); return !m.find() || base(s).equals(s) ? 0 : Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)); }
  private static Set<String> palavras(String s) { Set<String> r = new LinkedHashSet<>(Arrays.asList(Series.sem(s).split("[^\\p{L}\\p{N}]+"))); r.remove(""); r.removeAll(VAZIAS); return r; }
  /** De 0 a 1: quanto o título achado é o mesmo do arquivo. Número de edição diferente derruba. */
  static double nota(String pedido, String achado) {
    achado = Series.limpa(achado); Set<String> x = palavras(base(pedido)), y = palavras(base(achado)); if (x.isEmpty() || y.isEmpty()) return 0;
    int p = num(pedido), a = num(achado), total = x.size() + y.size(); x.retainAll(y); double k = 2. * x.size() / total;
    if (p > 0 && a > 0 && p != a) k *= .5; else if (p == 0 != (a == 0) && Math.max(p, a) > 1) k *= .8; return k;
  }
  private static String q(String s) { try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); } }
  private JSONObject rede(String u, String corpo) throws IOException, JSONException { if (t.estado.n("net", 0) != 1) throw new IOException("desligado"); return new JSONObject(new String(Rede.baixa(u, corpo), "UTF-8")); }
  private static String so(JSONObject o, String k) { return o == null || o.isNull(k) ? "" : o.optString(k); }

  private List<Achada> openLibrary(String s) throws Exception {
    List<Achada> r = new ArrayList<>(); JSONArray a = rede("https://openlibrary.org/search.json?q=" + q(s.replaceAll("[-:#]", " ")) + "&limit=8&fields=title,author_name,first_publish_year,cover_i", null).optJSONArray("docs"); if (a == null) return r;
    for (int i = 0; i < a.length(); i++) { JSONObject d = a.getJSONObject(i); long c = d.optLong("cover_i"); if (c <= 0) continue; Achada x = new Achada(); x.titulo = so(d, "title"); JSONArray n = d.optJSONArray("author_name"); if (n != null) x.autor = n.optString(0); x.mini = "https://covers.openlibrary.org/b/id/" + c + "-M.jpg"; x.img = "https://covers.openlibrary.org/b/id/" + c + "-L.jpg"; r.add(x); } return r;
  }
  private List<Achada> aniList(String base) throws Exception {
    JSONObject p = new JSONObject().put("query", "query($s:String){Page(perPage:5){media(search:$s,type:MANGA,isAdult:false){title{romaji english}startDate{year}coverImage{large extraLarge}staff(perPage:1,sort:RELEVANCE){nodes{name{full}}}}}}").put("variables", new JSONObject().put("s", base)); List<Achada> r = new ArrayList<>();
    JSONArray a = rede("https://graphql.anilist.co", p.toString()).getJSONObject("data").getJSONObject("Page").getJSONArray("media");
    for (int i = 0; i < a.length(); i++) { JSONObject m = a.getJSONObject(i), n = m.getJSONObject("title"), c = m.getJSONObject("coverImage"), s = m.optJSONObject("staff"); Achada x = new Achada(); String e = so(n, "english"), o = so(n, "romaji"); x.titulo = e.isEmpty() || !o.isEmpty() && nota(base, o) > nota(base, e) ? o : e; if (s != null && s.optJSONArray("nodes") != null && s.getJSONArray("nodes").length() > 0) x.autor = so(s.getJSONArray("nodes").getJSONObject(0).optJSONObject("name"), "full"); x.mini = so(c, "large"); x.img = so(c, "extraLarge"); x.serie = true; r.add(x); } return r;
  }
  private List<Achada> wikipedia(String s) throws Exception {
    List<Achada> r = new ArrayList<>(); JSONObject c = rede("https://pt.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrsearch=" + q(s) + "&gsrlimit=4&prop=pageimages&piprop=thumbnail&pithumbsize=500&pilicense=any", null).optJSONObject("query"), ps = c == null ? null : c.optJSONObject("pages"); if (ps == null) return r;
    for (Iterator<String> i = ps.keys(); i.hasNext();) { JSONObject p = ps.getJSONObject(i.next()), m = p.optJSONObject("thumbnail"); String n = so(p, "title"); if (m == null || OUTRA_COISA.matcher(n).find()) continue; Achada x = new Achada(); x.titulo = n.replaceAll("\\s*\\(.*\\)$", ""); x.mini = x.img = so(m, "source"); x.forma = (float) m.optInt("width") / Math.max(1, m.optInt("height")); x.serie = true; r.add(x); } return r;
  }
  /** As melhores primeiro. Catálogo fora do ar não derruba os outros; sem nenhum, avisa. Roda fora da tela. */
  List<Achada> procura(String nome) throws IOException {
    String s = Series.limpa(nome), b = base(s); ExecutorService e = Executors.newFixedThreadPool(3); List<Future<List<Achada>>> f = new ArrayList<>(); f.add(e.submit(() -> openLibrary(s))); f.add(e.submit(() -> aniList(b))); f.add(e.submit(() -> wikipedia(s))); e.shutdown();
    int falhas = 0; List<Achada> r = new ArrayList<>(); Set<String> vistos = new HashSet<>();
    for (Future<List<Achada>> x : f) try { for (Achada a : x.get()) if (!a.img.isEmpty() && !(a.forma > 0 && (a.forma < .5 || a.forma > .9)) && vistos.add(a.img)) { a.nota = a.serie ? nota(b, a.titulo) * .97 : nota(s, a.titulo); if (a.nota > .3) r.add(a); } } catch (ExecutionException y) { falhas++; } catch (InterruptedException y) { Thread.currentThread().interrupt(); throw new IOException(y); }
    if (falhas == 3) throw new IOException("rede"); r.sort((x, y) -> Double.compare(y.nota, x.nota)); return r.size() > 9 ? new ArrayList<>(r.subList(0, 9)) : r;
  }
  /** Baixa e guarda a capa. Roda fora da tela; a anotação no estado é na tela. */
  void poe(Obra o, Achada c, boolean fixo) throws IOException {
    t.acervo.guardaCapa(o.id, Rede.baixa(c.img, null)); boolean latino = c.autor.codePoints().anyMatch(x -> Character.UnicodeScript.of(x) == Character.UnicodeScript.LATIN); StringBuffer a = new StringBuffer(); Matcher m = Pattern.compile("\\p{Lu}{2,}").matcher(latino ? c.autor : ""); while (m.find()) m.appendReplacement(a, m.group().charAt(0) + m.group().substring(1).toLowerCase(Locale.ROOT)); m.appendTail(a);
    JSONObject d = new JSONObject(); Estado.poe(d, "img", c.img); Estado.poe(d, "v", Long.toString(System.currentTimeMillis(), 36)); Estado.poe(d, "autor", a.toString()); if (fixo) Estado.poe(d, "fixo", 1);
    t.runOnUiThread(() -> mudou(o, d));
  }
  void mudou(Obra o, JSONObject d) { t.minis.esquece(o); t.estado.dados(o.id, d); if (o.id.equals(t.estado.s("coresDe", ""))) t.estado.poe("coresDe", ""); t.estante.esqueceCena(); if (!t.lendo()) t.estante.refaz(); }
  void liga(boolean on) { t.estado.poe("net", on ? 1 : 0); t.estado.esqueceVazios(); if (on) ronda(); }

  /** Procura as que faltam, uma por vez e com pausa. PDF fica de fora: o nome dele pode ser de documento pessoal. */
  void ronda() {
    if (rodando || t.estado.n("net", 0) != 1) return; List<Obra> falta = new ArrayList<>(); for (Obra o : t.obras) if (!o.exemplo && !o.pdf && !t.estado.oculto(o.id) && t.estado.dados(o.id) == null) falta.add(o); if (falta.isEmpty()) return; rodando = true;
    new Thread(() -> {
      try {
        for (Obra o : falta) {
          List<Achada> c = procura(o.arq); if (t.estado.n("net", 0) != 1) break; boolean deu = false; if (!c.isEmpty() && c.get(0).nota >= CERTA) try { poe(o, c.get(0), false); deu = true; } catch (IOException e) { }
          if (!deu) t.runOnUiThread(() -> { if (t.estado.dados(o.id) == null) t.estado.dados(o.id, new JSONObject()); }); Thread.sleep(1500);
        }
      } catch (IOException | InterruptedException e) { } // sem internet: tenta de novo na próxima abertura
      t.runOnUiThread(() -> rodando = false);
    }, "capas").start();
  }
}
