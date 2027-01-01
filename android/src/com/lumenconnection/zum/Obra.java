package com.lumenconnection.zum;

import java.util.List;

/** Um item da estante: quadrinho, livro, PDF ou exemplo. */
class Obra {
  String id, titulo, arq, pasta = "", tipo;
  boolean pdf, rar, epub, meu, exemplo, rtl;
  int n;
  List<String> ordem;
  Series.Edicao ed;

  String parte() { return epub ? "Parte" : "Página"; }
  String resumo() { return tipo + ", " + n + (epub ? n > 1 ? " partes" : " parte" : n > 1 ? " páginas" : " página"); }
}
