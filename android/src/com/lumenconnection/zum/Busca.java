package com.lumenconnection.zum;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

/** A lupa da estante: acha pelo título, autor, nome do arquivo ou pasta, sem ligar para acento nem maiúscula. */
class Busca {
  static void abre(Tela t) {
    String[] pedido = {""};
    Painel a = t.painel(q -> {
      Pecas p = q.p; q.corpo.setMinimumHeight(t.altura()); // a altura não muda com o número de achados
      EditText c = new EditText(t); p.letra(c, 16, 400); c.setTextColor(p.k.ink); c.setHintTextColor(p.k.ink2); c.setHint("Título, autor ou pasta"); c.setText(pedido[0]); c.setSelection(pedido[0].length()); c.setSingleLine(); c.setBackground(null); c.setPadding(p.px(18), 0, p.px(8), 0); c.setMinimumHeight(p.px(48)); c.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); c.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
      ImageButton x = p.icone(R.drawable.i_fecha, "Limpar a busca"); x.setOnClickListener(v -> c.setText("")); LinearLayout campo = new LinearLayout(t); campo.setGravity(Gravity.CENTER_VERTICAL); campo.setBackground(Pecas.forma(p.k.toque, p.px(24))); campo.addView(c, new LinearLayout.LayoutParams(0, -2, 1)); campo.addView(x, p.px(48), p.px(48));
      TextView conta = p.texto("", 14, 400, p.k.ink2); conta.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); ListView l = new ListView(t); Pecas.lista(l); Achados ad = new Achados(t, p); l.setAdapter(ad);
      q.corpo.addView(p.titulo("Procurar na estante")); q.corpo.addView(campo, p.larg(16, 12)); q.corpo.addView(conta, p.larg(0, 8)); q.corpo.addView(l, new LinearLayout.LayoutParams(-1, 0, 1)); q.miolo = q.corpo;
      Runnable filtra = () -> { ad.ls = acha(t, pedido[0]); ad.notifyDataSetChanged(); int n = ad.ls.size(); conta.setText(n == 0 ? "Nada com esse nome neste celular." : n == 1 ? "1 arquivo" : n + " arquivos"); x.setVisibility(pedido[0].isEmpty() ? View.INVISIBLE : View.VISIBLE); }; filtra.run();
      c.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int i, int n, int d) { } @Override public void onTextChanged(CharSequence s, int i, int n, int d) { } @Override public void afterTextChanged(Editable s) { pedido[0] = s.toString(); filtra.run(); l.setSelection(0); } });
      c.setOnEditorActionListener((v, i, e) -> { teclado(t, c, false); return true; }); l.setOnScrollListener(new AbsListView.OnScrollListener() { @Override public void onScroll(AbsListView v, int i, int n, int d) { } @Override public void onScrollStateChanged(AbsListView v, int s) { if (s == SCROLL_STATE_TOUCH_SCROLL) teclado(t, c, false); } });
      c.requestFocus(); c.postDelayed(() -> { if (c.isAttachedToWindow()) teclado(t, c, true); }, 250);
    });
    a.aoFechar = () -> teclado(t, a, false);
  }
  private static void teclado(Tela t, View v, boolean on) { InputMethodManager m = (InputMethodManager) t.getSystemService(Context.INPUT_METHOD_SERVICE); if (on) m.showSoftInput(v, 0); else m.hideSoftInputFromWindow(t.raiz.getWindowToken(), 0); }

  /** Cada palavra pedida precisa aparecer, em qualquer ordem. Quem começa pelo que foi digitado vem antes. */
  static List<Obra> acha(Tela t, String pedido) {
    String alvo = limpa(pedido); String[] ps = alvo.split(" "); List<Obra> antes = new ArrayList<>(), depois = new ArrayList<>(); boolean ex = t.estado.n("exemplos", 1) == 1;
    for (Obra o : t.obras) {
      if (t.estado.oculto(o.id) || o.exemplo && !ex) continue; org.json.JSONObject d = t.estado.dados(o.id); String tit = limpa(o.titulo), tudo = tit + " " + limpa(o.arq) + " " + limpa(o.pasta) + " " + limpa(d == null ? "" : d.optString("autor")); boolean sim = true; for (String x : ps) sim &= tudo.contains(x);
      if (sim) (tit.startsWith(alvo) ? antes : depois).add(o);
    }
    antes.addAll(depois); return antes;
  }
  private static String limpa(String s) { return Series.sem(s).replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); }

  private static class Achados extends BaseAdapter {
    private final Tela t; private final Pecas p; List<Obra> ls = new ArrayList<>(); Achados(Tela t, Pecas p) { this.t = t; this.p = p; }
    @Override public int getCount() { return ls.size(); }
    @Override public Object getItem(int i) { return ls.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public View getView(int i, View v, ViewGroup g) {
      Obra o = ls.get(i); LinearLayout l = (LinearLayout) v;
      if (l == null) {
        l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(p.px(4), p.px(6), p.px(8), p.px(6)); l.setBackground(p.toca(null, p.px(14))); l.addView(new Miniaturas.Quadro(t, p.px(8), 2 / 3f, p.k.toque), p.px(44), -2);
        TextView a = p.texto("", 16, 600, p.k.ink), b = p.texto("", 14, 400, p.k.ink2); Pecas.corta(a, 2); Pecas.corta(b, 1); LinearLayout m = p.pilha(a); m.addView(b, p.larg(3, 0)); LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, -2, 1); ml.leftMargin = p.px(14); l.addView(m, ml);
      }
      LinearLayout m = (LinearLayout) l.getChildAt(1); int pct = t.estado.pct(o); String s = o.resumo() + (pct > 0 ? ", " + pct + "% lido" : ""); t.minis.poe((Miniaturas.Quadro) l.getChildAt(0), o); ((TextView) m.getChildAt(0)).setText(o.titulo); ((TextView) m.getChildAt(1)).setText(s); l.setContentDescription(o.titulo + ", " + s);
      l.setOnClickListener(x -> { teclado(t, x, false); t.abre(o); }); return l;
    }
  }
}
