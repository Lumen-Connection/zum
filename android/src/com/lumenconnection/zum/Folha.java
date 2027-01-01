package com.lumenconnection.zum;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.animation.PathInterpolator;

/**
 * A página do quadrinho, desenhada pela GPU numa superfície só dela, atrás dos botões.
 * Tudo aqui roda na linha "folha": a animação não espera a página web nem a tela principal.
 */
class Folha extends SurfaceView implements SurfaceHolder.Callback2, Choreographer.FrameCallback {
  private static final long TEMPO = 420_000_000L;
  private final PathInterpolator curva = new PathInterpolator(.3f, .7f, .2f, 1);
  private final Paint tinta = new Paint(Paint.FILTER_BITMAP_FLAG), sombra = new Paint();
  private Temas.Fundo luz;
  private final HandlerThread linha = new HandlerThread("folha", android.os.Process.THREAD_PRIORITY_DISPLAY);
  private final Handler mao;
  private final float animacao;
  // Escala, deslocamento (2) e o quadro da vez em pixels da página (esquerda, topo, direita, base).
  private final float[] de = new float[7], ate = new float[7], ja = new float[7];
  private final RectF palco = new RectF();
  private Bitmap mapa; private int w, h; private long inicio; private boolean viva, marcado, anda;

  Folha(Context c) {
    super(c); setVisibility(INVISIBLE); getHolder().addCallback(this); linha.start(); mao = new Handler(linha.getLooper());
    animacao = android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1); // 0 = a pessoa desligou animações
  }
  void mostra(Bitmap b, RectF area, float[] alvo, boolean anima) {
    setVisibility(VISIBLE);
    mao.post(() -> {
      anda = anima && b == mapa && animacao > 0; mapa = b; palco.set(area); inicio = 0;
      System.arraycopy(ja, 0, de, 0, 7); System.arraycopy(alvo, 0, ate, 0, 7); if (!anda) System.arraycopy(alvo, 0, ja, 0, 7); marca();
    });
  }
  void some() { setVisibility(INVISIBLE); mao.post(() -> { mapa = null; anda = false; }); }
  void fecha() { linha.quitSafely(); }
  void tema(String css, float dens) { Temas.Fundo f = new Temas.Fundo(css, dens, false); mao.post(() -> { luz = f; pintaFundo(); marca(); }); }

  private void marca() { if (viva && !marcado) { marcado = true; Choreographer.getInstance().postFrameCallback(this); } }
  @Override public void doFrame(long t) {
    marcado = false; if (!viva) return;
    if (anda) {
      if (inicio == 0) inicio = t; float p = Math.min(1, (t - inicio) / (TEMPO * animacao)), f = curva.getInterpolation(p);
      for (int i = 0; i < 7; i++) ja[i] = de[i] + (ate[i] - de[i]) * f; if (p == 1) anda = false; else marca();
    }
    desenha();
  }
  private void desenha() {
    Canvas c = null;
    try {
      c = getHolder().getSurface().lockHardwareCanvas();
      if (luz != null) luz.draw(c); c.drawRect(0, 0, w, h, sombra); if (mapa == null) return;
      c.clipRect(palco); c.translate(palco.left + ja[1], palco.top + ja[2]); c.scale(ja[0], ja[0]); c.clipRect(ja[3], ja[4], ja[5], ja[6]);
      c.drawBitmap(mapa, 0, 0, tinta);
    } catch (IllegalStateException | IllegalArgumentException | Surface.OutOfResourcesException e) { android.util.Log.w("Zum", "folha", e);
    } finally { if (c != null) try { getHolder().getSurface().unlockCanvasAndPost(c); } catch (RuntimeException e) { android.util.Log.w("Zum", "folha", e); } }
  }
  /** A luz do tema, bem baixa, para o desenho mandar. */
  private void pintaFundo() {
    if (w == 0) return; if (luz != null) luz.setBounds(0, 0, w, h);
    sombra.setShader(new LinearGradient(0, 0, 0, h, SOMBRA, new float[]{0, .7f, 1}, Shader.TileMode.CLAMP));
  }
  static final int[] SOMBRA = {0xc708080c, 0xb808080c, 0x9008080c};

  @Override public void surfaceCreated(SurfaceHolder s) { }
  @Override public void surfaceChanged(SurfaceHolder s, int f, int l, int a) { espera(() -> { viva = true; w = l; h = a; pintaFundo(); desenha(); }); }
  @Override public void surfaceRedrawNeeded(SurfaceHolder s) { espera(() -> { if (viva) desenha(); }); }
  // O Android só pode tomar a superfície de volta depois que ninguém mais desenha nela.
  @Override public void surfaceDestroyed(SurfaceHolder s) { espera(() -> viva = false); }
  private void espera(Runnable r) {
    java.util.concurrent.CountDownLatch fim = new java.util.concurrent.CountDownLatch(1);
    if (!mao.post(() -> { try { r.run(); } finally { fim.countDown(); } })) return;
    try { fim.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
  }
}
