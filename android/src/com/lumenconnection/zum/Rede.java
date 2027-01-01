package com.lumenconnection.zum;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Busca de capas: só com a opção ligada (quem confere é a classe Capas) e só nestes catálogos. As outras saídas para a internet são Pacotes e Versao. */
class Rede {
  static final String[] CASAS = {"openlibrary.org", "archive.org", "anilist.co", "wikipedia.org", "wikimedia.org"};
  static boolean pode(URL u) {
    if (!u.getProtocol().equals("https") || u.getUserInfo() != null || u.getPort() != -1) return false;
    for (String c : CASAS) if (u.getHost().equals(c) || u.getHost().endsWith("." + c)) return true;
    return false;
  }
  static byte[] baixa(String end, String corpo) throws IOException {
    URL u = new URL(end);
    for (int salto = 0; salto < 6; salto++) {
      if (!pode(u)) throw new IOException("endereço fora da lista");
      HttpURLConnection c = (HttpURLConnection) u.openConnection();
      try {
        c.setConnectTimeout(10000); c.setReadTimeout(15000); c.setInstanceFollowRedirects(false); c.setRequestProperty("User-Agent", "Zum (Android)");
        if (corpo != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); try (OutputStream o = c.getOutputStream()) { o.write(corpo.getBytes(StandardCharsets.UTF_8)); } }
        int r = c.getResponseCode();
        if (r >= 300 && r < 400 && c.getHeaderField("Location") != null) { u = new URL(u, c.getHeaderField("Location")); corpo = null; continue; }
        if (r != 200) throw new IOException("resposta " + r);
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384];
        try (InputStream in = c.getInputStream()) { for (int n; (n = in.read(b)) > 0;) { o.write(b, 0, n); if (o.size() > 8_000_000) throw new IOException("grande demais"); } }
        return o.toByteArray();
      } finally { c.disconnect(); }
    }
    throw new IOException("redirecionou demais");
  }
}
