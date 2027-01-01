package com.lumenconnection.zum;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import org.json.JSONObject;

/** Escolhe o dia da leitura, nas cores do tema. Tocar no dia já escolhe; tocar no nome do mês abre os meses do ano. */
class Calendario {
  private static final String[] SEMANA = {"D", "S", "T", "Q", "Q", "S", "S"};
  private static final int PRIMEIRO_ANO = 1900;

  static void abre(Tela t, LocalDate escolhido, Consumer<LocalDate> muda) {
    YearMonth[] mes = {YearMonth.from(escolhido)}; boolean[] meses = {false}; Set<String> lidos = new HashSet<>(); for (JSONObject l : t.diario.leituras()) lidos.add(l.optString("dia"));
    t.painel(q -> {
      Pecas p = q.p; LocalDate hoje = LocalDate.now(); YearMonth este = YearMonth.from(hoje); Consumer<LocalDate> escolhe = d -> { muda.accept(d); q.fecha(); }; q.corpo.addView(p.titulo("Quando terminou"));
      Button h = p.botao("Hoje", false), o = p.botao("Ontem", false); h.setOnClickListener(v -> escolhe.accept(hoje)); o.setOnClickListener(v -> escolhe.accept(hoje.minusDays(1))); q.corpo.addView(p.dupla(h, o), p.larg(16, 12));

      int passo = meses[0] ? 12 : 1; YearMonth antes = mes[0].minusMonths(passo), depois = mes[0].plusMonths(passo); boolean temAntes = antes.getYear() >= PRIMEIRO_ANO, temDepois = meses[0] ? depois.getYear() <= este.getYear() : !depois.isAfter(este);
      ImageButton a = p.icone(R.drawable.i_volta, meses[0] ? "Ano anterior" : "Mês anterior"), b = p.icone(R.drawable.i_volta, meses[0] ? "Próximo ano" : "Próximo mês"); b.setScaleX(-1); Pecas.liga(a, temAntes); Pecas.liga(b, temDepois); a.setOnClickListener(v -> { mes[0] = antes; q.refaz(); }); b.setOnClickListener(v -> { mes[0] = depois.isAfter(este) ? este : depois; q.refaz(); });
      Button nome = p.botao(meses[0] ? String.valueOf(mes[0].getYear()) : porExtenso(mes[0], "MMMM 'de' yyyy"), false); nome.setBackground(p.toca(null, p.px(24))); nome.setContentDescription(nome.getText() + (meses[0] ? ". Voltar aos dias" : ". Escolher outro mês ou ano")); nome.setOnClickListener(v -> { meses[0] = !meses[0]; q.refaz(); });
      LinearLayout topo = new LinearLayout(t); topo.setGravity(Gravity.CENTER_VERTICAL); topo.addView(a, p.px(48), p.px(48)); topo.addView(nome, new LinearLayout.LayoutParams(0, -2, 1)); topo.addView(b, p.px(48), p.px(48)); q.corpo.addView(topo);

      // Os dias ocupam sempre seis semanas e os meses têm a mesma altura: nada pula ao trocar
      LinearLayout grade = p.pilha(); grade.setMinimumHeight(p.px(24 + 6 * 46)); q.corpo.addView(grade, p.larg(4, 0));
      if (meses[0]) for (int i = 0; i < 12; i += 3) {
        LinearLayout l = new LinearLayout(t); for (int k = i; k < i + 3; k++) { YearMonth m = YearMonth.of(mes[0].getYear(), k + 1); boolean on = m.equals(YearMonth.from(escolhido)); TextView x = casa(p, porExtenso(m, "MMM"), on, m.equals(este), !m.isAfter(este), p.px(24)); x.setContentDescription(porExtenso(m, "MMMM 'de' yyyy")); x.setOnClickListener(m.isAfter(este) ? null : v -> { mes[0] = m; meses[0] = false; q.refaz(); }); LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(0, p.px(56), 1); if (k > i) xl.leftMargin = p.px(8); l.addView(x, xl); } grade.addView(l, p.larg(i == 0 ? 8 : 12, 0));
      } else {
        LinearLayout s = new LinearLayout(t); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); for (String x : SEMANA) { TextView c = p.texto(x, 14, 600, p.k.ink2); c.setGravity(Gravity.CENTER); s.addView(c, new LinearLayout.LayoutParams(0, p.px(24), 1)); } grade.addView(s);
        int vazios = mes[0].atDay(1).getDayOfWeek().getValue() % 7, n = mes[0].lengthOfMonth();
        for (int i = 0; i < 42; i += 7) {
          LinearLayout l = new LinearLayout(t);
          for (int k = i; k < i + 7; k++) {
            FrameLayout c = new FrameLayout(t); l.addView(c, new LinearLayout.LayoutParams(0, p.px(46), 1)); int dia = k - vazios + 1; if (dia < 1 || dia > n) continue; LocalDate d = mes[0].atDay(dia); boolean on = d.equals(escolhido), pode = !d.isAfter(hoje), lido = lidos.contains(d.toString());
            TextView x = casa(p, String.valueOf(dia), on, d.equals(hoje), pode, p.px(21)); c.addView(x, new FrameLayout.LayoutParams(p.px(42), p.px(42), Gravity.CENTER)); if (lido) { View m = new View(t); m.setBackground(Pecas.forma(on ? p.k.sobre : p.k.acc, p.px(3))); FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(p.px(5), p.px(5), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); ml.bottomMargin = p.px(7); c.addView(m, ml); }
            if (!pode) continue; c.setSelected(on); c.setContentDescription(Diario.porExtenso(d) + (lido ? ", já tem leitura" : "")); x.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); c.setOnClickListener(v -> escolhe.accept(d)); x.setDuplicateParentStateEnabled(true);
          }
          grade.addView(l);
        }
      }
      Button sai = p.botao("Cancelar", false); sai.setOnClickListener(v -> q.fecha()); q.corpo.addView(sai, p.larg(12, 0));
    });
  }
  private static String porExtenso(YearMonth m, String como) { return Abas.maiuscula(m.format(DateTimeFormatter.ofPattern(como, Diario.BR)).replace(".", "")); }
  /** O escolhido fica cheio, hoje ganha um anel e o que ainda não chegou fica apagado. */
  private static TextView casa(Pecas p, String s, boolean on, boolean agora, boolean pode, int raio) {
    TextView x = p.texto(s, 16, on || agora ? 600 : 400, on ? p.k.sobre : p.k.ink); x.setGravity(Gravity.CENTER); Drawable f = null; if (on) f = Pecas.forma(p.k.acc, raio); else if (agora) { GradientDrawable g = Pecas.forma(0, raio); g.setStroke(p.px(2), p.k.acc); f = g; } x.setBackground(pode ? p.toca(f, raio) : f); x.setAlpha(pode ? 1 : .35f); return x;
  }
}
