package com.lumenconnection.zum;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** A leitura: um quadro por vez, balão ampliado, livro em letra grande e correção de quadros. A página é desenhada pela Folha, atrás daqui. */
class Leitor extends LinearLayout {
  /** Uma parada da leitura: o quadro `i`, mostrado inteiro (v = q) ou em partes. */
  private static class Passo { int i; float[] q, v; }
  private final Tela t; final Palco palco; private final Livro livro; private final View noite, luz; private final FrameLayout fala; private final TextView aviso; private final LinearLayout fim; private final LinearLayout ferr, guia; private final FrameLayout nav; private Tutorial tut;
  private Pecas p; private TextView onde, parte, dica; private ImageButton bVolta, bInteira, bMarca, bAjustes; private Livro.Telas folhas; private JSONObject alvo; private View linha; private float andou; private Button bNovo, bApaga, bOrdem, bDesfaz;

  Obra o; int pag; private int passo, telas = 1, tela, vez; private Motor.Pagina pg; private boolean aberto, inteira, editando, original, chegou; boolean texto;
  private List<float[]> qs = new ArrayList<>(); private final List<Passo> passos = new ArrayList<>(); private JSONObject nova; private float mx, my, ms;

  Leitor(Tela t) {
    super(t); this.t = t; setOrientation(VERTICAL); setVisibility(GONE); palco = new Palco(t); addView(palco, new LayoutParams(-1, 0, 1));
    luz = new View(t); palco.addView(livro = new Livro(t), new FrameLayout.LayoutParams(-1, -1)); livro.setVisibility(GONE); noite = new View(t); noite.setBackgroundColor(0xff2a1300); noite.setAlpha(0); palco.addView(noite, new FrameLayout.LayoutParams(-1, -1));
    fala = new FrameLayout(t); fala.setVisibility(GONE); palco.addView(fala, new FrameLayout.LayoutParams(-1, -1)); aviso = new TextView(t); aviso.setVisibility(GONE); aviso.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); palco.addView(aviso);
    fim = new LinearLayout(t); fim.setOrientation(VERTICAL); fim.setVisibility(GONE); fim.setClickable(true); palco.addView(fim, new FrameLayout.LayoutParams(-1, -1)); ferr = new LinearLayout(t); ferr.setOrientation(VERTICAL); ferr.setVisibility(GONE); addView(ferr); guia = new LinearLayout(t); guia.setVisibility(GONE); addView(guia); nav = new FrameLayout(t); addView(nav); veste();
  }

  void veste() {
    Temas.Cores c = Temas.leitura(t.cores); p = new Pecas(t, c); fala.setBackgroundColor(0xc70b0b12); p.letra(aviso, 16, 400); aviso.setTextColor(c.ink); aviso.setGravity(Gravity.CENTER); aviso.setPadding(p.px(20), p.px(12), p.px(20), p.px(12)); aviso.setMaxWidth(p.px(420)); aviso.setBackground(new Vidro(aviso, null, 0xf414141e, p.px(24), c));
    FrameLayout.LayoutParams a = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); a.setMargins(p.px(16), 0, p.px(16), p.px(12)); aviso.setLayoutParams(a);
    nav.removeAllViews(); LayoutParams l = new LayoutParams(Math.min(t.largura() - p.px(20), p.px(560)), p.px(56)); l.gravity = Gravity.CENTER_HORIZONTAL; l.topMargin = p.px(4); l.bottomMargin = p.px(8); nav.setLayoutParams(l); nav.setBackground(new Vidro(nav, null, c.vidro, p.px(28), c)); nav.setPadding(p.px(4), p.px(4), p.px(4), p.px(4)); nav.setClipToOutline(true); nav.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), p.px(28)); } });
    LinearLayout b = new LinearLayout(t); b.setGravity(Gravity.CENTER_VERTICAL); ImageButton sai = p.icone(R.drawable.i_estante, "Voltar à estante"); sai.setOnClickListener(v -> fecha()); bVolta = p.icone(R.drawable.i_volta, "Quadro anterior"); bVolta.setOnClickListener(v -> pede(-1)); bInteira = p.icone(R.drawable.i_pagina, "Ver página inteira"); bInteira.setOnClickListener(v -> { if (tut != null) tut.botaoInteira(); else paginaInteira(); }); bMarca = p.icone(R.drawable.i_marca, "Marcar esta tela"); bMarca.setOnClickListener(v -> marca()); ImageButton aj = bAjustes = p.icone(R.drawable.i_ajustes, "Ajustes"); aj.setOnClickListener(v -> { if (tut != null) tut.botaoAjustes(); else if (chegou && !editando) t.ajustes.leitura(); });
    onde = p.texto("", 16, 600, c.ink); parte = p.texto("", 14, 400, c.ink2); onde.setGravity(Gravity.CENTER); parte.setGravity(Gravity.CENTER); onde.setSingleLine(); parte.setSingleLine(); onde.setEllipsize(android.text.TextUtils.TruncateAt.END); LinearLayout m = p.pilha(onde); m.addView(parte, p.larg(1, 0)); int q = p.px(48);
    b.addView(sai, q, q); b.addView(bVolta, q, q); b.addView(m, new LayoutParams(0, -2, 1)); b.addView(bInteira, q, q); b.addView(bMarca, q, q); b.addView(aj, q, q); nav.addView(b, new FrameLayout.LayoutParams(-1, -1));
    Paint x = new Paint(Paint.ANTI_ALIAS_FLAG); linha = new View(t) { @Override protected void onDraw(Canvas g) { float w = getWidth(), h = getHeight(); x.setColor(c.fio); g.drawRoundRect(0, 0, w, h, h, h, x); x.setColor(c.acc); g.drawRoundRect(0, 0, w * andou, h, h, h, x); } }; FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(-1, p.px(3), Gravity.BOTTOM); ll.leftMargin = ll.rightMargin = p.px(24); ll.bottomMargin = -p.px(4); nav.addView(linha, ll); nav.setClipToPadding(false);
    montaFerramentas(c); if (tut != null) tut.veste(p); aplicaLuz(); if (aberto && chegou) rotulo(); if (aberto) setBackground(texto ? new Escuro(c.fundo) : null);
  }
  /** Fundo da leitura de livro: a mesma luz que a Folha desenha atrás dos quadrinhos. */
  private class Escuro extends Temas.Fundo {
    private final Paint s = new Paint(); Escuro(String css) { super(css, t.dens(), false); }
    @Override protected void onBoundsChange(Rect r) { super.onBoundsChange(r); s.setShader(new LinearGradient(0, 0, 0, Math.max(1, r.height()), Folha.SOMBRA, new float[]{0, .7f, 1}, Shader.TileMode.CLAMP)); }
    @Override public void draw(Canvas c) { super.draw(c); c.drawRect(getBounds(), s); }
  }
  void aplicaLuz() { noite.setAlpha(t.estado.n("luz", 0) / 100f); }
  JSONObject e() { return t.estado.livro(o.id); }
  boolean sentido() { return t.sentido(o); }
  boolean aberto() { return aberto; }
  boolean comoLivro() { return texto || original; }

  // ---- Tutorial ----
  /** O exemplo abre num progresso de mentira: o que a pessoa já leu dele fica como estava. */
  void ensina(Obra x) { soltaTutorial(); t.estado.ensaia(x.id); tut = new Tutorial(t, this, guia); tut.veste(p); abre(x); }
  private void soltaTutorial() { if (tut == null) return; tut.solta(); tut = null; t.estado.ensaia(null); }
  /** Deixa a leitura neste ponto, se já não está. */
  void poeEm(int i, int q, boolean toda, boolean comFala) {
    if (!comFala) fala.setVisibility(GONE); if (pag == i && inteira == toda && (toda || quadro() == q)) return; inteira = toda; if (pag == i) { passo = prim(q); camera(true); return; } JSONObject m = new JSONObject(); Estado.poe(m, "q", q); alvo = m; vai(i, 0, 0, i);
  }
  void fechaFala() { fala.setVisibility(GONE); }
  /** Pulsa o botão que o tutorial pede e deixa o outro parado. */
  void pulsa(float v) { boolean a = tut != null && tut.nosAjustes(); for (ImageButton b : new ImageButton[]{bInteira, bAjustes}) { float k = (b == bAjustes) == a ? v : 1; b.setScaleX(k); b.setScaleY(k); } }
  /** Lendo esta página quadro a quadro. */
  boolean dePerto(int i) { return pag == i && !inteira; }
  /** Um ponto da página, em frações dela, no lugar em que aparece na tela. */
  float[] ponto(float x, float y) { return pg == null ? new float[]{-999, -999} : new float[]{mx + x * pg.mapa.getWidth() * ms, my + y * pg.mapa.getHeight() * ms}; }
  /** Avançar ou voltar por gesto, volume ou botão. */
  void pede(int d) { if (tut == null) anda(d); else if (chegou) tut.anda(d); }

  // ---- Abrir e fechar ----
  void abre(Obra x) {
    Series.herda(x, Series.todas(t.obras, t.estado), t.estado); aberto = true; o = x; inteira = editando = original = chegou = false; pg = null; setVisibility(VISIBLE); fim.setVisibility(GONE); fala.setVisibility(GONE); ferr.setVisibility(GONE); aviso.setVisibility(GONE);
    JSONObject e = e(); if (e.optInt("fim") == 1) for (String k : new String[]{"fim", "pag", "passo", "frac"}) Estado.poe(e, k, 0); onde.setText(""); parte.setText(""); andou = 0;
    usaModo(x.epub || e.optInt("modo") == 1); aplicaLuz(); palco.requestFocus(); if (x.rar || x.pdf) avisa("Abrindo o " + (x.pdf ? "PDF" : "CBR") + "...", 120000);
    // PDF tanto pode ser HQ quanto livro: olha três páginas do meio e decide pela maioria
    if (x.pdf && !e.has("modo")) { int eu = ++vez; t.faz(() -> { int sim = 0, foi = 0; for (int i : new TreeSet<>(Arrays.asList((int) (x.n * .3), (int) (x.n * .5), (int) (x.n * .7)))) { if (eu != vez) return; try { if (t.motor.impressa(x.id, i).texto) sim++; foi++; } catch (Exception | OutOfMemoryError y) { } } boolean l = foi > 0 && sim * 2 > foi; t.runOnUiThread(() -> { if (eu != vez) return; Estado.poe(e, "modo", l ? 1 : 0); t.estado.salva(); usaModo(l); comeca(); }); }); return; }
    comeca();
  }
  private void comeca() {
    JSONObject e = e(); vai(Math.max(0, Math.min(o.n - 1, e.optInt("pag"))), texto ? e.optDouble("frac", 0) : e.optInt("passo")); String li = t.estado.lingua(o.id); if (!texto && li != null && t.pacotes.instalado(li)) t.traducao.prepara(li);
    if (tut == null && !t.estado.d.has("pazVista")) { t.estado.poe("pazVista", 1); if (!t.silencio.pode(t.estado.n("avisos", 1))) t.ajustes.paz(); }
  }
  /** Só depois que a primeira página chegou, para não cobrir o "Abrindo". */
  private void ensina() {
    if (tut != null) { tut.comeca(); return; } if (aviso.getText().toString().startsWith("Abrindo")) aviso.setVisibility(GONE); String k = texto ? "dicaL" : "dica"; if (t.estado.n(k, 0) == 1) return; t.estado.poe(k, 1);
    avisa(texto ? "Toque para avançar, ou na borda esquerda para voltar. O tamanho da letra fica em Ajustes." : "Toque para avançar. Toque num balão para ampliar a fala.", 7000);
  }
  void fecha() { soltaTutorial(); vez++; aberto = false; pg = null; folhas = null; livro.solta(); setVisibility(GONE); t.fechou(); }
  private void usaModo(boolean on) { texto = on; original = inteira = false; livro.setVisibility(on ? VISIBLE : GONE); setBackground(on ? new Escuro(p.k.fundo) : null); if (on) t.folha.some(); else livro.solta(); palco.setContentDescription(on ? null : "Página. Toque para avançar."); }
  private final Runnable some = this::someAviso; private void someAviso() { aviso.setVisibility(GONE); }
  void avisa(String s, int ms) { aviso.setText(s); aviso.setVisibility(VISIBLE); removeCallbacks(some); postDelayed(some, ms); }

  // ---- Páginas ----
  private void vai(int i, double lugar) { alvo = null; vai(i, lugar, 0, i); }
  private void vai(int i, double lugar, int pulos, int pedida) {
    int eu = ++vez; if (texto) { vaiTexto(i, lugar, pulos, pedida, eu); return; } Obra x = o; Motor.Pagina ja = t.motor.pronta(x.id, i); if (ja != null) { chega(i, ja, lugar, pulos, pedida); return; }
    t.faz(() -> { if (eu != vez) return; Motor.Pagina n = null; boolean cheio = false; try { n = t.motor.pagina(x.id, i); } catch (Exception | OutOfMemoryError y) { cheio = y instanceof Acervo.SemEspaco; android.util.Log.w("Zum", "página " + i, y); } Motor.Pagina r = n; boolean c = cheio; t.runOnUiThread(() -> { if (eu != vez) return; if (c) avisa("Falta espaço no celular para abrir este CBR. Libere espaço e tente de novo.", 7000); else if (r == null) pula(i, lugar, pulos, pedida, 5); else chega(i, r, lugar, pulos, pedida); }); });
  }
  /** Página estragada não pode travar a leitura. */
  private void pula(int i, double lugar, int pulos, int pedida, int max) { int j = i + (chegou && i < pag ? -1 : 1); if (pulos < max && j >= 0 && j < o.n) vai(j, lugar, pulos + 1, pedida); else avisa("Não consegui abrir: " + o.lugar(Math.min(o.n - 1, pedida)) + ".", 4200); }
  private void chega(int i, Motor.Pagina n, double lugar, int pulos, int pedida) {
    boolean prim = !chegou; chegou = true; pag = i; pg = n; refaz((int) lugar); if (prim) ensina(); if (pulos > 0) avisa("A página " + (pedida + 1) + " está danificada e foi pulada.", 4200);
    int eu = vez; Obra x = o; if (i + 1 < x.n) t.faz(() -> { if (eu == vez) try { t.motor.pagina(x.id, i + 1); } catch (Exception | OutOfMemoryError y) { } });
  }
  private void refaz(int lugar) { float[] q = t.quadros(o, pag, pg); qs.clear(); for (int k = 0; k < q.length; k += 4) qs.add(Arrays.copyOfRange(q, k, k + 4)); monta(); JSONObject m = alvo; alvo = null; passo = m != null ? prim(m.optInt("q")) : lugar < 0 ? passos.size() - 1 : Math.min(lugar, passos.size() - 1); camera(false); guarda(); }
  private void guarda() { JSONObject e = e(); Estado.poe(e, "frac", texto ? (double) tela / telas : e.optInt("pag") == pag ? e.optDouble("frac", 0) : 0); Estado.poe(e, "pag", pag); if (o.epub) Estado.poe(e, "sec", 1); if (!texto) Estado.poe(e, "passo", passo); if (tut == null) t.estado.poe("ultimo", o.id); }

  /** Quadro largo em tela em pé vira 2 ou 3 passos com sobra entre eles, para a letra crescer. */
  private void monta() {
    float W = Math.max(1, palco.getWidth()), H = Math.max(1, palco.getHeight()), pw = pg.mapa.getWidth(), ph = pg.mapa.getHeight(); passos.clear();
    for (int i = 0; i < qs.size(); i++) {
      float[] q = qs.get(i); float alt = q[3] * W / q[2], ideal = Math.max(.62f * Math.min(pw, ph), q[3] * W / H); List<Passo> n = new ArrayList<>();
      int partes = t.estado.n("partes", 1) == 1 && !(toda(q) && (t.estado.como(o.id, pag) == Estado.INTEIRA || pg.solta())) && W < H && q[2] > ideal * 1.25f && alt < H * .55f ? (int) Math.ceil((q[2] - ideal * .22f) / (ideal * .78f)) : 1;
      for (int j = 0; j < partes; j++) { Passo s = new Passo(); s.i = i; s.q = q; s.v = partes == 1 ? q : new float[]{q[0] + (q[2] - ideal) * j / (partes - 1), q[1], ideal, q[3]}; n.add(s); } if (sentido()) Collections.reverse(n); passos.addAll(n);
    }
  }
  private void camera(boolean anima) {
    if (pg == null || texto || palco.getWidth() == 0 || passos.isEmpty()) return; float W = palco.getWidth(), H = palco.getHeight(), pw = pg.mapa.getWidth(), m = p.px(8); float[] tudo = {0, 0, pw, pg.mapa.getHeight()}, v = inteira ? tudo : passos.get(passo).v, q = inteira ? tudo : passos.get(passo).q;
    ms = Math.min(Math.min((W - m * 2) / v[2], (H - m * 2) / v[3]), inteira ? 9 * p.dens : 3.4f * W / pw); mx = W / 2 - (v[0] + v[2] / 2) * ms; my = H / 2 - (v[1] + v[3] / 2) * ms;
    int[] a = new int[2], b = new int[2]; palco.getLocationInWindow(a); t.folha.getLocationInWindow(b); float l = a[0] - b[0], c = a[1] - b[1]; t.folha.mostra(pg.mapa, new RectF(l, c, l + W, c + H), new float[]{ms, mx, my, q[0], q[1], q[0] + q[2], q[1] + q[3]}, anima); palco.invalidate(); rotulo();
  }
  private void aceso(ImageButton b, boolean on) { b.setSelected(on); b.setBackground(p.toca(on ? Pecas.forma(p.k.acc, p.px(24)) : null, p.px(24))); b.setImageTintList(android.content.res.ColorStateList.valueOf(on ? p.k.sobre : p.k.ink)); }
  void rotulo() {
    String de = " de " + o.n; bInteira.setVisibility(o.epub ? GONE : VISIBLE); bMarca.setVisibility(o.epub ? VISIBLE : GONE); // nos outros, marcar fica em Ajustes: aqui não cabe mais um botão
    boolean tem = o.epub && marcada() != null; bMarca.setImageResource(tem ? R.drawable.i_marcado : R.drawable.i_marca); bMarca.setContentDescription(tem ? "Tirar o marcador desta tela" : "Marcar esta tela"); boolean on = inteira || original || tut != null && tut.noBotao();
    if (texto) { onde.setText(o.temNomes() ? o.lugar(pag) : o.parte() + " " + (pag + 1) + de); parte.setText("Tela " + (tela + 1) + " de " + telas); andou = (pag + (tela + 1f) / telas) / o.n; on = false; }
    else {
      int k = 0, n = 0; for (Passo s : passos) if (s.i == passos.get(passo).i) { if (s == passos.get(passo)) k = n; n++; }
      onde.setText(editando ? "Corrigindo quadros" : original ? "Página original" : inteira || n == 1 && toda(passos.get(passo).q) ? "Página inteira" : "Quadro " + (passos.get(passo).i + 1) + " de " + qs.size()); parte.setText((!editando && !inteira && n > 1 ? "Parte " + (k + 1) + ", página " : "Página ") + (pag + 1) + de); andou = (pag + (passo + 1f) / passos.size()) / o.n;
    }
    aceso(bInteira, on); aceso(bAjustes, tut != null && tut.nosAjustes()); Pecas.liga(bVolta, !editando); linha.invalidate();
  }

  // ---- Modo livro ----
  private Livro.Medida medida() { Livro.Medida m = new Livro.Medida(); m.dens = p.dens; m.larg = Math.min(palco.getWidth() - p.px(40), p.px(680)); m.alt = palco.getHeight() - p.px(40); m.letra = t.estado.n("letra", 24) * p.dens; return m; }
  private int[] papel() { return Livro.PAPEL[Math.max(0, Math.min(2, t.estado.n("papel", 0)))]; }
  private void vaiTexto(int i, double lugar, int pulos, int pedida, int eu) {
    if (palco.getWidth() == 0) { palco.post(() -> { if (eu == vez) vaiTexto(i, lugar, pulos, pedida, eu); }); return; } Obra x = o; Livro.Medida m = medida(); int[] c = papel();
    t.faz(() -> {
      if (eu != vez) return; Livro.Telas n = null; boolean vazia = false; try { if (x.epub) { Livro.DeTexto d = new Livro.DeTexto(t, livro, x, i, m, c[1]); vazia = d.vazio(); n = vazia ? null : d; } else n = new Livro.DeImagem(t.motor.impressa(x.id, i), m, c[1]); } catch (Exception | OutOfMemoryError y) { android.util.Log.w("Zum", "livro " + i, y); }
      Livro.Telas r = n; boolean v = vazia; t.runOnUiThread(() -> {
        if (eu != vez) return; if (r == null) { if (v && pulos == 0 && (i == 0 || i == x.n - 1) && chegou) return; pula(i, lugar, pulos, v && pedida == i ? i + 1 : pedida, 8); return; }
        boolean prim = !chegou; chegou = true; telas = r.n(); folhas = r; JSONObject a = alvo; alvo = null; tela = a != null ? r.em(a.optDouble("pos", 0)) : lugar < 0 ? telas - 1 : Math.max(0, Math.min(telas - 1, (int) Math.floor(lugar * telas + .001))); pag = i; livro.poe(r, tela, m, c[0]); rotulo(); guarda(); if (prim) ensina();
      });
      if (!x.epub && i + 1 < x.n && eu == vez) try { t.motor.impressa(x.id, i + 1); } catch (Exception | OutOfMemoryError y) { }
    });
  }
  void refazTexto() { if (texto && chegou) vai(pag, (double) tela / telas); }
  void mudaModo(boolean l) { if (l == comoLivro()) return; Estado.poe(e(), "modo", l ? 1 : 0); fim.setVisibility(GONE); pg = null; usaModo(l); vai(pag, 0); }
  void mudaSentido(boolean manga) { Estado.poe(e(), "rtl", manga); t.estado.salva(); if (pg != null) refaz(0); }
  /** Automático, página inteira ou quadro a quadro: nesta página ou na edição toda. */
  void mudaComo(int c, boolean edicao) { if (edicao) t.estado.comoEdicao(o.id, c); else t.estado.comoPagina(o.id, pag, c); if (pg == null) return; inteira = false; fala.setVisibility(GONE); refaz(0); }
  private boolean toda(float[] q) { return qs.size() == 1 && q[2] >= pg.mapa.getWidth() && q[3] >= pg.mapa.getHeight(); }
  void mudaPartes() { if (pg == null) return; int i = passos.get(passo).i; monta(); passo = prim(i); camera(false); }
  private int prim(int i) { for (int k = 0; k < passos.size(); k++) if (passos.get(k).i == i) return k; return 0; }
  void pulaPara(int i) { if (i != pag) { fim.setVisibility(GONE); vai(i, 0); } }

  // ---- Marcadores ----
  private int quadro() { return passos.isEmpty() ? 0 : passos.get(passo).i; }
  /** O marcador da tela ou do quadro que está à vista, ou nulo. */
  JSONObject marcada() {
    if (!chegou) return null; for (JSONObject m : t.estado.marcas(o.id)) if (m.optInt("pag") == pag && (texto ? m.has("pos") && folhas != null && folhas.em(m.optDouble("pos")) == tela : m.has("q") && m.optInt("q") == quadro())) return m; return null;
  }
  void marca() {
    if (!chegou || editando || (texto && folhas == null)) return; JSONObject m = marcada();
    if (m != null) { for (; m != null; m = marcada()) t.estado.desmarca(o.id, m); avisa("Marcador tirado.", 2000); } // com a letra menor, dois podem cair na mesma tela
    else {
      m = new JSONObject(); Estado.poe(m, "pag", pag); if (texto) Estado.poe(m, "pos", folhas.pos(tela)); else Estado.poe(m, "q", quadro());
      String s = o.epub ? Partes.limpa(folhas.le(tela).replace('\ufffc', ' ')) : texto ? "Tela " + (tela + 1) : "Quadro " + (quadro() + 1); if (s.length() > 90) { int f = s.lastIndexOf(' ', 90); s = s.substring(0, f > 40 ? f : 90) + "..."; } Estado.poe(m, "txt", s.isEmpty() ? "Imagem" : s); t.estado.marca(o.id, m); avisa("Marcado. A lista fica em Ajustes.", 2500);
    }
    rotulo();
  }
  void mudouMarca() { if (chegou) rotulo(); }
  void vaiMarca(JSONObject m) { fim.setVisibility(GONE); fala.setVisibility(GONE); aviso.setVisibility(GONE); if (!original) inteira = false; int i = Math.max(0, Math.min(o.n - 1, m.optInt("pag"))); alvo = m; vai(i, 0, 0, i); }

  void paginaInteira() {
    if (!chegou || editando || o.epub) return; if (original) { usaModo(true); vai(pag, e().optDouble("frac", 0)); return; } if (texto) { usaModo(false); original = inteira = true; pg = null; vai(pag, 0); return; } inteira = !inteira; aviso.setVisibility(GONE); fala.setVisibility(GONE); camera(true); if (inteira) dica("dicaPagina", "Arraste para virar a página. Tocar abre o quadro.");
  }
  /** Lembrete do que o gesto faz, só nas duas primeiras vezes. */
  private void dica(String k, String s) { int n = t.estado.n(k, 0); if (tut != null || n >= 2) return; t.estado.poe(k, n + 1); avisa(s, 5000); }

  // ---- Andar ----
  void anda(int d) {
    if (!chegou || editando) return; if (fala.getVisibility() == VISIBLE) { fala.setVisibility(GONE); if (d > 0) return; }
    if (fim.getVisibility() == VISIBLE) { if (d < 0) { fim.setVisibility(GONE); Estado.poe(e(), "fim", 0); t.estado.salva(); if (nova != null && Diario.vazia(nova)) t.diario.tira(nova); nova = null; } return; } aviso.setVisibility(GONE);
    if (texto) { int n = tela + d; if (n >= 0 && n < telas) { tela = n; livro.vai(n); rotulo(); guarda(); } else if (n < 0) { if (pag > 0) vai(pag - 1, -1); } else if (pag + 1 < o.n) vai(pag + 1, 0); else acabou(); return; }
    if (inteira) { int n = pag + d; if (n >= 0 && n < o.n) vai(n, 0); else if (d > 0) acabou(); return; }
    int n = passo + d; if (n >= 0 && n < passos.size()) { passo = n; camera(true); guarda(); } else if (n < 0) { if (pag > 0) vai(pag - 1, -1); } else if (pag + 1 < o.n) vai(pag + 1, 0); else acabou();
  }
  private void acabou() {
    Estado.poe(e(), "fim", 1); t.estado.salva(); nova = t.diario.terminou(o); montaFim(); fim.setVisibility(VISIBLE);
  }
  private void montaFim() {
    Obra x = Series.proxima(o, Series.todas(t.obras, t.estado)); int falta = x == null ? 0 : Series.falta(o, x); fim.removeAllViews(); fim.setBackgroundColor(0xe60b0b12); ScrollView rola = new ScrollView(t); Pecas.semBarra(rola); rola.setFillViewport(true); fim.addView(rola, new LayoutParams(-1, -1)); LinearLayout fim = new LinearLayout(t); fim.setOrientation(VERTICAL); rola.addView(fim);
    fim.setGravity(Gravity.CENTER); fim.setPadding(p.px(24), p.px(24), p.px(24), p.px(24));
    TextView h = p.texto("Fim", 32, 700, p.k.ink), s = p.texto("Você terminou “" + o.titulo + "”." + (falta > 0 ? " A edição " + falta + " não está neste celular." : ""), 16, 400, p.k.ink); h.setLetterSpacing(-.03f); h.setGravity(Gravity.CENTER); s.setGravity(Gravity.CENTER); s.setMaxWidth(p.px(360)); fim.addView(h); LayoutParams l = new LayoutParams(-2, -2); l.topMargin = p.px(12); l.bottomMargin = p.px(24); fim.addView(s, l); int w = Math.min(t.largura() - p.px(48), p.px(360));
    JSONObject dh = t.diario.deHoje(o); if (dh != null) {
      LinearLayout c = p.pilha(p.texto("Entrou no seu diário", 16, 600, p.k.ink)); c.setPadding(p.px(18), p.px(16), p.px(18), p.px(12)); c.setBackground(Pecas.forma(p.k.toque, p.px(20))); c.addView(p.texto("Que nota você dá para esta edição?", 14, 400, p.k.ink2), p.larg(4, 4)); c.addView(Estrelas.campo(p, dh.optInt("nota"), n -> t.diario.muda(dh, Diario.dia(dh), n, dh.optString("txt"))));
      Button es = p.botao(dh.optString("txt").isEmpty() ? "Escrever o que achou" : "Mudar o que escrevi", false); es.setOnClickListener(z -> t.fichas.leitura(dh)); c.addView(es, p.larg(8, 4)); l = new LayoutParams(w, -2); l.bottomMargin = p.px(12); fim.addView(c, l);
    }
    if (x != null) {
      LinearLayout c = new LinearLayout(t); c.setGravity(Gravity.CENTER_VERTICAL); c.setPadding(p.px(10), p.px(10), p.px(20), p.px(10)); c.setBackground(p.toca(Pecas.forma(p.k.acc, p.px(20)), p.px(20))); Miniaturas.Quadro q = new Miniaturas.Quadro(t, p.px(12), 2 / 3f, 0x22000000); t.minis.poe(q, x); c.addView(q, new LayoutParams(p.px(64), -2)); TextView a = p.texto("Próxima edição", 14, 400, p.k.sobre), b = p.texto(x.titulo, 16, 600, p.k.sobre); LinearLayout m = p.pilha(a); m.addView(b, p.larg(4, 0)); LayoutParams ml = new LayoutParams(0, -2, 1); ml.leftMargin = p.px(14); c.addView(m, ml);
      c.setOnClickListener(v -> t.abre(x)); c.setContentDescription("Próxima edição: " + x.titulo); l = new LayoutParams(w, -2); l.bottomMargin = p.px(12); fim.addView(c, l);
    }
    Button d = p.botao("Ler de novo", false), v = p.botao("Voltar à estante", x == null); d.setOnClickListener(z -> { Estado.poe(e(), "fim", 0); this.fim.setVisibility(GONE); inteira = false; if (original) usaModo(true); vai(0, 0); }); v.setOnClickListener(z -> fecha()); l = new LayoutParams(w, -2); l.bottomMargin = p.px(12); fim.addView(d, l); fim.addView(v, new LayoutParams(w, -2));
  }
  /** A nota ou o texto mudou num painel aberto por cima do fim. */
  void refazFim() { if (aberto && fim.getVisibility() == VISIBLE) montaFim(); }
  /** Botão voltar do celular. Diz se havia algo para fechar. */
  void volta() { if (fala.getVisibility() == VISIBLE) { if (tut != null) tut.anda(-1); else fala.setVisibility(GONE); } else if (editando) edita(false); else fecha(); }

  // ---- Balão ----
  private void amplia(Motor.Balao b) {
    float W = palco.getWidth(), H = palco.getHeight(), k = Math.min(Math.min((W - p.px(24)) / b.w, (H - p.px(130)) / b.h), 5 * W / pg.mapa.getWidth()); int w = Math.round(b.w * k), h = Math.round(b.h * k); JSONObject e = e(); int eu = vez;
    LinearLayout c = new LinearLayout(t); c.setOrientation(VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setClipChildren(false); ImageView im = new ImageView(t); im.setImageBitmap(b.mapa); im.setScaleType(ImageView.ScaleType.FIT_XY); im.setContentDescription("Balão ampliado"); c.addView(im, new LayoutParams(w, h));
    TextView nota = p.texto("", 16, 400, p.k.ink); nota.setGravity(Gravity.CENTER); nota.setMaxWidth(p.px(360)); nota.setVisibility(GONE); LayoutParams l = new LayoutParams(-2, -2); l.topMargin = p.px(16); c.addView(nota, l); Button bt = p.botao("Traduzir", true); if (tut != null) bt.setVisibility(GONE); l = new LayoutParams(-2, -2); l.topMargin = p.px(16); c.addView(bt, l);
    fala.removeAllViews(); fala.setClipChildren(false); fala.addView(c, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); fala.setVisibility(VISIBLE); im.setScaleX(.5f); im.setScaleY(.5f); im.setAlpha(0f); im.animate().scaleX(1).scaleY(1).alpha(1).setDuration(200).setInterpolator(new DecelerateInterpolator());
    // Traduzir este lembra a escolha: os próximos balões do mesmo quadrinho já vêm traduzidos.
    Traducao.Fala[] r = {null}; boolean[] pt = {false}; Runnable mostra = () -> { pt[0] = !pt[0]; im.setImageBitmap(pt[0] && r[0].mapa != null ? r[0].mapa : b.mapa); String s = (pt[0] && r[0].mapa == null ? r[0].pt : "") + (pt[0] && r[0].certeza < 60 ? (r[0].mapa == null ? "\n\n" : "") + "A letra está difícil de ler: a tradução pode ter erro." : ""); nota.setText(s); nota.setVisibility(s.isEmpty() ? GONE : VISIBLE); bt.setText(pt[0] ? "Ver original" : "Ver em português"); im.setContentDescription(pt[0] ? r[0].pt : "Balão ampliado"); };
    Runnable pede = () -> {
      bt.setEnabled(false); bt.setText("Traduzindo..."); nota.setVisibility(GONE); Runnable demora = () -> bt.setText("Preparando o tradutor..."); bt.postDelayed(demora, 1500);
      t.traducao.balao(b.mapa, t.estado.lingua(o.id), f -> { bt.removeCallbacks(demora); bt.setEnabled(true); if (f == null) { nota.setText("Não consegui traduzir este balão." + (t.estado.lingua(o.id).equals("en") ? " Se ele não está em inglês, escolha o idioma em Ajustes." : "")); nota.setVisibility(VISIBLE); bt.setText("Tentar de novo"); return; } r[0] = f; pt[0] = false; mostra.run(); });
    };
    Runnable vai = () -> { String li = t.estado.lingua(o.id); if (li == null) return; if (t.pacotes.instalado(li)) pede.run(); else { nota.setText("O idioma deste quadrinho não está mais no celular."); nota.setVisibility(VISIBLE); bt.setText("Baixar de novo"); } };
    bt.setOnClickListener(v -> {
      if (r[0] != null) { mostra.run(); return; } String li = t.estado.lingua(o.id); if (li != null && !t.pacotes.instalado(li)) { t.ajustes.idiomas(); return; } if (li != null) { pede.run(); return; }
      if (t.ajustes.linguas().size() == 1) { Estado.poe(e, "trad", "en"); t.estado.salva(); pede.run(); } else t.ajustes.qualLingua(() -> { if (eu == vez && fala.getVisibility() == VISIBLE) vai.run(); });
    });
    vai.run();
  }
  void escolheuLingua(String li) { if (li != null && !texto && t.pacotes.instalado(li)) t.traducao.prepara(li); else if (li == null) t.traducao.solta(); }
  private int acha(float x, float y) { for (int i = 0; i < qs.size(); i++) { float[] q = qs.get(i); if (x >= q[0] && x <= q[0] + q[2] && y >= q[1] && y <= q[1] + q[3]) return i; } return -1; }
  void toque(float x, float y) {
    if (original) { paginaInteira(); return; } if (texto) { anda(x < palco.getWidth() * .28f ? -1 : 1); return; } if (fala.getVisibility() == VISIBLE) { fala.setVisibility(GONE); return; } if (pg == null) return; float u = (x - mx) / ms, v = (y - my) / ms;
    if (inteira) { int i = acha(u, v); if (i >= 0) { inteira = false; passo = prim(i); camera(true); guarda(); dica("dicaQuadro", "Agora é quadro a quadro. Para virar páginas, volte à página inteira e arraste."); } if (tut != null) tut.quadro(i >= 0); return; }
    float[] q = passos.get(passo).q; if (!(u > q[0] && u < q[0] + q[2] && v > q[1] && v < q[1] + q[3])) { if (tut != null) tut.balao(false); else anda(1); return; }
    int eu = vez, aqui = passo; Motor.Pagina g = pg; t.ja(() -> { Motor.Balao b = null; try { b = t.motor.balao(g, u, v); } catch (RuntimeException | OutOfMemoryError z) { } Motor.Balao r = b; t.runOnUiThread(() -> { if (eu != vez || aqui != passo || !aberto || fim.getVisibility() == VISIBLE) return; if (tut != null) { if (!tut.querBalao()) return; if (r != null) amplia(r); tut.balao(r != null); return; } if (r == null) { anda(1); return; } aviso.setVisibility(GONE); amplia(r); }); });
  }

  // ---- Corrigir quadros ----
  private static final int NADA = 0, NOVO = 1, ORDEM = 2; private int sel = -1, modo; private final List<Integer> feitos = new ArrayList<>(); private final List<Object[]> hist = new ArrayList<>(); private float[] arr; private float ax, ay; private boolean canto, mexeu, desenhando;
  private void montaFerramentas(Temas.Cores c) {
    ferr.removeAllViews(); LayoutParams l = new LayoutParams(Math.min(t.largura() - p.px(20), p.px(560)), -2); l.gravity = Gravity.CENTER_HORIZONTAL; l.topMargin = l.bottomMargin = p.px(4); ferr.setLayoutParams(l); ferr.setPadding(p.px(12), p.px(12), p.px(12), p.px(12)); ferr.setBackground(new Vidro(ferr, null, c.solido, p.px(28), c)); dica = p.texto("", 14, 400, c.ink); LayoutParams dl = p.larg(0, 12); dl.leftMargin = dl.rightMargin = p.px(8); ferr.addView(dica, dl);
    bNovo = p.botao("Novo quadro", false); bApaga = p.botao("Excluir", false); bOrdem = p.botao("Refazer ordem", false); bDesfaz = p.botao("Desfazer", false); Button auto = p.botao("Automático", false), pronto = p.botao("Pronto", true); for (Button b : new Button[]{bNovo, bApaga, bOrdem, bDesfaz, auto, pronto}) { p.letra(b, 14, 600); b.setPadding(p.px(4), p.px(6), p.px(4), p.px(6)); } ferr.addView(p.dupla(bNovo, bApaga, bOrdem)); ferr.addView(p.dupla(bDesfaz, auto, pronto), p.larg(8, 0));
    pronto.setOnClickListener(v -> edita(false)); bNovo.setOnClickListener(v -> { modo = modo == NOVO ? NADA : NOVO; sel = -1; caixas(); }); bOrdem.setOnClickListener(v -> { modo = modo == ORDEM ? NADA : ORDEM; feitos.clear(); sel = -1; caixas(); });
    bApaga.setOnClickListener(v -> { lembra(); qs.remove(sel); sel = -1; grava(); }); auto.setOnClickListener(v -> { lembra(); semEdicao(); sel = -1; modo = NADA; caixas(); });
    bDesfaz.setOnClickListener(v -> { Object[] h = hist.remove(hist.size() - 1); sel = -1; modo = NADA; if ((boolean) h[1]) { semEdicao((int) h[2]); caixas(); } else { qs = copia((List<?>) h[0]); grava(); } });
  }
  private static List<float[]> copia(List<?> a) { List<float[]> r = new ArrayList<>(); for (Object q : a) r.add(((float[]) q).clone()); return r; }
  private void semEdicao() { semEdicao(t.estado.comoSo(o.id, pag)); }
  private void semEdicao(int c) { t.estado.comoPagina(o.id, pag, c); JSONObject d = e().optJSONObject("edit"); if (d != null) d.remove(String.valueOf(pag)); t.estado.salva(); float[] q = t.quadros(o, pag, pg); qs.clear(); for (int k = 0; k < q.length; k += 4) qs.add(Arrays.copyOfRange(q, k, k + 4)); }
  private void lembra() { JSONObject d = e().optJSONObject("edit"); hist.add(new Object[]{copia(qs), d == null || !d.has(String.valueOf(pag)), t.estado.comoSo(o.id, pag)}); }
  private void grava() { JSONArray a = new JSONArray(); for (float[] q : qs) { JSONArray b = new JSONArray(); for (float v : q) b.put(Math.round(v)); a.put(b); } JSONObject d = e().optJSONObject("edit"); if (d == null) Estado.poe(e(), "edit", d = new JSONObject()); Estado.poe(d, String.valueOf(pag), a); if (t.estado.comoSo(o.id, pag) == Estado.INTEIRA) t.estado.comoPagina(o.id, pag, Estado.QUADROS); t.estado.salva(); caixas(); }
  void edita(boolean on) { if (pg == null) return; editando = on; inteira = on; sel = -1; modo = NADA; hist.clear(); fim.setVisibility(GONE); fala.setVisibility(GONE); aviso.setVisibility(GONE); ferr.setVisibility(on ? VISIBLE : GONE); if (!on) refaz(0); else { caixas(); camera(true); } }
  private void caixas() {
    dica.setText(modo == NOVO ? "Arraste sobre a página para desenhar o quadro." : modo == ORDEM ? "Toque nos quadros na ordem de leitura. Próximo: " + (feitos.size() + 1) + "." : "Toque num quadro para mover, ajustar pelo canto ou excluir."); acende(bNovo, modo == NOVO); acende(bOrdem, modo == ORDEM); Pecas.liga(bApaga, sel >= 0 && qs.size() > 1); Pecas.liga(bDesfaz, !hist.isEmpty()); palco.invalidate();
  }
  private void acende(Button b, boolean on) { b.setSelected(on); b.setTextColor(on ? 0xff14101f : p.k.ink); b.setBackground(p.toca(Pecas.forma(on ? Color.WHITE : p.k.toque, p.px(24)), p.px(24))); }
  private void editaBaixo(float x, float y) {
    int i = acha(x, y); arr = null; if (modo == ORDEM) { if (i >= 0 && !feitos.contains(i)) { feitos.add(i); if (feitos.size() == qs.size()) { lembra(); List<float[]> n = new ArrayList<>(); for (int j : feitos) n.add(qs.get(j)); qs = n; modo = NADA; grava(); return; } } caixas(); return; } ax = x; ay = y; mexeu = false; desenhando = modo == NOVO;
    if (desenhando) { lembra(); qs.add(new float[]{x, y, 1, 1}); sel = qs.size() - 1; arr = qs.get(sel).clone(); return; } float r = p.px(26) / ms; float[] a = sel >= 0 ? qs.get(sel) : null; canto = a != null && Math.abs(x - a[0] - a[2]) < r && Math.abs(y - a[1] - a[3]) < r; if (canto) arr = a.clone(); else { sel = i; if (i >= 0) arr = qs.get(i).clone(); caixas(); }
  }
  private static float entre(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
  private void editaMove(float x, float y) {
    if (arr == null) return; float W = pg.mapa.getWidth(), H = pg.mapa.getHeight(); if (!mexeu) { if (Math.hypot(x - ax, y - ay) * ms < p.px(5)) return; mexeu = true; if (!desenhando) { lembra(); qs = copia(qs); } } float[] q = qs.get(sel);
    if (desenhando) { float a = entre(x, 0, W), b = entre(y, 0, H), c = entre(ax, 0, W), d = entre(ay, 0, H); q[0] = Math.min(a, c); q[1] = Math.min(b, d); q[2] = Math.abs(a - c); q[3] = Math.abs(b - d); } else if (canto) { q[2] = entre(arr[2] + x - ax, 60, W - arr[0]); q[3] = entre(arr[3] + y - ay, 60, H - arr[1]); } else { q[0] = entre(arr[0] + x - ax, 0, W - arr[2]); q[1] = entre(arr[1] + y - ay, 0, H - arr[3]); } palco.invalidate();
  }
  private void editaSobe() { if (arr == null) return; arr = null; if (desenhando) { modo = NADA; float[] q = qs.get(sel); if (q[2] < 60 || q[3] < 60) { qs = copia((List<?>) hist.remove(hist.size() - 1)[0]); sel = -1; caixas(); return; } } if (mexeu) grava(); }

  /** Recebe os toques e desenha as caixas da correção. */
  class Palco extends FrameLayout {
    private final Paint pc = new Paint(Paint.ANTI_ALIAS_FLAG); private float ix, iy; private boolean dedo;
    Palco(Tela t) { super(t); setWillNotDraw(false); setFocusable(true); setFocusableInTouchMode(true); setDefaultFocusHighlightEnabled(false); }
    @Override public boolean performClick() { super.performClick(); pede(1); return true; }
    @Override protected void onSizeChanged(int w, int h, int a, int d) { post(() -> { if (!aberto || !chegou || getWidth() == 0) return; if (texto) { refazTexto(); return; } if (pg == null) return; int i = passos.get(passo).i; if (!editando) monta(); if (passo >= passos.size() || passos.get(passo).i != i) passo = prim(i); camera(false); }); }
    @Override public boolean onTouchEvent(MotionEvent e) {
      if (!chegou) return true; float x = e.getX(), y = e.getY(), u = (x - mx) / ms, v = (y - my) / ms;
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN: if (editando) editaBaixo(u, v); ix = x; iy = y; dedo = true; return true;
        case MotionEvent.ACTION_MOVE: if (editando) editaMove(u, v); return true;
        case MotionEvent.ACTION_CANCEL: dedo = false; if (editando) editaSobe(); return true;
        case MotionEvent.ACTION_UP:
          if (editando) { editaSobe(); return true; } if (!dedo || fim.getVisibility() == VISIBLE) return true; dedo = false; float dx = x - ix, dy = y - iy;
          if (Math.abs(dx) > p.px(45) && Math.abs(dx) > Math.abs(dy)) pede((dx < 0) != (!texto && sentido()) ? 1 : -1); else if (Math.hypot(dx, dy) < p.px(14)) { if (tut != null) tut.toca(x, y); else toque(x, y); } return true;
        default: return true;
      }
    }
    @Override protected void onDraw(Canvas c) {
      if (!editando || pg == null) return; float D = p.dens; pc.setTypeface(Pecas.peso(t, 600)); pc.setTextSize(16 * D); pc.setTextAlign(Paint.Align.CENTER); pc.setStrokeWidth(3 * D);
      for (int i = 0; i < qs.size(); i++) {
        float[] q = qs.get(i); float l = mx + q[0] * ms, a = my + q[1] * ms, r = l + q[2] * ms, b = a + q[3] * ms; boolean s = i == sel; int cor = s ? 0xffffe14a : 0xffff5b8f; pc.setStyle(Paint.Style.FILL); pc.setColor(Temas.alfa(cor, s ? .25f : .12f)); c.drawRect(l, a, r, b, pc); pc.setStyle(Paint.Style.STROKE); pc.setColor(cor); c.drawRect(l + 1.5f * D, a + 1.5f * D, r - 1.5f * D, b - 1.5f * D, pc);
        pc.setStyle(Paint.Style.FILL); c.drawRect(l, a, l + 32 * D, a + 28 * D, pc); pc.setColor(0xff14101f); c.drawText(modo == ORDEM ? feitos.contains(i) ? String.valueOf(feitos.indexOf(i) + 1) : "?" : String.valueOf(i + 1), l + 16 * D, a + 20 * D, pc); if (s && modo == NADA) { pc.setColor(0xff10131f); c.drawCircle(r, b, 12 * D, pc); pc.setColor(cor); c.drawCircle(r, b, 9 * D, pc); }
      }
    }
  }
}
