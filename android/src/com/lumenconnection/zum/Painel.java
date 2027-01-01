package com.lumenconnection.zum;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.function.Consumer;

/** Folha que sobe de baixo, por cima da estante ou da leitura. Toque fora ou o botão voltar fecha. */
class Painel extends FrameLayout {
  private final Tela t; private final Consumer<Painel> enche; private final FrameLayout carta; Runnable aoFechar; private boolean fechando;
  LinearLayout corpo; Pecas p; View miolo;

  /** `enche` monta o conteúdo em `corpo`; roda de novo quando o tema muda. */
  Painel(Tela t, Consumer<Painel> enche) {
    super(t); this.t = t; this.enche = enche; setBackgroundColor(0x59000000); setOnClickListener(v -> fecha()); setContentDescription("Fechar"); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    carta = new FrameLayout(t) { @Override protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(h) * .9f), MeasureSpec.AT_MOST)); } };
    carta.setClickable(true); carta.setClipToOutline(true); carta.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p.px(32)); } });
    refaz(); addView(carta); mede();
  }
  private void mede() {
    int m = p.px(8), larg = Math.min(t.largura() - m * 2, p.px(520)); LayoutParams l = new LayoutParams(larg, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); l.bottomMargin = m; carta.setLayoutParams(l);
  }
  void refaz() {
    p = new Pecas(t, t.cores); int y = miolo instanceof ScrollView ? miolo.getScrollY() : 0; corpo = new LinearLayout(t); corpo.setOrientation(LinearLayout.VERTICAL); corpo.setPadding(p.px(20), p.px(24), p.px(20), p.px(20)); miolo = null; enche.accept(this);
    if (miolo == null) { ScrollView s = new ScrollView(t); Pecas.semBarra(s); s.addView(corpo); miolo = s; s.post(() -> s.scrollTo(0, y)); }
    carta.removeAllViews(); carta.addView(miolo); boolean solido = t.estado.n("vidro", 0) == 1 || t.lendo(); carta.setBackground(new Vidro(carta, solido ? null : t.atras(), solido ? t.cores.solido | 0xff000000 : t.cores.painel, p.px(32), t.cores)); if (carta.getParent() != null) mede();
  }
  void abre() { carta.setAlpha(0); carta.setTranslationY(p.px(48)); carta.animate().alpha(1).translationY(0).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()); }
  void fecha() {
    if (fechando) return; fechando = true; t.saiu(this); if (aoFechar != null) aoFechar.run();
    animate().alpha(0).setDuration(130).withEndAction(() -> { if (getParent() != null) ((android.view.ViewGroup) getParent()).removeView(this); });
  }
}
