package com.lumenconnection.zum;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Supplier;
import org.json.JSONObject;

/** As abas ao lado da estante: diário, ranking e listas. Cada linha só é montada quando aparece. */
class Abas extends ListView {
  static final int ESTANTE = 0, DIARIO = 1, RANKING = 2, LISTAS = 3;
  private final Tela t; private Pecas p; private int aba; private List<Supplier<View>> ls = new ArrayList<>(); private final int[] onde = new int[4]; private final Linhas linhas = new Linhas();

  Abas(Tela t) { super(t); this.t = t; Pecas.lista(this); setClipToPadding(false); setVisibility(GONE); setAdapter(linhas); }
  void veste(Pecas p) { this.p = p; setPadding(0, 0, 0, p.px(100)); refaz(); }
  /** Tocar na aba que já está aberta volta ao topo. */
  void vai(int a) { boolean mesma = a == aba; if (!mesma) { onde[aba] = getFirstVisiblePosition(); aba = a; setVisibility(a == ESTANTE ? GONE : VISIBLE); refaz(); } if (a != ESTANTE) setSelection(mesma ? 0 : onde[a]); }

  void refaz() {
    if (aba == ESTANTE || p == null) return; ls = new ArrayList<>(); if (aba == DIARIO) diario(); else if (aba == RANKING) ranking(); else listas(); linhas.notifyDataSetChanged();
  }
  /** Nome da aba, uma frase e o que vier embaixo. */
  private void topo(String nome, String frase, View... mais) {
    LinearLayout c = p.pilha(p.texto(nome, 32, 700, p.k.ink)); ((TextView) c.getChildAt(0)).setLetterSpacing(-.03f); if (android.os.Build.VERSION.SDK_INT >= 28) c.getChildAt(0).setAccessibilityHeading(true); c.addView(p.texto(frase, 16, 400, p.k.ink2), p.larg(8, 0)); for (View v : mais) c.addView(v, p.larg(16, 0));
    int f = p.px(20) + Math.max(0, (t.largura() - p.px(1080)) / 2); c.setPadding(f, p.px(24), f, p.px(20)); ls.add(() -> { if (c.getParent() != null) ((ViewGroup) c.getParent()).removeView(c); return c; });
  }
  /** Uma folha de vidro com o título e as linhas dentro. */
  private void folha(String titulo, List<Supplier<View>> v) {
    if (titulo != null) ls.add(() -> Estante.naFolha(t, p, p.titulo(titulo), 28, 0, 24, 8)); for (int i = 0; i < v.size(); i++) { boolean prim = i == 0 && titulo == null; Supplier<View> x = v.get(i); ls.add(() -> Estante.naFolha(t, p, x.get(), prim ? 28 : 0, 0, prim ? 16 : 0, 0)); }
    ls.add(() -> { View f = Estante.naFolha(t, p, new View(t), 0, 28, 0, 0); ((FrameLayout) f).getChildAt(0).getLayoutParams().height = p.px(16); f.setPadding(0, 0, 0, p.px(12)); return f; });
  }
  private void vazio(String s, String acao, Runnable r, boolean pri) { ls.add(() -> { Button b = p.botao(acao, pri); b.setOnClickListener(v -> r.run()); LinearLayout c = p.pilha(p.texto(s, 16, 400, p.k.ink)); c.addView(b, p.larg(16, 0)); View f = Estante.naFolha(t, p, c, 28, 28, 24, 20); f.setPadding(0, 0, 0, p.px(12)); return f; }); }

  // ---- Diário ----
  private void diario() {
    Diario d = t.diario; Estado e = t.estado; List<JSONObject> todas = d.leituras(); int ano = LocalDate.now().getYear(), n = 0; for (JSONObject l : todas) if (Diario.dia(l).getYear() == ano) n++; boolean porDia = e.n("diarioPor", 0) == 0;
    Button b = p.botao("Registrar leitura", false); b.setOnClickListener(v -> t.fichas.registraQual()); View chave = p.chave(porDia ? 0 : 1, v -> { e.poe("diarioPor", v); refaz(); }, new Object[]{"Por data", 0}, new Object[]{"Por quadrinho", 1});
    String frase = todas.isEmpty() ? "As leituras que você termina ficam aqui." : n == 1 ? "1 leitura em " + ano + "." : n + " leituras em " + ano + "."; if (todas.isEmpty()) topo("Diário", frase); else topo("Diário", frase, b, chave);
    if (todas.isEmpty()) vazio("Ao chegar ao fim de um quadrinho, ele entra no diário sozinho. Você também pode registrar o que já leu.", "Registrar leitura", () -> t.fichas.registraQual(), true);
    else if (porDia) {
      Set<String> antes = new HashSet<>(), relidas = new HashSet<>(); for (int i = todas.size() - 1; i >= 0; i--) if (!antes.add(todas.get(i).optString("o"))) relidas.add(String.valueOf(i));
      String mes = null; List<Supplier<View>> v = new ArrayList<>();
      for (int i = 0; i < todas.size(); i++) {
        JSONObject l = todas.get(i); LocalDate q = Diario.dia(l); String m = q.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Diario.BR)); if (mes != null && !m.equals(mes)) { folha(maiuscula(mes), v); v = new ArrayList<>(); } mes = m; boolean re = relidas.contains(String.valueOf(i));
        v.add(() -> { Obra o = d.obra(l.optString("o")); Fila f = new Fila(t, p).lado(String.valueOf(q.getDayOfMonth()), q.getDayOfWeek().getDisplayName(TextStyle.SHORT, Diario.BR).replace(".", "")).capa(o, 48).texto(o.titulo, re ? "Releitura" : null).nota(l.optInt("nota") / 2.).trecho(l.optString("txt")); f.fala(Diario.porExtenso(q)); f.setOnClickListener(x -> t.fichas.leitura(l)); return f; });
      }
      folha(maiuscula(mes), v);
    } else {
      Map<String, List<JSONObject>> por = new LinkedHashMap<>(); for (JSONObject l : todas) por.computeIfAbsent(Diario.chave(d.obra(l.optString("o"))), k -> new ArrayList<>()).add(l); Map<String, Diario.Quadrinho> qs = d.quadrinhos(); List<Supplier<View>> v = new ArrayList<>();
      for (Map.Entry<String, List<JSONObject>> x : por.entrySet()) { Diario.Quadrinho q = qs.get(x.getKey()); int k = x.getValue().size(); JSONObject u = x.getValue().get(0); if (q != null) v.add(() -> { Fila f = new Fila(t, p).capa(d.obra(u.optString("o")), 56).texto(q.nome(), (k == 1 ? "1 leitura, " : k + " leituras, a última ") + Diario.porExtenso(Diario.dia(u))).nota(q.media).valor(q.media); f.setOnClickListener(z -> t.fichas.quadrinho(q.chave)); return f; }); }
      folha(null, v);
    }
    List<Obra> sem = d.semData(); if (sem.isEmpty()) return; List<Supplier<View>> v = new ArrayList<>(); for (Obra o : sem) v.add(() -> { Fila f = new Fila(t, p).capa(o, 48).texto(o.titulo, "Toque para dar nota e data").nota(d.nota(o.id) / 2.); f.setOnClickListener(x -> t.fichas.registra(o)); return f; }); folha("Terminados sem data", v);
  }
  static String maiuscula(String s) { return s.substring(0, 1).toUpperCase(Diario.BR) + s.substring(1); }

  // ---- Ranking ----
  private void ranking() {
    Diario d = t.diario; Estado e = t.estado; boolean eds = e.n("rankingPor", 0) == 1; List<Diario.Quadrinho> qs = new ArrayList<>();
    for (Diario.Quadrinho q : d.quadrinhos().values()) { if (!eds) { if (q.notas > 0) qs.add(q); } else for (Obra o : q.eds) if (d.nota(o.id) > 0) qs.add(d.acha(Diario.so(o), null)); }
    if (qs.isEmpty()) { topo("Ranking", "Do que você mais gostou ao que menos gostou."); vazio("Dê nota às edições e o ranking se monta sozinho. A nota de cada quadrinho é a média das edições dele.", "Avaliar uma edição", () -> t.fichas.avaliaQual(), true); return; }
    topo("Ranking", eds ? "As edições, pela nota que você deu." : "Os quadrinhos, pela média das edições.", p.chave(eds ? 1 : 0, v -> { e.poe("rankingPor", v); onde[RANKING] = 0; refaz(); }, new Object[]{"Quadrinhos", 0}, new Object[]{"Edições", 1}));
    qs.sort((a, b) -> { int c = Double.compare(b.media, a.media); return c != 0 ? c : a.notas != b.notas ? b.notas - a.notas : Acervo.natural(Series.sem(a.nome()), Series.sem(b.nome())); }); List<Supplier<View>> v = new ArrayList<>();
    for (int i = 0; i < qs.size(); i++) { Diario.Quadrinho q = qs.get(i); int n = i + 1; v.add(() -> { Fila f = new Fila(t, p).lado(String.valueOf(n), null).capa(q.eds.get(0), n == 1 ? 84 : n < 4 ? 64 : 48).texto(q.nome(), q.eds.size() == 1 ? q.eds.get(0).tipo : deNotas(q)).nota(q.media).valor(q.media); f.fala(n + "º lugar"); f.setOnClickListener(x -> t.fichas.abre(q)); return f; }); } folha(null, v);
  }
  static String deNotas(Diario.Quadrinho q) { return q.notas == q.eds.size() ? q.notas + " edições com nota" : q.notas + " de " + q.eds.size() + " edições com nota"; }

  // ---- Listas ----
  private void listas() {
    Diario d = t.diario; List<JSONObject> todas = d.listas(); Button b = p.botao("Nova lista", false); b.setOnClickListener(v -> t.fichas.nomeia(null, l -> t.fichas.lista(l)));
    if (todas.isEmpty()) { topo("Listas", "Junte quadrinhos do jeito que quiser."); vazio("Favoritos, os que faltam ler, os de um autor: você escolhe o nome, os quadrinhos e a ordem.", "Nova lista", b::performClick, true); return; }
    topo("Listas", todas.size() == 1 ? "1 lista sua." : todas.size() + " listas suas.", b); List<Supplier<View>> v = new ArrayList<>();
    for (JSONObject l : todas) v.add(() -> {
      List<Diario.Quadrinho> qs = d.daLista(l); LinearLayout f = new LinearLayout(t); f.setGravity(Gravity.CENTER_VERTICAL); f.setPadding(p.px(4), p.px(10), p.px(4), p.px(10)); f.setBackground(p.toca(null, p.px(14))); FrameLayout m = new FrameLayout(t); int w = p.px(56), vao = p.px(24);
      for (int i = Math.min(4, Math.max(1, qs.size())) - 1; i >= 0; i--) { Miniaturas.Quadro q = new Miniaturas.Quadro(t, p.px(8), 2 / 3f, p.k.toque); if (i < qs.size()) t.minis.poe(q, qs.get(i).eds.get(0)); FrameLayout.LayoutParams x = new FrameLayout.LayoutParams(w, -2); x.leftMargin = vao * i; m.addView(q, x); }
      f.addView(m, new LinearLayout.LayoutParams(w + vao * 3, -2)); TextView a = p.texto(l.optString("nome"), 16, 600, p.k.ink), c = p.texto(itens(qs.size()), 14, 400, p.k.ink2); Pecas.corta(a, 2); LinearLayout x = p.pilha(a); x.addView(c, p.larg(3, 0)); if (!l.optString("txt").isEmpty()) { TextView s = p.texto(l.optString("txt"), 14, 400, p.k.ink2); Pecas.corta(s, 2); x.addView(s, p.larg(3, 0)); }
      LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, -2, 1); xl.leftMargin = p.px(14); f.addView(x, xl); f.setOnClickListener(z -> t.fichas.lista(l)); f.setContentDescription(a.getText() + ", " + c.getText()); return f;
    });
    folha(null, v);
  }
  static String itens(int n) { return n == 0 ? "Vazia" : n == 1 ? "1 quadrinho" : n + " quadrinhos"; }

  private class Linhas extends BaseAdapter {
    @Override public int getCount() { return ls.size(); }
    @Override public Object getItem(int i) { return ls.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public boolean isEnabled(int i) { return false; }
    @Override public boolean areAllItemsEnabled() { return false; }
    @Override public int getItemViewType(int i) { return IGNORE_ITEM_VIEW_TYPE; } // cada linha é montada na hora: não há o que reaproveitar
    @Override public View getView(int i, View v, ViewGroup g) { return ls.get(i).get(); }
  }

  /** Uma linha do diário, do ranking ou de uma lista: número, capa, título, estrelas e média. */
  static class Fila extends LinearLayout {
    private final Tela t; private final Pecas p; private final LinearLayout meio; private String titulo = "", sub = "", antes = ""; private double nota;
    Fila(Tela t, Pecas p) { super(t); this.t = t; this.p = p; meio = p.pilha(); setGravity(Gravity.CENTER_VERTICAL); setPadding(p.px(4), p.px(8), p.px(4), p.px(8)); setBackground(p.toca(null, p.px(14))); LayoutParams l = new LayoutParams(0, -2, 1); l.leftMargin = p.px(14); addView(meio, l); }
    Fila lado(String a, String b) { TextView x = p.texto(a, 20, 700, p.k.ink); x.setGravity(Gravity.CENTER); x.setSingleLine(); LinearLayout l = p.pilha(x); if (b != null) { TextView y = p.texto(b, 14, 400, p.k.ink2); y.setGravity(Gravity.CENTER); l.addView(y); } LayoutParams lp = new LayoutParams(-2, -2); lp.rightMargin = p.px(10); l.setMinimumWidth(p.px(34)); addView(l, 0, lp); return this; }
    Fila capa(Obra o, int larg) { Miniaturas.Quadro q = new Miniaturas.Quadro(t, p.px(8), 2 / 3f, p.k.toque); t.minis.poe(q, o); addView(q, indexOfChild(meio), new LayoutParams(p.px(larg), -2)); return this; }
    Fila texto(String a, String b) { titulo = a; TextView x = p.texto(a, 16, 600, p.k.ink); Pecas.corta(x, 2); meio.addView(x); if (b != null) { sub = b; TextView y = p.texto(b, 14, 400, p.k.ink2); Pecas.corta(y, 2); meio.addView(y, p.larg(3, 0)); } return fala(); }
    Fila nota(double v) { nota = v; if (v > 0) { Estrelas e = new Estrelas(p, 15, null); e.poe(v); LayoutParams l = new LayoutParams(-2, -2); l.topMargin = p.px(6); meio.addView(e, l); } return fala(); }
    Fila trecho(String s) { if (!s.isEmpty()) { TextView x = p.texto(s, 14, 400, p.k.ink); Pecas.corta(x, 3); meio.addView(x, p.larg(6, 0)); } return this; }
    Fila valor(double v) { if (v > 0) { TextView x = p.texto(Diario.escreve(v), 20, 700, p.k.ink); LayoutParams l = new LayoutParams(-2, -2); l.leftMargin = p.px(10); addView(x, l); } return this; }
    Fila fala(String s) { antes = s + ", "; return fala(); }
    private Fila fala() { setContentDescription(antes + titulo + (sub.isEmpty() ? "" : ", " + sub) + (nota > 0 ? ", nota " + Diario.escreve(nota) + " de 5" : "")); return this; }
  }
}
