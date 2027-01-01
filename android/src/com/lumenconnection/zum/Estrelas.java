package com.lumenconnection.zum;

import android.graphics.*;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.function.IntConsumer;

/** Cinco estrelas. Parada, mostra nota ou média; com `muda`, toque ou arraste escolhe de meia em meia. */
class Estrelas extends View {
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path forma = new Path(); private final int cheia, vazia; private final float lado, passo; private final IntConsumer muda; private double valor; private int antes;

  Estrelas(Pecas k, float tam, IntConsumer muda) {
    super(k.c); this.muda = muda; cheia = k.k.acc; vazia = Temas.alfa(k.k.ink, .24f); lado = tam * k.dens; passo = muda == null ? lado * 1.14f : lado * 1.22f;
    for (int i = 0; i < 10; i++) { double a = Math.PI * i / 5 - Math.PI / 2, r = lado * (i % 2 == 0 ? .5 : .225); float x = (float) (lado / 2 + r * Math.cos(a)), y = (float) (lado * .53 + r * Math.sin(a)); if (i == 0) forma.moveTo(x, y); else forma.lineTo(x, y); } forma.close();
    p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(lado * .09f); p.setStyle(Paint.Style.FILL_AND_STROKE); if (muda != null) { setFocusable(true); setBackground(k.toca(null, k.px(24))); } else setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); poe(0);
  }
  /** Em estrelas, de 0 a 5. */
  void poe(double v) { valor = v; setContentDescription(v == 0 ? "Sem nota" : "Nota " + Diario.escreve(v) + " de 5"); invalidate(); }
  @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Math.round(passo * 5), Math.round(muda == null ? lado * 1.1f : Math.max(lado, 48 * getResources().getDisplayMetrics().density))); }
  @Override protected void onDraw(Canvas c) {
    float y = (getHeight() - lado) / 2, m = (passo - lado) / 2;
    for (int i = 0; i < 5; i++) { float f = (float) Math.max(0, Math.min(1, valor - i)); c.save(); c.translate(i * passo + m, y); if (f < 1) { p.setColor(vazia); c.save(); c.clipRect(lado * f, -lado, lado * 2, lado * 2); c.drawPath(forma, p); c.restore(); } if (f > 0) { p.setColor(cheia); c.clipRect(-lado, -lado, f == 1 ? lado * 2 : lado * f, lado * 2); c.drawPath(forma, p); } c.restore(); }
  }
  private void escolhe(int n) { n = Math.max(1, Math.min(10, n)); if (n == Math.round(valor * 2)) return; poe(n / 2.); muda.accept(n); }
  @Override public boolean performClick() { return super.performClick(); }
  @Override public boolean onTouchEvent(MotionEvent e) {
    if (muda == null) return false; int n = Math.max(1, Math.min(10, (int) Math.ceil(e.getX() / passo * 2)));
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: antes = (int) Math.round(valor * 2); poe(n / 2.); getParent().requestDisallowInterceptTouchEvent(true); return true;
      case MotionEvent.ACTION_MOVE: poe(n / 2.); return true;
      case MotionEvent.ACTION_UP: poe(n / 2.); if (n != antes) { muda.accept(n); performClick(); } return true;
      case MotionEvent.ACTION_CANCEL: poe(antes / 2.); return true;
      default: return true;
    }
  }
  @Override public boolean onKeyDown(int k, KeyEvent e) { if (muda != null && (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_LEFT)) { escolhe((int) Math.round(valor * 2) + (k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1)); return true; } return super.onKeyDown(k, e); }
  @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); if (muda == null) return; i.setClassName("android.widget.SeekBar"); i.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0, 5, (float) valor)); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD); }
  @Override public boolean performAccessibilityAction(int a, Bundle b) { if (muda != null && (a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || a == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) { escolhe((int) Math.round(valor * 2) + (a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1)); return true; } return super.performAccessibilityAction(a, b); }

  /** As estrelas de dar nota, com o número e o botão de tirar. `muda` recebe de 0 (tirou) a 10. */
  static LinearLayout campo(Pecas p, int nota, IntConsumer muda) {
    LinearLayout l = new LinearLayout(p.c); l.setGravity(Gravity.CENTER_VERTICAL); TextView v = p.texto("", 20, 700, p.k.ink); v.setGravity(Gravity.CENTER); v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); ImageButton x = p.icone(R.drawable.i_fecha, "Tirar a nota"); Estrelas[] e = {null};
    IntConsumer mostra = n -> { v.setText(n == 0 ? "" : Diario.escreve(n / 2.)); x.setVisibility(n == 0 ? INVISIBLE : VISIBLE); }; e[0] = new Estrelas(p, 32, n -> { mostra.accept(n); muda.accept(n); }); e[0].poe(nota / 2.); mostra.accept(nota); x.setOnClickListener(z -> { e[0].poe(0); mostra.accept(0); muda.accept(0); });
    l.addView(e[0], new LinearLayout.LayoutParams(-2, -2)); l.addView(v, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(x, p.px(48), p.px(48)); return l;
  }
}
