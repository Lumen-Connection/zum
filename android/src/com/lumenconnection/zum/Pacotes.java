package com.lumenconnection.zum;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Idiomas opcionais da tradução. Inglês vem no app; os outros a pessoa baixa um por um, só quando pede.
 * Cada arquivo tem versão fixa e é conferido pelo SHA-256: se não bater, não é usado.
 * Espanhol, francês e italiano usam o mesmo modelo, então o segundo deles baixa quase nada.
 */
class Pacotes {
  static class Arq { final String nome, url, sha; final long tam; Arq(String n, String u, long t, String s) { nome = n; url = u; tam = t; sha = s; } }
  static class Idioma {
    final String id, nome; final Arq[] arqs;
    Idioma(String i, String n, Arq[]... as) { id = i; nome = n; List<Arq> l = new ArrayList<>(); for (Arq[] a : as) l.addAll(Arrays.asList(a)); arqs = l.toArray(new Arq[0]); }
  }
  /** Como está um idioma agora. falta: bytes que ainda precisam ser baixados. ocupa: o que sai do celular se remover. */
  static class Estado { String id, nome; boolean instalado, baixando; long falta, ocupa; }
  interface Progresso { void anda(long feito, long total); }
  /** erro é null se deu certo, "" se a pessoa cancelou, ou a frase para mostrar. */
  interface Fim { void fim(String erro); }

  private static Arq a(String n, String u, long t, String s) { return new Arq(n, u, t, s); }
  private static final String HF = "https://huggingface.co/Xenova/opus-mt-";
  private static final String ROMANCE = HF + "ROMANCE-en/resolve/f60feaabe8bb435a5871e7702b25f53a01e770f8/";
  private static final String DEEN = HF + "de-en/resolve/399dfd68706739fffd503f876093e455ae268a06/";
  private static final String JAEN = HF + "ja-en/resolve/1a906cfaaf7c8f4193f67f5885c082aa6dbd9d16/";
  private static final String MANGA = "https://huggingface.co/onnx-community/manga-ocr-base-ONNX/resolve/f9023406bb2f6b17df67bc4a327c56ecd20611f0/";
  private static final String LETRAS = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/88169441a5a6de8aa40939d709b3db1ab4270774/";
  private static final Arq[] M_ROMANCE = {
      a("romance-config.json", ROMANCE + "config.json", 1361, "df1876a346b1852ef4590bc74c6e180eb2ba10193cf2bded24c31876f357d83c"),
      a("romance-generation_config.json", ROMANCE + "generation_config.json", 293, "b743baabb7da4c1a2f19fe558bd6b4c0c7c3b0762fcb5ca7a48fe5a2c2219803"),
      a("romance-tokenizer.json", ROMANCE + "tokenizer.json", 6120151, "34979cc78f4dfa92f7b39ad8f0d4068dc7d1be61940f09db5ac77818e013bd99"),
      a("romance-tokenizer_config.json", ROMANCE + "tokenizer_config.json", 503, "3e2f209841b92e5ed7cbb188e5bb2c2bcbb05afaef4777e3d03b4c4cc25da334"),
      a("romance-encoder_model_quantized.onnx", ROMANCE + "onnx/encoder_model_quantized.onnx", 52899741, "13750ba31ee80c88f6bbb28aa03320674c50394efb95f791d5c4f5c8894232bf"),
      a("romance-decoder_model_merged_quantized.onnx", ROMANCE + "onnx/decoder_model_merged_quantized.onnx", 60212803, "5c0d95a8072a463c747343cf25ac9b4a17e9a90e08131e7efab12691ca13c979")
  };
  private static final Arq[] M_DEEN = {
      a("deen-config.json", DEEN + "config.json", 1376, "6754743ec4754957d8552dad869d1314f3af6626b67446ec4cebe5e2fbaa0fc4"),
      a("deen-generation_config.json", DEEN + "generation_config.json", 293, "cd16a899388283889c6e87b903c689ce73430aaa18335415f9d9ea770606538e"),
      a("deen-tokenizer.json", DEEN + "tokenizer.json", 5498450, "8e0fcf45621ea87fa680c7f9969c37a7f819c1f4c7658a2e6e0879b866a14b17"),
      a("deen-tokenizer_config.json", DEEN + "tokenizer_config.json", 280, "e3687c40400600366d9b073a3fd9f75dc8b40d5a9d6e5c92544cf2e9592abe6c"),
      a("deen-encoder_model_quantized.onnx", DEEN + "onnx/encoder_model_quantized.onnx", 49366942, "4cedda8f8c89b72a42b3c6cd1e7a27f2de24457093e3bf80cb3e46829641fcd8"),
      a("deen-decoder_model_merged_quantized.onnx", DEEN + "onnx/decoder_model_merged_quantized.onnx", 56652404, "4712800584b2d77c2f9e620bf29523e2b20b62f65ade5011ee01780e2b0ea5d3")
  };
  private static final Arq[] M_JAEN = {
      a("jaen-config.json", JAEN + "config.json", 1376, "d35476f1d3858883feec67e5a63ddc387452a70fda9c8e26db99c71aa2ad6a34"),
      a("jaen-generation_config.json", JAEN + "generation_config.json", 293, "ed1bc2193210ca2a6dc9c144ea789936fed8a27113e01010d8e591f45f238912"),
      a("jaen-tokenizer.json", JAEN + "tokenizer.json", 5991485, "770ff2855437cf44f1f110550c5a9dca773253a167aeac36076b2073d259aa3b"),
      a("jaen-tokenizer_config.json", JAEN + "tokenizer_config.json", 280, "414e9e7e2492b95fa80f24ccb295645d35c4dd0a74d7ef8b89820c0c7e8ec356"),
      a("jaen-encoder_model_quantized.onnx", JAEN + "onnx/encoder_model_quantized.onnx", 50705822, "345262b16bcdda1468b0f3380c112b7ce79f731176b4b1d21f6edd5b2ae0d25c"),
      a("jaen-decoder_model_merged_quantized.onnx", JAEN + "onnx/decoder_model_merged_quantized.onnx", 58001744, "b304d0014e4e1575437b6af95467b6cb54405d923732d8359113bd6dbbee93c0")
  };
  private static final Arq[] M_MANGA = {
      a("manga-encoder_model_quantized.onnx", MANGA + "onnx/encoder_model_quantized.onnx", 86967767, "ddd1af56963093795705fa38da6ce7e6567d1658e7c7359db7e13fcd37dbf279"),
      a("manga-decoder_model_quantized.onnx", MANGA + "onnx/decoder_model_quantized.onnx", 29627936, "2e7177d2b0a59f1c612b694ed70c13971bee765cc2b2bc7bc9376e4753652f27"),
      a("manga-vocab.txt", "https://huggingface.co/kha-white/manga-ocr-base/resolve/aa6573bd10b0d446cbf622e29c3e084914df9741/vocab.txt", 24072, "344fbb6b8bf18c57839e924e2c9365434697e0227fac00b88bb4899b78aa594d")
  };
  private static final Arq[] L_SPA = {
      a("spa.traineddata", LETRAS + "spa.traineddata", 2294433, "6f2e04d02774a18f01bed44b1111f2cd7f3ba7ac9dc4373cd3f898a40ea6b464")
  };
  private static final Arq[] L_FRA = {
      a("fra.traineddata", LETRAS + "fra.traineddata", 1130365, "ced037562e8c80c13122dece28dd477d399af80911a28791a66a63ac1e3445ca")
  };
  private static final Arq[] L_ITA = {
      a("ita.traineddata", LETRAS + "ita.traineddata", 2701314, "b8f89e1e785118dac4d51ae042c029a64edb5c3ee42ef73027a6d412748d8827")
  };
  private static final Arq[] L_DEU = {
      a("deu.traineddata", LETRAS + "deu.traineddata", 1525436, "19d219bbb6672c869d20a9636c6816a81eb9a71796cb93ebe0cb1530e2cdb22d")
  };
  static final Idioma[] TODOS = {
    new Idioma("es", "Espanhol", L_SPA, M_ROMANCE), new Idioma("fr", "Francês", L_FRA, M_ROMANCE), new Idioma("it", "Italiano", L_ITA, M_ROMANCE),
    new Idioma("de", "Alemão", L_DEU, M_DEEN), new Idioma("ja", "Japonês", M_MANGA, M_JAEN)
  };
  private static final String[] CASAS = {"huggingface.co", "hf.co", "raw.githubusercontent.com"};

  private final File pasta;
  private final ExecutorService fila = Executors.newSingleThreadExecutor();
  private final Set<String> pedidos = Collections.synchronizedSet(new HashSet<>());

  /** pasta: uma pasta só disto, dentro dos arquivos do app. */
  Pacotes(File pasta) { this.pasta = pasta; pasta.mkdirs(); }

  private static Idioma acha(String id) { for (Idioma i : TODOS) if (i.id.equals(id)) return i; throw new IllegalArgumentException("idioma " + id); }
  // O nome final só existe depois da conferência, então basta o tamanho.
  private boolean tem(Arq q) { return new File(pasta, q.nome).length() == q.tam; }
  boolean instalado(String id) { if (id.equals("en")) return true; for (Arq q : acha(id).arqs) if (!tem(q)) return false; return true; }
  private boolean emUso(Arq q, String menos) { for (Idioma i : TODOS) if (!i.id.equals(menos) && (pedidos.contains(i.id) || instalado(i.id)) && Arrays.asList(i.arqs).contains(q)) return true; return false; }

  List<Estado> lista() {
    List<Estado> l = new ArrayList<>();
    for (Idioma i : TODOS) {
      Estado e = new Estado(); e.id = i.id; e.nome = i.nome; e.instalado = instalado(i.id); e.baixando = pedidos.contains(i.id);
      for (Arq q : i.arqs) { if (!tem(q)) e.falta += q.tam - Math.min(q.tam, parte(q).length()); else if (!emUso(q, i.id)) e.ocupa += q.tam; }
      l.add(e);
    }
    return l;
  }

  /** Baixa o que falta, um idioma por vez. Se a internet cair, a próxima tentativa continua de onde parou. Os avisos chegam fora da linha da tela. */
  void baixa(String id, Progresso p, Fim f) {
    Idioma i = acha(id); if (!pedidos.add(id)) return;
    fila.execute(() -> {
      String erro = null;
      try {
        long total = 0, falta = 0; for (Arq q : i.arqs) { total += q.tam; if (!tem(q)) falta += q.tam - Math.min(q.tam, parte(q).length()); }
        if (pasta.getUsableSpace() < falta + 50_000_000) throw new Aviso("Falta espaço no celular. Libere " + (falta + 50_000_000) / 1_000_000 + " MB e tente de novo.");
        long antes = 0;
        for (Arq q : i.arqs) { if (!tem(q)) traz(id, q, antes, total, p); antes += q.tam; p.anda(antes, total); }
      } catch (Parou e) { erro = ""; }
      catch (Aviso e) { erro = e.getMessage(); }
      catch (Exception e) { erro = pedidos.contains(id) ? "O download parou. Confira a internet e tente de novo: ele continua de onde estava." : ""; }
      pedidos.remove(id); f.fim(erro);
    });
  }
  /** Para o download. O que já veio fica guardado para continuar depois. */
  void cancela(String id) { pedidos.remove(id); }

  /** Apaga o idioma, menos o que outro idioma instalado também usa. */
  void remove(String id) {
    cancela(id);
    for (Arq q : acha(id).arqs) if (!emUso(q, id)) { new File(pasta, q.nome).delete(); parte(q).delete(); }
  }

  /** Para a página do tradutor: o pedido "pacote/NOME" é abre("NOME"). */
  InputStream abre(String nome) throws IOException {
    for (Idioma i : TODOS) for (Arq q : i.arqs) if (q.nome.equals(nome)) return new FileInputStream(new File(pasta, nome));
    throw new FileNotFoundException(nome);
  }

  private static class Parou extends IOException { }
  private static class Aviso extends IOException { Aviso(String m) { super(m); } }
  private File parte(Arq q) { return new File(pasta, q.nome + ".parte"); }
  private static boolean pode(URL u) {
    if (!u.getProtocol().equals("https") || u.getUserInfo() != null || u.getPort() != -1) return false;
    for (String c : CASAS) if (u.getHost().equals(c) || u.getHost().endsWith("." + c)) return true;
    return false;
  }
  private void traz(String id, Arq q, long antes, long total, Progresso p) throws Exception {
    File t = parte(q); if (t.length() > q.tam) t.delete();
    if (t.length() < q.tam) baixaParte(id, q, t, antes, total, p);
    MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[65536];
    try (InputStream in = new FileInputStream(t)) { for (int n; (n = in.read(b)) > 0;) d.update(b, 0, n); }
    StringBuilder h = new StringBuilder(); for (byte x : d.digest()) h.append(String.format("%02x", x));
    if (!h.toString().equals(q.sha)) { t.delete(); throw new Aviso("O arquivo chegou com defeito e foi descartado. Tente de novo."); }
    if (!t.renameTo(new File(pasta, q.nome))) throw new IOException("guardar");
  }
  private void baixaParte(String id, Arq q, File t, long antes, long total, Progresso p) throws IOException {
    URL u = new URL(q.url);
    for (int salto = 0; salto < 6; salto++) {
      if (!pode(u)) throw new IOException("endereço fora da lista");
      HttpURLConnection c = (HttpURLConnection) u.openConnection();
      try {
        long ja = t.length();
        c.setConnectTimeout(15000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(false); c.setRequestProperty("User-Agent", "Zum"); c.setRequestProperty("Accept-Encoding", "identity");
        if (ja > 0) c.setRequestProperty("Range", "bytes=" + ja + "-");
        int r = c.getResponseCode();
        if (r >= 300 && r < 400 && c.getHeaderField("Location") != null) { u = new URL(u, c.getHeaderField("Location")); continue; }
        if (r != 200 && r != 206) throw new IOException("resposta " + r);
        if (r == 200) ja = 0; // o servidor mandou desde o começo
        long avisado = 0; byte[] b = new byte[65536];
        try (InputStream in = c.getInputStream(); OutputStream o = new FileOutputStream(t, ja > 0)) {
          for (int n; (n = in.read(b)) > 0;) {
            if (!pedidos.contains(id)) throw new Parou();
            o.write(b, 0, n); ja += n; if (ja > q.tam) throw new IOException("maior que o esperado");
            if (ja - avisado > 500_000) { avisado = ja; p.anda(antes + ja, total); }
          }
        }
        if (ja != q.tam) throw new IOException("incompleto");
        return;
      } finally { c.disconnect(); }
    }
    throw new IOException("redirecionou demais");
  }
}
