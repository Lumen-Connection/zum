package com.lumenconnection.zum;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.function.IntConsumer;

/** As peças da tela, todas nas cores do tema: texto, botão, chave de opções, barra de arrastar. */
class Pecas {
  private static final Typeface[] PESOS = new Typeface[10];
  final Context c; final Temas.Cores k; final float dens;
  Pecas(Context c, Temas.Cores k) { this.c = c; this.k = k; dens = c.getResources().getDisplayMetrics().density; }

  static Typeface peso(Context c, int w) { int i = w / 100; if (PESOS[i] == null) PESOS[i] = new Typeface.Builder(c.getAssets(), "lexend.ttf").setFontVariationSettings("'wght' " + w).build(); return PESOS[i]; }
  int px(float dp) { return Math.round(dp * dens); }
  /** Acompanha a letra do sistema, até 30% maior, que é o que o desenho aguenta. */
  void letra(TextView t, float sp, int peso) { t.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp * dens * Math.min(1.3f, c.getResources().getConfiguration().fontScale)); t.setTypeface(peso(c, peso)); t.setIncludeFontPadding(false); }

  TextView texto(CharSequence s, float sp, int peso, int cor) { TextView t = new TextView(c); t.setText(s); letra(t, sp, peso); t.setTextColor(cor); t.setLineSpacing(0, sp >= 20 ? 1.05f : 1.2f); return t; }
  TextView titulo(CharSequence s) { TextView t = texto(s, 20, 600, k.ink); t.setLetterSpacing(-.01f); if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }

  static GradientDrawable forma(int cor, float raio) { GradientDrawable d = new GradientDrawable(); d.setColor(cor); d.setCornerRadius(raio); return d; }
  Drawable toca(Drawable d, float raio) { return new RippleDrawable(ColorStateList.valueOf(k.claro ? 0x22000000 : 0x33ffffff), d, forma(Color.WHITE, raio)); }

  Button botao(CharSequence s, boolean pri) { Button b = new Button(c); b.setText(s); veste(b, pri); return b; }
  void veste(Button b, boolean pri) {
    letra(b, 16, 600); b.setAllCaps(false); b.setStateListAnimator(null); b.setMinHeight(px(48)); b.setMinimumHeight(px(48)); b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(px(20), px(8), px(20), px(8)); b.setGravity(Gravity.CENTER);
    b.setTextColor(pri ? k.sobre : k.ink); b.setBackground(toca(forma(pri ? k.acc : k.toque, px(24)), px(24)));
  }
  static void liga(View b, boolean on) { b.setEnabled(on); b.setAlpha(on ? 1 : .4f); }
  ImageButton icone(int res, String nome) { ImageButton b = new ImageButton(c); b.setImageResource(res); b.setImageTintList(ColorStateList.valueOf(k.ink)); b.setScaleType(ImageView.ScaleType.CENTER); b.setPadding(0, 0, 0, 0); b.setContentDescription(nome); b.setBackground(toca(null, px(24))); return b; }

  LinearLayout pilha(View... vs) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); for (View v : vs) l.addView(v, larg()); return l; }
  static LinearLayout.LayoutParams larg() { return new LinearLayout.LayoutParams(-1, -2); }
  LinearLayout.LayoutParams larg(float cima, float baixo) { LinearLayout.LayoutParams p = larg(); p.topMargin = px(cima); p.bottomMargin = px(baixo); return p; }
  /** Lado a lado, todos da mesma largura. */
  LinearLayout dupla(View... vs) { LinearLayout l = new LinearLayout(c); for (int i = 0; i < vs.length; i++) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); if (i > 0) p.leftMargin = px(8); l.addView(vs[i], p); } return l; }

  /** Chave de opções: uma fica acesa. Cada opção é {texto, valor}. */
  LinearLayout chave(int valor, IntConsumer muda, Object[]... ops) {
    LinearLayout l = new LinearLayout(c); l.setBackground(forma(k.toque, px(24))); l.setPadding(px(4), px(4), px(4), px(4));
    for (Object[] o : ops) {
      Button b = botao((String) o[0], false); int v = (int) o[1]; b.setMinHeight(px(44)); b.setMinimumHeight(px(44)); b.setPadding(px(8), px(4), px(8), px(4)); b.setTag(v);
      b.setOnClickListener(x -> { if (x.isSelected()) return; acende(l, v); muda.accept(v); }); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); if (l.getChildCount() > 0) p.leftMargin = px(4); l.addView(b, p);
    }
    acende(l, valor); return l;
  }
  void acende(ViewGroup l, int v) {
    for (int i = 0; i < l.getChildCount(); i++) { Button b = (Button) l.getChildAt(i); boolean on = b.getTag().equals(v); b.setSelected(on); letra(b, 14, on ? 600 : 400); b.setTextColor(on ? k.sobre : k.ink); b.setBackground(toca(on ? forma(k.acc, px(20)) : null, px(20))); }
  }
  SeekBar barra(int max, int valor, String nome, IntConsumer anda, IntConsumer solta) {
    SeekBar s = new SeekBar(c); s.setMax(max); s.setProgress(valor); s.setContentDescription(nome); s.setMinimumHeight(px(44)); s.setPadding(px(14), px(10), px(14), px(10)); s.setSplitTrack(false);
    s.setProgressTintList(ColorStateList.valueOf(k.acc)); s.setThumbTintList(ColorStateList.valueOf(k.acc)); s.setProgressBackgroundTintList(ColorStateList.valueOf(k.ink));
    s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      boolean dedo;
      @Override public void onProgressChanged(SeekBar b, int v, boolean eu) { if (!eu) return; anda.accept(v); if (!dedo) solta.accept(v); } // teclado e leitor de tela não "soltam"
      @Override public void onStartTrackingTouch(SeekBar b) { dedo = true; }
      @Override public void onStopTrackingTouch(SeekBar b) { dedo = false; solta.accept(b.getProgress()); }
    });
    return s;
  }
  static void corta(TextView t, int linhas) { t.setMaxLines(linhas); t.setEllipsize(TextUtils.TruncateAt.END); }
  static void semBarra(ScrollView s) { s.setVerticalScrollBarEnabled(false); s.setOverScrollMode(View.OVER_SCROLL_NEVER); }
  static void lista(ListView l) { l.setDivider(null); l.setSelector(new ColorDrawable(0)); l.setCacheColorHint(0); l.setVerticalScrollBarEnabled(false); l.setItemsCanFocus(true); l.setOverScrollMode(View.OVER_SCROLL_NEVER); }
}
