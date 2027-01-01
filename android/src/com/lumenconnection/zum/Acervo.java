package com.lumenconnection.zum;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.json.JSONArray;
import org.json.JSONObject;

/** Procura quadrinhos e PDFs no celular e entrega as páginas. Só lê: nunca muda nem apaga arquivo. */
class Acervo {
  static class Item { File f; boolean pdf, rar; int n; Epub epub; }
  private static final Pattern IMG = Pattern.compile("(?i).+\\.(jpe?g|png|webp|gif|bmp|avif)$");
  private final Context ctx;
  private final SharedPreferences conta;
  private final Map<String, Item> itens = new ConcurrentHashMap<>();
  private final ExecutorService fila = Executors.newSingleThreadExecutor();
  private final Object trava = new Object();
  private boolean buscando;
  // Último arquivo aberto, para não reabrir a cada página.
  private String aberto; private ZipFile zip; private List<ZipEntry> paginas; private PdfRenderer pdf; private File[] soltas;

  Acervo(Context c) { ctx = c; conta = c.getSharedPreferences("contagem", 0); }

  // ---- Busca ----
  synchronized void busca(Consumer<String> pronto) {
    if (buscando) return;
    buscando = true;
    fila.execute(() -> {
      String r;
      try { r = varre(); } catch (Exception e) { r = "{\"acesso\":true,\"erro\":true,\"itens\":[],\"fora\":{}}"; }
      synchronized (this) { buscando = false; }
      pronto.accept(r);
    });
  }

  private List<File> raizes() {
    LinkedHashSet<File> r = new LinkedHashSet<>();
    r.add(Environment.getExternalStorageDirectory());
    if (Build.VERSION.SDK_INT >= 30) {
      for (StorageVolume v : ctx.getSystemService(StorageManager.class).getStorageVolumes()) if (v.getDirectory() != null) r.add(v.getDirectory());
    } else for (File d : ctx.getExternalFilesDirs(null)) if (d != null) { int i = d.getPath().indexOf("/Android/"); if (i > 0) r.add(new File(d.getPath().substring(0, i))); }
    return new ArrayList<>(r);
  }

  private String varre() throws Exception {
    JSONArray lista = new JSONArray(); int ruins = 0;
    Map<String, Item> novos = new HashMap<>(); Set<String> vistos = new HashSet<>();
    SharedPreferences.Editor ed = conta.edit();
    for (File raiz : raizes()) {
      Deque<File> pilha = new ArrayDeque<>(); pilha.push(raiz);
      while (!pilha.isEmpty()) {
        File[] fs = pilha.pop().listFiles();
        if (fs == null) continue;
        for (File f : fs) {
          String nome = f.getName();
          if (nome.startsWith(".")) continue;
          if (f.isDirectory()) { String p = f.getPath(); if (!p.endsWith("/Android/data") && !p.endsWith("/Android/obb")) pilha.push(f); continue; }
          int pt = nome.lastIndexOf('.'); String ext = pt < 0 ? "" : nome.substring(pt + 1).toLowerCase(Locale.ROOT);
          if (!ext.equals("cbz") && !ext.equals("cbr") && !ext.equals("rar") && !ext.equals("zip") && !ext.equals("pdf") && !ext.equals("epub")) continue;
          // Nome e tamanho identificam: cópias iguais aparecem uma vez, e mover de pasta não perde o progresso.
          String id = resumo(nome + "|" + f.length());
          if (!vistos.add(id)) continue;
          String tipo = assina(f); if (ext.equals("epub")) tipo = tipo.equals("zip") ? "epub" : "";
          boolean comum = ext.equals("zip") || ext.equals("rar");
          if (tipo.isEmpty()) { if (!comum) ruins++; continue; }
          int n = conta.getInt(id, -1);
          if (n < 0) { n = conta(f, tipo, comum); ed.putInt(id, n); }
          Epub ep = null;
          if (tipo.equals("epub") && n > 0) { Item velho = itens.get(id); try { ep = velho != null ? velho.epub : Epub.abre(f); } catch (Exception e) { n = 0; } }
          if (n == 0) { if (!comum) ruins++; continue; }
          Item it = new Item(); it.f = f; it.pdf = tipo.equals("pdf"); it.rar = tipo.equals("rar"); it.n = n; it.epub = ep; novos.put(id, it);
          JSONObject o = new JSONObject().put("id", id).put("titulo", nome.substring(0, pt).replace('_', ' ').trim()).put("pdf", it.pdf).put("cbr", it.rar).put("n", n);
          if (ep != null) o.put("epub", true).put("ordem", new JSONArray(ep.ordem));
          lista.put(o);
        }
      }
    }
    ed.apply(); itens.keySet().retainAll(novos.keySet()); itens.putAll(novos);
    return new JSONObject().put("acesso", true).put("itens", lista).put("fora", new JSONObject().put("ruins", ruins)).toString();
  }

  /** O começo do arquivo diz o que ele é: muito ".cbr" por aí é ZIP, e o contrário também. */
  private static String assina(File f) {
    byte[] b = new byte[4];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); } catch (IOException e) { return ""; }
    String s = new String(b, StandardCharsets.ISO_8859_1);
    return s.equals("%PDF") ? "pdf" : s.equals("Rar!") ? "rar" : s.startsWith("PK") ? "zip" : "";
  }
  private static int conta(File f, String tipo, boolean comum) {
    try {
      if (tipo.equals("pdf")) try (PdfRenderer p = abrePdf(f)) { return p.getPageCount(); }
      if (tipo.equals("epub")) return Epub.abre(f).ordem.size();
      if (tipo.equals("rar")) {
        String[] ns = Cbr.nomes(f); int n = ordem(ns).size(), total = 0;
        for (String x : ns) if (!x.isEmpty()) total++;
        return comum && (n < 3 || n < total * .8) ? 0 : n;
      }
      try (ZipFile z = abreZip(f)) {
        int n = lista(z).size(), total = 0;
        for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) if (!e.nextElement().isDirectory()) total++;
        // Um .zip ou .rar qualquer só entra se for praticamente só imagem.
        return comum && (n < 3 || n < total * .8) ? 0 : n;
      }
    } catch (Exception | OutOfMemoryError | LinkageError e) { return 0; }
  }
  private static String resumo(String s) throws Exception {
    StringBuilder o = new StringBuilder("c"); byte[] h = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
    for (int i = 0; i < 8; i++) o.append(String.format("%02x", h[i]));
    return o.toString();
  }

  // ---- Abrir ----
  static ZipFile abreZip(File f) throws IOException {
    try { return new ZipFile(f); } catch (IOException | IllegalArgumentException e) { return new ZipFile(f, StandardCharsets.ISO_8859_1); } // nomes fora do UTF-8
  }
  private static PdfRenderer abrePdf(File f) throws IOException {
    ParcelFileDescriptor d = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    try { return new PdfRenderer(d); } catch (IOException | RuntimeException e) { try { d.close(); } catch (IOException x) { } throw e; }
  }
  private static List<ZipEntry> lista(ZipFile z) {
    List<ZipEntry> r = new ArrayList<>();
    for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) { ZipEntry x = e.nextElement(); if (!x.isDirectory() && ehPagina(x.getName())) r.add(x); }
    r.sort((a, b) -> natural(a.getName(), b.getName()));
    return r;
  }
  private static boolean ehPagina(String n) { return IMG.matcher(n).matches() && !n.contains("__MACOSX") && !n.substring(n.lastIndexOf('/') + 1).startsWith("."); }
  /** Posição de cada página dentro do CBR, já na ordem de leitura. */
  private static List<Integer> ordem(String[] nomes) {
    List<Integer> r = new ArrayList<>();
    for (int i = 0; i < nomes.length; i++) if (ehPagina(nomes[i])) r.add(i);
    r.sort((a, b) -> natural(nomes[a], nomes[b]));
    return r;
  }
  /** RAR não permite pular direto para uma página, então o CBR é aberto inteiro no cache. Ficam os 3 últimos. */
  private File[] abreCbr(String id, File f) throws IOException {
    File pai = new File(ctx.getCacheDir(), "cbr"), d = new File(pai, id), ok = new File(d, "pronto");
    String[] nomes = Cbr.nomes(f); List<Integer> ord = ordem(nomes);
    if (!ok.exists()) {
      apaga(d); if (!d.mkdirs()) throw new IOException("cache");
      boolean[] q = new boolean[nomes.length]; for (int i : ord) q[i] = true;
      try { Cbr.tira(f, d, q); if (!ok.createNewFile()) throw new IOException("cache"); } catch (IOException e) { apaga(d); throw e; }
    }
    ok.setLastModified(System.currentTimeMillis());
    File[] todos = pai.listFiles();
    if (todos != null) { Arrays.sort(todos, (a, b) -> Long.compare(new File(b, "pronto").lastModified(), new File(a, "pronto").lastModified())); for (int i = 3; i < todos.length; i++) apaga(todos[i]); }
    File[] r = new File[ord.size()]; for (int i = 0; i < r.length; i++) r[i] = new File(d, String.valueOf(ord.get(i)));
    return r;
  }
  private static void apaga(File d) { File[] fs = d.listFiles(); if (fs != null) for (File f : fs) f.delete(); d.delete(); }
  /** Página 2 antes da página 10. */
  static int natural(String a, String b) {
    int i = 0, j = 0;
    while (i < a.length() && j < b.length()) {
      char c = a.charAt(i), d = b.charAt(j);
      if (num(c) && num(d)) {
        int p = i, q = j; while (p < a.length() && num(a.charAt(p))) p++; while (q < b.length() && num(b.charAt(q))) q++;
        String x = a.substring(i, p).replaceFirst("^0+", ""), y = b.substring(j, q).replaceFirst("^0+", "");
        int r = x.length() != y.length() ? x.length() - y.length() : x.compareTo(y);
        if (r != 0) return r;
        i = p; j = q;
      } else { int r = Character.toLowerCase(c) - Character.toLowerCase(d); if (r != 0) return r; i++; j++; }
    }
    return (a.length() - i) - (b.length() - j);
  }
  private static boolean num(char c) { return c >= '0' && c <= '9'; }

  private void prepara(String id) throws IOException {
    if (id.equals(aberto)) return;
    fecha();
    Item it = itens.get(id);
    if (it == null) throw new FileNotFoundException(id);
    if (it.epub != null) throw new IOException("epub"); if (it.pdf) pdf = abrePdf(it.f); else if (it.rar) soltas = abreCbr(id, it.f); else { zip = abreZip(it.f); paginas = lista(zip); }
    aberto = id;
  }
  private void fecha() { aberto = null; try { if (zip != null) zip.close(); } catch (IOException e) { } if (pdf != null) pdf.close(); zip = null; pdf = null; paginas = null; soltas = null; }

  InputStream pagina(String id, int i) throws IOException {
    synchronized (trava) {
      prepara(id);
      if (soltas != null) { if (!soltas[i].exists()) { aberto = null; } return new FileInputStream(soltas[i]); }
      return new ByteArrayInputStream(pdf != null ? jpeg(desenha(pdf, i, 2400), 94) : le(zip, paginas.get(i)));
    }
  }
  /** A mesma página, já aberta na memória para a folha nativa. O limite de 2600 é o mesmo do leitor em HTML: as correções de quadro valem nos dois. */
  Bitmap mapa(String id, int i) throws IOException {
    byte[] b;
    synchronized (trava) {
      prepara(id);
      if (pdf != null) return desenha(pdf, i, 2400);
      b = soltas != null ? java.nio.file.Files.readAllBytes(soltas[i].toPath()) : le(zip, paginas.get(i));
    }
    Bitmap m;
    if (android.os.Build.VERSION.SDK_INT >= 28) m = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(b)), (d, info, s) -> {
      int w = info.getSize().getWidth(), h = info.getSize().getHeight(); float k = Math.min(1, 2600f / Math.max(w, h));
      d.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB));
      d.setOnPartialImageListener(e -> true); if (k < 1) d.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
    });
    else {
      m = BitmapFactory.decodeByteArray(b, 0, b.length); if (m == null) throw new IOException("imagem");
      float k = 2600f / Math.max(m.getWidth(), m.getHeight()); if (k < 1) m = Bitmap.createScaledBitmap(m, Math.max(1, Math.round(m.getWidth() * k)), Math.max(1, Math.round(m.getHeight() * k)), true);
    }
    return m.getConfig() == Bitmap.Config.ARGB_8888 ? m : m.copy(Bitmap.Config.ARGB_8888, false);
  }
  /** Um arquivo de dentro do EPUB: capítulo ou imagem. */
  InputStream parte(String id, String nome) throws IOException {
    Item it = itens.get(id);
    if (it == null || it.epub == null) throw new FileNotFoundException(id);
    try (ZipFile z = abreZip(it.f)) { ZipEntry e = z.getEntry(nome); if (e == null) throw new FileNotFoundException(nome); return new ByteArrayInputStream(le(z, e)); }
  }
  // ---- Capa escolhida na internet: fica em arquivos do app, a original não é tocada ----
  private File escolhida(String id) throws IOException { if (!id.matches("c[0-9a-f]{16}")) throw new IOException("id"); return new File(new File(ctx.getFilesDir(), "capas"), id + ".jpg"); }
  void guardaCapa(String id, byte[] b) throws IOException {
    if (!itens.containsKey(id)) throw new FileNotFoundException(id);
    BitmapFactory.Options q = new BitmapFactory.Options(); q.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, q);
    float forma = q.outHeight > 0 ? (float) q.outWidth / q.outHeight : 0;
    if (q.outWidth < 180 || forma < .45f || forma > 1.05f) throw new IOException("imagem não serve de capa");
    q.inJustDecodeBounds = false; q.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, q.outWidth / 480)));
    Bitmap m = BitmapFactory.decodeByteArray(b, 0, b.length, q); if (m == null) throw new IOException("imagem");
    File f = escolhida(id); f.getParentFile().mkdirs(); File t = File.createTempFile("capa", null, f.getParentFile());
    try (FileOutputStream s = new FileOutputStream(t)) { s.write(jpeg(m, 88)); }
    if (!t.renameTo(f)) { t.delete(); throw new IOException("gravar"); }
  }
  void tiraCapa(String id) { try { escolhida(id).delete(); } catch (IOException e) { } }

  InputStream capa(String id) throws IOException {
    if (id.matches("c[0-9a-f]{16}") && itens.containsKey(id) && escolhida(id).exists()) return new FileInputStream(escolhida(id));
    File pasta = new File(ctx.getCacheDir(), "capas"), f = new File(pasta, id + ".jpg");
    Item it = itens.get(id);
    if (it == null) throw new FileNotFoundException(id);
    if (!f.exists()) {
      byte[] b;
      synchronized (Acervo.class) { // uma capa por vez, para não lotar a memória
        if (it.pdf) try (PdfRenderer p = abrePdf(it.f)) { b = jpeg(desenha(p, 0, 640), 85); }
        else {
          byte[] o = primeira(it); BitmapFactory.Options q = new BitmapFactory.Options(); q.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(o, 0, o.length, q);
          q.inJustDecodeBounds = false; q.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, q.outWidth / 360)));
          Bitmap m = BitmapFactory.decodeByteArray(o, 0, o.length, q);
          if (m == null) throw new IOException("capa");
          b = jpeg(m, 85);
        }
      }
      pasta.mkdirs(); File t = File.createTempFile("capa", null, pasta);
      try (FileOutputStream s = new FileOutputStream(t)) { s.write(b); }
      if (!t.renameTo(f)) t.delete();
      return new ByteArrayInputStream(b);
    }
    return new FileInputStream(f);
  }
  private byte[] primeira(Item it) throws IOException {
    if (it.epub != null) { if (it.epub.capa == null) throw new IOException("sem capa"); try (ZipFile z = abreZip(it.f)) { return le(z, z.getEntry(it.epub.capa)); } }
    if (!it.rar) try (ZipFile z = abreZip(it.f)) { return le(z, lista(z).get(0)); }
    File d = new File(ctx.getCacheDir(), "capa-cbr"); apaga(d); d.mkdirs();
    try { String[] n = Cbr.nomes(it.f); int i = ordem(n).get(0); boolean[] q = new boolean[n.length]; q[i] = true; Cbr.tira(it.f, d, q); return java.nio.file.Files.readAllBytes(new File(d, String.valueOf(i)).toPath()); } finally { apaga(d); }
  }
  private static Bitmap desenha(PdfRenderer p, int i, int lado) {
    try (PdfRenderer.Page g = p.openPage(i)) {
      float k = (float) lado / Math.max(g.getWidth(), g.getHeight());
      Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(g.getWidth() * k)), Math.max(1, Math.round(g.getHeight() * k)), Bitmap.Config.ARGB_8888);
      b.eraseColor(Color.WHITE); g.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); return b;
    }
  }
  private static byte[] jpeg(Bitmap b, int q) { ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, q, o); b.recycle(); return o.toByteArray(); }
  static byte[] le(ZipFile z, ZipEntry e) throws IOException {
    if (e.getSize() > 80_000_000L) throw new IOException("imagem grande demais");
    ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536];
    try (InputStream in = z.getInputStream(e)) { for (int n; (n = in.read(b)) > 0;) { o.write(b, 0, n); if (o.size() > 80_000_000) throw new IOException("imagem grande demais"); } }
    return o.toByteArray();
  }
}
