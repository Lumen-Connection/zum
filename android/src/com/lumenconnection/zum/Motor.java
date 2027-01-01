package com.lumenconnection.zum;

import android.graphics.Bitmap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Páginas abertas e prontas para desenhar. Abrir é do Android; achar quadros e balões é do motor em Rust (motor/). */
class Motor {
  static { System.loadLibrary("motor"); }
  private static native float[] quadros(Bitmap b);
  private static native byte[] balao(Bitmap b, float x, float y);

  static class Pagina { final Bitmap mapa; final float[] quadros; Pagina(Bitmap b) { mapa = b; quadros = Motor.quadros(b); } }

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
  String json(String id, int i) throws java.io.IOException {
    Pagina p = pagina(id, i); StringBuilder s = new StringBuilder("{\"w\":" + p.mapa.getWidth() + ",\"h\":" + p.mapa.getHeight() + ",\"q\":[");
    for (int k = 0; k < p.quadros.length; k++) s.append(k == 0 ? "" : ",").append(p.quadros[k]);
    return s.append("]}").toString();
  }
  /** Cabeçalho e pixels do balão, ou nada se não houver balão ali. */
  byte[] balao(String id, int i, float x, float y) throws java.io.IOException { byte[] b = balao(pagina(id, i).mapa, x, y); return b == null ? new byte[0] : b; }
  void solta() { synchronized (perto) { perto.clear(); } }
}
