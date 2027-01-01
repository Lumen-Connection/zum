package com.lumenconnection.zum;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** Separa o PDF que é HQ, mangá ou livro do que é conta, contrato ou apostila. Olha algumas páginas de cada um, uma vez só, e nada sai do celular. */
class Filtro {
  static final int NOVO = 0, HQ = 1, LIVRO = 2, TEXTO = 3, IMAGEM = 4;
  /** Só vale para PDF de texto: "Um contrato com Deus" é HQ, e quadrinho se reconhece pelos quadros. */
  private static final Pattern PAPEL = Pattern.compile("\\b(boletos?|faturas?|recibos?|contratos?|comprovantes?|extratos?|holerites?|contracheques?|curriculos?|curriculum|cv|nfe?|nfse?|danfe|nota fiscal|orcamentos?|propostas?|relatorios?|procuracao|certidao|certificados?|declaracao|laudos?|exames?|editais|edital|apolices?|manual|invoice|receipt|statement|resume|report)\\b");
  private final Tela t; private final SharedPreferences classes; private volatile boolean fim; volatile int faltam; private int vez;
  private final ExecutorService mao = Executors.newSingleThreadExecutor(r -> { Thread h = new Thread(r, "filtro"); h.setPriority(Thread.MIN_PRIORITY); return h; });

  Filtro(Tela t) { this.t = t; classes = t.getSharedPreferences("classes1", Context.MODE_PRIVATE); }
  int classe(Obra o) { return o.pdf ? classes.getInt(o.id, NOVO) : o.epub ? LIVRO : HQ; }
  /** Vai para a estante? A escolha da pessoa vale mais que a análise. */
  boolean leitura(Obra o) {
    if (!o.pdf) return true; int v = t.estado.leitura(o.id); if (v >= 0) return v == 1;
    int c = classe(o); return o.meu || c == HQ || c == LIVRO || o.n >= 32 && t.estado.comecou(o.id);
  }
  boolean quadrinho(Obra o) { int c = classe(o); return c == HQ || c == IMAGEM; }

  /** Analisa os que faltam, um por vez, e para enquanto a pessoa lê. */
  void ronda() {
    List<Obra> falta = new ArrayList<>(); for (Obra o : t.obras) if (o.pdf && classe(o) == NOVO) falta.add(o);
    int eu = ++vez; faltam = falta.size(); if (falta.isEmpty()) return;
    mao.execute(() -> {
      long mostrou = System.currentTimeMillis();
      for (Obra o : falta) {
        while (!fim && t.lendo()) try { Thread.sleep(500); } catch (InterruptedException e) { return; }
        if (fim || eu != vez) return;
        try { int c = classe(o); if (c == NOVO) { c = analisa(o); classes.edit().putInt(o.id, c).apply(); } } catch (OutOfMemoryError e) { android.util.Log.w("Zum", "filtro", e); }
        faltam--; if (System.currentTimeMillis() - mostrou > 1500) { mostrou = System.currentTimeMillis(); mostra(); }
      }
      faltam = 0; mostra();
    });
  }
  private void mostra() { t.runOnUiThread(() -> { if (!fim && !t.lendo()) t.estante.refaz(); }); }
  void fecha() { fim = true; mao.shutdownNow(); }

  private int analisa(Obra o) {
    int foi = 0, texto = 0, quadros = 0, cheias = 0, deitadas = 0, folhas = 0;
    try (PdfRenderer p = t.acervo.pdf(o.id)) {
      TreeSet<Integer> quais = new TreeSet<>(); int n = p.getPageCount(); if (n <= 4) for (int i = 0; i < n; i++) quais.add(i); else for (float f : new float[]{.15f, .3f, .5f, .7f, .85f}) quais.add((int) (n * f));
      for (int i : quais) {
        if (fim) return NOVO;
        try {
          try (PdfRenderer.Page g = p.openPage(i)) { int w = g.getWidth(), h = g.getHeight(); if (w > h) deitadas++; if (perto(w, 595) && perto(h, 842) || perto(w, 612) && perto(h, 792)) folhas++; }
          Bitmap b = Acervo.desenha(p, i, 2400); foi++;
          try { if (Motor.deTexto(b)) texto++; else { if (Motor.quantos(b) >= 2) quadros++; if (cheia(b)) cheias++; } } finally { b.recycle(); }
        } catch (RuntimeException e) { android.util.Log.w("Zum", "filtro " + i, e); }
      }
    } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("Zum", "filtro", e); }
    return decide(o.arq, o.n, foi, texto, quadros, cheias, deitadas, folhas);
  }
  private static boolean perto(int a, int b) { return Math.abs(a - b) <= 3; }

  static int decide(String nome, int n, int foi, int texto, int quadros, int cheias, int deitadas, int folhas) {
    if (foi == 0) return IMAGEM;
    if (texto * 2 > foi) { // folha A4 ou carta é de impressora: só vira livro se for comprida
      if (PAPEL.matcher(simples(nome)).find()) return TEXTO; return n >= (folhas * 2 > foi ? 80 : 40) ? LIVRO : TEXTO;
    }
    if (deitadas * 2 > foi || cheias * 2 < foi - texto) return IMAGEM; // apresentação, formulário, folha quase em branco
    return quadros * 2 >= foi || n >= 16 ? HQ : IMAGEM; // mangá sangrado às vezes não tem calha
  }
  static String simples(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " "); }
  /** Quadrinho cobre a página de desenho. Formulário é quase todo papel. */
  private static boolean cheia(Bitmap b) {
    Bitmap m = Bitmap.createScaledBitmap(b, 256, 256, true); int[] c = new int[256 * 256]; m.getPixels(c, 0, 256, 0, 0, 256, 256); if (m != b) m.recycle(); int k = 0;
    for (int v : c) if (Color.red(v) * 3 + Color.green(v) * 6 + Color.blue(v) < 2200) k++;
    return k > c.length * .2;
  }
}
