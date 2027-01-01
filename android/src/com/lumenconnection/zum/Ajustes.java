package com.lumenconnection.zum;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Os painéis que sobem de baixo: ajustes do app, da leitura, ícone, avisos, idiomas, ficha e série. */
class Ajustes {
  private static final Object[][] JEITOS = {{1, "Só o essencial", "Passam ligações, mensagens, alarmes e agenda."}, {3, "Silêncio total", "Nada passa, nem ligação nem alarme. Só a sua música."}, {0, "Não mexer", "Os avisos chegam como sempre."}};
  private final Tela t; private Painel abertoPaz, abertoIdiomas;
  private final Map<String, String> andamento = new HashMap<>(), erros = new HashMap<>();
  Ajustes(Tela t) { this.t = t; }

  /** Como ler a página: a mesma escolha na leitura e no tutorial. */
  static void como(Painel q, int valor, java.util.function.IntConsumer muda) { rotulo(q, "Ler esta página como"); q.corpo.addView(q.p.chave(valor, muda, new Object[]{"Automático", Estado.AUTO}, new Object[]{"Página inteira", Estado.INTEIRA}, new Object[]{"Por quadros", Estado.QUADROS})); }
  static void rotulo(Painel q, String s) { q.corpo.addView(q.p.texto(s, 14, 600, q.p.k.ink2), q.p.larg(20, 8)); }
  private static void nota(Painel q, String s) { q.corpo.addView(q.p.texto(s, 14, 400, q.p.k.ink2), q.p.larg(8, 0)); }
  static void pronto(Painel q, String s) { Button b = q.p.botao(s, true); b.setOnClickListener(v -> q.fecha()); q.corpo.addView(b, q.p.larg(20, 0)); }
  static void vai(Painel q, String s, Runnable r) { Button b = q.p.botao(s, false); b.setOnClickListener(v -> r.run()); q.corpo.addView(b, q.p.larg(8, 0)); }
  /** Opção de uma lista em que só uma vale: nome, explicação e a marca do lado. */
  static View opcao(Painel q, String nome, String sub, boolean on, Runnable r) {
    Pecas p = q.p; int cor = on ? p.k.sobre : p.k.ink; LinearLayout l = p.pilha(p.texto(nome, 16, 600, cor)); if (sub != null) { TextView s = p.texto(sub, 14, 400, cor); l.addView(s, p.larg(4, 0)); } l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(p.px(52)); l.setPadding(p.px(18), p.px(12), p.px(18), p.px(12)); l.setBackground(p.toca(Pecas.forma(on ? p.k.acc : p.k.toque, p.px(20)), p.px(20))); l.setSelected(on); l.setOnClickListener(v -> r.run()); l.setContentDescription(nome + (sub == null ? "" : ". " + sub)); return l;
  }

  // ---- Ajustes do app ----
  void temas() {
    t.painel(q -> {
      Pecas p = q.p; Estado e = t.estado; q.corpo.addView(p.titulo("Ajustes")); rotulo(q, "Tema"); String atual = e.s("tema", "capa"); int n = t.largura() > p.px(480) ? 4 : 3; LinearLayout linha = null;
      for (int i = 0; i < Temas.LISTA.length; i++) {
        if (i % n == 0) { linha = new LinearLayout(t); q.corpo.addView(linha, p.larg(i == 0 ? 0 : 12, 0)); } Temas.Tema x = Temas.LISTA[i]; boolean on = x.id.equals(atual); JSONObject c = e.d.optJSONObject("cores"); String css = x.fundo != null ? x.fundo : Temas.daCapa(c);
        View a = new View(t); a.setBackground(new Temas.Fundo(css, p.dens, false)); a.setClipToOutline(true); a.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p.px(14)); } });
        FrameLayout m = new FrameLayout(t); GradientDrawable anel = Pecas.forma(0, p.px(18)); anel.setStroke(p.px(2), on ? p.k.acc : 0); m.setBackground(anel); m.setPadding(p.px(4), p.px(4), p.px(4), p.px(4)); m.addView(a, new FrameLayout.LayoutParams(-1, p.px(64)));
        TextView nome = p.texto(x.nome, 14, on ? 600 : 400, p.k.ink); nome.setGravity(Gravity.CENTER); LinearLayout b = p.pilha(m); b.addView(nome, p.larg(4, 0)); b.setSelected(on); b.setContentDescription("Tema " + x.nome); b.setForeground(p.toca(null, p.px(18))); b.setOnClickListener(v -> { e.poe("tema", x.id); t.mudou(); });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1); if (i % n > 0) l.leftMargin = p.px(8); linha.addView(b, l);
      }
      nota(q, "“Da capa” usa as cores do que você está lendo.");
      rotulo(q, "Ícone do app"); int ic = Icones.atual(t); LinearLayout l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(p.px(12), p.px(10), p.px(18), p.px(10)); l.setBackground(p.toca(Pecas.forma(p.k.toque, p.px(20)), p.px(20))); ImageView im = new ImageView(t); im.setImageResource(Icones.DESENHO[ic]); l.addView(im, p.px(48), p.px(48)); TextView tx = p.texto(Icones.LISTA[ic][1], 16, 600, p.k.ink); LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1); tl.leftMargin = p.px(14); l.addView(tx, tl); l.addView(p.texto("Trocar", 14, 600, p.k.ink2)); l.setContentDescription("Ícone do app: " + Icones.LISTA[ic][1] + ". Trocar"); l.setOnClickListener(v -> icones(q)); q.corpo.addView(l);
      rotulo(q, "Vidro"); q.corpo.addView(p.chave(e.n("vidro", 0), v -> { e.poe("vidro", v); t.mudou(); }, new Object[]{"Transparente", 0}, new Object[]{"Sólido, mais leve", 1}));
      rotulo(q, "Capas e autores pela internet"); q.corpo.addView(p.chave(e.n("net", 0), v -> t.capas.liga(v == 1), new Object[]{"Desligado", 0}, new Object[]{"Ligado", 1})); nota(q, "Envia só o nome do arquivo de HQ ou EPUB para Open Library, AniList e Wikipédia. O arquivo não sai do celular.");
      rotulo(q, "Exemplos na estante"); q.corpo.addView(p.chave(e.n("exemplos", 1), v -> { e.poe("exemplos", v); t.estante.refaz(); }, new Object[]{"Mostrar", 1}, new Object[]{"Esconder", 0}));
      rotulo(q, "Versão nova do Zum"); q.corpo.addView(p.chave(e.n("versao", 1), v -> { e.poe("versao", v); t.estante.refaz(); }, new Object[]{"Avisar", 1}, new Object[]{"Não avisar", 0})); nota(q, "Você usa a " + t.versao.minha + ". Uma vez por dia o Zum pergunta ao GitHub se saiu outra. Nada seu é enviado, e só baixa se você mandar.");
      Button ver = p.botao("Procurar agora", false); ver.setOnClickListener(v -> { ver.setText("Procurando..."); Pecas.liga(ver, false); t.versao.procura(m -> { ver.setText(m); Pecas.liga(ver, true); }); }); q.corpo.addView(ver, p.larg(8, 0));
      rotulo(q, "Leitura"); vai(q, "Aprender os gestos", t::tutorial); vai(q, avisos(), this::paz); vai(q, "Idiomas da tradução", this::idiomas); pronto(q, "Pronto");
    });
  }

  /** Como no X: toca no desenho e o ícone da tela inicial muda. */
  private void icones(Painel de) {
    t.painel(q -> {
      Pecas p = q.p; int ic = Icones.atual(t); q.corpo.addView(p.titulo("Ícone do app")); q.corpo.addView(p.texto("Escolha como o Zum aparece na tela inicial do celular.", 16, 400, p.k.ink), p.larg(8, 16)); LinearLayout linha = null;
      for (int i = 0; i < Icones.LISTA.length; i++) {
        if (i % 4 == 0) { linha = new LinearLayout(t); q.corpo.addView(linha, p.larg(i == 0 ? 0 : 12, 0)); } int k = i; boolean on = i == ic; ImageView a = new ImageView(t); a.setImageResource(Icones.DESENHO[i]); a.setAdjustViewBounds(true); FrameLayout m = new FrameLayout(t); m.addView(a, new FrameLayout.LayoutParams(p.px(56), p.px(56), Gravity.CENTER)); m.setPadding(0, p.px(10), 0, p.px(4));
        TextView n = p.texto(Icones.LISTA[i][1], 14, on ? 600 : 400, p.k.ink); n.setGravity(Gravity.CENTER); n.setSingleLine(); LinearLayout b = p.pilha(m, n); b.setPadding(0, 0, 0, p.px(10)); GradientDrawable g = Pecas.forma(on ? p.k.toque : 0, p.px(20)); g.setStroke(p.px(2), on ? p.k.acc : 0); b.setBackground(p.toca(g, p.px(20))); b.setSelected(on); b.setContentDescription("Ícone " + Icones.LISTA[i][1]);
        b.setOnClickListener(v -> { if (k == Icones.atual(t)) return; Icones.escolhe(t, k); q.refaz(); de.refaz(); }); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1); if (i % 4 > 0) l.leftMargin = p.px(4); linha.addView(b, l);
      }
      nota(q, "O ícone muda quando você sair do app. Se o atalho sumir da tela inicial, arraste o Zum de novo da lista de apps."); pronto(q, "Pronto");
    });
  }

  // ---- Ajustes da leitura ----
  void leitura() {
    Leitor r = t.leitor; Obra o = r.o; t.painel(q -> {
      Pecas p = q.p; Estado e = t.estado; boolean livro = r.comoLivro(); q.corpo.addView(p.titulo("Ajustes da leitura"));
      Button mk = p.botao(r.marcada() != null ? "Tirar marcador" : "Marcar aqui", false), ms = p.botao("Marcadores: " + e.marcas(o.id).size(), false); mk.setOnClickListener(v -> { r.marca(); q.refaz(); }); ms.setOnClickListener(v -> marcadores(q)); q.corpo.addView(p.dupla(mk, ms), p.larg(16, 0)); if (o.temNomes()) vai(q, "Sumário", () -> sumario(q));
      if (!o.epub) { rotulo(q, "Jeito de ler"); q.corpo.addView(p.chave(livro ? 1 : 0, v -> { r.mudaModo(v == 1); q.refaz(); }, new Object[]{"Quadro a quadro", 0}, new Object[]{"Livro, letra grande", 1})); }
      if (livro) {
        rotulo(q, "Tamanho da letra: " + e.n("letra", 24)); TextView nome = (TextView) q.corpo.getChildAt(q.corpo.getChildCount() - 1); Button a = p.botao("A", false), b = p.botao("A", false); p.letra(a, 16, 600); p.letra(b, 28, 600); a.setContentDescription("Diminuir a letra"); b.setContentDescription("Aumentar a letra");
        Consumer<Integer> muda = d -> { int v = Math.max(16, Math.min(44, e.n("letra", 24) + d)); e.poe("letra", v); nome.setText("Tamanho da letra: " + v); Pecas.liga(a, v > 16); Pecas.liga(b, v < 44); if (d != 0) r.refazTexto(); }; muda.accept(0); a.setOnClickListener(v -> muda.accept(-2)); b.setOnClickListener(v -> muda.accept(2)); q.corpo.addView(p.dupla(a, b));
        rotulo(q, "Papel"); q.corpo.addView(p.chave(e.n("papel", 0), v -> { e.poe("papel", v); r.refazTexto(); }, new Object[]{"Claro", 0}, new Object[]{"Sépia", 1}, new Object[]{"Escuro", 2}));
      } else {
        int como = e.como(o.id, r.pag), geral = e.ve(o.id).optInt("como"); como(q, como, v -> { r.mudaComo(v, false); q.refaz(); });
        if (como != geral) { Button ed = p.botao("Usar na edição toda", false); ed.setOnClickListener(v -> { r.mudaComo(como, true); q.refaz(); }); q.corpo.addView(ed, p.larg(8, 0)); }
        else if (geral != Estado.AUTO) q.corpo.addView(p.texto("Vale para a edição toda.", 14, 400, p.k.ink2), p.larg(8, 0));
        rotulo(q, "Sentido da leitura"); q.corpo.addView(p.chave(r.sentido() ? 1 : 0, v -> r.mudaSentido(v == 1), new Object[]{"HQ, da esquerda", 0}, new Object[]{"Mangá, da direita", 1}));
        rotulo(q, "Quadros largos"); q.corpo.addView(p.chave(e.n("partes", 1), v -> { e.poe("partes", v); r.mudaPartes(); }, new Object[]{"Em partes, letra maior", 1}, new Object[]{"Inteiros", 0}));
        rotulo(q, "Idioma dos balões"); vai(q, nomeLingua(e.lingua(o.id)), () -> qualLingua(q::refaz)); ((LinearLayout.LayoutParams) q.corpo.getChildAt(q.corpo.getChildCount() - 1).getLayoutParams()).topMargin = 0;
      }
      rotulo(q, "Conforto noturno"); q.corpo.addView(p.barra(12, e.n("luz", 0) / 5, "Conforto noturno", v -> { e.poe("luz", v * 5); r.aplicaLuz(); }, v -> { }));
      rotulo(q, "Ir para: " + o.lugar(r.pag)); TextView alvo = (TextView) q.corpo.getChildAt(q.corpo.getChildCount() - 1); q.corpo.addView(p.barra(Math.max(1, o.n - 1), r.pag, "Ir para", v -> alvo.setText("Ir para: " + o.lugar(Math.min(o.n - 1, v))), v -> r.pulaPara(Math.min(o.n - 1, v)))); Button tema = p.botao("Trocar tema", false); tema.setOnClickListener(v -> { q.fecha(); temas(); });
      if (livro) q.corpo.addView(tema, p.larg(12, 0)); else { Button c = p.botao("Corrigir quadros", false); c.setOnClickListener(v -> { q.fecha(); r.edita(true); }); q.corpo.addView(p.dupla(c, tema), p.larg(12, 0)); }
      vai(q, avisos(), this::paz); pronto(q, "Continuar lendo");
    });
  }

  /** As partes do livro pelo nome. `de` é o painel de ajustes, que fecha junto quando a pessoa escolhe. */
  private void sumario(Painel de) {
    Leitor r = t.leitor; Obra o = r.o; t.painel(q -> { q.corpo.addView(q.p.titulo("Sumário"), q.p.larg(0, 8)); for (int i = 0; i < o.n; i++) { int k = i; q.corpo.addView(opcao(q, o.lugar(i), null, i == r.pag, () -> { q.fecha(); de.fecha(); r.pulaPara(k); }), q.p.larg(8, 0)); } pronto(q, "Pronto"); });
  }
  private void marcadores(Painel de) {
    Leitor r = t.leitor; Obra o = r.o; Painel a = t.painel(q -> {
      Pecas p = q.p; List<JSONObject> ms = t.estado.marcas(o.id); q.corpo.addView(p.titulo("Marcadores"), p.larg(0, 8)); if (ms.isEmpty()) q.corpo.addView(p.texto("Nenhum ainda. " + (o.epub ? "Toque na fita, ao lado de Ajustes, para marcar a tela que está lendo." : "Toque em “Marcar aqui”, nos ajustes da leitura."), 16, 400, p.k.ink), p.larg(8, 0));
      for (JSONObject m : ms) {
        String nome = o.lugar(Math.min(o.n - 1, m.optInt("pag"))); nome = nome.substring(0, 1).toUpperCase(Locale.ROOT) + nome.substring(1); LinearLayout l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); l.addView(opcao(q, nome, m.optString("txt"), false, () -> { q.fecha(); de.fecha(); r.vaiMarca(m); }), new LinearLayout.LayoutParams(0, -2, 1));
        ImageButton x = p.icone(R.drawable.i_fecha, "Tirar o marcador: " + nome); x.setOnClickListener(v -> { t.estado.desmarca(o.id, m); r.mudouMarca(); q.refaz(); }); l.addView(x, p.px(48), p.px(48)); q.corpo.addView(l, p.larg(8, 0));
      }
      pronto(q, "Pronto");
    });
    a.aoFechar = de::refaz;
  }

  // ---- Idiomas dos balões ----
  /** Os que já dá para usar: inglês e os baixados. {id, nome} */
  List<String[]> linguas() { List<String[]> r = new ArrayList<>(); r.add(new String[]{"en", "Inglês"}); for (Pacotes.Estado x : t.pacotes.lista()) if (x.instalado) r.add(new String[]{x.id, x.nome}); return r; }
  private String nomeLingua(String id) { if (id == null) return "Não traduzir"; if (id.equals("en")) return "Inglês"; for (Pacotes.Estado x : t.pacotes.lista()) if (x.id.equals(id)) return x.nome + (x.instalado ? "" : " (falta baixar)"); return "Não traduzir"; }
  void qualLingua(Runnable fim) {
    Obra o = t.leitor.o; t.painel(q -> {
      Pecas p = q.p; q.corpo.addView(p.titulo("Idioma dos balões")); q.corpo.addView(p.texto("O Zum traduz para o português. Vale só para este quadrinho e para os próximos da série.", 16, 400, p.k.ink), p.larg(8, 8)); String li = t.estado.lingua(o.id);
      Consumer<String> poe = v -> { JSONObject e = t.estado.livro(o.id); Estado.poe(e, "trad", v == null ? 0 : v); t.estado.salva(); t.leitor.escolheuLingua(v); q.fecha(); fim.run(); };
      q.corpo.addView(opcao(q, "Não traduzir", null, li == null, () -> poe.accept(null)), p.larg(8, 0)); for (String[] x : linguas()) q.corpo.addView(opcao(q, x[1], null, x[0].equals(li), () -> poe.accept(x[0])), p.larg(8, 0)); vai(q, "Baixar outro idioma", () -> { q.fecha(); idiomas(); });
    });
  }
  private static String mb(long b) { return Math.max(1, Math.round(b / 1e6)) + " MB"; }
  void idiomas() {
    Painel a = t.painel(q -> {
      Pecas p = q.p; q.corpo.addView(p.titulo("Idiomas da tradução")); q.corpo.addView(p.texto("O Zum traduz balões para o português sem internet. Inglês já vem no app. Os outros você baixa se quiser.", 16, 400, p.k.ink), p.larg(8, 8));
      for (Pacotes.Estado x : t.pacotes.lista()) {
        LinearLayout l = new LinearLayout(t); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(p.px(18), p.px(10), p.px(10), p.px(10)); l.setBackground(Pecas.forma(p.k.toque, p.px(20))); String er = erros.get(x.id); TextView n = p.texto(x.nome, 16, 600, p.k.ink), s = p.texto(er != null ? er : x.baixando ? andamento.getOrDefault(x.id, "Na fila...") : x.instalado ? "Pronto para usar" : mb(x.falta), 14, 400, p.k.ink2); s.setTag(x.id); LinearLayout m = p.pilha(n); m.addView(s, p.larg(3, 0)); l.addView(m, new LinearLayout.LayoutParams(0, -2, 1));
        Button b = p.botao(x.baixando ? "Cancelar" : x.instalado ? "Remover" : "Baixar", !x.baixando && !x.instalado); p.letra(b, 14, 600); b.setContentDescription(b.getText() + " " + x.nome); LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2); bl.leftMargin = p.px(12); l.addView(b, bl); q.corpo.addView(l, p.larg(8, 0));
        b.setOnClickListener(v -> { erros.remove(x.id); if (x.baixando) t.pacotes.cancela(x.id); else if (x.instalado) { if (!"Remover?".contentEquals(b.getText())) { b.setText("Remover?"); return; } t.traducao.solta(); t.pacotes.remove(x.id); } else baixa(x.id); q.refaz(); });
      }
      nota(q, "Os arquivos vêm de huggingface.co e raw.githubusercontent.com. Nada do seu quadrinho é enviado."); pronto(q, "Pronto");
    });
    abertoIdiomas = a; a.aoFechar = () -> abertoIdiomas = null;
  }
  private void baixa(String id) {
    andamento.remove(id);
    t.pacotes.baixa(id, (feito, total) -> t.runOnUiThread(() -> { String s = "Baixando: " + Math.round(feito / 1e6) + " de " + mb(total); andamento.put(id, s); if (abertoIdiomas != null) { TextView v = abertoIdiomas.corpo.findViewWithTag(id); if (v != null) v.setText(s); } }),
      erro -> t.runOnUiThread(() -> { if (erro != null && !erro.isEmpty()) erros.put(id, erro); if (abertoIdiomas != null) abertoIdiomas.refaz(); }));
  }

  // ---- Avisos durante a leitura ----
  private String avisos() { int m = t.estado.n("avisos", 1); for (Object[] j : JEITOS) if ((int) j[0] == m) return "Avisos ao ler: " + ((String) j[1]).toLowerCase(Locale.ROOT) + (t.silencio.pode(m) ? "" : " (falta permitir)"); return "Avisos ao ler"; }
  /** Entrega a escolha para quem cala os avisos e aplica se a leitura está aberta. */
  void mandaPaz() { t.silencio.guarda(t.estado.n("avisos", 1)); t.cala(); }
  void voltou() { if (abertoPaz != null) abertoPaz.refaz(); }
  void paz() {
    if (abertoPaz != null) return;
    Painel a = t.painel(q -> {
      Pecas p = q.p; int m = t.estado.n("avisos", 1); boolean falta = !t.silencio.pode(m); q.corpo.addView(p.titulo("Avisos durante a leitura")); q.corpo.addView(p.texto("Tudo volta ao normal quando você fecha a leitura ou sai do app.", 16, 400, p.k.ink), p.larg(8, 8));
      for (Object[] j : JEITOS) { int v = (int) j[0]; q.corpo.addView(opcao(q, (String) j[1], (String) j[2], v == m, () -> { t.estado.poe("avisos", v); mandaPaz(); q.refaz(); }), p.larg(8, 0)); }
      if (falta) { q.corpo.addView(p.texto("O Android pede sua permissão: ligue o Zum em “Não perturbe”.", 16, 400, p.k.ink), p.larg(16, 12)); Button b = p.botao("Permitir no Android", true), n = p.botao("Agora não", false); b.setOnClickListener(v -> t.pedeCalar()); n.setOnClickListener(v -> q.fecha()); q.corpo.addView(b); q.corpo.addView(n, p.larg(8, 0)); } else pronto(q, "Pronto");
    });
    abertoPaz = a; a.aoFechar = () -> abertoPaz = null;
  }

  // ---- Série e ficha ----
  void serie(String chave) {
    t.painel(q -> {
      Series.Serie s = null; for (Series.Serie x : Series.todas(t.obras, t.estado)) if (x.chave.equals(chave)) s = x; if (s == null) { q.post(q::fecha); return; } // sobrou uma edição só: volta a ser um cartão comum
      Pecas p = q.p; int l = s.lidas(t.estado); q.corpo.addView(p.titulo(s.nome)); q.corpo.addView(p.texto(s.ls.size() + " edições neste celular" + (l == 0 ? "." : l == 1 ? ", 1 lida." : ", " + l + " lidas."), 16, 400, p.k.ink), p.larg(8, 16)); Obra v = Series.daVez(s, t.estado);
      Button b = p.botao((t.estado.terminou(v.id) ? "Ler de novo" : t.estado.comecou(v.id) ? "Continuar" : "Ler") + ": " + v.titulo, true); b.setOnClickListener(x -> t.abre(v)); q.corpo.addView(b); double media = t.diario.media(s.chave); vai(q, media > 0 ? "Diário e notas, média " + Diario.escreve(media) : "Diário e notas", () -> t.fichas.quadrinho(chave)); int n = Math.max(2, Math.min(t.largura(), p.px(520)) / p.px(150));
      for (int i = 0; i < s.ls.size(); i += n) { LinearLayout f = Estante.fileira(t, p, n); Estante.enche(f, s.ls.subList(i, Math.min(s.ls.size(), i + n)).toArray()); q.corpo.addView(f, p.larg(20, 0)); } vai(q, "Pronto", q::fecha); ((LinearLayout.LayoutParams) q.corpo.getChildAt(q.corpo.getChildCount() - 1).getLayoutParams()).topMargin = p.px(20);
    });
  }
  void ficha(Obra o) {
    String[] msg = {null}; boolean[] busca = {false}, sai = {false}; List<Capas.Achada> cs = new ArrayList<>(); Map<Capas.Achada, Bitmap> minis = new HashMap<>();
    Painel a = t.painel(q -> {
      Pecas p = q.p; JSONObject d = t.estado.dados(o.id); String au = d == null ? "" : d.optString("autor"); boolean on = t.estado.n("net", 0) == 1; LinearLayout c = new LinearLayout(t); c.setGravity(Gravity.CENTER_VERTICAL); Miniaturas.Quadro k = new Miniaturas.Quadro(t, p.px(12), 2 / 3f, p.k.toque); t.minis.poe(k, o); c.addView(k, p.px(96), -2); LinearLayout x = p.pilha(p.titulo(o.titulo)); x.addView(p.texto((au.isEmpty() ? "" : au + ". ") + o.resumo(), 14, 400, p.k.ink2), p.larg(6, 0)); LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, -2, 1); xl.leftMargin = p.px(16); c.addView(x, xl); q.corpo.addView(c, p.larg(0, 8));
      t.fichas.avalia(q, o); if (!t.diario.leituras(o.id).isEmpty()) vai(q, "Ver no diário", () -> t.fichas.edicao(o)); rotulo(q, "Capa e arquivo"); if (msg[0] != null) q.corpo.addView(p.texto(msg[0], 16, 400, p.k.ink), p.larg(8, 8)); LinearLayout linha = null; int i = 0;
      for (Capas.Achada z : cs) {
        Bitmap m = minis.get(z); if (m == null) continue; if (i % 3 == 0) { linha = new LinearLayout(t); q.corpo.addView(linha, p.larg(12, 0)); } boolean sel = d != null && z.img.equals(d.optString("img")); Miniaturas.Quadro im = new Miniaturas.Quadro(t, p.px(10), 2 / 3f, p.k.toque); im.poe(m); TextView n = p.texto(z.titulo, 14, sel ? 600 : 400, p.k.ink); Pecas.corta(n, 2); LinearLayout b = p.pilha(im); b.addView(n, p.larg(6, 0)); GradientDrawable g = Pecas.forma(0, p.px(14)); g.setStroke(p.px(2), sel ? p.k.acc : 0); b.setBackground(p.toca(g, p.px(14))); b.setPadding(p.px(4), p.px(4), p.px(4), p.px(6)); b.setContentDescription("Usar a capa de " + z.titulo); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1); if (i % 3 > 0) l.leftMargin = p.px(8); linha.addView(b, l); i++;
        b.setOnClickListener(v -> new Thread(() -> { String er = null; try { t.capas.poe(o, z, true); } catch (Exception | OutOfMemoryError y) { er = "Essa imagem não serve de capa. Escolha outra."; } String r = er; t.runOnUiThread(() -> { msg[0] = r; q.refaz(); }); }).start());
      }
      if (linha != null) while (i++ % 3 != 0) linha.addView(new View(t), new LinearLayout.LayoutParams(0, 1, 1));
      Button b = p.botao(busca[0] ? "Procurando..." : on ? "Procurar outra capa" : "Ligar a internet e procurar capa", false); Pecas.liga(b, !busca[0]); q.corpo.addView(b, p.larg(linha == null ? 0 : 12, 0));
      b.setOnClickListener(v -> {
        if (t.estado.n("net", 0) != 1) t.capas.liga(true); busca[0] = true; msg[0] = null; cs.clear(); minis.clear(); q.refaz();
        new Thread(() -> {
          List<Capas.Achada> r = new ArrayList<>(); Map<Capas.Achada, Bitmap> ms = new HashMap<>(); String er = null; try { r = t.capas.procura(o.arq); if (r.isEmpty()) er = "Nenhum catálogo tem “" + o.titulo + "”. Mudar o nome do arquivo para o título da HQ costuma resolver."; } catch (java.io.IOException y) { er = "Não consegui falar com os catálogos. Confira a internet e tente de novo."; }
          for (Capas.Achada z : r) try { ms.put(z, Miniaturas.abre(Rede.baixa(z.mini, null), 240)); } catch (Exception | OutOfMemoryError y) { } List<Capas.Achada> f = r; String m = er; t.runOnUiThread(() -> { busca[0] = false; cs.addAll(f); minis.putAll(ms); msg[0] = m; if (!sai[0]) q.refaz(); });
        }, "ficha").start();
      });
      if (d != null && d.has("img")) vai(q, "Voltar à capa original", () -> { t.acervo.tiraCapa(o.id); JSONObject n = new JSONObject(); Estado.poe(n, "fixo", 1); Estado.poe(n, "v", Long.toString(System.currentTimeMillis(), 36)); t.capas.mudou(o, n); q.refaz(); });
      if (o.pdf) { boolean le = t.filtro.leitura(o); vai(q, le ? "Não é leitura, pôr em outros PDFs" : "É leitura, pôr na estante", () -> { t.estado.leitura(o.id, !le); q.fecha(); }); }
      vai(q, "Esconder da estante", () -> { t.estado.esconde(o.id); q.fecha(); });
      if (o.meu) { Button r = p.botao("Remover do Zum", false); r.setOnClickListener(v -> { if (!"Apagar a cópia do Zum?".contentEquals(r.getText())) { r.setText("Apagar a cópia do Zum?"); return; } t.acervo.apagaMeu(o.id); t.estado.esquece(o.id); q.fecha(); t.busca(); }); q.corpo.addView(r, p.larg(8, 0)); } pronto(q, "Pronto");
    });
    a.aoFechar = () -> { sai[0] = true; t.estante.refaz(); t.refazPaineis(); };
  }
}
