package com.lumenconnection.zum;

import android.graphics.Bitmap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Páginas abertas e prontas para desenhar. Abrir é do Android; achar quadros, balões e texto é do motor em Rust (motor/). */
class Motor {
  static { System.loadLibrary("motor"); }
  private static native float[] quadros(Bitmap b);
  private static native float[] divide(Bitmap b);
  private static native byte[] balao(Bitmap b, float x, float y);

  /** Os mesmos quadros (x, y, largura, altura), na ordem de leitura. */
  static native float[] ordem(float[] quadros, boolean manga, float w, float h);
  private static native float angulo(Bitmap b);
  private static native float[] texto(Bitmap b);
  private static native boolean mascara(Bitmap b, int papel, Bitmap sai);
  /** Capítulo de EPUB: marcas, imagens e texto, separados pelo caractere zero. */
  static native String capitulo(byte[] xhtml);

  /** Página de livro: as palavras e parágrafos achados, e a tinta em um byte por pixel para pintar na cor do papel. */
  static class Impressa {
    final boolean texto; final int w, h; final float med; final float[] n; final Bitmap tinta; Bitmap cor;
    Impressa(Bitmap b) {
      float a = Motor.angulo(b);
      if (a != 0) { Bitmap r = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888); r.eraseColor(android.graphics.Color.WHITE); android.graphics.Canvas c = new android.graphics.Canvas(r); c.rotate(-a, b.getWidth() / 2f, b.getHeight() / 2f); c.drawBitmap(b, 0, 0, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)); b.recycle(); b = r; }
      n = Motor.texto(b); w = b.getWidth(); h = b.getHeight(); texto = n[0] == 1; med = n[2]; boolean letras = false, figuras = n.length <= 3;
      for (int i = 3; i < n.length;) { if (n[i] == 3) i++; else if (n[i] == 2) { figuras = true; i += 5; } else { letras = true; i += 6 + (int) n[i + 5] * 6; } }
      if (letras) { tinta = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8); Motor.mascara(b, (int) n[1], tinta); } else tinta = null;
      if (figuras) cor = b; else b.recycle(); // página só de texto não precisa das cores: um quarto da memória
    }
  }
  /** Para o filtro: a página parece de livro? Quantos quadros tem? */
  static boolean deTexto(Bitmap b) { return texto(b)[0] == 1; }
  static int quantos(Bitmap b) { return quadros(b).length / 4; }
  /** `quadros` é o que o motor propõe; `divididos`, para quem pediu quadro a quadro. Só diferem quando ele propôs a página inteira. */
  static class Pagina { final Bitmap mapa; final float[] quadros, divididos; Pagina(Bitmap b) { mapa = b; quadros = Motor.quadros(b); divididos = quadros.length > 4 ? quadros : Motor.divide(b); }
    /** O motor achou desenhos soltos e preferiu a página inteira. */
    boolean solta() { return !java.util.Arrays.equals(quadros, divididos); }
  }

  private final Acervo acervo;
  // A da tela, a próxima e a anterior.
  private final Map<String, Pagina> perto = new LinkedHashMap<String, Pagina>(8, .75f, true) {
    @Override protected boolean removeEldestEntry(Map.Entry<String, Pagina> e) { return size() > 3; }
  };
  Motor(Acervo a) { acervo = a; }

  Pagina pronta(String id, int i) { synchronized (perto) { return perto.get(id + "/" + i); } }
  /** Abre a página se for preciso. Uma de cada vez: duas páginas grandes abrindo juntas podem faltar memória. */
  synchronized Pagina pagina(String id, int i) throws java.io.IOException {
    Pagina p = pronta(id, i);
    if (p == null) {
      Bitmap b = acervo.mapa(id, i); b.setHasMipMap(true); p = new Pagina(b); b.prepareToDraw();
      synchronized (perto) { perto.put(id + "/" + i, p); }
    }
    return p;
  }
  static class Balao { float x, y, w, h; Bitmap mapa; }
  /** O balão sob o dedo, já recortado, ou nulo. Coordenadas na página. */
  Balao balao(Pagina p, float x, float y) {
    byte[] b = balao(p.mapa, x, y); if (b == null) return null;
    java.nio.ByteBuffer n = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN); Balao r = new Balao(); r.x = n.getFloat(); r.y = n.getFloat(); r.w = n.getFloat(); r.h = n.getFloat(); int l = (int) n.getFloat(), a = (int) n.getFloat();
    int[] c = new int[l * a]; for (int i = 0, k = 24; i < c.length; i++, k += 4) c[i] = (b[k + 3] & 255) << 24 | (b[k] & 255) << 16 | (b[k + 1] & 255) << 8 | b[k + 2] & 255;
    r.mapa = Bitmap.createBitmap(c, l, a, Bitmap.Config.ARGB_8888); return r;
  }
  private final Map<String, Impressa> livro = new LinkedHashMap<String, Impressa>(8, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Impressa> e) { return size() > 3; } };
  synchronized Impressa impressa(String id, int i) throws java.io.IOException { Impressa p = livro.get(id + "/" + i); if (p == null) livro.put(id + "/" + i, p = new Impressa(acervo.mapa(id, i))); return p; }
  void solta() { synchronized (perto) { perto.clear(); } synchronized (this) { livro.clear(); } }
}
