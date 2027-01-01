package com.lumenconnection.zum;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;

/** A estante: a leitura atual em destaque e, embaixo, as capas em grade. Só existem na memória as linhas que estão à vista. */
class Estante extends FrameLayout {
  private static final int HEROI = 0, BUSCA = 1, TITULO = 2, LINHA = 3, FIM = 4, OCULTOS = 5, IMPORTA = 6, CREDITO = 7, PAGINAS = 8, OUTROS = 9, NOVA = 10;
  private static final int FILEIRAS = 5;
  private static class Linha { final int tipo; String texto; Object[] cartas; int pag, de; Linha(int t) { tipo = t; } Linha(int t, String s) { tipo = t; texto = s; } }

  private final Tela t; final Vidro.Atras atras; private final View luz; private final ListView lista; private final Button abre; private final LinearLayout mini, alto; private final Abas abas; private final LinearLayout barra; private int aba; private final FrameLayout recarrega; private final ImageView seta; private android.animation.ObjectAnimator gira; private final Linhas linhas = new Linhas();
  private List<Linha> ls = new ArrayList<>(); private Pecas p; private int colunas = 2;
  private Acervo.Achados r; private String recado = PADRAO; Obra alvo; private Bitmap cena; private float forma = 1.1f; private String cenaDe = "";
  /** Em que página está cada grupo. Vale até fechar o app. */
  private final Map<String, Integer> paginas = new HashMap<>(); private boolean verOutros; private TextView baixando;
  static final String PADRAO = "Escolha um CBZ, CBR, PDF ou EPUB, ou várias imagens. O Zum guarda uma cópia só neste aparelho.";

  Estante(Tela t) {
    super(t); this.t = t; atras = new Vidro.Atras(t); addView(atras, new LayoutParams(-1, -1)); atras.addView(luz = new View(t), new LayoutParams(-1, -1));
    lista = new ListView(t); Pecas.lista(lista); atras.addView(lista, new LayoutParams(-1, -1)); lista.setAdapter(linhas); lista.setClipToPadding(false);
    atras.addView(abas = new Abas(t), new LayoutParams(-1, -1)); abre = new Button(t); abre.setOnClickListener(v -> t.ajustes.temas());
    seta = new ImageView(t); seta.setImageResource(R.drawable.i_recarrega); recarrega = new FrameLayout(t); recarrega.addView(seta, new LayoutParams(-2, -2, Gravity.CENTER)); recarrega.setContentDescription("Procurar arquivos novos"); recarrega.setOnClickListener(v -> recarrega());
    recarrega.setAccessibilityDelegate(new AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(v, i); i.setClassName("android.widget.Button"); } });
    alto = new LinearLayout(t); alto.setGravity(Gravity.CENTER_VERTICAL); alto.addView(recarrega); alto.addView(abre, new LinearLayout.LayoutParams(-2, -2)); addView(alto, new LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
    mini = new LinearLayout(t); mini.setVisibility(GONE); mini.setOnClickListener(v -> { if (alvo != null) t.abre(alvo); }); addView(mini); barra = new LinearLayout(t); addView(barra);
    abas.setOnScrollListener(new AbsListView.OnScrollListener() { @Override public void onScrollStateChanged(AbsListView v, int s) { } @Override public void onScroll(AbsListView v, int a, int b, int c) { if (barra != null) barra.invalidate(); } });
    lista.setOnScrollListener(new AbsListView.OnScrollListener() { @Override public void onScrollStateChanged(AbsListView v, int s) { } @Override public void onScroll(AbsListView v, int a, int b, int c) { rolou(); } });
    veste();
  }
  /** A barra com a leitura atual aparece quando o botão do destaque sai da tela. */
  private void rolou() {
    if (aba != Abas.ESTANTE) { alto.setVisibility(GONE); mini.setVisibility(GONE); return; } barra.invalidate();
    View v = lista.getChildAt(0); boolean topo = v != null && lista.getFirstVisiblePosition() == 0; alto.setVisibility(topo ? VISIBLE : INVISIBLE); if (topo) alto.setTranslationY(v.getTop());
    boolean fora = alvo != null && ls.size() > 0 && v != null && (!topo || v.getBottom() < p.px(76)); if (fora != (mini.getVisibility() == VISIBLE)) mini.setVisibility(fora ? VISIBLE : GONE); if (fora) mini.invalidate(); if (topo) { abre.invalidate(); recarrega.invalidate(); }
  }
  /** Cores do tema em tudo que não é linha da lista. */
  void veste() {
    Temas.Cores c = t.cores; p = new Pecas(t, c); boolean solido = t.estado.n("vidro", 0) == 1; luz.setBackground(new Temas.Fundo(c.fundo, p.dens, true)); lista.setPadding(0, 0, 0, p.px(176)); abas.veste(p); montaBarra(solido);
    abre.setText("Ajustes"); p.veste(abre, false); abre.setBackground(p.toca(new Vidro(abre, solido ? null : atras, solido ? c.solido : c.vidro, p.px(24), c), p.px(24)));
    int lado = Math.max(p.px(20), (t.largura() - p.px(1040)) / 2); LayoutParams l = (LayoutParams) alto.getLayoutParams(); l.topMargin = p.px(16); l.rightMargin = lado; alto.setLayoutParams(l);
    seta.setImageTintList(ColorStateList.valueOf(c.ink)); recarrega.setBackground(p.toca(new Vidro(recarrega, solido ? null : atras, solido ? c.solido : c.vidro, p.px(24), c), p.px(24))); LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(p.px(48), p.px(48)); rl.rightMargin = p.px(8); recarrega.setLayoutParams(rl);
    l = new LayoutParams(Math.min(t.largura() - p.px(24), p.px(560)), p.px(68), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); l.bottomMargin = p.px(84); mini.setLayoutParams(l); mini.setPadding(p.px(8), p.px(8), p.px(8), p.px(8)); mini.setGravity(Gravity.CENTER_VERTICAL);
    mini.setBackground(p.toca(new Vidro(mini, solido ? null : atras, solido ? c.solido : c.vidro, p.px(34), c), p.px(34))); montaMini(); linhas.notifyDataSetChanged();
  }
  private static final Object[][] ABAS = {{"Estante", R.drawable.i_estante}, {"Diário", R.drawable.i_diario}, {"Ranking", R.drawable.i_ranking}, {"Listas", R.drawable.i_listas}};
  private void montaBarra(boolean solido) {
    Temas.Cores c = p.k; LayoutParams l = new LayoutParams(Math.min(t.largura() - p.px(24), p.px(560)), p.px(64), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); l.bottomMargin = p.px(12); barra.setLayoutParams(l); barra.setPadding(p.px(6), p.px(6), p.px(6), p.px(6)); barra.setBackground(new Vidro(barra, solido ? null : atras, solido ? c.solido : Temas.alfa(c.base, .74f), p.px(32), c)); barra.setClickable(true); barra.removeAllViews();
    // Com a letra do celular grande, o maior nome encostaria na borda da pílula: todos diminuem juntos até sobrar margem
    TextView mede = p.texto("", 14, 600, c.ink); float cabe = (l.width - p.px(12)) / (float) ABAS.length * .67f, maior = 0; for (Object[] a : ABAS) maior = Math.max(maior, mede.getPaint().measureText((String) a[0])); float letra = mede.getTextSize() * Math.min(1, cabe / maior);
    for (int i = 0; i < ABAS.length; i++) {
      int k = i; boolean on = i == aba; int cor = on ? c.sobre : c.ink; ImageView im = new ImageView(t); im.setImageResource((int) ABAS[i][1]); im.setImageTintList(ColorStateList.valueOf(cor)); TextView n = p.texto((String) ABAS[i][0], 14, on ? 600 : 400, cor); n.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, letra); n.setSingleLine(); n.setGravity(Gravity.CENTER); LinearLayout b = new LinearLayout(t); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER); b.addView(im, p.px(24), p.px(24)); b.addView(n); b.setPadding(0, 0, 0, p.px(3));
      b.setBackground(p.toca(on ? Pecas.forma(c.acc, p.px(26)) : null, p.px(26))); b.setSelected(on); b.setContentDescription(ABAS[i][0] + ", aba " + (i + 1) + " de " + ABAS.length); b.setOnClickListener(v -> vaiAba(k)); barra.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
    }
  }
  void vaiAba(int a) { if (a == aba && a == Abas.ESTANTE) { lista.setSelection(0); return; } boolean mesma = a == aba; aba = a; lista.setVisibility(a == Abas.ESTANTE ? VISIBLE : GONE); abas.vai(a); if (mesma) return; montaBarra(t.estado.n("vidro", 0) == 1); rolou(); if (a == Abas.ESTANTE) lista.post(this::rolou); }
  /** O botão voltar do celular leva das outras abas para a estante. */
  boolean volta() { if (aba == Abas.ESTANTE) return false; vaiAba(Abas.ESTANTE); return true; }
  /** A busca já terminou alguma vez? Antes disso não dá para dizer que um arquivo sumiu. */
  boolean procurou() { return r != null && r.acesso && !r.erro; }
  private void montaMini() {
    mini.removeAllViews(); if (alvo == null) return; int l = p.px(52); Miniaturas.Quadro q = new Miniaturas.Quadro(t, l / 2f, 1, p.k.toque); q.noTopo = false; if (cena != null) q.poe(cena); mini.addView(q, new LinearLayout.LayoutParams(l, l));
    TextView a = p.texto(alvo.titulo, 16, 600, p.k.ink), b = p.texto(onde(), 14, 400, p.k.ink2); a.setSingleLine(); a.setEllipsize(android.text.TextUtils.TruncateAt.END); LinearLayout m = p.pilha(a, b); ((LinearLayout.LayoutParams) b.getLayoutParams()).topMargin = p.px(3); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = lp.rightMargin = p.px(12); mini.addView(m, lp);
    ImageView v = new ImageView(t); v.setImageResource(R.drawable.i_ler); v.setImageTintList(ColorStateList.valueOf(p.k.sobre)); v.setScaleType(ImageView.ScaleType.CENTER); v.setBackground(Pecas.forma(p.k.acc, l / 2f)); mini.addView(v, new LinearLayout.LayoutParams(l, l)); mini.setContentDescription(acao() + ": " + alvo.titulo);
  }
  private String onde() { if (alvo.temNomes()) return alvo.lugar(t.estado.terminou(alvo.id) ? 0 : Math.min(alvo.n - 1, t.estado.ve(alvo.id).optInt("pag"))); return alvo.parte() + " " + (t.estado.terminou(alvo.id) ? 1 : t.estado.ve(alvo.id).optInt("pag") + 1) + " de " + alvo.n; }
  private String acao() { return t.estado.terminou(alvo.id) ? "Ler de novo" : t.estado.comecou(alvo.id) ? "Continuar" : "Começar a ler"; }

  /** O botão ao lado de Ajustes: percorre o celular de novo e conta o que mudou. */
  private void recarrega() {
    if (!t.temAcesso()) { t.pedeAcesso(); return; } if (gira != null) return; Set<String> antes = new HashSet<>(); for (Obra o : t.obras) antes.add(o.id); boolean sabia = r != null; long quando = System.currentTimeMillis();
    gira = android.animation.ObjectAnimator.ofFloat(seta, ROTATION, 0, 360); gira.setDuration(900); gira.setRepeatCount(android.animation.ValueAnimator.INFINITE); gira.setInterpolator(new android.view.animation.LinearInterpolator()); gira.start(); recarrega.setContentDescription("Procurando arquivos novos");
    t.busca(() -> postDelayed(() -> { // uma volta inteira, para dar tempo de ver que procurou
      gira.cancel(); gira = null; seta.setRotation(0); recarrega.setContentDescription("Procurar arquivos novos"); int n = 0; for (Obra o : t.obras) if (!antes.contains(o.id)) n++;
      if (!t.lendo()) Toast.makeText(t, r == null || r.erro ? "A busca falhou. Tente de novo." : !sabia ? "Busca terminada." : n == 0 ? "Nenhum arquivo novo." : n == 1 ? "1 arquivo novo na estante." : n + " arquivos novos na estante.", Toast.LENGTH_SHORT).show();
    }, Math.max(0, 900 - (System.currentTimeMillis() - quando))));
  }

  void recado(String s) { recado = s; linhas.notifyDataSetChanged(); }
  void achou(Acervo.Achados a) { r = a; refaz(); }

  /** Remonta as linhas com o que há agora no acervo e no progresso. */
  void refaz() {
    Estado e = t.estado; List<Obra> todas = t.obras; List<Series.Serie> ss = Series.todas(todas, e); Obra novo = null; String ultimo = e.s("ultimo", ""); boolean verEx = e.n("exemplos", 1) == 1;
    for (Obra o : todas) if (o.id.equals(ultimo) && (verEx || !o.exemplo) && !e.oculto(o.id)) novo = o;
    if (novo != null && e.terminou(novo.id)) { Obra x = Series.proxima(novo, ss); if (x != null) novo = x; }
    if (novo == null) for (Obra o : todas) if (!o.exemplo && !o.pdf && !e.oculto(o.id)) { novo = o; break; }
    if (novo == null && verEx) for (Obra o : todas) if (o.exemplo) { novo = o; break; } // só os exemplos
    alvo = novo; int util = Math.min(t.largura(), p.px(1080)) - p.px(56); colunas = Math.max(2, (util + p.px(12)) / p.px(152));
    List<Linha> n = new ArrayList<>(); n.add(new Linha(HEROI)); if (t.versao.mostra()) n.add(new Linha(NOVA)); n.add(new Linha(BUSCA));
    List<Obra> hqs = new ArrayList<>(), livros = new ArrayList<>(), outros = new ArrayList<>(), ex = new ArrayList<>(); int ocultos = 0;
    for (Obra o : todas) { if (o.exemplo && !verEx) continue; if (e.oculto(o.id)) { ocultos++; continue; } (o.exemplo ? ex : !t.filtro.leitura(o) ? outros : t.filtro.quadrinho(o) ? hqs : livros).add(o); }
    Map<Obra, Series.Serie> pilha = new HashMap<>(); for (Series.Serie s : ss) for (Obra o : s.ls) pilha.put(o, s);
    grupo(n, "Seus quadrinhos", hqs, pilha); grupo(n, "Seus livros", livros, pilha); if (verOutros) grupo(n, "Outros PDFs", outros, pilha); grupo(n, "Exemplos", ex, pilha); if (ls(n)) n.add(new Linha(FIM));
    if (!outros.isEmpty()) n.add(new Linha(OUTROS, verOutros ? "Esconder outros PDFs" : outros.size() == 1 ? "Ver 1 outro PDF" : "Ver " + outros.size() + " outros PDFs"));
    if (ocultos > 0) n.add(new Linha(OCULTOS, ocultos == 1 ? "Mostrar 1 escondido" : "Mostrar " + ocultos + " escondidos")); if (r != null && !r.acesso) n.add(new Linha(IMPORTA)); n.add(new Linha(CREDITO)); ls = n; linhas.notifyDataSetChanged(); montaMini(); pedeCena(); abas.refaz();
  }
  private void grupo(List<Linha> n, String nome, List<Obra> os, Map<Obra, Series.Serie> pilha) {
    if (os.isEmpty()) return; Linha h = new Linha(TITULO, nome); h.cartas = ls(n) ? null : new Object[0]; n.add(h); Set<Object> cs = new LinkedHashSet<>(); for (Obra o : os) { Series.Serie s = pilha.get(o); cs.add(s == null ? o : s); } Object[] a = cs.toArray();
    int cabem = FILEIRAS * colunas, de = (a.length + cabem - 1) / cabem, pag = Math.min(paginas.getOrDefault(nome, 0), de - 1), fim = Math.min(a.length, (pag + 1) * cabem);
    for (int i = pag * cabem; i < fim; i += colunas) { Linha l = new Linha(LINHA); l.cartas = Arrays.copyOf(Arrays.copyOfRange(a, i, Math.min(fim, i + colunas)), colunas); n.add(l); }
    if (de > 1) { Linha l = new Linha(PAGINAS, nome); l.pag = pag; l.de = de; n.add(l); }
  }
  /** Troca a página do grupo e volta ao título dele. */
  private void vira(String nome, int pag) { paginas.put(nome, pag); refaz(); topo(nome); }
  /** Só troca o texto: refazer a linha a cada passo perderia o toque em "Parar". */
  void baixou() { if (baixando != null) baixando.setText("Baixando: " + t.versao.pct + "%"); }
  private void topo(String nome) { for (int i = 0; i < ls.size(); i++) if (ls.get(i).tipo == TITULO && nome.equals(ls.get(i).texto)) { lista.setSelectionFromTop(i, p.px(12)); return; } }
  /** Já houve um grupo antes deste? O primeiro arredonda a folha em cima. */
  private static boolean ls(List<Linha> n) { for (Linha l : n) if (l.tipo == TITULO) return true; return false; }

  /** O quadro onde a pessoa parou, no alto da estante. Fica guardado em arquivo para abrir na hora. */
  private void pedeCena() {
    Obra o = alvo; if (o == null) return; int pag = t.estado.terminou(o.id) ? 0 : t.estado.ve(o.id).optInt("pag"); String k = o.id + "-" + (o.epub ? 0 : pag); if (k.equals(cenaDe)) { t.colore(o); return; } cenaDe = k;
    t.faz(() -> {
      Bitmap b = null; java.io.File pasta = new java.io.File(t.getCacheDir(), "destaque"), f = new java.io.File(pasta, k + ".jpg");
      try { if (f.exists()) b = BitmapFactory.decodeFile(f.getPath()); } catch (OutOfMemoryError x) { }
      if (b == null) try {
        if (o.epub) { Bitmap c; try { byte[] x = Acervo.tudo(t.acervo.capa(o.id)); c = BitmapFactory.decodeByteArray(x, 0, x.length); } catch (java.io.IOException x) { c = Miniaturas.escrita(t, o.titulo); } b = c; }
        else {
          Motor.Pagina g = t.motor.pagina(o.id, pag); float[] q = t.quadros(o, pag, g); float w = q[2], h = q[3], a = Math.max(.9f, Math.min(1.15f, w / h)), x = q[0], y = q[1]; if (w / h > a) { x += (w - h * a) / 2; w = h * a; } else { y += (h - w / a) / 2; h = w / a; }
          int L = Math.min(1100, Math.round(w)); b = Bitmap.createBitmap(Math.max(1, L), Math.max(1, Math.round(L / a)), Bitmap.Config.ARGB_8888); new Canvas(b).drawBitmap(g.mapa, new Rect(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h)), new Rect(0, 0, b.getWidth(), b.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG)); g = null; if (!t.lendo()) t.motor.solta();
        }
        java.io.File[] velhos = pasta.listFiles(); if (velhos != null) for (java.io.File v : velhos) v.delete(); pasta.mkdirs(); try (java.io.FileOutputStream s = new java.io.FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 90, s); }
      } catch (Exception | OutOfMemoryError x) { android.util.Log.w("Zum", "destaque", x); }
      if (b == null) return; float a = o.epub ? 1 : (float) b.getWidth() / b.getHeight(); Bitmap m = Miniaturas.naPlaca(b); t.runOnUiThread(() -> { if (!k.equals(cenaDe)) return; cena = m; forma = a; linhas.notifyDataSetChanged(); montaMini(); t.colore(o); });
    });
  }
  void esqueceCena() { cenaDe = ""; java.io.File[] v = new java.io.File(t.getCacheDir(), "destaque").listFiles(); if (v != null) for (java.io.File f : v) f.delete(); }

  /** O desenho some aos poucos para dentro da luz do tema. */
  private static class Cena extends View {
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), v = new Paint(); private Bitmap b; private final int veu, nada; private final float dens, alta; private float forma;
    Cena(Tela t, int veu) { super(t); this.veu = veu; nada = veu & 0xffffff; dens = t.getResources().getDisplayMetrics().density; alta = .76f * t.altura(); }
    void poe(Bitmap m, float f) { b = m; forma = f; requestLayout(); pinta(); invalidate(); }
    @Override protected void onMeasure(int w, int h) { int l = MeasureSpec.getSize(w); setMeasuredDimension(l, Math.round(Math.min(alta, l / forma))); }
    @Override protected void onSizeChanged(int w, int h, int a, int d) { pinta(); }
    private void pinta() {
      int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return; v.setShader(new LinearGradient(0, 0, 0, 128 * dens, new int[]{veu, veu, nada}, new float[]{0, .24f, 1}, Shader.TileMode.CLAMP)); if (b == null) return;
      BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max((float) w / b.getWidth(), (float) h / b.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((w - b.getWidth() * k) / 2, (h - b.getHeight() * k) / 2); s.setLocalMatrix(m);
      p.setShader(new ComposeShader(s, new LinearGradient(0, h * .52f, 0, h * .97f, 0xff000000, 0, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN));
    }
    @Override protected void onDraw(Canvas c) { if (b != null) c.drawRect(0, 0, getWidth(), getHeight(), p); c.drawRect(0, 0, getWidth(), 128 * dens, v); }
  }
  private View heroi() {
    Temas.Cores c = p.k; FrameLayout f = new FrameLayout(t); if (alvo == null) { f.setMinimumHeight(p.px(92)); poeNome(f); return f; }
    LinearLayout v = p.pilha(); Cena cn = new Cena(t, c.veu); cn.poe(cena, forma); v.addView(cn, new LinearLayout.LayoutParams(-1, -2));
    TextView h = p.texto(alvo.titulo, 32, 700, c.ink), s = p.texto(onde(), 16, 400, c.ink2); h.setLetterSpacing(-.03f); Button b = p.botao(acao(), r == null || r.acesso || !alvo.exemplo); b.setOnClickListener(x -> t.abre(alvo));
    int lado = Math.max(p.px(20), (t.largura() - p.px(1040)) / 2); LinearLayout x = p.pilha(h); x.addView(s, p.larg(8, 16)); x.addView(b, new LinearLayout.LayoutParams(Math.min(t.largura() - lado * 2, p.px(360)), -2)); x.setPadding(lado, p.px(72), lado, p.px(24));
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c.pele & 0xffffff, c.pele, c.pele & 0xffffff}); if (android.os.Build.VERSION.SDK_INT >= 29) g.setColors(g.getColors(), new float[]{0, .56f, 1}); x.setBackground(g);
    LinearLayout.LayoutParams lp = Pecas.larg(); lp.topMargin = -p.px(132); v.addView(x, lp); v.setOnClickListener(z -> t.abre(alvo)); v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); f.addView(v); poeNome(f); return f;
  }
  private void poeNome(FrameLayout f) {
    Temas.Cores c = p.k; int lado = Math.max(p.px(20), (t.largura() - p.px(1040)) / 2);
    Drawable tinta = t.getDrawable(R.drawable.nome_tinta).mutate(); tinta.setTint(c.ink); ImageView n = new ImageView(t); n.setImageDrawable(new LayerDrawable(new Drawable[]{tinta, t.getDrawable(R.drawable.nome_lente)})); n.setContentDescription("Zum"); FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-2, -2); nl.leftMargin = lado; nl.topMargin = p.px(21); f.addView(n, nl);
  }
  private String achados() {
    if (r == null) return "Procurando quadrinhos e livros no celular..."; if (!r.acesso) return "Permita o acesso aos arquivos e o Zum acha sozinho os quadrinhos, PDFs e EPUBs do celular. Nenhum arquivo sai do aparelho.";
    if (r.erro) return "A busca falhou. Saia do app e volte para tentar de novo."; int q = 0, l = 0, d = 0; for (Obra o : r.obras) if (!t.filtro.leitura(o)) d++; else if (t.filtro.quadrinho(o)) q++; else l++;
    List<String> x = new ArrayList<>(); if (q > 0) x.add(q + (q == 1 ? " quadrinho" : " quadrinhos")); if (l > 0) x.add(l + (l == 1 ? " livro" : " livros")); int f = t.filtro.faltam; if (d > 0 && f == 0) x.add(d + (d == 1 ? " outro PDF" : " outros PDFs"));
    String s = x.isEmpty() && f > 0 ? "" : x.isEmpty() ? "Não achei nenhum CBZ, CBR, PDF ou EPUB. Baixe um e volte aqui: ele aparece sozinho." : "Achei " + (x.size() == 1 ? x.get(0) : String.join(", ", x.subList(0, x.size() - 1)) + " e " + x.get(x.size() - 1)) + " neste celular."; if (f > 0) s = (s + " Separando os PDFs que são leitura: " + (f == 1 ? "falta 1." : "faltam " + f + ".")).trim();
    return s + (r.ruins == 0 ? "" : r.ruins == 1 ? " 1 arquivo está danificado ou com senha." : " " + r.ruins + " arquivos estão danificados ou com senha.");
  }

  /** Cartão da grade. O mesmo serve para obra e para pilha de edições; também é usado na tela da série. */
  static class Carta extends FrameLayout {
    private final Tela t; private final Pecas p; final Miniaturas.Quadro q; private final TextView a, b; private final View barra; private final Estrelas nota; private final ImageButton mais; private final LinearLayout v; private final Paint folha = new Paint(Paint.ANTI_ALIAS_FLAG); private boolean pilha; private float pct;
    Carta(Tela t, Pecas p) {
      super(t); this.t = t; this.p = p; setWillNotDraw(false); q = new Miniaturas.Quadro(t, p.px(12), 2 / 3f, p.k.toque); a = p.texto("", 16, 600, p.k.ink); Pecas.corta(a, 2); b = p.texto("", 14, 400, p.k.ink2); Pecas.corta(b, 2);
      Paint x = new Paint(Paint.ANTI_ALIAS_FLAG); barra = new View(t) { @Override protected void onDraw(Canvas c) { float h = getHeight(), w = getWidth(); x.setColor(p.k.fio); c.drawRoundRect(0, 0, w, h, h / 2, h / 2, x); x.setColor(p.k.acc); c.drawRoundRect(0, 0, Math.max(h, w * pct / 100), h, h / 2, h / 2, x); } };
      v = p.pilha(q); v.addView(a, p.larg(10, 0)); v.addView(b, p.larg(3, 0)); nota = new Estrelas(p, 14, null); LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2); nl.topMargin = p.px(6); v.addView(nota, nl); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, p.px(4)); l.topMargin = p.px(8); v.addView(barra, l); addView(v);
      mais = p.icone(R.drawable.i_mais, ""); mais.setImageTintList(ColorStateList.valueOf(Color.WHITE)); mais.setBackground(new android.graphics.drawable.InsetDrawable(Pecas.forma(0xa6000000, p.px(15)), p.px(7))); mais.setScaleType(ImageView.ScaleType.CENTER_INSIDE); mais.setPadding(p.px(13), p.px(13), p.px(13), p.px(13)); addView(mais, new LayoutParams(p.px(44), p.px(44), Gravity.TOP | Gravity.END)); setForeground(p.toca(null, p.px(12)));
    }
    void poe(Object o) {
      setVisibility(o == null ? INVISIBLE : VISIBLE); if (o == null) return; pilha = o instanceof Series.Serie; v.setPadding(0, pilha ? p.px(10) : 0, 0, 0); q.cor(pilha ? p.k.solido : p.k.toque); mais.setVisibility(pilha || ((Obra) o).exemplo ? GONE : VISIBLE);
      if (pilha) { Series.Serie s = (Series.Serie) o; int soma = 0; for (Obra x : s.ls) soma += t.estado.pct(x); pct = Math.round((float) soma / s.ls.size()); a.setText(s.nome); b.setText(s.resumo(t.estado)); t.minis.poe(q, Series.daVez(s, t.estado)); setOnClickListener(x -> t.ajustes.serie(s.chave)); setOnLongClickListener(null); }
      else { Obra x = (Obra) o; pct = t.estado.pct(x); org.json.JSONObject d = t.estado.dados(x.id); String au = d == null ? "" : d.optString("autor"); a.setText(x.titulo); b.setText(!au.isEmpty() ? au : x.epub ? "EPUB" : x.resumo()); t.minis.poe(q, x); setOnClickListener(z -> t.abre(x)); mais.setContentDescription("Opções de " + x.titulo); mais.setOnClickListener(z -> t.ajustes.ficha(x)); if (x.exemplo) setOnLongClickListener(null); else setOnLongClickListener(z -> { t.ajustes.ficha(x); return true; }); }
      double m = pilha ? t.diario.media(((Series.Serie) o).chave) : t.diario.nota(((Obra) o).id) / 2.; nota.poe(m); nota.setVisibility(m > 0 ? VISIBLE : GONE);
      barra.setVisibility(pct > 0 ? VISIBLE : GONE); barra.invalidate(); setContentDescription(a.getText() + ", " + b.getText() + (m > 0 ? (pilha ? ", média " : ", nota ") + Diario.escreve(m) + " de 5" : "") + (pct > 0 ? ", " + Math.round(pct) + " por cento lido" : "")); invalidate();
    }
    /** As duas edições de trás, aparecendo por cima da capa. */
    @Override protected void onDraw(Canvas c) { if (!pilha) return; float w = getWidth(), r = p.px(12); folha.setColor(p.k.ink); folha.setAlpha(56); c.drawRoundRect(r, 0, w - r, p.px(40), r, r, folha); folha.setAlpha(97); c.drawRoundRect(r / 2, p.px(5), w - r / 2, p.px(45), r, r, folha); }
  }
  static LinearLayout fileira(Tela t, Pecas p, int n) { LinearLayout l = new LinearLayout(t); for (int i = 0; i < n; i++) { LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(0, -2, 1); if (i > 0) x.leftMargin = p.px(12); l.addView(new Carta(t, p), x); } return l; }
  static void enche(LinearLayout l, Object[] os) { for (int i = 0; i < l.getChildCount(); i++) ((Carta) l.getChildAt(i)).poe(i < os.length ? os[i] : null); }

  /** A folha translúcida que segura a grade, cortada em linhas. */
  static FrameLayout naFolha(Tela t, Pecas p, View v, int raioCima, int raioBaixo, int cima, int baixo) {
    FrameLayout f = new FrameLayout(t); int fora = p.px(12) + Math.max(0, (t.largura() - p.px(1080)) / 2); if (v.getBackground() != null) v = p.pilha(v); // a linha que já tem fundo vai dentro de outra
    v.setBackground(new Vidro.Fatia(p.k, p.px(raioCima), p.px(raioBaixo), p.dens)); v.setPadding(p.px(16), p.px(cima), p.px(16), p.px(baixo)); FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2); l.leftMargin = l.rightMargin = fora; f.addView(v, l); return f;
  }

  private class Linhas extends BaseAdapter {
    @Override public int getCount() { return ls.size(); }
    @Override public Object getItem(int i) { return ls.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public boolean isEnabled(int i) { return false; }
    @Override public boolean areAllItemsEnabled() { return false; }
    @Override public int getViewTypeCount() { return 11; }
    @Override public int getItemViewType(int i) { return ls.get(i).tipo; }
    private View naFolha(View v, int raioCima, int raioBaixo, int cima, int baixo) { return Estante.naFolha(t, p, v, raioCima, raioBaixo, cima, baixo); }
    @Override public View getView(int i, View v, ViewGroup g) {
      Linha l = ls.get(i);
      if (l.tipo == LINHA) { if (v == null || v.getTag() != p || ((LinearLayout) ((FrameLayout) v).getChildAt(0)).getChildCount() != colunas) { v = naFolha(fileira(t, p, colunas), 0, 0, 0, 20); v.setTag(p); } enche((LinearLayout) ((FrameLayout) v).getChildAt(0), l.cartas); return v; }
      switch (l.tipo) {
        case HEROI: return heroi();
        case TITULO: return naFolha(p.titulo(l.texto), l.cartas != null ? 28 : 0, 0, l.cartas != null ? 24 : 4, 12);
        case FIM: { View x = naFolha(new View(t), 0, 28, 0, 0); ((FrameLayout) x).getChildAt(0).getLayoutParams().height = p.px(28); x.setPadding(0, 0, 0, p.px(12)); return x; }
        case BUSCA: {
          TextView s = p.texto(achados(), r != null && r.acesso ? 14 : 16, 400, r != null && r.acesso ? p.k.ink2 : p.k.ink); s.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); if (r == null || r.acesso) {
            int f = p.px(20) + Math.max(0, (t.largura() - p.px(1080)) / 2); LinearLayout c = new LinearLayout(t); c.setGravity(Gravity.CENTER_VERTICAL); c.setPadding(f, 0, f, p.px(16)); c.addView(s, new LinearLayout.LayoutParams(0, -2, 1)); boolean tem = false; for (Obra o : t.obras) tem |= !o.exemplo; if (!tem) return c;
            ImageButton b = p.icone(R.drawable.i_busca, "Procurar na estante"); b.setBackground(p.toca(Pecas.forma(p.k.toque, p.px(24)), p.px(24))); b.setOnClickListener(x -> Busca.abre(t)); LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(p.px(48), p.px(48)); bl.leftMargin = p.px(12); c.addView(b, bl); return c;
          }
          Button b = p.botao("Permitir busca", true); b.setOnClickListener(x -> t.pedeAcesso()); LinearLayout c = p.pilha(s); c.addView(b, p.larg(16, 0)); View f = naFolha(c, 28, 28, 20, 20); f.setPadding(0, 0, 0, p.px(12)); return f;
        }
        case NOVA: {
          Versao o = t.versao; baixando = null; String m = o.estado == Versao.BAIXANDO ? "Baixando: " + o.pct + "%" : o.estado == Versao.INSTALANDO ? "Siga na tela do Android. Quando terminar, toque em Abrir." : o.erro != null ? o.erro : "São " + o.mb() + " MB. Sua estante e seu progresso continuam iguais.";
          TextView s = p.texto(m, 16, 400, p.k.ink); LinearLayout c = p.pilha(p.titulo("Saiu a Zum " + o.nova())); c.addView(s, p.larg(8, 0)); if (o.estado == Versao.BAIXANDO) baixando = s; else s.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
          if (o.estado == Versao.BAIXANDO) { Button b = p.botao("Parar", false); b.setOnClickListener(x -> { Pecas.liga(b, false); o.cancela(); }); c.addView(b, p.larg(16, 0)); }
          else if (o.estado == Versao.PARADA) { Button a = p.botao("Agora não", false), b = p.botao(o.erro == null ? "Atualizar" : "Tentar de novo", true); a.setOnClickListener(x -> o.pula()); b.setOnClickListener(x -> o.atualiza()); c.addView(p.dupla(a, b), p.larg(16, 0)); }
          View f = naFolha(c, 28, 28, 20, 20); f.setPadding(0, 0, 0, p.px(16)); return f;
        }
        case PAGINAS: {
          Button a = p.botao("Anterior", false), b = p.botao("Próxima", false); Pecas.liga(a, l.pag > 0); Pecas.liga(b, l.pag < l.de - 1); a.setOnClickListener(x -> vira(l.texto, l.pag - 1)); b.setOnClickListener(x -> vira(l.texto, l.pag + 1)); a.setContentDescription("Página anterior de " + l.texto); b.setContentDescription("Próxima página de " + l.texto);
          TextView s = p.texto((l.pag + 1) + " de " + l.de, 16, 600, p.k.ink); s.setGravity(Gravity.CENTER); s.setContentDescription("Página " + (l.pag + 1) + " de " + l.de); LinearLayout c = new LinearLayout(t); c.setGravity(Gravity.CENTER_VERTICAL); c.addView(a, new LinearLayout.LayoutParams(-2, -2)); c.addView(s, new LinearLayout.LayoutParams(0, -2, 1)); c.addView(b, new LinearLayout.LayoutParams(-2, -2)); return naFolha(c, 0, 0, 0, 20);
        }
        case OUTROS: { Button b = p.botao(l.texto, false); b.setOnClickListener(x -> { verOutros = !verOutros; refaz(); if (verOutros) topo("Outros PDFs"); }); FrameLayout f = new FrameLayout(t); f.addView(b, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); f.setPadding(0, 0, 0, p.px(12)); return f; }
        case OCULTOS: { Button b = p.botao(l.texto, false); b.setOnClickListener(x -> { t.estado.mostraTudo(); refaz(); }); FrameLayout f = new FrameLayout(t); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER); f.addView(b, q); f.setPadding(0, 0, 0, p.px(12)); return f; }
        case IMPORTA: { Button b = p.botao("Escolher arquivo", false); b.setOnClickListener(x -> t.escolheArquivo()); TextView s = p.texto(recado, 16, 400, p.k.ink); s.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); LinearLayout c = p.pilha(p.titulo("Ler um arquivo seu")); c.addView(s, p.larg(12, 0)); c.addView(b, p.larg(16, 0)); return naFolha(c, 28, 28, 20, 20); }
        default: { TextView s = p.texto("CBR lido com UnRAR, de Alexander Roshal.", 14, 400, p.k.ink2); int f = p.px(28) + Math.max(0, (t.largura() - p.px(1080)) / 2); s.setPadding(f, p.px(12), f, 0); return s; }
      }
    }
  }
}
