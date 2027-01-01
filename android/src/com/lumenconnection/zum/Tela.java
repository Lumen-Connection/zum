package com.lumenconnection.zum;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** A única tela do app. De baixo para cima: a página do quadrinho, os botões da leitura, a estante e os painéis. */
public class Tela extends Activity {
  Estado estado; Acervo acervo; Motor motor; Silencio silencio; Miniaturas minis; Capas capas; Traducao traducao; Pacotes pacotes; Ajustes ajustes; Filtro filtro; Versao versao; Diario diario; Fichas fichas;
  Temas.Cores cores; FrameLayout raiz; Folha folha; Leitor leitor; Estante estante; private FrameLayout sobre;
  List<Obra> obras = Acervo.exemplos(); private final List<Painel> paineis = new ArrayList<>(); private boolean naTela, jaVolta; private String colorindo = ""; private int larg;
  // Uma fila para abrir páginas e outra para o que não pode esperar por elas.
  private final ExecutorService fila = Executors.newSingleThreadExecutor(), rapida = Executors.newSingleThreadExecutor();

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); estado = new Estado(this); acervo = new Acervo(this); motor = new Motor(acervo); minis = new Miniaturas(this, acervo, estado); capas = new Capas(this); traducao = new Traducao(this); pacotes = new Pacotes(new File(getFilesDir(), "pacotes")); ajustes = new Ajustes(this); filtro = new Filtro(this); versao = new Versao(this); diario = new Diario(this); fichas = new Fichas(this);
    silencio = new Silencio(this); silencio.desliga(); Thread.UncaughtExceptionHandler antes = Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler((th, e) -> { try { silencio.desliga(); } catch (Throwable x) { } antes.uncaughtException(th, e); });
    cores = Temas.usa(estado); raiz = new FrameLayout(this); setContentView(raiz); raiz.addView(folha = new Folha(this)); raiz.addView(leitor = new Leitor(this)); raiz.addView(estante = new Estante(this)); raiz.addView(sobre = new FrameLayout(this)); pinta();
    Obra atual = acervo.atual(estado.s("ultimo", "")); if (atual != null) lembrou(Collections.singletonList(atual)); estante.refaz();
    acervo.anteriores(l -> runOnUiThread(() -> { if (!isDestroyed()) { lembrou(l); estante.refaz(); } }));
    if (estado.n("avisos", 1) == 2) { estado.d.remove("calar"); estado.d.remove("calaLig"); estado.d.remove("pazVista"); estado.poe("avisos", 1); } // "Eu escolho" saiu na 0.1.2: vira "Só o essencial", e a leitura pede a permissão se faltar
    ajustes.mandaPaz();
    larg = largura(); raiz.addOnLayoutChangeListener((v, l, t, r, x, a, c, d, e) -> { if (r - l != larg && r > l) { larg = r - l; raiz.post(this::mudou); } }); Migra.seFalta(this);
    // Só quem acabou de instalar: o navegador embutido indica uso de versões até a 0.8, que ainda vai ser trazido
    if (!estado.d.has("tutorial") && !estado.d.has("ultimo") && !new File(getDataDir(), "app_webview").exists()) raiz.post(() -> Tutorial.convida(this));
  }

  // ---- Medidas e filas ----
  float dens() { return getResources().getDisplayMetrics().density; }
  int largura() { return raiz.getWidth() > 0 ? raiz.getWidth() : getResources().getDisplayMetrics().widthPixels; }
  int altura() { return raiz.getHeight() > 0 ? raiz.getHeight() : getResources().getDisplayMetrics().heightPixels; }
  void faz(Runnable r) { if (!fila.isShutdown()) fila.execute(r); }
  void ja(Runnable r) { if (!rapida.isShutdown()) rapida.execute(r); }
  boolean lendo() { return leitor != null && leitor.aberto(); }
  Vidro.Atras atras() { return estante.atras; }
  boolean sentido(Obra o) { return estado.ve(o.id).optBoolean("rtl", o.rtl); }
  /** Os quadros da página na ordem de leitura, ou os que a pessoa corrigiu. Pedir a página inteira só nesta página vale mais que a correção. */
  float[] quadros(Obra o, int pag, Motor.Pagina g) {
    int c = estado.como(o.id, pag); float w = g.mapa.getWidth(), h = g.mapa.getHeight(); float[] toda = {0, 0, w, h}; if (estado.comoSo(o.id, pag) == Estado.INTEIRA) return toda;
    JSONObject d = estado.ve(o.id).optJSONObject("edit"); JSONArray a = d == null ? null : d.optJSONArray(String.valueOf(pag)); if (a != null && a.length() > 0) return Estado.numeros(a);
    return c == Estado.INTEIRA ? toda : Motor.ordem(c == Estado.QUADROS ? g.divididos : g.quadros, sentido(o), w, h);
  }

  // ---- Painéis ----
  Painel painel(Consumer<Painel> enche) { Painel p = new Painel(this, enche); paineis.add(p); sobre.addView(p, new FrameLayout.LayoutParams(-1, -1)); p.abre(); return p; }
  void saiu(Painel p) { paineis.remove(p); }
  void refazPaineis() { for (Painel p : new ArrayList<>(paineis)) p.refaz(); }

  // ---- Tema ----
  /** Tema, vidro ou largura mudou: tudo se veste de novo. */
  void mudou() { cores = Temas.usa(estado); pinta(); estante.veste(); estante.refaz(); leitor.veste(); refazPaineis(); }
  @SuppressWarnings("deprecation")
  private void pinta() {
    raiz.setBackgroundColor(cores.base); getWindow().setStatusBarColor(cores.base); getWindow().setNavigationBarColor(cores.base); folha.tema(cores.fundo, dens()); if (!lendo()) barras();
    if (Build.VERSION.SDK_INT >= 30) { int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; WindowInsetsController i = getWindow().getInsetsController(); if (i != null) i.setSystemBarsAppearance(cores.claro ? m : 0, m); }
  }
  /** As cores da leitura atual, para o tema "Da capa". */
  void colore(Obra o) {
    if (o.id.equals(estado.s("coresDe", "")) || o.id.equals(colorindo)) return; colorindo = o.id;
    ja(() -> { JSONObject c = null; try { byte[] b = Acervo.tudo(acervo.capa(o.id)); BitmapFactory.Options q = new BitmapFactory.Options(); q.inSampleSize = 4; Bitmap m = BitmapFactory.decodeByteArray(b, 0, b.length, q); if (m != null) c = Temas.daCapa(m); } catch (Exception | OutOfMemoryError e) { } JSONObject r = c; runOnUiThread(() -> { if (!o.id.equals(colorindo)) return; colorindo = ""; if (r == null) return; estado.poe("cores", r); estado.poe("coresDe", o.id); if (estado.s("tema", "capa").equals("capa")) mudou(); }); });
  }

  // ---- Leitura ----
  void tutorial() { for (Obra o : Acervo.exemplos()) if (o.id.equals("farol")) { abre(o, () -> leitor.ensina(o)); return; } }
  void abre(Obra o) { abre(o, () -> leitor.abre(o)); }
  private void abre(Obra o, Runnable como) {
    for (Painel p : new ArrayList<>(paineis)) { p.aoFechar = null; p.fecha(); } boolean ja = lendo(); folha.some(); como.run(); estante.setVisibility(View.GONE); if (!ja) minis.solta(); barras(); cala();
  }
  void fechou() { folha.some(); faz(() -> { if (!lendo()) motor.solta(); }); traducao.solta(); estante.setVisibility(View.VISIBLE); estante.refaz(); barras(); cala(); estado.gravaJa(); }
  @SuppressWarnings("deprecation")
  private void barras() {
    boolean le = lendo(); if (le) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (Build.VERSION.SDK_INT >= 30) { WindowInsetsController c = getWindow().getInsetsController(); if (c == null) return; c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); if (le) c.hide(WindowInsets.Type.systemBars()); else c.show(WindowInsets.Type.systemBars()); }
    else getWindow().getDecorView().setSystemUiVisibility(le ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION : cores.claro ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
  }
  /** Só cala com a leitura aberta na tela: atender uma ligação ou trocar de app já devolve os avisos. */
  void cala() { if (lendo() && naTela) silencio.liga(); else silencio.desliga(); }
  void pedeCalar() { try { startActivity(silencio.pedido()); } catch (RuntimeException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }

  // ---- Arquivos do celular ----
  boolean temAcesso() { return Build.VERSION.SDK_INT >= 30 ? Environment.isExternalStorageManager() : checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED; }
  /** O que a última busca achou, até a de agora terminar. */
  private void lembrou(List<Obra> l) { List<Obra> n = new ArrayList<>(l); estado.paraPartes(n); n.addAll(Acervo.exemplos()); obras = n; }
  void busca() { busca(null); }
  void busca(Runnable fim) {
    acervo.busca(temAcesso(), r -> runOnUiThread(() -> {
      if (isDestroyed()) return; if (!r.erro) { List<Obra> n = new ArrayList<>(r.obras); estado.paraPartes(n); n.addAll(Acervo.exemplos()); obras = n; filtro.ronda(); diario.atualiza(); } estante.achou(r); if (fim != null) fim.run(); capas.ronda();
    }));
  }
  void pedeAcesso() {
    if (Build.VERSION.SDK_INT < 30) { requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 2); return; }
    try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException e) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
  }
  void escolheArquivo() { try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1); } catch (RuntimeException e) { estante.recado("Este celular não tem um seletor de arquivos."); } }
  @Override protected void onActivityResult(int c, int res, Intent d) {
    if (c != 1 || res != RESULT_OK || d == null) return; List<Uri> us = new ArrayList<>(); if (d.getClipData() != null) for (int i = 0; i < d.getClipData().getItemCount(); i++) us.add(d.getClipData().getItemAt(i).getUri()); else if (d.getData() != null) us.add(d.getData()); if (us.isEmpty()) return;
    estante.recado("Copiando..."); ja(() -> traz(us));
  }
  private String nome(Uri u) { try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0); } catch (RuntimeException e) { } String n = u.getLastPathSegment(); return n == null ? "Arquivo" : n.substring(n.lastIndexOf('/') + 1); }
  private static void copia(InputStream in, OutputStream o) throws IOException { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) > 0;) o.write(b, 0, n); }
  /** Guarda uma cópia do que a pessoa escolheu. Várias imagens viram um quadrinho só. */
  private void traz(List<Uri> us) {
    List<Uri> imgs = new ArrayList<>(); List<File> novos = new ArrayList<>(); String erro = null; File p = new File(acervo.meus(), ".nova"); us.sort((a, b) -> Acervo.natural(nome(a), nome(b)));
    try {
      for (Uri u : us) {
        String n = nome(u), t = getContentResolver().getType(u); if (t != null && t.startsWith("image/") || n.matches("(?i).+\\.(jpe?g|png|webp|gif|bmp|avif)")) { imgs.add(u); continue; }
        try (InputStream in = getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(p)) { if (in == null) throw new IOException("vazio"); copia(in, o); }
        String e = Acervo.ext(p, n); if (e == null) { erro = "“" + n + "” não é CBZ, CBR, PDF nem EPUB."; continue; } int i = n.lastIndexOf('.'); File f = acervo.livre(i > 0 ? n.substring(0, i) : n, e); if (!p.renameTo(f)) throw new IOException("guardar"); novos.add(f);
      }
      if (!imgs.isEmpty()) {
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(p)))) { z.setLevel(Deflater.NO_COMPRESSION); int k = 0; for (Uri u : imgs) { String n = nome(u); if (!n.matches("(?i).+\\.(jpe?g|png|webp|gif|bmp|avif)")) n += ".jpg"; z.putNextEntry(new ZipEntry(String.format(Locale.ROOT, "%04d-%s", k++, n.replace('/', '-')))); try (InputStream in = getContentResolver().openInputStream(u)) { if (in == null) throw new IOException("vazio"); copia(in, z); } z.closeEntry(); } }
        String n = nome(imgs.get(0)).replaceAll("\\.[^.]+$", "").replaceAll("[\\s_-]*\\d+$", ""); File f = acervo.livre(n.isEmpty() ? "Minhas imagens" : n, "cbz"); if (!p.renameTo(f)) throw new IOException("guardar"); novos.add(f);
      }
    } catch (IOException | RuntimeException e) { android.util.Log.w("Zum", "trazer", e); erro = "Não consegui copiar o arquivo. Veja se há espaço no celular e tente de novo."; } finally { p.delete(); }
    String er = erro; runOnUiThread(() -> { if (novos.isEmpty()) { estante.recado(er == null ? Estante.PADRAO : er); return; } confere(novos, er); });
  }
  private void confere(List<File> novos, String erro) {
    busca(() -> {
      String er = erro; Obra so = null; int bons = 0;
      for (File f : novos) { Obra a = null; try { String id = acervo.id(f); for (Obra o : obras) if (o.id.equals(id)) a = o; if (a != null && !acervo.naEstante(id, f)) f.delete(); } catch (Exception e) { } if (a == null) { f.delete(); er = "Não consegui abrir “" + f.getName() + "”. Ele pode estar danificado ou com senha."; } else { so = a; bons++; } }
      estante.recado(er != null ? er : Estante.PADRAO); if (bons == 1 && er == null) abre(so);
    });
  }

  // ---- Ciclo do app ----
  @Override protected void onStart() { super.onStart(); naTela = true; if (lendo()) cala(); }
  @Override protected void onStop() { super.onStop(); naTela = false; silencio.desliga(); if (!jaVolta && !isChangingConfigurations()) Icones.aplica(this); }
  // Foi só dar uma permissão ou escolher um arquivo: ainda não saiu do app.
  @Override public void startActivityForResult(Intent i, int c, Bundle b) { jaVolta = true; super.startActivityForResult(i, c, b); }
  // Ao voltar para o app, procura de novo: pega downloads novos e a permissão recém-dada.
  @Override protected void onResume() { super.onResume(); jaVolta = false; busca(); versao.voltou(); ajustes.voltou(); raiz.postDelayed(ajustes::voltou, 900); } // o Android demora um instante para gravar a permissão
  @Override protected void onPause() { super.onPause(); estado.gravaJa(); }
  @Override protected void onDestroy() { versao.fecha(); filtro.fecha(); traducao.solta(); folha.fecha(); fila.shutdown(); rapida.shutdown(); super.onDestroy(); }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { busca(); }
  @Override public void onTrimMemory(int n) { super.onTrimMemory(n); if (n >= TRIM_MEMORY_UI_HIDDEN) minis.solta(); }

  // Volume avança e volta, só durante a leitura.
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    int k = e.getKeyCode(); boolean setas = leitor.palco.isFocused(), vai = k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_PAGE_DOWN || setas && (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_SPACE), volta = k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_PAGE_UP || setas && k == KeyEvent.KEYCODE_DPAD_LEFT;
    if (lendo() && paineis.isEmpty() && (vai || volta)) { if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) leitor.pede(vai ? 1 : -1); return true; } return super.dispatchKeyEvent(e);
  }
  @Override public void onBackPressed() { if (!paineis.isEmpty()) paineis.get(paineis.size() - 1).fecha(); else if (lendo()) leitor.volta(); else if (!estante.volta()) moveTaskToBack(true); }
}
