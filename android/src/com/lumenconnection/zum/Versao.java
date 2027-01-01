package com.lumenconnection.zum;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** Versão nova do Zum: pergunta ao GitHub uma vez por dia, baixa só se a pessoa mandar e entrega ao instalador do Android. Nada da pessoa é enviado. */
class Versao {
  private static final String REPO = "Lumen-Connection/zum", ULTIMA = "https://api.github.com/repos/" + REPO + "/releases/latest", ARQUIVO = "https://github.com/" + REPO + "/releases/download/";
  private static final String[] CASAS = {"api.github.com", "github.com", "githubusercontent.com"};
  private static final long DIA = 24 * 3600_000L, MAIOR = 400_000_000L;
  static final int PARADA = 0, BAIXANDO = 1, INSTALANDO = 2;
  private static class Aviso extends IOException { Aviso(String m) { super(m); } }

  private final Tela t; private final SharedPreferences p; private final File pasta; private final ExecutorService mao = Executors.newSingleThreadExecutor();
  final String minha; int estado = PARADA; volatile int pct; String erro; private volatile boolean para, fim; private boolean procurando, esperaPermissao;

  Versao(Tela t) {
    this.t = t; p = t.getSharedPreferences("versao", Context.MODE_PRIVATE); pasta = new File(t.getFilesDir(), "versao"); String v = "0"; try { v = t.getPackageManager().getPackageInfo(t.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { } minha = v;
    if (!tem()) limpa(); // acabou de atualizar: o arquivo baixado não serve mais
  }
  void fecha() { fim = para = true; mao.shutdown(); }
  private File apk() { return Entrega.arquivo(t); }
  private File parte() { return new File(pasta, "Zum.apk.parte"); }
  private void limpa() { apk().delete(); parte().delete(); }

  String nova() { return p.getString("nome", ""); }
  int mb() { return Math.round(p.getLong("tam", 0) / 1e6f); }
  boolean tem() { return compara(nova(), minha) > 0; }
  /** Aparece na estante? "Agora não" vale até sair outra. */
  boolean mostra() { return tem() && (estado != PARADA || t.estado.n("versao", 1) == 1 && !nova().equals(p.getString("pulou", ""))); }
  void pula() { p.edit().putString("pulou", nova()).apply(); erro = null; t.estante.refaz(); }

  /** 0.10.0 é maior que 0.9.1. */
  static int compara(String a, String b) {
    String[] x = a.replaceAll("[^0-9.]", "").split("\\."), y = b.replaceAll("[^0-9.]", "").split("\\.");
    for (int i = 0; i < Math.max(x.length, y.length); i++) { int d = Integer.compare(num(x, i), num(y, i)); if (d != 0) return d; } return 0;
  }
  private static int num(String[] v, int i) { try { return i < v.length ? Integer.parseInt(v[i]) : 0; } catch (NumberFormatException e) { return 0; } }

  /** Ao abrir ou voltar ao app. */
  void voltou() {
    if (esperaPermissao) { esperaPermissao = false; if (t.getPackageManager().canRequestPackageInstalls()) { instala(); return; } erro = "Sem essa permissão o Android não deixa o Zum se atualizar."; t.estante.refaz(); }
    if (estado == INSTALANDO) acabou(null); // voltou sem a troca: desistiu ou saiu da tela de instalação
    long faz = System.currentTimeMillis() - p.getLong("quando", 0); if (t.estado.n("versao", 1) == 1 && (faz > DIA || faz < 0)) procura(null);
  }
  /** `pronto` recebe o recado para mostrar em Ajustes. */
  void procura(java.util.function.Consumer<String> pronto) {
    if (procurando || estado != PARADA) { if (pronto != null) pronto.accept(estado == PARADA ? "Procurando..." : "A versão " + nova() + " já está sendo instalada."); return; } procurando = true;
    mao.execute(() -> {
      String er = null;
      try {
        JSONObject r = new JSONObject(pergunta()); String nome = r.getString("tag_name").replaceFirst("^v", ""); JSONArray as = r.getJSONArray("assets"); JSONObject a = null; for (int i = 0; i < as.length(); i++) if (as.getJSONObject(i).getString("name").endsWith(".apk")) { a = as.getJSONObject(i); break; }
        SharedPreferences.Editor e = p.edit().putLong("quando", System.currentTimeMillis());
        if (a != null) {
          String url = a.getString("browser_download_url"), sha = a.optString("digest", ""); long tam = a.getLong("size");
          if (url.startsWith(ARQUIVO) && sha.matches("sha256:[0-9a-f]{64}") && tam > 0 && tam < MAIOR) { if (!sha.substring(7).equals(p.getString("sha", ""))) limpa(); e.putString("nome", nome).putString("url", url).putString("sha", sha.substring(7)).putLong("tam", tam); }
        }
        e.apply();
      } catch (Exception e) { android.util.Log.w("Zum", "versao", e); er = "Não consegui falar com o GitHub. Confira a internet e tente de novo."; }
      String m = er; t.runOnUiThread(() -> { procurando = false; if (fim) return; if (pronto != null) { if (tem()) p.edit().remove("pulou").apply(); pronto.accept(m != null ? m : tem() ? "Saiu a versão " + nova() + ". O aviso está na estante." : "Você já tem a versão mais nova."); } if (!t.lendo()) t.estante.refaz(); });
    });
  }

  /** O botão "Atualizar". */
  void atualiza() {
    if (estado != PARADA) return; erro = null; para = false; estado = BAIXANDO; pct = 0; t.estante.refaz();
    mao.execute(() -> {
      String er = null; boolean ok = false;
      try { if (!apk().exists()) baixa(); confere(); ok = true; }
      catch (Aviso e) { er = e.getMessage(); } catch (Exception e) { android.util.Log.w("Zum", "versao", e); if (!para) er = "O download parou. Confira a internet e tente de novo: ele continua de onde estava."; }
      String m = er; boolean bom = ok; t.runOnUiThread(() -> { if (fim) return; estado = PARADA; erro = m; if (bom && !para) instala(); else t.estante.refaz(); });
    });
  }
  void cancela() { para = true; }

  private static boolean pode(URL u) {
    if (!u.getProtocol().equals("https") || u.getUserInfo() != null || u.getPort() != -1) return false; for (String c : CASAS) if (u.getHost().equals(c) || u.getHost().endsWith("." + c)) return true; return false;
  }
  private static HttpURLConnection abre(String end, long desde) throws IOException {
    URL u = new URL(end);
    for (int salto = 0; salto < 6; salto++) {
      if (!pode(u)) throw new IOException("endereço fora da lista"); HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(false); c.setRequestProperty("User-Agent", "Zum"); c.setRequestProperty("Accept-Encoding", "identity"); if (desde > 0) c.setRequestProperty("Range", "bytes=" + desde + "-");
      int r; try { r = c.getResponseCode(); } catch (IOException e) { c.disconnect(); throw e; } String l = c.getHeaderField("Location"); if (r >= 300 && r < 400 && l != null) { c.disconnect(); u = new URL(u, l); continue; }
      if (r != 200 && r != 206) { c.disconnect(); throw new IOException("resposta " + r); } return c;
    }
    throw new IOException("redirecionou demais");
  }
  private static String pergunta() throws IOException {
    HttpURLConnection c = abre(ULTIMA, 0); try (InputStream in = c.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int n; (n = in.read(b)) > 0;) { o.write(b, 0, n); if (o.size() > 2_000_000) throw new IOException("grande demais"); } return new String(o.toByteArray(), StandardCharsets.UTF_8); } finally { c.disconnect(); }
  }
  private void baixa() throws Exception {
    long tam = p.getLong("tam", 0); pasta.mkdirs(); File f = parte(); if (f.length() > tam) f.delete();
    long precisa = tam * 2 - f.length() + 50_000_000; if (pasta.getUsableSpace() < precisa) throw new Aviso("Falta espaço no celular. Libere " + precisa / 1_000_000 + " MB e tente de novo."); // o instalador guarda outra cópia
    if (f.length() < tam) {
      HttpURLConnection c = abre(p.getString("url", ""), f.length());
      try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(f, c.getResponseCode() == 206)) {
        long n = c.getResponseCode() == 206 ? f.length() : 0; byte[] b = new byte[65536]; for (int k; (k = in.read(b)) > 0;) { if (para) throw new IOException("parou"); n += k; if (n > tam) throw new IOException("maior que o anunciado"); o.write(b, 0, k); int v = (int) (n * 100 / tam); if (v != pct) { pct = v; t.runOnUiThread(() -> t.estante.baixou()); } }
      } finally { c.disconnect(); }
      if (f.length() < tam) throw new IOException("faltou");
    }
    if (!sha(f).equals(p.getString("sha", ""))) { f.delete(); throw new Aviso("O arquivo chegou com defeito e foi descartado. Tente de novo."); } if (!f.renameTo(apk())) throw new IOException("guardar");
  }
  private static String sha(File f) throws Exception {
    MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[65536]; try (InputStream in = new FileInputStream(f)) { for (int n; (n = in.read(b)) > 0;) d.update(b, 0, n); } StringBuilder h = new StringBuilder(); for (byte x : d.digest()) h.append(String.format("%02x", x)); return h.toString();
  }
  /** É mesmo o Zum, mais novo e assinado com a mesma chave? O Android confere de novo na instalação. */
  private void confere() throws Exception {
    PackageManager m = t.getPackageManager(); PackageInfo a = m.getPackageArchiveInfo(apk().getPath(), marca()), b = m.getPackageInfo(t.getPackageName(), marca());
    if (a == null || !t.getPackageName().equals(a.packageName)) { limpa(); throw new Aviso("O arquivo publicado não é do Zum e foi descartado."); }
    Signature[] x = chaves(a), y = chaves(b); if (x != null && y != null && !new HashSet<>(Arrays.asList(x)).equals(new HashSet<>(Arrays.asList(y)))) { limpa(); throw new Aviso("O arquivo publicado tem outra assinatura e foi descartado. O Zum que você usa continua igual."); }
    if (codigo(a) <= codigo(b)) { limpa(); throw new Aviso("O arquivo publicado não é mais novo que o seu."); }
  }
  @SuppressWarnings("deprecation") private static int marca() { return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES; }
  @SuppressWarnings("deprecation") private static Signature[] chaves(PackageInfo i) { return Build.VERSION.SDK_INT < 28 ? i.signatures : i.signingInfo == null ? null : i.signingInfo.getApkContentsSigners(); }
  @SuppressWarnings("deprecation") private static long codigo(PackageInfo i) { return Build.VERSION.SDK_INT >= 28 ? i.getLongVersionCode() : i.versionCode; }

  private void instala() {
    if (!t.getPackageManager().canRequestPackageInstalls()) {
      esperaPermissao = true; t.estante.refaz(); try { t.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + t.getPackageName()))); } catch (RuntimeException e) { esperaPermissao = false; erro = "Este celular não deixa o Zum instalar a atualização."; t.estante.refaz(); } return;
    }
    // A tela do Android fica de pé quando ele fecha o Zum para trocar a versão, e termina com o botão Abrir. Instalar por conta própria deixava a pessoa na tela inicial.
    estado = INSTALANDO; erro = null; t.estante.refaz(); t.estado.gravaJa();
    try { t.startActivity(tela(Intent.ACTION_INSTALL_PACKAGE)); } catch (RuntimeException e) { try { t.startActivity(tela(Intent.ACTION_VIEW)); } catch (RuntimeException x) { android.util.Log.w("Zum", "instala", x); acabou("O Android não abriu a instalação. Tente de novo."); } }
  }
  private static Intent tela(String acao) { return new Intent(acao).setDataAndType(Entrega.APK, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK); }
  private void acabou(String m) { if (fim) return; estado = PARADA; erro = m; t.estante.refaz(); }
}
