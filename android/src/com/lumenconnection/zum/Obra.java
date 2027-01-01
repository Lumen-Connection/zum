package com.lumenconnection.zum;

import java.util.List;

/** Um item da estante: quadrinho, livro, PDF ou exemplo. */
class Obra {
  String id, titulo, arq, pasta = "", tipo;
  boolean pdf, rar, epub, meu, exemplo, rtl;
  /** Está no diário, mas o arquivo não está mais no celular. */
  boolean sumiu;
  int n;
  Epub livro;
  Series.Edicao ed;

  /** Como a pessoa chama o lugar `i`: "Ato 3", "parte 3" ou "página 3". */
  String lugar(int i) { String s = livro == null || i >= livro.partes.size() ? "" : livro.partes.get(i).titulo; return s.isEmpty() ? parte().toLowerCase(java.util.Locale.ROOT) + " " + (i + 1) : s; }
  boolean temNomes() { return livro != null && !livro.partes.get(0).titulo.isEmpty(); }
  String parte() { return epub ? "Parte" : "Página"; }
  String resumo() { return tipo + ", " + n + (epub ? n > 1 ? " partes" : " parte" : n > 1 ? " páginas" : " página"); }
}
