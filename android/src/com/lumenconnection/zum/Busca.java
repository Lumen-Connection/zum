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
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Acha pelo título, autor, nome do arquivo ou pasta, sem ligar para acento nem maiúscula. Serve à lupa da estante, ao diário e às listas. */
class Busca {
  static void abre(Tela t) { abre(t, "Procurar na estante", false, null, (q, o) -> t.abre((Obra) o)); }
  /** `series` mostra a coleção inteira como um item só. Com `marcado`, a lista fica aberta e cada linha liga e desliga. `toca` recebe Obra ou Quadrinho. */
  static Painel abre(Tela t, String titulo, boolean series, Predicate<String> marcado, BiConsumer<Painel, Object> toca) {
    String[] pedido = {""};
    Painel a = t.painel(q -> {
      Pecas p = q.p; q.corpo.setMinimumHeight(t.altura()); // a altura não muda com o número de achados
      EditText c = new EditText(t); p.letra(c, 16, 400); c.setTextColor(p.k.ink); c.setHintTextColor(p.k.ink2); c.setHint("Título, autor ou pasta"); c.setText(pedido[0]); c.setSelection(pedido[0].length()); c.setSingleLine(); c.setBackground(null); c.setPadding(p.px(18), 0, p.px(8), 0); c.setMinimumHeight(p.px(48)); c.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); c.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
      ImageButton x = p.icone(R.drawable.i_fecha, "Limpar a busca"); x.setOnClickListener(v -> c.setText("")); LinearLayout campo = new LinearLayout(t); campo.setGravity(Gravity.CENTER_VERTICAL); campo.setBackground(Pecas.forma(p.k.toque, p.px(24))); campo.addView(c, new LinearLayout.LayoutParams(0, -2, 1)); campo.addView(x, p.px(48), p.px(48));
      TextView conta = p.texto("", 14, 400, p.k.ink2); conta.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); ListView l = new ListView(t); Pecas.lista(l); Achados ad = new Achados(t, q, marcado, toca); l.setAdapter(ad); Map<String, Diario.Quadrinho> todos = series ? t.diario.quadrinhos() : null;
      q.corpo.addView(p.titulo(titulo)); q.corpo.addView(campo, p.larg(16, 12)); q.corpo.addView(conta, p.larg(0, 8)); q.corpo.addView(l, new LinearLayout.LayoutParams(-1, 0, 1)); if (marcado != null) { Button ok = p.botao("Pronto", true); ok.setOnClickListener(v -> q.fecha()); q.corpo.addView(ok, p.larg(12, 0)); } q.miolo = q.corpo;
      Runnable filtra = () -> { ad.ls = series ? achaTudo(t, todos, pedido[0]) : new ArrayList<>(acha(t, pedido[0])); ad.notifyDataSetChanged(); int n = ad.ls.size(); conta.setText(n == 0 ? "Nada com esse nome neste celular." : series ? n == 1 ? "1 resultado" : n + " resultados" : n == 1 ? "1 arquivo" : n + " arquivos"); x.setVisibility(pedido[0].isEmpty() ? View.INVISIBLE : View.VISIBLE); }; filtra.run();
      c.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int i, int n, int d) { } @Override public void onTextChanged(CharSequence s, int i, int n, int d) { } @Override public void afterTextChanged(Editable s) { pedido[0] = s.toString(); filtra.run(); l.setSelection(0); } });
      c.setOnEditorActionListener((v, i, e) -> { teclado(t, c, false); return true; }); l.setOnScrollListener(new AbsListView.OnScrollListener() { @Override public void onScroll(AbsListView v, int i, int n, int d) { } @Override public void onScrollStateChanged(AbsListView v, int s) { if (s == SCROLL_STATE_TOUCH_SCROLL) teclado(t, c, false); } });
      c.requestFocus(); c.postDelayed(() -> { if (c.isAttachedToWindow()) teclado(t, c, true); }, 250);
    });
    a.aoFechar = () -> teclado(t, a, false); return a;
  }
  static void teclado(Tela t, View v, boolean on) { InputMethodManager m = (InputMethodManager) t.getSystemService(Context.INPUT_METHOD_SERVICE); if (on) m.showSoftInput(v, 0); else m.hideSoftInputFromWindow(t.raiz.getWindowToken(), 0); }

  /** Cada palavra pedida precisa aparecer, em qualquer ordem. Quem começa pelo que foi digitado vem antes. */
  static List<Obra> acha(Tela t, String pedido) {
    String alvo = limpa(pedido); String[] ps = alvo.split(" "); List<Obra> antes = new ArrayList<>(), depois = new ArrayList<>(); boolean ex = t.estado.n("exemplos", 1) == 1;
    for (Obra o : t.obras) {
      if (t.estado.oculto(o.id) || o.exemplo && !ex) continue; org.json.JSONObject d = t.estado.dados(o.id); String tit = limpa(o.titulo), tudo = tit + " " + limpa(o.arq) + " " + limpa(o.pasta) + " " + limpa(d == null ? "" : d.optString("autor")); boolean sim = true; for (String x : ps) sim &= tudo.contains(x);
      if (sim) (tit.startsWith(alvo) ? antes : depois).add(o);
    }
    antes.addAll(depois); return antes;
  }
  /** Coleções primeiro; as edições delas só aparecem quando a pessoa escreve algo. */
  private static List<Object> achaTudo(Tela t, Map<String, Diario.Quadrinho> todos, String pedido) {
    String[] ps = limpa(pedido).split(" "); List<Object> r = new ArrayList<>(), eds = new ArrayList<>();
    for (Diario.Quadrinho q : todos.values()) { boolean uma = q.eds.size() == 1; if (!uma && tem(limpa(q.nome()), ps)) r.add(q); if (uma || !limpa(pedido).isEmpty()) for (Obra o : q.eds) if (tem(limpa(o.titulo + " " + o.arq + " " + o.pasta), ps)) eds.add(o); }
    r.addAll(eds); return r;
  }
  private static boolean tem(String s, String[] ps) { for (String x : ps) if (!s.contains(x)) return false; return true; }
  private static String limpa(String s) { return Series.sem(s).replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); }

  private static class Achados extends BaseAdapter {
    private final Tela t; private final Painel q; private final Pecas p; private final Predicate<String> marcado; private final BiConsumer<Painel, Object> toca; List<Object> ls = new ArrayList<>(); Achados(Tela t, Painel q, Predicate<String> marcado, BiConsumer<Painel, Object> toca) { this.t = t; this.q = q; p = q.p; this.marcado = marcado; this.toca = toca; }
    @Override public int getCount() { return ls.size(); }
    @Override public Object getItem(int i) { return ls.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public View getView(int i, View v, ViewGroup g) {
      Object x = ls.get(i); Diario.Quadrinho s = x instanceof Diario.Quadrinho ? (Diario.Quadrinho) x : null; Obra o = s != null ? s.eds.get(0) : (Obra) x; LinearLayout l = (LinearLayout) v;
      if (l == null) {
        l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(p.px(4), p.px(6), p.px(8), p.px(6)); l.setBackground(p.toca(null, p.px(14))); l.addView(new Miniaturas.Quadro(t, p.px(8), 2 / 3f, p.k.toque), p.px(44), -2);
        TextView a = p.texto("", 16, 600, p.k.ink), b = p.texto("", 14, 400, p.k.ink2); Pecas.corta(a, 2); Pecas.corta(b, 1); LinearLayout m = p.pilha(a); m.addView(b, p.larg(3, 0)); LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, -2, 1); ml.leftMargin = p.px(14); l.addView(m, ml); if (marcado != null) { ImageView c = new ImageView(t); c.setScaleType(ImageView.ScaleType.CENTER); l.addView(c, p.px(40), p.px(40)); }
      }
      LinearLayout m = (LinearLayout) l.getChildAt(1); int pct = t.estado.pct(o); String nome = s != null ? s.nome() : o.titulo, sub = s != null ? s.eds.size() + " edições" : o.resumo() + (pct > 0 ? ", " + pct + "% lido" : ""); t.minis.poe((Miniaturas.Quadro) l.getChildAt(0), o); ((TextView) m.getChildAt(0)).setText(nome); ((TextView) m.getChildAt(1)).setText(sub); l.setContentDescription(nome + ", " + sub);
      if (marcado != null) { boolean on = marcado.test(s != null ? s.chave : Diario.so(o)); ImageView c = (ImageView) l.getChildAt(2); c.setImageResource(on ? R.drawable.i_certo : R.drawable.i_soma); c.setImageTintList(android.content.res.ColorStateList.valueOf(on ? p.k.sobre : p.k.ink)); c.setBackground(Pecas.forma(on ? p.k.acc : p.k.toque, p.px(20))); l.setContentDescription(nome + ", " + sub + (on ? ", na lista" : ", fora da lista")); }
      l.setOnClickListener(z -> { teclado(t, z, false); toca.accept(q, x); if (marcado != null) notifyDataSetChanged(); }); return l;
    }
  }
}
