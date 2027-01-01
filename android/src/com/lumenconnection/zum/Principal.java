package com.lumenconnection.zum;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collections;

/** Casca do leitor: mostra a página que está em assets e liga nela a busca de arquivos do celular. */
public class Principal extends Activity {
  // Domínio reservado pelo Android para conteúdo local; nada aqui passa pela rede.
  static final String BASE = "https://appassets.androidplatform.net/";
  private WebView web;
  private Acervo acervo;
  private Motor motor;
  private Folha folha;
  private FrameLayout raiz;
  private int pedido;
  private Silencio silencio;
  private boolean pronta, lendo, claro, naTela;
  private ValueCallback<Uri[]> escolha;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    acervo = new Acervo(this); motor = new Motor(acervo);
    silencio = new Silencio(this); silencio.desliga();
    Thread.UncaughtExceptionHandler antes = Thread.getDefaultUncaughtExceptionHandler();
    if (b == null) Thread.setDefaultUncaughtExceptionHandler((th, e) -> { try { silencio.desliga(); } catch (Throwable x) { } antes.uncaughtException(th, e); });
    web = new WebView(this);
    // De baixo para cima: cor do tema, página do quadrinho e botões. A página web é transparente onde a folha aparece.
    raiz = new FrameLayout(this); raiz.setBackgroundColor(Color.parseColor(getSharedPreferences("tema", 0).getString("cor", "#15181e")));
    web.setBackgroundColor(Color.TRANSPARENT); raiz.addView(folha = new Folha(this)); raiz.addView(web);
    setContentView(raiz);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setTextZoom(100);
    web.addJavascriptInterface(new Ponte(), "Nativo");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !r.getUrl().toString().startsWith(BASE); }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return responde(r.getUrl()); }
      // a página caiu (falta de memória, por exemplo): solta os avisos e abre de novo na estante
      @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { lendo = false; silencio.desliga(); recreate(); return true; }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (escolha != null) escolha.onReceiveValue(null);
        escolha = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(i, 1); return true; } catch (Exception e) { escolha = null; return false; }
      }
    });
    web.loadUrl(BASE + "index.html");
  }

  private WebResourceResponse responde(Uri u) {
    try {
      if (!u.toString().startsWith(BASE)) return falta();
      String[] p = u.getPath().substring(1).split("/");
      if (p[0].equals("pag") && p.length == 3) return manda(acervo.pagina(p[1], Integer.parseInt(p[2])), "image/jpeg");
      if (p[0].equals("motor") && p.length == 4) {
        int i = Integer.parseInt(p[3]);
        if (p[1].equals("pagina")) return manda(new ByteArrayInputStream(motor.json(p[2], i).getBytes("UTF-8")), "application/json");
        return manda(new ByteArrayInputStream(motor.balao(p[2], i, Float.parseFloat(u.getQueryParameter("x")), Float.parseFloat(u.getQueryParameter("y")))), "application/octet-stream");
      }
      if (p[0].equals("capa") && p.length == 2) return manda(acervo.capa(p[1]), "image/jpeg");
      if (p[0].equals("rede") || p[0].equals("guardacapa")) {
        if (!getSharedPreferences("rede", 0).getBoolean("ligada", false)) return falta();
        byte[] b = Rede.baixa(u.getQueryParameter("u"), u.getQueryParameter("c"));
        if (p[0].equals("rede")) return manda(new ByteArrayInputStream(b), "application/octet-stream");
        acervo.guardaCapa(p[1], b); return manda(new ByteArrayInputStream(new byte[]{'1'}), "text/plain");
      }
      if (p[0].equals("epub") && p.length > 2) {
        String n = u.getPath().substring(7 + p[1].length()), m = n.toLowerCase(java.util.Locale.ROOT);
        // capítulo vai como texto puro: a página limpa antes de mostrar, e ele nunca roda sozinho
        return manda(acervo.parte(p[1], n), m.endsWith(".png") ? "image/png" : m.endsWith(".gif") ? "image/gif" : m.endsWith(".webp") ? "image/webp" : m.endsWith(".svg") ? "image/svg+xml" : m.matches(".*\\.jpe?g") ? "image/jpeg" : "text/plain");
      }
      if (p[0].equals("icone") && p.length == 2) return manda(icone(p[1]), "image/png");
      String n = u.getPath().substring(1);
      // o tradutor pede os arquivos em pastas; no APK eles ficam todos juntos
      if (n.startsWith("modelo/")) n = n.substring(n.lastIndexOf('/') + 1);
      return manda(getAssets().open(n), n.endsWith(".js") || n.endsWith(".mjs") ? "text/javascript" : n.endsWith(".html") ? "text/html" : n.endsWith(".png") ? "image/png" : n.endsWith(".wasm") ? "application/wasm" : n.endsWith(".json") ? "application/json" : "application/octet-stream");
    } catch (Exception | OutOfMemoryError | LinkageError e) { android.util.Log.w("Zum", "falhou " + u.getPath(), e); return falta(); }
  }
  private static WebResourceResponse manda(InputStream in, String tipo) { return new WebResourceResponse(tipo, tipo.startsWith("text") ? "utf-8" : null, in); }
  private static WebResourceResponse falta() { return new WebResourceResponse("text/plain", "utf-8", 404, "Nao achei", Collections.<String, String>emptyMap(), new ByteArrayInputStream(new byte[0])); }

  private InputStream icone(String app) throws PackageManager.NameNotFoundException {
    android.graphics.Bitmap m = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
    android.graphics.drawable.Drawable d = getPackageManager().getApplicationIcon(app); d.setBounds(0, 0, 96, 96); d.draw(new android.graphics.Canvas(m));
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); m.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); return new ByteArrayInputStream(o.toByteArray());
  }

  boolean temAcesso() {
    return Build.VERSION.SDK_INT >= 30 ? Environment.isExternalStorageManager() : checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
  }
  private void js(String c) { runOnUiThread(() -> web.evaluateJavascript(c, null)); }
  private void busca() {
    if (!temAcesso()) js("ZumApp.achou({acesso:false,itens:[],fora:{}})");
    else acervo.busca(json -> js("ZumApp.achou(" + json + ")"));
  }

  /** O que a página pode pedir ao app. */
  class Ponte {
    @JavascriptInterface public void busca() { runOnUiThread(() -> { pronta = true; Principal.this.busca(); }); }
    @JavascriptInterface public void pedeAcesso() {
      runOnUiThread(() -> {
        if (Build.VERSION.SDK_INT < 30) { requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 2); return; }
        try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
      });
    }
    // Medidas em pixels da tela, menos o quadro (q), que vem em pixels da página.
    @JavascriptInterface public void camera(String id, int i, float l, float t, float r, float b, float s, float x, float y, float ql, float qt, float qr, float qb, boolean anima) {
      runOnUiThread(() -> {
        int eu = ++pedido; android.graphics.RectF area = new android.graphics.RectF(l, t, r, b); float[] alvo = {s, x, y, ql, qt, qr, qb};
        Motor.Pagina p = motor.pronta(id, i);
        if (p != null) { folha.mostra(p.mapa, area, alvo, anima); return; }
        new Thread(() -> { try { Motor.Pagina n = motor.pagina(id, i); runOnUiThread(() -> { if (eu == pedido) folha.mostra(n.mapa, area, alvo, false); }); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Zum", "folha", e); } }).start();
      });
    }
    @JavascriptInterface public void some() { runOnUiThread(() -> { pedido++; folha.some(); motor.solta(); }); }
    @JavascriptInterface public void fundo(float graus, String cores, String onde) {
      String[] c = cores.split(","), o = onde.split(","); if (c.length < 2 || c.length != o.length) return;
      int[] cs = new int[c.length]; float[] os = new float[c.length]; for (int i = 0; i < c.length; i++) { cs[i] = Color.parseColor(c[i]); os[i] = Float.parseFloat(o[i]); }
      runOnUiThread(() -> folha.fundo(graus, cs, os));
    }
    @JavascriptInterface public void rede(boolean on) { getSharedPreferences("rede", 0).edit().putBoolean("ligada", on).commit(); }
    @JavascriptInterface public void tiraCapa(String id) { acervo.tiraCapa(id); }
    // As barras do sistema acompanham o tema escolhido.
    @JavascriptInterface public void cor(String hex, boolean claro) {
      if (!hex.matches("#[0-9a-f]{6}")) return;
      getSharedPreferences("tema", 0).edit().putString("cor", hex).apply();
      runOnUiThread(() -> pinta(hex, claro));
    }
    @JavascriptInterface public void lendo(boolean on) { runOnUiThread(() -> { lendo = on; telaCheia(); cala(); }); }
    // Avisos durante a leitura. apps: um pacote por linha.
    @JavascriptInterface public void silencio(int modo, String apps, boolean ligacoes) {
      silencio.guarda(modo, new java.util.HashSet<>(java.util.Arrays.asList(apps.split("\n"))), ligacoes);
      runOnUiThread(Principal.this::cala);
    }
    @JavascriptInterface public boolean podeCalar(int modo) { return silencio.pode(modo); }
    @JavascriptInterface public void pedeCalar(int modo) { runOnUiThread(() -> { try { startActivity(silencio.pedido(modo)); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }); }
    @JavascriptInterface public void apps() { new Thread(() -> js("ZumApp.apps(" + silencio.apps() + ")")).start(); }
  }

  @SuppressWarnings("deprecation")
  private void pinta(String hex, boolean claro) {
    int c = Color.parseColor(hex);
    raiz.setBackgroundColor(c); getWindow().setStatusBarColor(c); getWindow().setNavigationBarColor(c);
    if (!lendo) getWindow().getDecorView().setSystemUiVisibility(claro ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
    if (Build.VERSION.SDK_INT >= 30) {
      int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
      WindowInsetsController i = getWindow().getInsetsController(); if (i != null) i.setSystemBarsAppearance(claro ? m : 0, m);
    }
    this.claro = claro;
  }

  @SuppressWarnings("deprecation")
  private void telaCheia() {
    if (lendo) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (Build.VERSION.SDK_INT >= 30) {
      WindowInsetsController c = getWindow().getInsetsController();
      if (c == null) return;
      c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
      if (lendo) c.hide(WindowInsets.Type.systemBars()); else c.show(WindowInsets.Type.systemBars());
    } else getWindow().getDecorView().setSystemUiVisibility(lendo ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION : claro ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
  }

  // Só cala com a leitura aberta na tela: atender uma ligação ou trocar de app já devolve os avisos.
  private void cala() { if (lendo && naTela) silencio.liga(); else silencio.desliga(); }
  @Override protected void onStart() { super.onStart(); naTela = true; if (lendo) cala(); }
  @Override protected void onStop() { super.onStop(); naTela = false; silencio.desliga(); }

  // Volume avança e volta, só durante a leitura.
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    int k = e.getKeyCode();
    if (lendo && (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP)) {
      if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) js("ZumApp.anda(" + (k == KeyEvent.KEYCODE_VOLUME_DOWN ? 1 : -1) + ")");
      return true;
    }
    return super.dispatchKeyEvent(e);
  }
  @Override public void onBackPressed() {
    if (!pronta) { super.onBackPressed(); return; }
    web.evaluateJavascript("ZumApp.volta()", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
  }
  // Ao voltar para o app, procura de novo: pega downloads novos e a permissão recém-dada.
  @Override protected void onResume() { super.onResume(); web.onResume(); if (pronta) { busca(); js("ZumApp.voltou()"); } }
  @Override protected void onPause() { super.onPause(); web.onPause(); }
  @Override protected void onDestroy() { folha.fecha(); web.destroy(); super.onDestroy(); }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (pronta) busca(); }
  @Override protected void onActivityResult(int c, int res, Intent d) {
    if (c != 1 || escolha == null) return;
    Uri[] us = null;
    if (res == RESULT_OK && d != null) {
      if (d.getClipData() != null) { us = new Uri[d.getClipData().getItemCount()]; for (int i = 0; i < us.length; i++) us[i] = d.getClipData().getItemAt(i).getUri(); }
      else if (d.getData() != null) us = new Uri[]{d.getData()};
    }
    escolha.onReceiveValue(us); escolha = null;
  }
}
