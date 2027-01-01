package com.lumenconnection.zum;

import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Progresso e escolhas da pessoa, num arquivo só. Mesmo formato das versões em HTML, para nada se perder na troca. */
class Estado {
  private final AtomicFile arquivo;
  private final ExecutorService mao = Executors.newSingleThreadExecutor();
  private final android.os.Handler tela = new android.os.Handler(android.os.Looper.getMainLooper());
  private final Runnable grava = this::gravaJa;
  final boolean novo;
  JSONObject d = new JSONObject();

  Estado(Context c) {
    File f = new File(c.getFilesDir(), "estado.json"); arquivo = new AtomicFile(f); novo = !f.exists();
    if (!novo) try { d = new JSONObject(new String(arquivo.readFully(), StandardCharsets.UTF_8)); } catch (IOException | JSONException e) { android.util.Log.w("Zum", "estado", e); f.renameTo(new File(c.getFilesDir(), "estado-ruim.json")); }
  }
  int n(String k, int padrao) { return d.optInt(k, padrao); }
  String s(String k, String padrao) { return d.isNull(k) ? padrao : d.optString(k, padrao); }
  void poe(String k, Object v) { poe(d, k, v); salva(); }
  static void poe(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (JSONException e) { throw new IllegalArgumentException(e); } }
  JSONObject gaveta(String k) { JSONObject o = d.optJSONObject(k); if (o == null) poe(d, k, o = new JSONObject()); return o; }

  private String ensaio; private JSONObject rascunho;
  /** Enquanto o tutorial usa esta obra, o progresso dela é um rascunho que não vai para o arquivo. Nulo desfaz. */
  void ensaia(String id) { ensaio = id; rascunho = new JSONObject(); }

  /** Progresso da obra; cria se ainda não há. */
  JSONObject livro(String id) { if (id.equals(ensaio)) return rascunho; JSONObject g = gaveta("livros"), o = g.optJSONObject(id); if (o == null) poe(g, id, o = new JSONObject()); return o; }
  /** Progresso da obra, ou vazio, sem criar nada. */
  JSONObject ve(String id) { if (id.equals(ensaio)) return rascunho; JSONObject o = gaveta("livros").optJSONObject(id); return o == null ? new JSONObject() : o; }
  void esquece(String id) { gaveta("livros").remove(id); gaveta("dados").remove(id); salva(); }
  /** Como a página é lida: `como` vale para a edição, `comoPag` só para algumas páginas. */
  static final int AUTO = 0, INTEIRA = 1, QUADROS = 2;
  /** A escolha feita só para esta página, ou -1. */
  int comoSo(String id, int pag) { JSONObject g = ve(id).optJSONObject("comoPag"); return g == null ? -1 : g.optInt(String.valueOf(pag), -1); }
  int como(String id, int pag) { int c = comoSo(id, pag); return c >= 0 ? c : ve(id).optInt("como"); }
  /** `c` igual ao da edição, ou -1, tira a exceção da página. */
  void comoPagina(String id, int pag, int c) {
    JSONObject e = livro(id), g = e.optJSONObject("comoPag"); if (g == null) poe(e, "comoPag", g = new JSONObject()); if (c < 0 || c == e.optInt("como")) g.remove(String.valueOf(pag)); else poe(g, String.valueOf(pag), c); salva();
  }
  void comoEdicao(String id, int c) { JSONObject e = livro(id); poe(e, "como", c); e.remove("comoPag"); salva(); }
  boolean terminou(String id) { return ve(id).optInt("fim") == 1; }
  boolean comecou(String id) { JSONObject e = ve(id); return e.optInt("pag") > 0 || e.optInt("passo") > 0 || e.optDouble("frac", 0) > 0; }
  int pct(Obra o) { return terminou(o.id) ? 100 : Math.round(ve(o.id).optInt("pag") * 100f / o.n); }
  boolean oculto(String id) { return gaveta("oculto").has(id); }
  void esconde(String id) { poe(gaveta("oculto"), id, 1); salva(); }
  /** A pessoa disse se este PDF é leitura: 1 é, 0 não é, -1 não disse. */
  int leitura(String id) { return gaveta("leitura").optInt(id, -1); }
  void leitura(String id, boolean v) { poe(gaveta("leitura"), id, v ? 1 : 0); salva(); }
  void mostraTudo() { d.remove("oculto"); salva(); }
  /** Capa e autor que vieram da internet. */
  JSONObject dados(String id) { return gaveta("dados").optJSONObject(id); }
  void dados(String id, JSONObject v) { if (v == null) gaveta("dados").remove(id); else poe(gaveta("dados"), id, v); salva(); }
  /** Idioma dos balões deste quadrinho, ou nulo se não é para traduzir. Até a 0.8 era só 1, de inglês. */
  String lingua(String id) { String v = ve(id).optString("trad", ""); return v.isEmpty() || v.equals("0") ? null : v.equals("1") ? "en" : v; }
  /** Ao religar a internet, tenta de novo o que não achou. */
  void esqueceVazios() { for (Iterator<String> i = gaveta("dados").keys(); i.hasNext();) { JSONObject v = gaveta("dados").optJSONObject(i.next()); if (v == null || (!v.has("img") && !v.has("fixo"))) i.remove(); } salva(); }

  /** Até a 0.1.1 a parte de um EPUB era um arquivo de dentro dele; agora é um item do sumário. Leva o progresso uma vez só. */
  void paraPartes(java.util.List<Obra> os) {
    boolean mudou = false;
    for (Obra o : os) { JSONObject e = o.epub ? gaveta("livros").optJSONObject(o.id) : null; if (e == null || e.optInt("sec") == 1) continue; mudou = true; poe(e, "sec", 1); if (e.optInt("pag") == 0 && e.optDouble("frac", 0) == 0) continue; double[] r = o.livro.converte(e.optInt("pag"), e.optDouble("frac", 0)); poe(e, "pag", (int) r[0]); poe(e, "frac", r[1]); }
    if (mudou) salva();
  }

  // ---- Marcadores ----
  /** Na ordem da leitura. Cada um tem `pag`, o texto `txt` e o lugar nela: `pos` no livro, `q` (quadro) no quadrinho. */
  java.util.List<JSONObject> marcas(String id) {
    java.util.List<JSONObject> r = new java.util.ArrayList<>(); JSONArray a = ve(id).optJSONArray("marcas"); if (a != null) for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null) r.add(a.optJSONObject(i));
    r.sort((x, y) -> x.optInt("pag") != y.optInt("pag") ? x.optInt("pag") - y.optInt("pag") : Double.compare(x.optDouble("pos", x.optInt("q")), y.optDouble("pos", y.optInt("q")))); return r;
  }
  void marca(String id, JSONObject m) { JSONObject e = livro(id); JSONArray a = e.optJSONArray("marcas"); if (a == null) poe(e, "marcas", a = new JSONArray()); a.put(m); salva(); }
  void desmarca(String id, JSONObject m) { JSONArray a = ve(id).optJSONArray("marcas"); if (a == null) return; for (int i = a.length() - 1; i >= 0; i--) if (a.opt(i) == m) a.remove(i); salva(); }

  /** Junta o que veio da versão em HTML. O que já existe aqui vale mais. */
  void junta(JSONObject velho) {
    for (Iterator<String> i = velho.keys(); i.hasNext();) {
      String k = i.next(); JSONObject a = d.optJSONObject(k), b = velho.optJSONObject(k);
      if (a != null && b != null) { for (Iterator<String> j = b.keys(); j.hasNext();) { String q = j.next(); if (!a.has(q)) poe(a, q, b.opt(q)); } } else if (!d.has(k)) poe(d, k, velho.opt(k));
    }
    salva();
  }
  private static boolean lido(JSONObject o) { return o != null && (o.optInt("pag") > 0 || o.optInt("passo") > 0 || o.optDouble("frac", 0) > 0 || o.optInt("fim") == 1); }
  /** A obra trocou de nome por dentro: leva o progresso junto, a não ser que o destino já tenha o dele. */
  void muda(String de, String para) { JSONObject g = gaveta("livros"); if (g.has(de)) { if (!lido(g.optJSONObject(para))) poe(g, para, g.opt(de)); g.remove(de); } if (de.equals(s("ultimo", ""))) poe(d, "ultimo", para); salva(); }

  static float[] numeros(JSONArray a) { float[] r = new float[a.length() * 4]; for (int i = 0; i < a.length(); i++) for (int j = 0; j < 4; j++) r[i * 4 + j] = (float) a.optJSONArray(i).optDouble(j); return r; }

  void salva() { tela.removeCallbacks(grava); tela.postDelayed(grava, 500); }
  /** Ao sair da tela, sem esperar: o Android pode encerrar o app a qualquer momento. */
  void gravaJa() {
    tela.removeCallbacks(grava); byte[] b = d.toString().getBytes(StandardCharsets.UTF_8);
    mao.execute(() -> { FileOutputStream o = null; try { o = arquivo.startWrite(); o.write(b); arquivo.finishWrite(o); } catch (IOException e) { if (o != null) arquivo.failWrite(o); android.util.Log.w("Zum", "estado", e); } });
  }
}
