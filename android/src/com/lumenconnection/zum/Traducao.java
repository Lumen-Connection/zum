package com.lumenconnection.zum;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.function.Consumer;
import org.json.JSONObject;

/**
 * Tradução dos balões. Os modelos de leitura e de tradução rodam num navegador embutido que só existe enquanto a pessoa
 * traduz: nasce no primeiro pedido e é destruído ao fechar a leitura. Nada aqui passa pela rede.
 */
class Traducao {
  static class Fala { String pt; double certeza; Bitmap mapa; }
  // Domínio reservado pelo Android para conteúdo local.
  static final String BASE = "https://appassets.androidplatform.net/";
  private final Tela t; private WebView web; private boolean pronta; private String fila; private int vez; private byte[] balao; private Consumer<Fala> espera;
  Traducao(Tela t) { this.t = t; }

  /** Cria o navegador na primeira vez; quem chega antes dele ficar pronto espera na fila, e só o último pedido vale. */
  private void roda(String js) {
    if (web == null) {
      web = navegador(t, this::arquivo, () -> solta()); web.addJavascriptInterface(new Ponte(), "App"); web.loadUrl(BASE + "tradutor.html");
    }
    if (pronta) web.evaluateJavascript(js, null); else fila = js;
  }
  /** Navegador sem acesso a nada além dos arquivos que `da` entregar. */
  static WebView navegador(Tela t, java.util.function.Function<String, InputStream> da, Runnable caiu) {
    WebView w = new WebView(t); w.setVisibility(View.INVISIBLE); w.setBackgroundColor(Color.TRANSPARENT); WebSettings s = w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); t.raiz.addView(w, 0, new ViewGroup.LayoutParams(1, 1));
    w.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !r.getUrl().toString().startsWith(BASE); }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl(); String n = u.toString().startsWith(BASE) ? u.getPath().substring(1) : ""; InputStream in = null; if (!n.isEmpty()) try { in = da.apply(n); } catch (RuntimeException e) { android.util.Log.w("Zum", "falta " + n); }
        if (in == null) return new WebResourceResponse("text/plain", "utf-8", 404, "Nao achei", Collections.<String, String>emptyMap(), new ByteArrayInputStream(new byte[0]));
        String m = n.endsWith("js") ? "text/javascript" : n.endsWith(".html") ? "text/html" : n.endsWith(".png") ? "image/png" : n.endsWith(".wasm") ? "application/wasm" : n.endsWith(".json") ? "application/json" : "application/octet-stream"; return new WebResourceResponse(m, m.startsWith("text") ? "utf-8" : null, in);
      }
      @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { caiu.run(); return true; } // faltou memória: desiste desta vez, sem derrubar a leitura
    });
    return w;
  }
  static InputStream doApp(Tela t, String n) { try { return t.getAssets().open(n); } catch (java.io.IOException e) { return null; } }
  private InputStream arquivo(String n) {
    if (n.startsWith("pacote/")) try { return t.pacotes.abre(n.substring(7)); } catch (java.io.IOException e) { return null; }
    return n.equals("balao.png") ? new ByteArrayInputStream(balao) : doApp(t, n);
  }

  /** Deixa o tradutor pronto enquanto a pessoa lê. */
  void prepara(String lingua) { roda("prepara('" + lingua + "')"); }
  void balao(Bitmap b, String lingua, Consumer<Fala> fim) { ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.PNG, 100, o); balao = o.toByteArray(); espera = fim; roda("balao(" + ++vez + ",'" + lingua + "')"); }
  /** Devolve a memória ao celular. */
  void solta() { vez++; fila = null; pronta = false; WebView w = web; web = null; if (w != null) { t.raiz.removeView(w); w.destroy(); } Consumer<Fala> e = espera; espera = null; if (e != null) e.accept(null); }

  class Ponte {
    @JavascriptInterface public void pronta() { t.runOnUiThread(() -> { pronta = true; if (fila != null && web != null) web.evaluateJavascript(fila, null); fila = null; }); }
    @JavascriptInterface public void fala(int n, String json, String png) {
      Fala f = null; if (json != null) try { JSONObject j = new JSONObject(json); f = new Fala(); f.pt = j.optString("pt"); f.certeza = j.optDouble("certeza", 100); if (!png.isEmpty()) { byte[] b = Base64.decode(png, Base64.DEFAULT); f.mapa = BitmapFactory.decodeByteArray(b, 0, b.length); } } catch (org.json.JSONException e) { f = null; }
      Fala r = f; t.runOnUiThread(() -> { if (n != vez || espera == null) return; Consumer<Fala> e = espera; espera = null; e.accept(r); });
    }
  }
}
