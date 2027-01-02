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
import android.util.AtomicFile;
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
import org.json.JSONException;
import org.json.JSONObject;

/** Procura quadrinhos e livros no celular e entrega as páginas. Nos arquivos da pessoa só lê: nunca muda nem apaga. */
class Acervo {
  static class Item { File f; boolean pdf, rar; int n; Epub epub; }
  static class Achados { boolean acesso, erro; int ruins; final List<Obra> obras = new ArrayList<>(); }
  private static final Pattern IMG = Pattern.compile("(?i).+\\.(jpe?g|png|webp|gif|bmp|avif)$");
  private final Context ctx;
  private final SharedPreferences conta, partes;
  private final Digitais digitais;
  private final Map<String, Item> itens = new ConcurrentHashMap<>();
  private final ExecutorService fila = Executors.newSingleThreadExecutor();
  private final Object trava = new Object();
  private boolean buscando, depoisAcesso; private Consumer<Achados> depois;
  // Último arquivo aberto, para não reabrir a cada página.
  private String aberto; private ZipFile zip; private List<ZipEntry> paginas; private PdfRenderer pdf; private File[] soltas;

  Acervo(Context c) { ctx = c; conta = c.getSharedPreferences("contagem", 0); partes = c.getSharedPreferences("partes", 0);
    SharedPreferences d = c.getSharedPreferences("digitais", 0); digitais = new Digitais(k -> d.getString(k, null), (k, v) -> d.edit().putString(k, v).apply(), conta::contains);
  }

  // ---- Exemplos que vêm no app ----
  private static final String[][] EXEMPLOS = {{"farol", "O último farol", "HQ"}, {"entrega", "Entrega às três", "Mangá"}, {"lighthouse", "The Last Lighthouse", "HQ em inglês"}};
  static List<Obra> exemplos() {
    List<Obra> r = new ArrayList<>();
    for (String[] e : EXEMPLOS) { Obra o = new Obra(); o.id = e[0]; o.titulo = o.arq = e[1]; o.tipo = e[2]; o.n = 2; o.exemplo = true; o.rtl = e[0].equals("entrega"); r.add(o); }
    return r;
  }
  private InputStream exemplo(String id, int i) throws IOException { for (int j = 0; j < EXEMPLOS.length; j++) if (EXEMPLOS[j][0].equals(id)) return ctx.getAssets().open("ex-" + j + "-" + i + ".png"); return null; }

  // ---- Arquivos que a pessoa trouxe um a um: viram cópia na pasta do app ----
  File meus() { File d = new File(ctx.getFilesDir(), "meus"); d.mkdirs(); return d; }
  void apagaMeu(String id) { Item it = itens.get(id); if (it != null && it.f.getParentFile().equals(meus())) { synchronized (trava) { if (id.equals(aberto)) fecha(); } File[] fs = meus().listFiles(); if (fs != null) for (File f : fs) try { if (!f.getName().startsWith(".") && id(f).equals(id)) f.delete(); } catch (Exception e) { } it.f.delete(); tiraCapa(id); } }
  /** Nome ainda não usado na pasta do app. */
  File livre(String titulo, String ext) { String n = titulo.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim().replaceAll("^\\.+", ""); if (n.isEmpty()) n = "Sem nome"; if (n.length() > 100) n = n.substring(0, 100).trim(); File f = new File(meus(), n + "." + ext); for (int i = 2; f.exists(); i++) f = new File(meus(), n + " (" + i + ")." + ext); return f; }
  String id(File f) throws Exception { return digitais.id(f); }
  /** Este arquivo é o que aparece na estante, e não uma cópia igual a outro que já estava lá? */
  boolean naEstante(String id, File f) { Item it = itens.get(id); return it != null && it.f.equals(f); }

  /** A extensão certa para um arquivo recém-chegado, ou nulo se não é nada que o Zum abra. */
  static String ext(File f, String nome) {
    String a = assina(f); if (!a.equals("zip")) return a.isEmpty() ? null : a.equals("rar") ? "cbr" : a; if (nome.toLowerCase(Locale.ROOT).endsWith(".epub")) return "epub";
    try (ZipFile z = abreZip(f)) { return z.getEntry("META-INF/container.xml") != null ? "epub" : "cbz"; } catch (IOException e) { return "cbz"; }
  }

  // ---- Busca ----
  /** Pedido feito no meio de uma busca espera ela acabar e roda em seguida; dois na espera viram um só. */
  synchronized void busca(boolean acesso, Consumer<Achados> pronto) {
    if (buscando) { Consumer<Achados> p = depois; depois = p == null ? pronto : a -> { p.accept(a); pronto.accept(a); }; depoisAcesso = acesso; return; }
    buscando = true;
    fila.execute(() -> {
      Achados r;
      try { r = varre(acesso); } catch (Exception e) { android.util.Log.w("Zum", "busca", e); r = new Achados(); r.erro = true; }
      r.acesso = acesso;
      pronto.accept(r); Consumer<Achados> p; synchronized (this) { buscando = false; p = depois; depois = null; if (p != null) busca(depoisAcesso, p); }
    });
  }

  private List<File> raizes(boolean acesso) {
    LinkedHashSet<File> r = new LinkedHashSet<>(); r.add(meus()); if (!acesso) return new ArrayList<>(r);
    r.add(Environment.getExternalStorageDirectory());
    if (Build.VERSION.SDK_INT >= 30) {
      for (StorageVolume v : ctx.getSystemService(StorageManager.class).getStorageVolumes()) if (v.getDirectory() != null) r.add(v.getDirectory());
    } else for (File d : ctx.getExternalFilesDirs(null)) if (d != null) { int i = d.getPath().indexOf("/Android/"); if (i > 0) r.add(new File(d.getPath().substring(0, i))); }
    return new ArrayList<>(r);
  }

  private Achados varre(boolean acesso) throws Exception {
    Achados sai = new Achados();
    Map<String, Item> novos = new HashMap<>(); Set<String> vistos = new HashSet<>();
    SharedPreferences.Editor ed = conta.edit(), ep2 = partes.edit();
    for (File raiz : raizes(acesso)) {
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
          // Cópias iguais aparecem uma vez, e mover de pasta ou mudar o nome não perde o progresso.
          String id = id(f);
          if (!vistos.add(id)) continue;
          String tipo = assina(f); if (ext.equals("epub")) tipo = tipo.equals("zip") ? "epub" : "";
          boolean comum = ext.equals("zip") || ext.equals("rar");
          if (tipo.isEmpty()) { if (!comum) sai.ruins++; continue; }
          int n = conta.getInt(id, -1);
          if (n < 0) { n = conta(f, tipo, comum); ed.putInt(id, n); }
          Epub ep = null;
          if (tipo.equals("epub") && n > 0) { Item velho = itens.get(id); try { if (velho != null) ep = velho.epub; else { String k = partes.getString(id, null); ep = Epub.abre(f, k); String g = ep.guarda(); if (!g.equals(k)) ep2.putString(id, g); } n = ep.partes.size(); } catch (Exception e) { n = 0; } }
          if (n == 0) { if (!comum) sai.ruins++; continue; }
          Item it = new Item(); it.f = f; it.pdf = tipo.equals("pdf"); it.rar = tipo.equals("rar"); it.n = n; it.epub = ep; novos.put(id, it);
          sai.obras.add(obra(id, it));
        }
      }
    }
    ed.apply(); ep2.apply(); itens.keySet().retainAll(novos.keySet()); itens.putAll(novos);
    sai.obras.sort((a, b) -> natural(a.arq, b.arq)); guardaLista(sai.obras); return sai;
  }
  private Obra obra(String id, Item it) {
    File f = it.f; String nome = f.getName(); Obra o = new Obra(); o.id = id; o.arq = nome.substring(0, nome.lastIndexOf('.')).replace('_', ' ').trim(); o.pasta = f.getParentFile().getName(); o.pdf = it.pdf; o.rar = it.rar; o.epub = it.epub != null; o.n = it.n; o.meu = f.getParentFile().equals(meus());
    o.tipo = o.pdf ? "PDF" : o.epub ? "EPUB" : "Quadrinho"; o.livro = it.epub; o.titulo = Series.titulo(o); if (!o.pdf) o.ed = Series.edicao(o.arq, o.meu ? "" : o.pasta); return o;
  }

  // ---- A estante da última vez, para não esperar a busca ----
  // Percorrer o celular inteiro demora. Até a busca acabar, vale o que ela achou antes e continua no mesmo lugar.
  private JSONArray lista = new JSONArray();
  private File ondeLista() { return new File(ctx.getFilesDir(), "estante.json"); }
  private void guardaLista(List<Obra> os) {
    try {
      JSONArray a = new JSONArray(); for (Obra o : os) { Item it = itens.get(o.id); a.put(new JSONObject().put("id", o.id).put("f", it.f.getPath()).put("t", it.pdf ? "pdf" : it.rar ? "rar" : it.epub != null ? "epub" : "zip").put("n", it.n)); }
      String s = a.toString(); if (s.equals(lista.toString())) return; lista = a; AtomicFile f = new AtomicFile(ondeLista()); FileOutputStream o = f.startWrite(); try { o.write(s.getBytes(StandardCharsets.UTF_8)); f.finishWrite(o); } catch (IOException e) { f.failWrite(o); throw e; }
    } catch (IOException | JSONException e) { android.util.Log.w("Zum", "lista", e); }
  }
  /** Só a obra que a pessoa está lendo, ou nulo. Chamado uma vez, antes de qualquer busca: é rápido e roda na tela principal. */
  Obra atual(String id) {
    try { lista = new JSONArray(new String(new AtomicFile(ondeLista()).readFully(), StandardCharsets.UTF_8)); } catch (IOException | JSONException e) { return null; } // primeira vez, ou lista estragada: a busca refaz
    for (int i = 0; i < lista.length(); i++) { JSONObject x = lista.optJSONObject(i); if (x != null && x.optString("id").equals(id)) return lembra(x); } return null;
  }
  /** O resto da lista. Entra na fila antes da busca. */
  void anteriores(Consumer<List<Obra>> pronto) {
    fila.execute(() -> { List<Obra> r = new ArrayList<>(); for (int i = 0; i < lista.length(); i++) { Obra o = lembra(lista.optJSONObject(i)); if (o != null) r.add(o); } if (!r.isEmpty()) pronto.accept(r); });
  }
  /** Nulo se o arquivo sumiu, mudou, ou se abrir agora seria demorado. */
  private Obra lembra(JSONObject x) {
    if (x == null) return null;
    try {
      String id = x.getString("id"), t = x.getString("t"); File f = new File(x.getString("f")); if (!f.canRead() || !id(f).equals(id)) return null; Item it = itens.get(id);
      if (it == null) { it = new Item(); it.f = f; it.pdf = t.equals("pdf"); it.rar = t.equals("rar"); it.n = x.getInt("n"); if (t.equals("epub")) { String k = partes.getString(id, null); if (k == null) return null; it.epub = Epub.abre(f, k); it.n = it.epub.partes.size(); } if (it.n < 1) return null; itens.put(id, it); }
      return obra(id, it);
    } catch (Exception e) { return null; }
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
      if (tipo.equals("epub")) return Epub.abre(f, null).partes.size();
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
  /** Não há onde guardar as páginas do CBR. */
  static class SemEspaco extends IOException { SemEspaco() { super("sem espaço para abrir o CBR"); } }
  /** RAR não permite pular direto para uma página, então o CBR é aberto inteiro no cache. Ficam os 3 últimos. */
  private File[] abreCbr(String id, File f) throws IOException {
    File pai = new File(ctx.getCacheDir(), "cbr"), d = new File(pai, id), ok = new File(d, "pronto");
    String[] nomes = Cbr.nomes(f); List<Integer> ord = ordem(nomes);
    if (!inteiro(d, ok)) {
      boolean[] q = new boolean[nomes.length]; for (int i : ord) q[i] = true;
      try { tira(f, d, ok, q); } catch (IOException e) { File[] outros = pai.listFiles(); if (outros != null) for (File o : outros) apaga(o); tira(f, d, ok, q); } // pode ter faltado espaço: os outros CBRs abertos saem e tenta de novo
    }
    ok.setLastModified(System.currentTimeMillis());
    File[] todos = pai.listFiles();
    if (todos != null) { Arrays.sort(todos, (a, b) -> Long.compare(new File(b, "pronto").lastModified(), new File(a, "pronto").lastModified())); for (int i = 3; i < todos.length; i++) apaga(todos[i]); }
    File[] r = new File[ord.size()]; for (int i = 0; i < r.length; i++) r[i] = new File(d, String.valueOf(ord.get(i)));
    return r;
  }
  /** O Android limpa o cache quando falta espaço e pode levar só as imagens: "pronto" diz quantas eram. */
  private static boolean inteiro(File d, File ok) { String[] tem = d.list(); return tem != null && ok.length() == 4 && tem.length - 1 == numero(ok); }
  private static int numero(File f) { try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { return in.readInt(); } catch (IOException e) { return -1; } }
  private static void tira(File f, File d, File ok, boolean[] q) throws IOException {
    apaga(d); if (!d.mkdirs()) throw new SemEspaco();
    try {
      Cbr.tira(f, d, q); String[] tem = d.list(); if (tem == null || tem.length == 0) throw new IOException("CBR sem páginas: " + f.getName());
      try (DataOutputStream o = new DataOutputStream(new FileOutputStream(ok))) { o.writeInt(tem.length); } catch (IOException e) { throw new SemEspaco(); }
    } catch (IOException e) { apaga(d); throw e; }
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
  /** Esquece o arquivo antes de fechar: um PDF que falha ao fechar não pode impedir de abrir os outros. */
  private void fecha() {
    ZipFile z = zip; PdfRenderer p = pdf; aberto = null; zip = null; pdf = null; paginas = null; soltas = null;
    try { if (z != null) z.close(); } catch (IOException e) { } try { if (p != null) p.close(); } catch (RuntimeException e) { android.util.Log.w("Zum", "fechar PDF", e); }
  }

  /** A página como está no arquivo: a imagem ainda fechada ou, no PDF, já desenhada. */
  private Object pagina(String id, int i) throws IOException {
    prepara(id); if (pdf != null) return desenha(pdf, i, 2400); return soltas != null ? java.nio.file.Files.readAllBytes(soltas[i].toPath()) : le(zip, paginas.get(i));
  }
  /** A página aberta na memória. O limite de 2600 não pode mudar: as correções de quadro da pessoa estão nessa medida. */
  Bitmap mapa(String id, int i) throws IOException {
    byte[] b; InputStream ex = exemplo(id, i);
    if (ex != null) b = tudo(ex);
    else synchronized (trava) {
      Object r; try { r = pagina(id, i); } catch (IllegalStateException | java.nio.file.NoSuchFileException e) { fecha(); r = pagina(id, i); } // o arquivo aberto ficou inválido ou o cache foi limpo: abre de novo
      if (r instanceof Bitmap) return (Bitmap) r; b = (byte[]) r;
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
  /** O PDF aberto à parte, para o filtro não mexer na página que está sendo lida. Quem pede fecha. */
  PdfRenderer pdf(String id) throws IOException { Item it = itens.get(id); if (it == null || !it.pdf) throw new FileNotFoundException(id); return abrePdf(it.f); }
  /** O EPUB aberto, para ler o capítulo e as imagens dele. Quem pede fecha. */
  ZipFile epub(String id) throws IOException { Item it = itens.get(id); if (it == null || it.epub == null) throw new FileNotFoundException(id); return abreZip(it.f); }
  String lingua(String id) { Item it = itens.get(id); return it == null || it.epub == null ? null : it.epub.lingua; }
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

  /** Capa do que está no diário, guardada para quando o arquivo sair do celular. */
  private File lembrada(String id) { return new File(new File(ctx.getFilesDir(), "lidas"), id + ".jpg"); }
  void lembraCapa(String id) {
    if (!id.matches("c[0-9a-f]{16}") || !itens.containsKey(id)) return; File f = lembrada(id); f.getParentFile().mkdirs(); AtomicFile a = new AtomicFile(f); FileOutputStream o = null;
    try { byte[] b = tudo(capa(id)); o = a.startWrite(); o.write(b); a.finishWrite(o); } catch (IOException | RuntimeException | OutOfMemoryError e) { if (o != null) a.failWrite(o); } // sem capa, aparece o título escrito
  }

  InputStream capa(String id) throws IOException {
    InputStream ex = exemplo(id, 0); if (ex != null) return ex;
    if (id.matches("c[0-9a-f]{16}") && itens.containsKey(id) && escolhida(id).exists()) return new FileInputStream(escolhida(id));
    File pasta = new File(ctx.getCacheDir(), "capas"), f = new File(pasta, id + ".jpg");
    Item it = itens.get(id);
    if (it == null) { if (!id.matches("c[0-9a-f]{16}")) throw new FileNotFoundException(id); return new FileInputStream(lembrada(id)); }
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
  static Bitmap desenha(PdfRenderer p, int i, int lado) {
    try (PdfRenderer.Page g = p.openPage(i)) {
      float k = (float) lado / Math.max(g.getWidth(), g.getHeight());
      Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(g.getWidth() * k)), Math.max(1, Math.round(g.getHeight() * k)), Bitmap.Config.ARGB_8888);
      b.eraseColor(Color.WHITE); g.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); return b;
    }
  }
  private static byte[] jpeg(Bitmap b, int q) { ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, q, o); b.recycle(); return o.toByteArray(); }
  static byte[] tudo(InputStream in) throws IOException { try (InputStream x = in) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536]; for (int n; (n = x.read(b)) > 0;) o.write(b, 0, n); return o.toByteArray(); } }
  static byte[] le(ZipFile z, ZipEntry e) throws IOException {
    if (e.getSize() > 80_000_000L) throw new IOException("imagem grande demais");
    ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536];
    try (InputStream in = z.getInputStream(e)) { for (int n; (n = in.read(b)) > 0;) { o.write(b, 0, n); if (o.size() > 80_000_000) throw new IOException("imagem grande demais"); } }
    return o.toByteArray();
  }
}
