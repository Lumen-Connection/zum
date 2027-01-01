package com.lumenconnection.zum;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Identidade de cada arquivo, que guarda progresso, capa e quadros corrigidos. Nasce do nome e do tamanho, mas fica presa ao
 * conteúdo: se o arquivo mudar de nome, a digital é reconhecida e ele continua sendo o mesmo. Cópias iguais também são um só.
 */
class Digitais {
  private static final int PEDACO = 65536;
  private final Function<String, String> le; private final BiConsumer<String, String> guarda; private final Predicate<String> antigo;
  /** antigo: diz se um id já existia antes de haver digitais. Esses não se juntam, para ninguém perder o progresso de um deles. */
  Digitais(Function<String, String> le, BiConsumer<String, String> guarda, Predicate<String> antigo) { this.le = le; this.guarda = guarda; this.antigo = antigo; }

  synchronized String id(File f) throws Exception {
    String nome = resumo("c", (f.getName() + "|" + f.length()).getBytes(StandardCharsets.UTF_8)), ja = le.apply(nome);
    if (ja != null) return ja;
    String d; try { d = digital(f); } catch (IOException e) { return nome; } // não deu para ler agora: tenta na próxima busca
    String dono = le.apply(d), id = dono == null || antigo.test(nome) ? nome : dono;
    if (dono == null) guarda.accept(d, id);
    guarda.accept(nome, id); return id;
  }
  /** Tamanho, começo, meio e fim. No CBZ e no EPUB, o fim é o índice, que tem a soma de conferência de cada página. */
  private static String digital(File f) throws Exception {
    try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
      long n = r.length(); MessageDigest m = MessageDigest.getInstance("SHA-256"); m.update(Long.toString(n).getBytes(StandardCharsets.UTF_8));
      for (long onde : new long[]{0, Math.max(0, n / 2 - PEDACO / 2), Math.max(0, n - PEDACO)}) { byte[] b = new byte[(int) Math.min(PEDACO, n - onde)]; r.seek(onde); r.readFully(b); m.update(b); }
      return texto("d", m.digest(), 16);
    }
  }
  private static String resumo(String letra, byte[] b) throws Exception { return texto(letra, MessageDigest.getInstance("SHA-256").digest(b), 8); }
  private static String texto(String letra, byte[] h, int n) { StringBuilder o = new StringBuilder(letra); for (int i = 0; i < n; i++) o.append(String.format("%02x", h[i])); return o.toString(); }
}
