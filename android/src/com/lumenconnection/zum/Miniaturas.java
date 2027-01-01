package com.lumenconnection.zum;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.View;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Capas da estante: abertas fora da tela principal, no tamanho certo, e guardadas na memória da placa de vídeo. */
class Miniaturas {
  private final Acervo acervo; private final Estado estado; private final Context ctx;
  private final ExecutorService maos = Executors.newFixedThreadPool(2);
  private final LruCache<String, Bitmap> perto = new LruCache<String, Bitmap>(28 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getWidth() * b.getHeight() * 4; } };
  Miniaturas(Context c, Acervo a, Estado e) { ctx = c; acervo = a; estado = e; }

  private String chave(Obra o) { JSONObject d = estado.dados(o.id); return o.id + "?" + (d == null ? "" : d.optString("v")); }
  void esquece(Obra o) { perto.remove(chave(o)); }
  void solta() { perto.evictAll(); }

  /** Imagem com cantos redondos que se carrega quando aparece. */
  static class Quadro extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), vazio = new Paint(Paint.ANTI_ALIAS_FLAG); private final float raio, forma; private Bitmap b; private Runnable pede; String de; boolean noTopo = true;
    Quadro(Context c, float raio, float forma, int cor) { super(c); this.raio = raio; this.forma = forma; vazio.setColor(cor); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    void cor(int c) { vazio.setColor(c); }
    void poe(Bitmap m) { b = m; encaixa(); invalidate(); }
    void espera(Runnable r) { pede = r; b = null; p.setShader(null); invalidate(); }
    @Override protected void onMeasure(int w, int h) { int l = MeasureSpec.getSize(w); setMeasuredDimension(l, forma > 0 ? Math.round(l / forma) : MeasureSpec.getSize(h)); }
    @Override protected void onSizeChanged(int w, int h, int a, int d) { encaixa(); }
    private void encaixa() {
      if (b == null || getWidth() == 0) return; BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max((float) getWidth() / b.getWidth(), (float) getHeight() / b.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((getWidth() - b.getWidth() * k) / 2, noTopo ? 0 : (getHeight() - b.getHeight() * k) / 2); s.setLocalMatrix(m); p.setShader(s);
    }
    @Override protected void onDraw(Canvas c) { if (pede != null) { Runnable r = pede; pede = null; post(r); } c.drawRoundRect(0, 0, getWidth(), getHeight(), raio, raio, b == null ? vazio : p); }
  }

  void poe(Quadro v, Obra o) {
    String k = chave(o); if (k.equals(v.de) && v.b != null) return; v.de = k; Bitmap b = perto.get(k); if (b != null) { v.pede = null; v.poe(b); return; }
    v.espera(() -> maos.execute(() -> {
      if (!k.equals(v.de)) return; // a linha já rolou para fora
      Bitmap n = perto.get(k); if (n == null) { try { n = abre(Acervo.tudo(acervo.capa(o.id)), 480); } catch (Exception | OutOfMemoryError e) { } if (n == null) n = naPlaca(escrita(ctx, o.titulo)); perto.put(k, n); }
      Bitmap m = n; v.post(() -> { if (k.equals(v.de)) v.poe(m); });
    }));
  }
  /** Abre com a largura perto de `larg`, direto na memória da placa de vídeo. */
  static Bitmap abre(byte[] b, int larg) {
    BitmapFactory.Options q = new BitmapFactory.Options(); q.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, q); if (q.outWidth <= 0) return null;
    q.inJustDecodeBounds = false; q.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, q.outWidth / larg))); return naPlaca(BitmapFactory.decodeByteArray(b, 0, b.length, q));
  }
  static Bitmap naPlaca(Bitmap b) { if (b == null) return null; Bitmap h = b.copy(Bitmap.Config.HARDWARE, false); if (h == null) return b; b.recycle(); return h; }
  /** Capa para quem não tem: o título escrito sobre uma cor só dele. */
  static Bitmap escrita(Context c, String t) {
    Bitmap b = Bitmap.createBitmap(480, 720, Bitmap.Config.ARGB_8888); int s = 7; for (int i = 0; i < t.length(); i++) s = (s * 31 + t.charAt(i)) % 360; b.eraseColor(Color.HSVToColor(new float[]{s, .55f, .386f}));
    android.text.TextPaint p = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); p.setColor(Color.WHITE); p.setTextSize(44); p.setTypeface(Pecas.peso(c, 600)); android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain(t, 0, t.length(), p, 400).setMaxLines(9).setEllipsize(android.text.TextUtils.TruncateAt.END).build();
    Canvas g = new Canvas(b); g.translate(40, 180); l.draw(g); return b;
  }
}
