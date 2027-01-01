package com.lumenconnection.zum;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Ensina os gestos na leitura de verdade, com um exemplo. Cada passo só anda quando a pessoa faz o gesto; o gesto errado explica o que ele faria. */
class Tutorial {
  private static final int AVANCA = 0, VOLTA = 1, BALAO = 2, FECHA = 3, INTEIRA = 4, VIRA = 5, ENTRA = 6, AJUSTA = 7, PRONTA = 8;
  /** O que fazer e o que dizer quando o gesto é outro. */
  private static final String[][] FALAS = {
    {"Toque na tela para ir ao próximo quadro.", "Para avançar, toque na tela."},
    {"Para voltar, arraste o dedo para a direita.", "Assim você avançaria. Para voltar, arraste o dedo para a direita."},
    {"Letra pequena? Toque na fala para ampliar.", "Toque bem em cima do balão branco."},
    {"Ficou grande. Toque em qualquer lugar para fechar.", "Toque em qualquer lugar para fechar."},
    {"Para ver a página toda, toque no botão aceso na barra de baixo.", "O botão é o que está aceso na barra de baixo."},
    {"Na página inteira, arraste para a esquerda para virar a página.", "Aqui o toque abre um quadro, não vira a página. Para virar, arraste o dedo para a esquerda."},
    {"Agora toque num quadro para voltar a ler de perto.", "Toque em cima de um dos quadros."},
    {"Há páginas que pedem para ser vistas inteiras. Abra Ajustes, o botão aceso na barra de baixo.", "O botão de Ajustes é o que está aceso na barra de baixo."},
    {"Agora esta página aparece sempre inteira. Toque na tela para terminar.", "Toque na tela para terminar."}};
  // Onde cada passo começa: página, quadro e se é página inteira.
  private static final int[][] LUGAR = {{0, 1, 0}, {0, 2, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 0, 1}, {1, 1, 1}, {1, 1, 0}, {1, 0, 0}};

  private final Tela t; private final Leitor r; private final LinearLayout carta; private final Mao mao; private TextView texto, conta; private int passo; private boolean errado, acabou;

  /** Convite de quem acabou de instalar. */
  static void convida(Tela t) {
    Painel a = t.painel(q -> {
      q.corpo.addView(q.p.titulo("Boas-vindas ao Zum")); q.corpo.addView(q.p.texto("Aqui você lê um quadro por vez, sem dar zoom. Quer aprender os gestos num quadrinho de exemplo? Leva cerca de um minuto.", 16, 400, q.p.k.ink), q.p.larg(8, 20));
      Button s = q.p.botao("Aprender os gestos", true), n = q.p.botao("Pular", false); s.setOnClickListener(v -> { t.estado.poe("tutorial", 1); t.tutorial(); }); n.setOnClickListener(v -> q.fecha()); q.corpo.addView(s); q.corpo.addView(n, q.p.larg(8, 0)); q.corpo.addView(q.p.texto("Dá para ver depois, em Ajustes.", 14, 400, q.p.k.ink2), q.p.larg(12, 0));
    });
    a.aoFechar = () -> t.estado.poe("tutorial", 1);
  }

  Tutorial(Tela t, Leitor r, LinearLayout carta) { this.t = t; this.r = r; this.carta = carta; mao = new Mao(t); r.palco.addView(mao, new FrameLayout.LayoutParams(-1, -1)); carta.setVisibility(View.VISIBLE); }

  void veste(Pecas p) {
    boolean deitado = t.largura() > t.altura(); int larg = Math.min(t.largura() - p.px(20), p.px(deitado ? 800 : 560)); carta.removeAllViews(); carta.setOrientation(deitado ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL); carta.setGravity(Gravity.CENTER_VERTICAL); carta.setPadding(p.px(20), p.px(14), p.px(12), p.px(8)); carta.setBackground(new Vidro(carta, null, p.k.solido, p.px(28), p.k));
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(larg, -2); l.gravity = Gravity.CENTER_HORIZONTAL; l.topMargin = l.bottomMargin = p.px(4); carta.setLayoutParams(l);
    texto = p.texto("", 16, 600, p.k.ink); texto.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); conta = p.texto("", 14, 400, p.k.ink2);
    Button sai = p.botao("Sair", false), pula = p.botao("Pular passo", false); for (Button b : new Button[]{sai, pula}) { p.letra(b, 14, 600); b.setPadding(p.px(14), 0, p.px(14), 0); b.setBackground(p.toca(null, p.px(24))); } sai.setOnClickListener(v -> r.fecha()); pula.setOnClickListener(v -> segue(passo == BALAO ? INTEIRA : passo == AJUSTA ? FALAS.length : passo + 1));
    // A carta tem a altura da maior fala: se mudasse no meio, a página pularia junto
    int cabe = larg - p.px(32) - (deitado ? p.px(210) : 0), alto = 0; texto.setLayoutParams(Pecas.larg()); for (String[] f : FALAS) for (String s : f) { texto.setText(s); texto.measure(View.MeasureSpec.makeMeasureSpec(cabe, View.MeasureSpec.EXACTLY), 0); alto = Math.max(alto, texto.getMeasuredHeight()); } texto.setMinHeight(alto);
    LinearLayout b = new LinearLayout(t); b.setGravity(Gravity.CENTER_VERTICAL); if (deitado) { LinearLayout e = p.pilha(texto, conta); carta.addView(e, new LinearLayout.LayoutParams(0, -2, 1)); } else { carta.addView(texto, p.larg(0, 2)); b.addView(conta, new LinearLayout.LayoutParams(0, -2, 1)); carta.addView(b, Pecas.larg()); }
    b.addView(sai); b.addView(pula); if (deitado) carta.addView(b, new LinearLayout.LayoutParams(p.px(210), -2)); escreve();
  }
  private void escreve() { texto.setText(FALAS[passo][errado ? 1 : 0]); conta.setText("Passo " + (passo + 1) + " de " + FALAS.length); }

  /** A primeira página chegou. */
  void comeca() { vai(AVANCA); }
  private void vai(int n) { passo = n; errado = false; escreve(); int[] l = LUGAR[n]; if (n != AJUSTA || !r.dePerto(l[0])) r.poeEm(l[0], l[1], l[2] == 1, n == FECHA); r.rotulo(); mao.mostra(); }
  private void segue(int n) { if (acabou) return; if (n < FALAS.length) vai(n); else fim(); }
  private void errou() { errado = true; escreve(); }
  boolean noBotao() { return !acabou && passo == INTEIRA; }
  boolean nosAjustes() { return !acabou && passo == AJUSTA; }
  boolean querBalao() { return !acabou && passo == BALAO; }

  // ---- O que a pessoa fez ----
  /** Arrastou, usou o volume ou o botão de voltar quadro: 1 avança, -1 volta. */
  void anda(int d) {
    if (acabou) return;
    if (passo == PRONTA) segue(FALAS.length); else if (passo == FECHA) { r.fechaFala(); segue(INTEIRA); } else if (passo == AVANCA && d > 0 || passo == VOLTA && d < 0 || passo == VIRA && d > 0) { r.anda(d); segue(passo + 1); } else errou();
  }
  void toca(float x, float y) { if (acabou) return; if (passo == AVANCA || passo == FECHA || passo == PRONTA) anda(1); else if (passo == BALAO || passo == ENTRA) r.toque(x, y); else errou(); }
  void botaoInteira() { if (acabou) return; if (passo != INTEIRA) { outro(); return; } r.paginaInteira(); segue(VIRA); }
  /** Só a escolha de como ler a página: os outros ajustes distrairiam. Fechar sem escolher deixa no mesmo passo. */
  void botaoAjustes() {
    if (acabou) return; if (passo != AJUSTA) { outro(); return; }
    t.painel(q -> {
      Pecas p = q.p; q.corpo.addView(p.titulo("Ajustes da leitura")); q.corpo.addView(p.texto("O Zum decide sozinho se divide a página em quadros. Quando ele errar, escolha aqui. Toque em “Página inteira”.", 16, 400, p.k.ink), p.larg(8, 0));
      Ajustes.como(q, t.estado.como(r.o.id, r.pag), v -> { if (v != Estado.INTEIRA || acabou || passo != AJUSTA) { r.mudaComo(v, false); return; } r.mudaComo(v, false); q.fecha(); segue(PRONTA); });
      q.corpo.addView(p.texto("A escolha vale só para esta página. Na leitura, um botão leva a mesma escolha para a edição toda.", 14, 400, p.k.ink2), p.larg(12, 0));
    });
  }
  /** Botão que não é deste passo: só repete o pedido. */
  void outro() { if (acabou) return; errado = false; escreve(); }
  void balao(boolean achou) { if (passo != BALAO || acabou) return; if (achou) segue(FECHA); else errou(); }
  void quadro(boolean achou) { if (passo != ENTRA || acabou) return; if (achou) segue(AJUSTA); else errou(); }

  private void fim() {
    acabou = true; mao.para(); for (String k : new String[]{"dica", "dicaPagina", "dicaQuadro"}) t.estado.poe(k, 9);
    Painel a = t.painel(q -> {
      q.corpo.addView(q.p.titulo("Pronto, é só isso"));
      String[][] s = {{"Quadro a quadro", "Toque para avançar. Arraste para os lados para avançar ou voltar."}, {"Página inteira", "Arraste para virar a página. Tocar abre o quadro."}, {"Botões de volume", "Também avançam e voltam."}, {"Ajustes, durante a leitura", "Como ler cada página, sentido do mangá, letra dos livros, tradução e marcadores."}};
      for (String[] x : s) { q.corpo.addView(q.p.texto(x[0], 16, 600, q.p.k.ink), q.p.larg(16, 2)); q.corpo.addView(q.p.texto(x[1], 16, 400, q.p.k.ink2)); }
      Button b = q.p.botao("Ir para a estante", true); b.setOnClickListener(v -> q.fecha()); q.corpo.addView(b, q.p.larg(24, 0));
    });
    a.aoFechar = r::fecha;
  }
  void solta() { acabou = true; mao.para(); r.palco.removeView(mao); carta.removeAllViews(); carta.setVisibility(View.GONE); }

  /** O dedo que mostra o gesto por cima da página. Não recebe toque. */
  private class Mao extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final ValueAnimator a = ValueAnimator.ofFloat(0, 1); private final float d; private float f = .5f;
    Mao(Tela t) { super(t); d = t.dens(); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); a.setDuration(1600); a.setRepeatCount(ValueAnimator.INFINITE); a.addUpdateListener(x -> { f = (float) x.getAnimatedValue(); r.pulsa(noBotao() || nosAjustes() ? 1 + .14f * (float) Math.sin(Math.PI * f) : 1); invalidate(); }); }
    /** Espera a página assentar antes de apontar. */
    void mostra() { a.cancel(); setAlpha(0); animate().alpha(1).setStartDelay(450).setDuration(200); if (ValueAnimator.areAnimatorsEnabled()) { a.setStartDelay(450); a.start(); } else { f = .5f; invalidate(); } }
    void para() { a.cancel(); r.pulsa(1); setVisibility(GONE); }
    @Override protected void onDraw(Canvas c) {
      float W = getWidth(), H = getHeight(), x, y; if (passo == INTEIRA || passo == AJUSTA || acabou) return;
      if (passo == VOLTA || passo == VIRA) {
        float s = Math.min(1, f / .7f), de = passo == VOLTA ? .28f : .72f; s = s * s * (3 - 2 * s); x = W * (de + (1 - 2 * de) * s); y = H * .62f; float some = f > .8f ? (1 - f) / .2f : 1;
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(20 * d); p.setColor(Temas.alfa(0xffffffff, .35f * some)); c.drawLine(W * de, y, x, y, p); dedo(c, x, y, 22 * d, some); return;
      }
      float[] q = passo == BALAO ? r.ponto(.222f, .39f) : passo == ENTRA ? r.ponto(.31f, .5f) : new float[]{W * .5f, H * .84f}; x = q[0]; y = q[1]; float b = Math.min(1, Math.abs(f - .35f) / .35f);
      if (f > .35f) { float o = (f - .35f) / .65f; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(Temas.alfa(0xffffffff, .9f * (1 - o))); c.drawCircle(x, y, (22 + 34 * o) * d, p); } dedo(c, x, y, (18 + 6 * b) * d, 1);
    }
    /** Branco com borda escura: aparece em qualquer desenho. */
    private void dedo(Canvas c, float x, float y, float raio, float some) { p.setStyle(Paint.Style.FILL); p.setColor(Temas.alfa(0xffffffff, .8f * some)); c.drawCircle(x, y, raio, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(Temas.alfa(0xff14101f, .9f * some)); c.drawCircle(x, y, raio, p); }
  }
}
