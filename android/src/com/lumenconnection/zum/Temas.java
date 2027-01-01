package com.lumenconnection.zum;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;

/** Cada tema é um fundo de luz e as cores do vidro que vai por cima. "Da capa" tira tudo do que está sendo lido. */
class Temas {
  static class Tema { final String id, nome, base, acc, fundo; final boolean claro; Tema(String i, String n, String b, String a, String f, boolean c) { id = i; nome = n; base = b; acc = a; fundo = f; claro = c; } }
  private static Tema t(String i, String n, String b, String a, String f) { return new Tema(i, n, b, a, f, false); }
  static final Tema[] LISTA = {
    t("capa", "Da capa", null, null, null),
    t("contafios", "Conta-fios", "#15181e", "#ffd400", "linear-gradient(#15181e 34%,#15181e00 92%),radial-gradient(circle,#0097d6 0 30%,#0097d600 33%) 0 0/15px 15px,linear-gradient(#15181e,#0b1a44)"),
    t("alvorada", "Alvorada", "#0d1530", "#f6dfae", "radial-gradient(170% 62% at 62% 122%,#0d1222 0 70%,#57302c 75%,#f7e7c400 80%),linear-gradient(176deg,#0b1430,#173a86 40%,#5b8bea 62%,#f5ead0 73%)"),
    t("seda", "Seda", "#2a0738", "#e6c8ff", "linear-gradient(167deg,#2c0638,#5e1178 13%,#c9aaff 21%,#3a0a4f 27%,#2a0536 35%,#d983c4 44%,#a24fb5 54%,#c772d8 63%,#35094a 73%,#2a0536 84%,#e07f9a)"),
    t("neon", "Neon", "#1a0f4a", "#ffe75c", "radial-gradient(75% 20% at 66% 38%,#120a2c 0 40%,#ff7ac0 74%,#ff7ac000),radial-gradient(70% 18% at 0 56%,#ffe75c,#ff8a3c 45%,#ff8a3c00),linear-gradient(170deg,#0c1fae,#1c2ef0 24%,#ff3a55 48%,#ff2a1a 70%,#ff5fa2 86%,#2a145e)"),
    t("aurora", "Aurora", "#0f1c14", "#b6f07a", "radial-gradient(130% 24% at 18% 12%,#79cf3f,#3b8a2c66 55%,#3b8a2c00),radial-gradient(150% 24% at 92% 78%,#9be35a,#3f9a3a77 50%,#3f9a3a00),linear-gradient(170deg,#1d5a1f,#11190f 35%,#0f1a16 62%,#2b6d2c)"),
    t("brasa", "Brasa", "#1d0a2c", "#b7f7cf", "radial-gradient(160% 50% at 46% 112%,#08060f 0 56%,#5a2bff 63%,#b7f7cf 69%,#ff5a2a 77%,#ff5a2a00),linear-gradient(192deg,#6d22ff,#9a3bdc 22%,#ff3b3f 46%,#ff8b2e 72%)"),
    t("mare", "Maré", "#0b1626", "#8fd4f4", "radial-gradient(170% 62% at 88% 118%,#2e8fcc,#1a659c 38%,#3a9bd4 52%,#1f74ae 58%,#86cdee 68%,#10263b 75%,#10263b00 79%),linear-gradient(#0a101c,#0d1a2c)"),
    t("prisma", "Prisma", "#170a22", "#ffe04a", "radial-gradient(105% 88% at 112% 108%,#17a7e0,#2ad39a 24%,#ffe04a 38%,#ff9b2e 48%,#ff2f6c 62%,#3a0a2a 78%,#3a0a2a00 88%),linear-gradient(100deg,#3b3bef,#150a28 26%)"),
    t("crepusculo", "Crepúsculo", "#140f2c", "#ffd0d4", "linear-gradient(#08091c,#1d1746 30%,#45306f 48%,#a8749f 61%,#ffd0d4 68%,#8a5570 73%,#3d2438 88%,#1a0d1c)"),
    new Tema("nuvem", "Nuvem", "#eaf0ff", "#2b3f9e", "radial-gradient(95% 60% at 104% 30%,#e6edff,#e6edff00 70%),linear-gradient(185deg,#b4c5fb,#cddaff 35%,#f3f2fb 60%,#fbd5cd 84%,#f8c2b0)", true),
    new Tema("perola", "Pérola", "#f5eff6", "#6a3f7c", "linear-gradient(165deg,#c1b0e3,#d8cbee 22%,#f6f1f0 36%,#e6c6da 48%,#f3e8ee 60%,#c6b0dc 78%,#ecd9e0)", true)};

  /** Cores prontas para usar. As do leitor são sempre escuras, para o desenho mandar. */
  static class Cores {
    int base, acc, sobre, realce, ink = Color.WHITE, ink2 = 0xd1ffffff, fio = 0x2effffff, luz = 0x59ffffff, toque = 0x1fffffff, erro = 0xffff5b8f, pele, vidro, painel, solido, veu;
    boolean claro; String fundo;
  }
  static Cores usa(Estado e) {
    Tema t = LISTA[0]; String id = e.s("tema", "capa"); for (Tema x : LISTA) if (x.id.equals(id)) t = x;
    if (t.base == null) { JSONObject c = e.d.optJSONObject("cores"); if (c == null || !c.has("fundo")) c = CINZA(); t = t("capa", t.nome, c.optString("base"), c.optString("acc"), c.optString("fundo")); }
    Cores c = new Cores(); c.base = cor(t.base); c.acc = cor(t.acc); c.fundo = t.fundo; c.claro = t.claro; c.sobre = contraste(c.acc, Color.WHITE) > 4.5 ? Color.WHITE : 0xff14101f;
    c.realce = t.id.equals("nuvem") ? 0xffc3cfff : t.id.equals("perola") ? 0xffecd0f6 : c.acc;
    c.pele = alfa(c.base, t.claro ? .62f : .66f); c.vidro = alfa(c.base, t.claro ? .58f : .5f); c.painel = alfa(c.base, .84f); c.veu = alfa(c.base, .9f); c.solido = t.claro ? Color.WHITE : c.base;
    if (t.claro) { c.ink = 0xff1b1730; c.ink2 = 0xd91b1730; c.fio = 0x241b1730; c.luz = Color.WHITE; c.toque = 0x171b1730; }
    return c;
  }
  static Cores leitura(Cores t) { Cores c = new Cores(); c.base = 0xff08080c; c.acc = c.realce = t.realce; c.sobre = 0xff14101f; c.toque = 0x24ffffff; c.vidro = 0xd91b1b26; c.solido = c.painel = 0xff22222c; c.fundo = t.fundo; return c; }

  static int alfa(int c, float a) { return (c & 0xffffff) | Math.round(a * 255) << 24; }
  /** #rrggbb ou #rrggbbaa, como no CSS. */
  static int cor(String h) { long v = Long.parseLong(h.substring(1), 16); return h.length() == 9 ? (int) (v >> 8 | (v & 255) << 24) : (int) (v | 0xff000000L); }
  private static double lum(int c) { double s = 0; double[] k = {.2126, .7152, .0722}; for (int i = 0; i < 3; i++) { double v = (c >> (16 - 8 * i) & 255) / 255.; s += k[i] * (v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); } return s; }
  static double contraste(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }
  private static String hsl(double h, double s, double l) {
    StringBuilder o = new StringBuilder("#"); for (int n : new int[]{0, 8, 4}) { double k = (n + h / 30) % 12; o.append(String.format(Locale.ROOT, "%02x", Math.round(255 * (l - s * Math.min(l, 1 - l) * Math.max(-1, Math.min(Math.min(k - 3, 9 - k), 1)))))); } return o.toString();
  }
  /** Escurece a cor até o texto branco ficar folgado em cima dela. */
  private static String sob(double h, double s, double l, double c) { while (l > .06 && contraste(Color.WHITE, cor(hsl(h, s, l))) < c) l -= .01; return hsl(h, s, l); }
  private static JSONObject monta(String base, String acc, String fundo) { JSONObject o = new JSONObject(); Estado.poe(o, "base", base); Estado.poe(o, "acc", acc); Estado.poe(o, "fundo", fundo); return o; }
  private static JSONObject CINZA() { return monta("#1b2030", "#e6eaf6", "radial-gradient(120% 50% at 85% 8%,#66708f,#66708f00),linear-gradient(170deg,#39415a,#1b2030 60%,#2b3146)"); }

  static String daCapa(JSONObject c) { return c == null || !c.has("fundo") ? CINZA().optString("fundo") : c.optString("fundo"); }
  /** As duas cores que mais pesam no desenho; em preto e branco, um cinza-azulado. */
  static JSONObject daCapa(Bitmap m) {
    int n = 40; Bitmap b = Bitmap.createScaledBitmap(m, n, n, true); int[] d = new int[n * n]; b.getPixels(d, 0, n, 0, 0, n, n); double[] p = new double[24], s = new double[24]; double total = 0;
    for (int c : d) {
      int r = Color.red(c), g = Color.green(c), z = Color.blue(c), M = Math.max(r, Math.max(g, z)), k = M - Math.min(r, Math.min(g, z)); if (k < 36) continue;
      double h = ((M == r ? (double) (g - z) / k : M == g ? 2 + (double) (z - r) / k : 4 + (double) (r - g) / k) * 60 + 360) % 360; p[(int) (h / 15)] += k / 255.; total += k / 255.;
    }
    if (total < n * n * .02) return CINZA();
    int a = 0; for (int i = 0; i < 24; i++) { s[i] = p[i] + .5 * (p[(i + 1) % 24] + p[(i + 23) % 24]); if (s[i] > s[a]) a = i; }
    int q = a; for (int i = 0; i < 24; i++) { int dist = Math.min(Math.abs(i - a), 24 - Math.abs(i - a)); if (dist >= 4 && s[i] > s[a] * .12 && (q == a || s[i] > s[q])) q = i; }
    if (a >= 2 && a <= 5 && q != a && s[q] > s[a] * .2) { int x = a; a = q; q = x; } // amarelo escuro vira marrom: melhor de destaque que de fundo
    double h1 = a * 15 + 7, h2 = q * 15 + 7; String x = sob(h2, .7, .42, 4.6), y = sob(h1, .72, .46, 5), base = sob(h1, .6, .3, 11);
    return monta(base, hsl(h2, .9, .8), "radial-gradient(110% 42% at 92% 96%," + x + "," + x + "00),radial-gradient(120% 55% at 0 40%," + y + "," + y + "00),linear-gradient(170deg," + sob(h1, .66, .4, 7) + "," + base + " 70%)");
  }

  /** Desenha os degradês escritos como no CSS (linear e radial), direto na GPU, com um grão leve por cima. */
  static class Fundo extends Drawable {
    private static class Camada { boolean radial, circulo; float graus = 180, rx, ry, cx = .5f, cy = .5f, passo; int[] cores; float[] onde; final Paint p = new Paint(Paint.DITHER_FLAG); }
    private static Bitmap grao;
    private final List<Camada> cs = new ArrayList<>();
    private final float dens; private final Paint pg;
    Fundo(String css, float dens, boolean comGrao) {
      this.dens = dens; for (String s : parte(css)) cs.add(0, le(s)); // no CSS a primeira fica por cima
      if (!comGrao) { pg = null; return; }
      if (grao == null) { int[] v = new int[128 * 128]; java.util.Random r = new java.util.Random(7); for (int i = 0; i < v.length; i++) { int t = r.nextInt(256); v[i] = Color.argb(13, t, t, t); } grao = Bitmap.createBitmap(v, 128, 128, Bitmap.Config.ARGB_8888); }
      pg = new Paint(); pg.setShader(new BitmapShader(grao, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }
    private static List<String> parte(String s) { List<String> r = new ArrayList<>(); int f = 0, a = 0; for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == '(') f++; else if (c == ')') f--; else if (c == ',' && f == 0) { r.add(s.substring(a, i)); a = i + 1; } } r.add(s.substring(a)); return r; }
    private static float pc(String s) { return Float.parseFloat(s.replace("%", "")) / 100; }
    private static Camada le(String s) {
      Camada c = new Camada(); c.radial = s.startsWith("radial"); int a = s.indexOf('('), z = s.lastIndexOf(')'); String resto = s.substring(z + 1); if (resto.contains("/")) c.passo = Float.parseFloat(resto.substring(resto.indexOf('/') + 1, resto.indexOf("px")));
      List<String> ps = parte(s.substring(a + 1, z)); String p0 = ps.get(0).trim();
      if (!p0.startsWith("#")) {
        ps.remove(0); if (p0.endsWith("deg")) c.graus = Float.parseFloat(p0.replace("deg", "")); else if (p0.equals("circle")) c.circulo = true;
        else { String[] v = p0.split(" "); c.rx = pc(v[0]); c.ry = pc(v[1]); c.cx = pc(v[3]); c.cy = pc(v[4]); }
      }
      List<Integer> co = new ArrayList<>(); List<Float> on = new ArrayList<>();
      for (String p : ps) { String[] v = p.trim().split(" "); if (v.length == 1) { co.add(cor(v[0])); on.add(null); } for (int i = 1; i < v.length; i++) { co.add(cor(v[0])); on.add(pc(v[i])); } }
      int n = co.size(); if (on.get(0) == null) on.set(0, 0f); if (on.get(n - 1) == null) on.set(n - 1, 1f);
      c.cores = new int[n]; c.onde = new float[n];
      for (int i = 0; i < n; i++) { if (on.get(i) == null) { int f = i; while (on.get(f) == null) f++; on.set(i, on.get(i - 1) + (on.get(f) - on.get(i - 1)) / (f - i + 1)); } c.cores[i] = co.get(i); c.onde[i] = on.get(i); }
      return c;
    }
    @Override protected void onBoundsChange(Rect r) {
      float w = r.width(), h = r.height(); if (w <= 0 || h <= 0) return;
      for (Camada c : cs) {
        Shader s;
        if (c.circulo) { // pontos que se repetem: desenha um e ladrilha
          int l = Math.round(c.passo * dens); Bitmap b = Bitmap.createBitmap(l, l, Bitmap.Config.ARGB_8888); Paint p = new Paint(); p.setShader(new RadialGradient(l / 2f, l / 2f, l * .7071f, c.cores, c.onde, Shader.TileMode.CLAMP)); new Canvas(b).drawRect(0, 0, l, l, p); s = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        } else if (c.radial) { s = new RadialGradient(0, 0, 1, c.cores, c.onde, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(Math.max(1, c.rx * w), Math.max(1, c.ry * h)); m.postTranslate(c.cx * w, c.cy * h); s.setLocalMatrix(m); }
        else { double a = Math.toRadians(c.graus), x = Math.sin(a), y = -Math.cos(a), m = (Math.abs(w * x) + Math.abs(h * y)) / 2; s = new LinearGradient((float) (w / 2 - x * m), (float) (h / 2 - y * m), (float) (w / 2 + x * m), (float) (h / 2 + y * m), c.cores, c.onde, Shader.TileMode.CLAMP); }
        c.p.setShader(s);
      }
    }
    @Override public void draw(Canvas c) { Rect r = getBounds(); c.save(); c.translate(r.left, r.top); for (Camada x : cs) c.drawRect(0, 0, r.width(), r.height(), x.p); if (pg != null) c.drawRect(0, 0, r.width(), r.height(), pg); c.restore(); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
  }
}
