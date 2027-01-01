package com.lumenconnection.zum;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebStorage;
import android.webkit.WebView;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONException;
import org.json.JSONObject;

/** Até a 0.8 o progresso e os arquivos escolhidos à mão moravam no navegador embutido. Traz tudo para o app, uma vez só. */
class Migra {
  private final Tela t; private final Handler mao = new Handler(Looper.getMainLooper()); private WebView web; private boolean fim;
  private File parte; private OutputStream saida; private String de, titulo; private boolean imagens, tudo = true, nova; private final List<String[]> trocas = new ArrayList<>();
  private final Runnable demorou = () -> acaba(false); // tenta de novo na próxima abertura

  static void seFalta(Tela t) {
    android.content.SharedPreferences p = t.getSharedPreferences("mudanca", 0); if (p.getBoolean("feita", false)) return;
    if (!new File(t.getDataDir(), "app_webview").exists()) { p.edit().putBoolean("feita", true).apply(); return; } new Migra(t).comeca();
  }
  private Migra(Tela t) { this.t = t; }
  private void comeca() {
    try { web = Traducao.navegador(t, n -> Traducao.doApp(t, n), () -> acaba(false)); } catch (RuntimeException e) { android.util.Log.w("Zum", "mudanca", e); return; } // celular sem WebView
    web.addJavascriptInterface(new Ponte(), "App"); web.loadUrl(Traducao.BASE + "mudanca.html"); vivo();
  }
  private void vivo() { mao.removeCallbacks(demorou); mao.postDelayed(demorou, 30000); }
  private void acaba(boolean ok) {
    if (fim) return; fim = true; mao.removeCallbacks(demorou); fecha(); if (parte != null) parte.delete(); for (String[] x : trocas) t.estado.muda(x[0], x[1]);
    if (ok && tudo) { t.estado.gravaJa(); t.getSharedPreferences("mudanca", 0).edit().putBoolean("feita", true).apply(); WebStorage.getInstance().deleteAllData(); }
    t.raiz.removeView(web); web.destroy(); t.mudou(); t.busca();
  }
  private void fecha() { try { if (saida != null) saida.close(); } catch (IOException e) { tudo = false; } saida = null; }

  class Ponte {
    @JavascriptInterface public void estado(String s) { t.runOnUiThread(() -> { vivo(); try { t.estado.junta(new JSONObject(s)); t.mudou(); } catch (JSONException e) { android.util.Log.w("Zum", "mudanca", e); } }); }
    @JavascriptInterface public void comeca(String id, String nome, boolean deImagens) throws IOException {
      de = id; titulo = nome; imagens = deImagens; nova = false; parte = new File(t.acervo.meus(), ".mudanca"); saida = new BufferedOutputStream(new FileOutputStream(parte));
      if (imagens) { ZipOutputStream z = new ZipOutputStream(saida); z.setLevel(Deflater.NO_COMPRESSION); saida = z; }
    }
    @JavascriptInterface public void imagem(String nome) throws IOException { ZipOutputStream z = (ZipOutputStream) saida; if (nova) z.closeEntry(); nova = true; z.putNextEntry(new ZipEntry(nome)); }
    @JavascriptInterface public void pedaco(String b64) throws IOException { mao.post(Migra.this::vivo); saida.write(Base64.decode(b64, Base64.DEFAULT)); }
    @JavascriptInterface public void termina(boolean ok) {
      fecha(); if (!ok || parte == null) { tudo = false; return; }
      try { File f = t.acervo.livre(titulo, "cbz"); if (!parte.renameTo(f)) throw new IOException("guardar"); String[] x = {de, t.acervo.id(f)}; mao.post(() -> trocas.add(x)); } catch (Exception e) { tudo = false; android.util.Log.w("Zum", "mudanca", e); }
    }
    @JavascriptInterface public void fim(boolean ok) { mao.post(() -> acaba(ok)); }
  }
}
