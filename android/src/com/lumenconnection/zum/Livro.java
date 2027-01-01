package com.lumenconnection.zum;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.text.style.*;
import android.util.LruCache;
import android.view.View;
import java.net.URI;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** O livro em letra grande, dividido em telas. EPUB é texto de verdade; PDF e escaneado remontam as palavras da página. */
class Livro extends View {
  interface Telas {
    int n(); void pinta(Canvas c, int i); String le(int i);
    /** Onde a tela `i` começa, de 0 a 1. No EPUB conta letras, e por isso não muda com o tamanho delas. */
    default double pos(int i) { return (double) i / n(); }
    default int em(double pos) { int i = n() - 1; while (i > 0 && pos(i) > pos + 1e-9) i--; return i; }
  }
  static class Medida { int larg, alt; float letra, dens; }
  // papel, tinta
  static final int[][] PAPEL = {{0xfffffdf7, 0xff191714}, {0xfff1e2c4, 0xff3d2c18}, {0xff121214, 0xffd6d2ca}};

  private Telas telas; private int tela; private float esq, topo; private int papel = PAPEL[0][0];
  Livro(Context c) { super(c); }
  void poe(Telas t, int i, Medida m, int papel) { telas = t; this.papel = papel; esq = (getWidth() - m.larg) / 2f; topo = 22 * m.dens; vai(i); }
  void vai(int i) { tela = i; if (telas != null) setContentDescription(telas.le(i)); invalidate(); }
  void solta() { telas = null; invalidate(); }
  @Override protected void onDraw(Canvas c) { c.drawColor(papel); if (telas == null) return; c.translate(esq, topo); telas.pinta(c, tela); }

  // ---- PDF e escaneado: cada palavra é um recorte da página ----
  static class DeImagem implements Telas {
    private final Motor.Impressa m; private final List<List<float[]>> telas = new ArrayList<>(); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), fio = new Paint(); private float y; private final int alt, larg; private final Rect de = new Rect(); private final RectF para = new RectF();
    DeImagem(Motor.Impressa m, Medida d, int cor) {
      this.m = m; larg = d.larg; alt = d.alt; p.setColor(cor); fio.setColor(Temas.alfa(cor, .4f)); fio.setStrokeWidth(Math.max(1, d.dens)); telas.add(new ArrayList<>()); float[] n = m.n; float k0 = d.letra * .92f / Math.max(1, m.med);
      if (n.length <= 3) { float k = Math.min((float) larg / m.w, (float) alt / m.h); ult().add(new float[]{2, 0, 0, m.w, m.h, (larg - m.w * k) / 2, 0, m.w * k, m.h * k}); return; }
      for (int i = 3; i < n.length;) {
        if (n[i] == 3) { float v = d.letra * .8f; cabe(v * 2); ult().add(new float[]{3, 0, 0, 0, 0, larg * .25f, y + v, larg * .5f, 0}); y += v * 2; i++; }
        else if (n[i] == 2) { float l = Math.min(larg, n[i + 3] * k0), a = n[i + 4] * l / n[i + 3]; if (a > alt) { l *= alt / a; a = alt; } cabe(a); ult().add(new float[]{2, n[i + 1], n[i + 2], n[i + 3], n[i + 4], (larg - l) / 2, y, l, a}); y += a + d.letra * .6f; i += 5; }
        else i = paragrafo(n, i, d, k0);
      }
    }
    private List<float[]> ult() { return telas.get(telas.size() - 1); }
    private void cabe(float h) { if (y > 0 && y + h > alt) { telas.add(new ArrayList<>()); y = 0; } }
    private int paragrafo(float[] n, int i, Medida d, float k0) {
      boolean centro = n[i + 1] == 1, grande = n[i + 2] == 1, recuo = n[i + 3] == 1; float em = d.letra * (n[i + 4] > 1 ? Math.min(n[i + 4], 2.2f) : 1), min = em * (grande ? 1.15f : 1.5f), vao = em * .32f; int q = (int) n[i + 5], a = i + 6, fim = a + q * 6;
      if (grande && y > 0) y += em * .3f; float x = recuo ? em * 1.2f : 0; List<float[]> linha = new ArrayList<>();
      while (a < fim) {
        // as duas metades de uma palavra partida não podem se separar de novo
        int z = a; float w = 0; do { w += (n[z + 2] + 2) * escala(n, z, k0); z += 6; } while (z < fim && n[z - 1] == 1);
        if (!linha.isEmpty() && x + w > larg) { fecha(linha, x - vao, min, centro); x = 0; }
        for (; a < z; a += 6) { float k = escala(n, a, k0), l = (n[a + 2] + 2) * k; linha.add(new float[]{1, n[a] - 1, n[a + 1] - 1, n[a + 2] + 2, n[a + 3] + 2, x, (n[a + 3] - n[a + 4] + 1) * k, l, (n[a + 3] + 2) * k}); x += l; } x += vao;
      }
      fecha(linha, x - vao, min, centro); y += em * (grande ? .7f : .55f); return fim;
    }
    private float escala(float[] n, int a, float k0) { return Math.min(k0, Math.min((larg - 2) / (n[a + 2] + 2), alt * .9f / n[a + 3])); }
    /** Na linha, o número 6 ainda é a distância até a base das letras; aqui vira a altura na tela. */
    private void fecha(List<float[]> l, float w, float min, boolean centro) {
      float cima = 0, baixo = 0; for (float[] v : l) { cima = Math.max(cima, v[6]); baixo = Math.max(baixo, v[8] - v[6]); } float h = Math.max(min, cima + baixo); cabe(h); float base = y + (h - cima - baixo) / 2 + cima, dx = centro ? (larg - w) / 2 : 0;
      for (float[] v : l) { v[5] += dx; v[6] = base - v[6]; ult().add(v); } l.clear(); y += h;
    }
    @Override public int n() { return telas.size(); }
    @Override public void pinta(Canvas c, int i) {
      for (float[] v : telas.get(i)) {
        if (v[0] == 3) { c.drawLine(v[5], v[6], v[5] + v[7], v[6], fio); continue; }
        Bitmap b = v[0] == 1 ? m.tinta : m.cor; if (b == null) continue; de.set((int) v[1], (int) v[2], (int) (v[1] + v[3]), (int) (v[2] + v[4])); para.set(v[5], v[6], v[5] + v[7], v[6] + v[8]); c.drawBitmap(b, de, para, p);
      }
    }
    @Override public String le(int i) { return "Página de livro"; }
  }

  // ---- EPUB ----
  private static class Titulo extends RelativeSizeSpan { Titulo(float k) { super(k); } }
  /** Entrelinha de leitura e um respiro no fim de cada parágrafo. */
  private static class Ritmo implements LineHeightSpan.WithDensity {
    private final float em; private final Paint.FontMetricsInt n = new Paint.FontMetricsInt(); Ritmo(float e) { em = e; }
    @Override public void chooseHeight(CharSequence t, int a, int b, int x, int y, Paint.FontMetricsInt f) { }
    /** O Android entrega em `f` a medida já mexida da linha anterior, então a altura é sempre calculada do zero. */
    @Override public void chooseHeight(CharSequence t, int a, int b, int x, int y, Paint.FontMetricsInt f, TextPaint p) {
      Spanned s = (Spanned) t; if (s.getSpans(a, b, ReplacementSpan.class).length == 0) {
        float k = 1, e = .12f; for (Titulo i : s.getSpans(a, b, Titulo.class)) { k = i.getSizeChange(); e = -.05f; } p.getFontMetricsInt(n); float d = (n.descent - n.ascent) * k * e; f.ascent = Math.min(f.ascent, Math.round(n.ascent * k - d / 2)); f.descent = Math.max(f.descent, Math.round(n.descent * k + d / 2));
      }
      if (b > 0 && t.charAt(b - 1) == '\n' && !(b > 1 && t.charAt(b - 2) == '\u200b')) f.descent += Math.round(em * .55f); f.top = f.ascent; f.bottom = f.descent;
    }
  }
  private static class Fio extends ReplacementSpan {
    private final int l, h; Fio(int l, int h) { this.l = l; this.h = h; }
    @Override public int getSize(Paint p, CharSequence t, int a, int b, Paint.FontMetricsInt f) { if (f != null) { f.ascent = f.top = -h; f.descent = f.bottom = 0; } return l; }
    @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int y0, int y, int y1, Paint p) { int al = p.getAlpha(); p.setAlpha(100); c.drawRect(x + l * .25f, y - h / 2f, x + l * .75f, y - h / 2f + Math.max(1, h / 20f), p); p.setAlpha(al); }
  }
  static class DeTexto implements Telas {
    private class Figura extends ReplacementSpan {
      final String nome; final int w, h; Figura(String n, int w, int h) { nome = n; this.w = w; this.h = h; }
      @Override public int getSize(Paint p, CharSequence t, int a, int b, Paint.FontMetricsInt f) { if (f != null) { f.ascent = f.top = -h; f.descent = f.bottom = 0; } return w; }
      @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int y0, int y, int y1, Paint p) { Bitmap m = figura(this); if (m != null) c.drawBitmap(m, null, new RectF(x, y - h, x + w, y), new Paint(Paint.FILTER_BITMAP_FLAG)); }
    }
    private final Tela t; private final Livro dono; private final String id; private final StaticLayout l; private final List<Integer> pag = new ArrayList<>(); private final int alt, larg; private final boolean vazio;
    private final LruCache<String, Bitmap> perto = new LruCache<>(5); private final Set<String> pedidas = new HashSet<>();

    /** Roda fora da tela principal: um capítulo longo leva um tempo para quebrar em linhas. */
    DeTexto(Tela t, Livro dono, Obra o, int i, Medida d, int cor) throws Exception {
      this.t = t; this.dono = dono; id = o.id; alt = d.alt; larg = d.larg; SpannableStringBuilder x = new SpannableStringBuilder(); boolean temFigura = false;
      try (ZipFile z = t.acervo.epub(o.id)) {
       for (int[] k0 : o.livro.pedacos(i)) { // um ato pode estar picado em vários arquivos
        String cam = o.livro.ordem.get(k0[0]); ZipEntry e = z.getEntry(cam); if (e == null) throw new java.io.FileNotFoundException(cam); String s = Motor.capitulo(Partes.recorta(Acervo.le(z, e), k0[1], k0[2])); int a = s.indexOf(0), b = s.indexOf(0, a + 1); String[] ims = s.substring(a + 1, b).split("\n"); SpannableStringBuilder y = new SpannableStringBuilder(s.substring(b + 1));
        URI base = new URI(null, null, "/" + cam, null); List<int[]> some = new ArrayList<>();
        for (String m : a == 0 ? new String[0] : s.substring(0, a).split(";")) {
          String[] v = m.split(","); int tipo = Integer.parseInt(v[0]), ini = Integer.parseInt(v[1]), fim = Integer.parseInt(v[2]), ex = Integer.parseInt(v[3]); List<Object> q = new ArrayList<>();
          switch (tipo) {
            case 1: case 2: case 3: case 4: case 5: case 6: q.add(new Titulo(tipo == 1 ? 1.55f : 1.3f)); q.add(new StyleSpan(Typeface.BOLD)); break;
            case 7: q.add(new StyleSpan(Typeface.BOLD)); break;
            case 8: q.add(new StyleSpan(Typeface.ITALIC)); break;
            case 9: q.add(new SuperscriptSpan()); q.add(new RelativeSizeSpan(.65f)); break;
            case 10: q.add(new SubscriptSpan()); q.add(new RelativeSizeSpan(.65f)); break;
            case 11: q.add(new RelativeSizeSpan(.83f)); break;
            case 12: q.add(new LeadingMarginSpan.Standard(Math.round(d.letra))); break;
            case 13: q.add(new LeadingMarginSpan.Standard(ex == 1 ? 0 : Math.round(d.letra * .9f), Math.round(d.letra * .9f))); break;
            case 14: q.add(new TypefaceSpan("monospace")); q.add(new RelativeSizeSpan(.85f)); break;
            case 16: q.add(new Fio(larg, Math.round(d.letra))); break;
            case 17: { int[] t2 = null; String n = null; try { n = base.resolve(ims[ex].replace(" ", "%20")).getPath().substring(1); t2 = mede(z, n, d); } catch (Exception ruim) { } if (t2 == null) some.add(new int[]{ini, fim}); else { temFigura = true; q.add(new Figura(n, t2[0], t2[1])); q.add(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER)); } break; }
            case 19: q.add(new UnderlineSpan()); break;
            case 20: q.add(new StrikethroughSpan()); break;
            default:
          }
          for (Object k : q) y.setSpan(k, ini, fim, Spanned.SPAN_INCLUSIVE_EXCLUSIVE);
        }
        Collections.reverse(some); for (int[] k : some) y.delete(k[0], Math.min(y.length(), k[1] + 1)); // imagem que não abre não deixa buraco
        if (y.length() > 0) { if (x.length() > 0 && x.charAt(x.length() - 1) != '\n') x.append('\n'); x.append(y); }
       }
        vazio = !temFigura && x.toString().trim().isEmpty(); x.setSpan(new Ritmo(d.letra), 0, x.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); p.setTypeface(Typeface.SERIF); p.setTextSize(d.letra); p.setColor(cor); String li = t.acervo.lingua(o.id); p.setTextLocale(li == null || li.isEmpty() || li.equals("und") || li.equals("pt") ? new Locale("pt", "BR") : Locale.forLanguageTag(li));
        l = StaticLayout.Builder.obtain(x, 0, x.length(), p, larg).setIncludePad(false).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL).build();
      }
      int n = l.getLineCount(); for (int a = 0; a < n;) {
        int f = a + 1, cima = l.getLineTop(a); while (f < n && fimDaLinha(f) - cima <= alt) f++;
        if (f < n) { int q = f; while (q > a + 1 && titulo(q - 1)) q--; if (q > a + 1 || !titulo(a)) f = q; } // título não fica sozinho no pé da tela
        pag.add(a); a = f;
      }
      if (pag.isEmpty()) pag.add(0); pag.add(n);
    }
    private int fimDaLinha(int i) { int f = l.getLineEnd(i); return l.getLineBottom(i) - (f > 0 && l.getText().charAt(f - 1) == '\n' ? Math.round(l.getPaint().getTextSize() * .55f) : 0); }
    private boolean titulo(int i) { int a = l.getLineStart(i); return ((Spanned) l.getText()).getSpans(a, Math.min(a + 1, l.getText().length()), Titulo.class).length > 0; }
    boolean vazio() { return vazio; }

    private int[] mede(ZipFile z, String n, Medida d) throws java.io.IOException {
      ZipEntry e = z.getEntry(n); if (e == null) return null; BitmapFactory.Options q = new BitmapFactory.Options(); q.inJustDecodeBounds = true; try (java.io.InputStream in = z.getInputStream(e)) { BitmapFactory.decodeStream(in, null, q); } if (q.outWidth <= 0) return null;
      float w = q.outWidth * d.dens, h = q.outHeight * d.dens, k = Math.min(1, Math.min(larg / w, alt / h)); return new int[]{Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k))};
    }
    private Bitmap figura(Figura f) {
      Bitmap b = perto.get(f.nome); if (b != null || !pedidas.add(f.nome)) return b;
      t.faz(() -> { Bitmap m = null; try (ZipFile z = t.acervo.epub(id)) { m = Miniaturas.abre(Acervo.le(z, z.getEntry(f.nome)), Math.max(1, f.w)); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Zum", "figura", e); } Bitmap r = m; t.runOnUiThread(() -> { if (r != null) { perto.put(f.nome, r); pedidas.remove(f.nome); dono.invalidate(); } }); }); return null;
    }
    @Override public double pos(int i) { return (double) l.getLineStart(Math.min(pag.get(i), l.getLineCount() - 1)) / Math.max(1, l.getText().length()); }
    @Override public int n() { return pag.size() - 1; }
    @Override public void pinta(Canvas c, int i) { int a = l.getLineTop(pag.get(i)), b = pag.get(i + 1) > pag.get(i) ? fimDaLinha(pag.get(i + 1) - 1) : a; c.save(); c.translate(0, -a); c.clipRect(-20, a, larg + 20, b); l.draw(c); c.restore(); }
    @Override public String le(int i) { int a = pag.get(i), b = pag.get(i + 1); return b > a ? l.getText().subSequence(l.getLineStart(a), l.getLineEnd(b - 1)).toString() : ""; }
  }
}
