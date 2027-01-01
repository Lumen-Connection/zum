package com.lumenconnection.zum;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

/** O vidro: desfoca o que passa atrás e tem um fio de luz na borda de cima. Antes do Android 12 fica só a cor translúcida. */
class Vidro extends Drawable {
  /** O que fica atrás do vidro. Guarda o próprio desenho para o vidro repetir desfocado, tudo na GPU. */
  static class Atras extends FrameLayout {
    Object no;
    Atras(android.content.Context c) { super(c); if (Build.VERSION.SDK_INT >= 31) no = new RenderNode("atras"); setWillNotDraw(true); }
    @Override protected void dispatchDraw(Canvas c) {
      if (Build.VERSION.SDK_INT < 31 || !c.isHardwareAccelerated()) { super.dispatchDraw(c); return; }
      RenderNode n = (RenderNode) no; n.setPosition(0, 0, getWidth(), getHeight()); Canvas r = n.beginRecording(); try { super.dispatchDraw(r); } finally { n.endRecording(); } c.drawRenderNode(n);
    }
  }
  /** Fatia de uma folha translúcida que continua na linha de cima ou na de baixo: só arredonda e risca onde a folha acaba. */
  static class Fatia extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), b = new Paint(Paint.ANTI_ALIAS_FLAG); private final float cima, baixo, d; private final int luz, fio; private final Path f = new Path();
    Fatia(Temas.Cores c, float cima, float baixo, float dens) { this.cima = cima; this.baixo = baixo; d = dens; luz = c.luz; fio = c.fio; p.setColor(c.pele); b.setStyle(Paint.Style.STROKE); b.setStrokeWidth(dens); }
    @Override protected void onBoundsChange(Rect r) {
      float m = d / 2, s = cima > 0 ? r.top + m : r.top - 2 * d, i = baixo > 0 ? r.bottom - m : r.bottom + 2 * d; f.reset(); f.addRoundRect(r.left + m, s, r.right - m, i, new float[]{cima, cima, cima, cima, baixo, baixo, baixo, baixo}, Path.Direction.CW);
      b.setShader(cima > 0 ? new LinearGradient(0, r.top, 0, r.top + cima, luz, fio, Shader.TileMode.CLAMP) : null); if (cima == 0) b.setColor(fio);
    }
    @Override public void draw(Canvas c) { c.save(); c.clipRect(getBounds()); c.drawPath(f, p); c.drawPath(f, b); c.restore(); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter x) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
  }
  private final View dono; private final Atras atras; private final int cor; private final float raio, dens;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), borda = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int luz, fio; private final RectF r = new RectF(); private final Path forma = new Path(); private Object no;

  Vidro(View dono, Atras atras, int cor, float raio, Temas.Cores c) {
    this.dono = dono; this.atras = Build.VERSION.SDK_INT >= 31 ? atras : null; this.raio = raio; dens = dono.getResources().getDisplayMetrics().density; luz = c.luz; fio = c.fio;
    // sem desfoque, a cor precisa ser mais fechada para o texto de trás não atrapalhar
    this.cor = this.atras == null && Color.alpha(cor) < 235 ? Temas.alfa(cor, .92f) : cor; borda.setStyle(Paint.Style.STROKE); borda.setStrokeWidth(dens);
  }
  @Override protected void onBoundsChange(Rect b) {
    r.set(b); forma.reset(); forma.addRoundRect(r, raio, raio, Path.Direction.CW); borda.setShader(new LinearGradient(0, b.top, 0, b.top + Math.max(1, raio), luz, fio, Shader.TileMode.CLAMP)); p.setColor(cor);
  }
  @Override public void draw(Canvas c) {
    if (Build.VERSION.SDK_INT >= 31 && atras != null && c.isHardwareAccelerated() && atras.getWidth() > 0) desfoca(c);
    c.drawRoundRect(r, raio, raio, p); float m = dens / 2; c.drawRoundRect(r.left + m, r.top + m, r.right - m, r.bottom - m, raio - m, raio - m, borda);
  }
  @android.annotation.TargetApi(31)
  private void desfoca(Canvas c) {
    RenderNode n = (RenderNode) no;
    if (n == null) {
      no = n = new RenderNode("vidro"); ColorMatrix s = new ColorMatrix(); s.setSaturation(1.5f);
      n.setRenderEffect(RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(s), RenderEffect.createBlurEffect(18 * dens, 18 * dens, Shader.TileMode.CLAMP)));
    }
    int[] a = new int[2], b = new int[2]; dono.getLocationInWindow(a); atras.getLocationInWindow(b); int w = Math.round(r.width()), h = Math.round(r.height());
    n.setPosition(0, 0, w, h); Canvas g = n.beginRecording(); g.translate(b[0] - a[0], b[1] - a[1]); g.drawRenderNode((RenderNode) atras.no); n.endRecording();
    c.save(); c.clipPath(forma); c.drawRenderNode(n); c.restore();
  }
  @Override public void setAlpha(int a) { }
  @Override public void setColorFilter(ColorFilter f) { }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
