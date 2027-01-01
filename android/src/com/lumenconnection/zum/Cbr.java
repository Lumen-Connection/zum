package com.lumenconnection.zum;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Leitura de CBR (RAR) pelo UnRAR. */
class Cbr {
  static { System.loadLibrary("zum"); }
  private static native String[] nomes(byte[] caminho);
  private static native int tira(byte[] caminho, byte[] pasta, boolean[] quais);
  private static byte[] b(File f) { return f.getPath().getBytes(StandardCharsets.UTF_8); }

  static String[] nomes(File f) throws IOException {
    String[] n = nomes(b(f));
    if (n == null) throw new IOException("CBR ilegivel: " + f.getName());
    return n;
  }
  static void tira(File f, File pasta, boolean[] quais) throws IOException {
    int n = tira(b(f), b(pasta), quais);
    if (n < 0) throw new IOException("sem espaco");
  }
}
