package com.lumenconnection.zum;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Os painéis do diário: registrar leitura, edição, quadrinho com a média e listas. */
class Fichas {
  private final Tela t; private final Map<String, String> rascunhos = new HashMap<>();
  Fichas(Tela t) { this.t = t; }

  /** Ao fechar um painel, o que está atrás mostra o que mudou. */
  private void mudou() { if (t.lendo()) t.leitor.refazFim(); else t.estante.refaz(); t.refazPaineis(); }
  private void cabeca(Painel q, Obra capa, String titulo, String... subs) {
    Pecas p = q.p; LinearLayout l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); Miniaturas.Quadro k = new Miniaturas.Quadro(t, p.px(12), 2 / 3f, p.k.toque); t.minis.poe(k, capa); l.addView(k, p.px(84), -2); LinearLayout x = p.pilha(p.titulo(titulo)); for (String s : subs) if (s != null) x.addView(p.texto(s, 14, 400, p.k.ink2), p.larg(6, 0)); LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, -2, 1); xl.leftMargin = p.px(16); l.addView(x, xl); q.corpo.addView(l);
  }
  private String sumiu(Obra o) { return o.sumiu && t.estante.procurou() ? "O arquivo não está mais neste celular." : null; }
  private EditText campo(Pecas p, String dica, String valor, int linhas, Consumer<String> muda) {
    EditText c = new EditText(t); p.letra(c, 16, 400); c.setTextColor(p.k.ink); c.setHintTextColor(p.k.ink2); c.setHint(dica); c.setText(valor); c.setBackground(Pecas.forma(p.k.toque, p.px(20))); c.setPadding(p.px(18), p.px(14), p.px(18), p.px(14)); c.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI); c.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | (linhas > 1 ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0)); if (linhas > 1) { c.setMinLines(linhas); c.setGravity(Gravity.TOP); }
    c.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int i, int n, int d) { } @Override public void onTextChanged(CharSequence s, int i, int n, int d) { } @Override public void afterTextChanged(Editable s) { muda.accept(s.toString()); } }); return c;
  }
  /** Botão que só faz na segunda vez. */
  private Button confirma(Pecas p, String s, String certeza, Runnable r) { Button b = p.botao(s, false); b.setOnClickListener(v -> { if (!certeza.contentEquals(b.getText())) { b.setText(certeza); return; } r.run(); }); return b; }

  // ---- Registrar e mudar uma leitura ----
  void registraQual() { Busca.abre(t, "O que você leu?", false, null, (q, x) -> { q.fecha(); registra((Obra) x); }); }
  void avaliaQual() { Busca.abre(t, "Qual edição?", false, null, (q, x) -> { q.fecha(); edicao((Obra) x); }); }
  void registra(Obra o) { registro(o, null); }
  void leitura(JSONObject l) { registro(t.diario.obra(l.optString("o")), l); }
  /** Uma leitura que já existe guarda ao fechar. Na nova, o texto espera por "Guardar" e não se perde se o painel fechar antes. */
  private void registro(Obra o, JSONObject l) {
    LocalDate[] dia = {l == null ? LocalDate.now() : Diario.dia(l)}; int[] nota = {l == null ? t.diario.nota(o.id) : l.optInt("nota")}; String[] txt = {l == null ? rascunhos.getOrDefault(o.id, "") : l.optString("txt")}; boolean[] fora = {false};
    Painel a = t.painel(q -> {
      Pecas p = q.p; cabeca(q, o, o.titulo, o.resumo(), sumiu(o)); Ajustes.rotulo(q, "Quando terminou"); Button d = p.botao(Abas.maiuscula(Diario.porExtenso(dia[0])), false); d.setContentDescription("Dia da leitura: " + d.getText() + ". Trocar"); q.corpo.addView(d);
      d.setOnClickListener(v -> { Busca.teclado(t, d, false); Calendario.abre(t, dia[0], x -> { dia[0] = x; d.setText(Abas.maiuscula(Diario.porExtenso(x))); d.setContentDescription("Dia da leitura: " + d.getText() + ". Trocar"); }); });
      Ajustes.rotulo(q, "Sua nota para a edição"); q.corpo.addView(Estrelas.campo(p, nota[0], n -> nota[0] = n)); Ajustes.rotulo(q, "O que achou"); q.corpo.addView(campo(p, "Escreva se quiser", txt[0], 3, s -> txt[0] = s));
      Button g = p.botao(l == null ? "Guardar no diário" : "Pronto", true); g.setOnClickListener(v -> { if (l == null) { t.diario.registra(o, dia[0], nota[0], txt[0].trim()); txt[0] = ""; } q.fecha(); }); q.corpo.addView(g, p.larg(20, 0));
      if (l != null) { if (!t.lendo()) Ajustes.vai(q, "Ver a edição", () -> { q.fecha(); edicao(o); }); q.corpo.addView(confirma(p, "Tirar do diário", "Tirar esta leitura?", () -> { fora[0] = true; t.diario.tira(l); q.fecha(); }), p.larg(8, 0)); }
    });
    a.aoFechar = () -> { Busca.teclado(t, a, false); if (l == null) { if (txt[0].trim().isEmpty()) rascunhos.remove(o.id); else rascunhos.put(o.id, txt[0]); } else if (!fora[0]) t.diario.muda(l, dia[0], nota[0], txt[0].trim()); mudou(); };
  }

  // ---- Edição e quadrinho ----
  void abre(Diario.Quadrinho x) { if (x.eds.size() == 1) edicao(x.eds.get(0)); else quadrinho(x.chave); }
  /** Nota, diário e listas de uma edição só. */
  void edicao(Obra o) {
    Painel a = t.painel(q -> {
      Pecas p = q.p; Diario d = t.diario; cabeca(q, o, o.titulo, o.resumo(), sumiu(o)); avalia(q, o);
      if (!o.sumiu) { Button b = p.botao(t.estado.terminou(o.id) ? "Ler de novo" : t.estado.comecou(o.id) ? "Continuar" : "Ler", true); b.setOnClickListener(v -> t.abre(o)); q.corpo.addView(b, p.larg(8, 0)); }
      Diario.Quadrinho s = d.quadrinhos().get(Diario.chave(o)); if (s != null && s.eds.size() > 1) Ajustes.vai(q, "Ver " + s.nome() + (s.media > 0 ? ", média " + Diario.escreve(s.media) : ""), () -> { q.fecha(); quadrinho(s.chave); }); leituras(q, d.leituras(o.id), false); Ajustes.pronto(q, "Pronto");
    });
    a.aoFechar = this::mudou;
  }
  /** As estrelas e os dois botões, também na ficha da estante. */
  void avalia(Painel q, Obra o) {
    Pecas p = q.p; Ajustes.rotulo(q, "Sua nota"); q.corpo.addView(Estrelas.campo(p, t.diario.nota(o.id), n -> t.diario.nota(o, n))); Button r = p.botao("Registrar leitura", false), l = p.botao("Pôr numa lista", false); for (Button b : new Button[]{r, l}) { p.letra(b, 14, 600); b.setPadding(p.px(8), p.px(8), p.px(8), p.px(8)); } r.setOnClickListener(v -> registra(o)); l.setOnClickListener(v -> emListas(Diario.so(o), o.titulo)); q.corpo.addView(p.dupla(r, l), p.larg(12, 0));
  }
  private void leituras(Painel q, List<JSONObject> ls, boolean comTitulo) {
    if (ls.isEmpty()) return; Ajustes.rotulo(q, ls.size() == 1 ? "1 leitura no diário" : ls.size() + " leituras no diário");
    for (JSONObject l : ls) { Obra o = t.diario.obra(l.optString("o")); String dia = Abas.maiuscula(Diario.porExtenso(Diario.dia(l))); Abas.Fila f = new Abas.Fila(t, q.p); if (comTitulo) f.capa(o, 40); f.texto(comTitulo ? o.titulo : dia, comTitulo ? dia : null).nota(l.optInt("nota") / 2.).trecho(l.optString("txt")); f.setOnClickListener(v -> leitura(l)); q.corpo.addView(f); }
  }
  /** O quadrinho inteiro: a média, o diário dele e cada edição. */
  void quadrinho(String chave) {
    Painel a = t.painel(q -> {
      Diario d = t.diario; Diario.Quadrinho s = d.acha(chave, d.quadrinhos()); if (s == null) { q.post(q::fecha); return; } Pecas p = q.p; List<JSONObject> ls = d.leituras(); Set<String> ids = new HashSet<>(); for (Obra o : s.eds) ids.add(o.id); ls.removeIf(l -> !ids.contains(l.optString("o")));
      cabeca(q, s.eds.get(0), s.nome(), s.eds.size() == 1 ? s.eds.get(0).resumo() : s.eds.size() + " edições"); LinearLayout m = new LinearLayout(t); m.setGravity(Gravity.CENTER_VERTICAL); m.setPadding(p.px(18), p.px(14), p.px(18), p.px(14)); m.setBackground(Pecas.forma(p.k.toque, p.px(20)));
      if (s.media > 0) { TextView v = p.texto(Diario.escreve(s.media), 32, 700, p.k.ink); v.setLetterSpacing(-.03f); m.addView(v); Estrelas e = new Estrelas(p, 20, null); e.poe(s.media); LinearLayout c = new LinearLayout(t); c.setOrientation(LinearLayout.VERTICAL); c.addView(e, new LinearLayout.LayoutParams(-2, -2)); c.addView(p.texto(s.eds.size() == 1 ? "Sua nota" : "Média: " + Abas.deNotas(s), 14, 400, p.k.ink2), p.larg(5, 0)); LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1); cl.leftMargin = p.px(16); m.addView(c, cl); m.setContentDescription("Média " + Diario.escreve(s.media) + " de 5, " + Abas.deNotas(s)); }
      else m.addView(p.texto("Ainda sem nota. Toque numa edição para avaliar: a média aparece aqui.", 16, 400, p.k.ink)); q.corpo.addView(m, p.larg(16, 0)); Ajustes.vai(q, "Pôr numa lista", () -> emListas(s.chave, s.nome())); leituras(q, ls, true);
      Ajustes.rotulo(q, "Edições"); for (Obra o : s.eds) { int n = d.nota(o.id); Abas.Fila f = new Abas.Fila(t, p).capa(o, 48).texto(o.titulo, n > 0 ? null : t.estado.terminou(o.id) ? "Lida, sem nota" : "Sem nota").nota(n / 2.).valor(n / 2.); f.setOnClickListener(v -> edicao(o)); q.corpo.addView(f); } Ajustes.pronto(q, "Pronto");
    });
    a.aoFechar = this::mudou;
  }

  // ---- Listas ----
  void lista(JSONObject l) {
    boolean[] edita = {false}; Painel a = t.painel(q -> {
      Pecas p = q.p; Diario d = t.diario; List<Diario.Quadrinho> qs = d.daLista(l); q.corpo.addView(p.titulo(l.optString("nome"))); if (!l.optString("txt").isEmpty()) q.corpo.addView(p.texto(l.optString("txt"), 16, 400, p.k.ink), p.larg(8, 0)); q.corpo.addView(p.texto(qs.isEmpty() ? "Nenhum quadrinho ainda." : Abas.itens(qs.size()), 14, 400, p.k.ink2), p.larg(6, 12));
      for (int i = 0; i < qs.size(); i++) {
        Diario.Quadrinho x = qs.get(i); Abas.Fila f = new Abas.Fila(t, p).lado(String.valueOf(i + 1), null).capa(x.eds.get(0), 48).texto(x.nome(), edita[0] ? null : x.eds.size() == 1 ? x.eds.get(0).tipo : x.eds.size() + " edições"); f.fala(String.valueOf(i + 1)); q.corpo.addView(f); if (!edita[0]) { f.nota(x.media).valor(x.media); f.setOnClickListener(v -> abre(x)); continue; }
        f.setBackground(null); int k = i; ImageButton c = p.icone(R.drawable.i_cima, "Subir " + x.nome()), b = p.icone(R.drawable.i_baixo, "Descer " + x.nome()), s = p.icone(R.drawable.i_fecha, "Tirar " + x.nome() + " da lista"); Pecas.liga(c, i > 0); Pecas.liga(b, i < qs.size() - 1);
        c.setOnClickListener(v -> { d.move(l, x.chave, qs.get(k - 1).chave); q.refaz(); }); b.setOnClickListener(v -> { d.move(l, x.chave, qs.get(k + 1).chave); q.refaz(); }); s.setOnClickListener(v -> { d.alterna(l, x.chave); q.refaz(); }); for (View v : new View[]{c, b, s}) f.addView(v, p.px(44), p.px(48));
      }
      if (edita[0]) { Ajustes.vai(q, "Mudar nome e descrição", () -> nomeia(l, null)); q.corpo.addView(confirma(p, "Apagar lista", "Apagar esta lista?", () -> { d.tiraLista(l); q.fecha(); }), p.larg(8, 0)); Button b = p.botao("Terminar de editar", true); b.setOnClickListener(v -> { edita[0] = false; q.refaz(); }); q.corpo.addView(b, p.larg(20, 0)); return; }
      Button m = p.botao("Adicionar", qs.isEmpty()), e = p.botao("Editar", false); m.setOnClickListener(v -> { Painel b = Busca.abre(t, "Adicionar a " + l.optString("nome"), true, k -> d.naLista(l, k), (z, x) -> d.alterna(l, x instanceof Obra ? Diario.so((Obra) x) : ((Diario.Quadrinho) x).chave)); Runnable antes = b.aoFechar; b.aoFechar = () -> { antes.run(); mudou(); }; }); e.setOnClickListener(v -> { edita[0] = true; q.refaz(); }); q.corpo.addView(p.dupla(m, e), p.larg(16, 0)); Button ok = p.botao("Pronto", !qs.isEmpty()); ok.setOnClickListener(v -> q.fecha()); q.corpo.addView(ok, p.larg(8, 0));
    });
    a.aoFechar = this::mudou;
  }
  /** Nome e descrição. Sem lista, cria uma. */
  void nomeia(JSONObject l, Consumer<JSONObject> depois) {
    String[] v = {l == null ? "" : l.optString("nome"), l == null ? "" : l.optString("txt")}; JSONObject[] feita = {null}; Painel a = t.painel(q -> {
      Pecas p = q.p; q.corpo.addView(p.titulo(l == null ? "Nova lista" : "Nome e descrição")); Button g = p.botao(l == null ? "Criar lista" : "Guardar", true); EditText n = campo(p, "Nome da lista", v[0], 1, s -> { v[0] = s; Pecas.liga(g, !s.trim().isEmpty()); }); Pecas.liga(g, !v[0].trim().isEmpty()); q.corpo.addView(n, p.larg(16, 0)); q.corpo.addView(campo(p, "Descrição, se quiser", v[1], 2, s -> v[1] = s), p.larg(8, 0)); q.corpo.addView(g, p.larg(20, 0));
      g.setOnClickListener(x -> { String nome = v[0].trim(), txt = v[1].trim(); if (l == null) feita[0] = t.diario.novaLista(nome, txt); else { Estado.poe(l, "nome", nome); Estado.poe(l, "txt", txt); t.estado.salva(); } q.fecha(); }); n.requestFocus(); n.postDelayed(() -> { if (n.isAttachedToWindow()) Busca.teclado(t, n, true); }, 250);
    });
    a.aoFechar = () -> { Busca.teclado(t, a, false); mudou(); if (feita[0] != null && depois != null) depois.accept(feita[0]); };
  }
  void emListas(String chave, String nome) {
    Painel a = t.painel(q -> {
      Pecas p = q.p; Diario d = t.diario; q.corpo.addView(p.titulo("Pôr numa lista")); q.corpo.addView(p.texto(nome, 16, 400, p.k.ink2), p.larg(6, 8)); for (JSONObject l : d.listas()) { boolean on = d.naLista(l, chave); q.corpo.addView(Ajustes.opcao(q, l.optString("nome"), on ? "Está nesta lista. Toque para tirar." : Abas.itens(d.daLista(l).size()), on, () -> { d.alterna(l, chave); q.refaz(); }), p.larg(8, 0)); }
      Ajustes.vai(q, "Nova lista", () -> nomeia(null, l -> { d.alterna(l, chave); mudou(); })); Ajustes.pronto(q, "Pronto");
    });
    a.aoFechar = this::mudou;
  }
}
