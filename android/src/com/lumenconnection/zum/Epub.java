package com.lumenconnection.zum;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Índice de um EPUB: arquivos na ordem de leitura, as partes que a pessoa vê e a imagem de capa. */
class Epub {
  final List<String> ordem = new ArrayList<>();
  List<Partes.Parte> partes; private long[] tam;
  String capa, lingua;

  /** `pronto` são as partes guardadas da outra vez, ou nulo: achar de novo pede ler o livro inteiro. */
  static Epub abre(File f, String pronto) throws Exception {
    try (ZipFile z = Acervo.abreZip(f)) {
      ZipEntry cifra = z.getEntry("META-INF/encryption.xml");
      // fontes embaralhadas são normais; capítulo cifrado é livro com proteção (DRM)
      if (cifra != null && new String(Acervo.le(z, cifra), StandardCharsets.UTF_8).matches("(?is).*URI=\"[^\"]+\\.x?html?\".*")) throw new IOException("protegido");
      String opf = ((Element) todos(xml(z, "META-INF/container.xml"), "rootfile").item(0)).getAttribute("full-path");
      Document d = xml(z, opf); URI base = new URI(null, null, "/" + opf, null);
      Map<String, String> por = new HashMap<>(); Epub e = new Epub(); String idCapa = null, nav = null, ncx = null;
      NodeList ms = todos(d, "meta"); for (int i = 0; i < ms.getLength(); i++) if (((Element) ms.item(i)).getAttribute("name").equals("cover")) idCapa = ((Element) ms.item(i)).getAttribute("content");
      NodeList is = todos(d, "item");
      for (int i = 0; i < is.getLength(); i++) {
        Element x = (Element) is.item(i); String c;
        try { c = base.resolve(x.getAttribute("href").replace(" ", "%20")).getPath().substring(1); } catch (Exception ruim) { continue; }
        por.put(x.getAttribute("id"), c);
        if ((" " + x.getAttribute("properties") + " ").contains(" nav ")) nav = c; if (x.getAttribute("media-type").equals("application/x-dtbncx+xml")) ncx = c;
        if (x.getAttribute("media-type").startsWith("image/") && z.getEntry(c) != null && ((" " + x.getAttribute("properties") + " ").contains(" cover-image ") || (e.capa == null && x.getAttribute("id").equals(idCapa)))) e.capa = c;
      }
      NodeList ls = todos(d, "language"); if (ls.getLength() > 0) e.lingua = ls.item(0).getTextContent().trim();
      NodeList rs = todos(d, "itemref");
      for (int i = 0; i < rs.getLength(); i++) { String c = por.get(((Element) rs.item(i)).getAttribute("idref")); if (c != null && z.getEntry(c) != null) e.ordem.add(c); }
      if (e.ordem.isEmpty()) throw new IOException("sem capitulos");
      e.tam = new long[e.ordem.size()]; for (int i = 0; i < e.tam.length; i++) e.tam[i] = Math.max(1, z.getEntry(e.ordem.get(i)).getSize());
      e.partes = solta(pronto, e.ordem.size());
      if (e.partes == null) { List<Partes.Entrada> s = sumario(z, nav, true); if (s.size() < 2) s = sumario(z, ncx, false); e.partes = Partes.acha(e.ordem, e.tam, s, n -> Acervo.le(z, z.getEntry(n))); }
      return e;
    }
  }
  private static List<Partes.Entrada> sumario(ZipFile z, String n, boolean nav) {
    if (n == null || z.getEntry(n) == null) return new ArrayList<>();
    try {
      URI base = new URI(null, null, "/" + n, null); Document d = xml(z, n);
      Partes.Caminho c = h -> { try { URI u = base.resolve(h.replace(" ", "%20")); return u.getPath() == null || u.getPath().isEmpty() ? null : new String[]{u.getPath().substring(1), u.getFragment() == null ? "" : u.getFragment()}; } catch (IllegalArgumentException ruim) { return null; } };
      return nav ? Partes.nav(d, c) : Partes.ncx(d, c);
    } catch (Exception ruim) { return new ArrayList<>(); } // sumário quebrado não impede a leitura
  }

  // ---- Partes guardadas ----
  String guarda() { StringBuilder s = new StringBuilder("1"); for (Partes.Parte p : partes) s.append('\n').append(p.arq).append('\t').append(p.pos).append('\t').append(p.titulo); return s.toString(); }
  private static List<Partes.Parte> solta(String s, int arqs) {
    if (s == null || !s.startsWith("1\n")) return null; List<Partes.Parte> r = new ArrayList<>();
    try { for (String l : s.substring(2).split("\n")) { String[] v = l.split("\t", 3); int a = Integer.parseInt(v[0]); if (a >= arqs) return null; r.add(new Partes.Parte(v[2], a, Integer.parseInt(v[1]))); } } catch (RuntimeException ruim) { return null; } return r;
  }

  /** Os pedaços de arquivo da parte `i`: {arquivo, do byte, até o byte}. */
  List<int[]> pedacos(int i) {
    Partes.Parte p = partes.get(i), q = i + 1 < partes.size() ? partes.get(i + 1) : null; List<int[]> r = new ArrayList<>(); int fim = q == null ? ordem.size() : q.arq;
    for (int a = p.arq; a < fim; a++) r.add(new int[]{a, a == p.arq ? p.pos : 0, Integer.MAX_VALUE}); if (q != null && q.pos > 0) r.add(new int[]{q.arq, q.arq == p.arq ? p.pos : 0, q.pos}); return r;
  }
  /** Até a 0.1.1 o progresso contava arquivos: {arquivo, fração dele} vira {parte, fração dela}. */
  double[] converte(int arq, double frac) {
    arq = Math.max(0, Math.min(ordem.size() - 1, arq)); double x = frac * tam[arq]; int i = partes.size() - 1; while (i > 0 && (partes.get(i).arq > arq || (partes.get(i).arq == arq && partes.get(i).pos > x))) i--;
    double antes = 0, todo = 0; for (int[] k : pedacos(i)) { double n = Math.min(k[2], tam[k[0]]) - k[1]; if (k[0] < arq) antes += n; else if (k[0] == arq) antes += Math.max(0, x - k[1]); todo += n; } return new double[]{i, todo <= 0 ? 0 : Math.max(0, Math.min(.999, antes / todo))};
  }

  private static NodeList todos(Document d, String n) { return d.getElementsByTagNameNS("*", n); }
  private static Document xml(ZipFile z, String n) throws Exception {
    ZipEntry e = z.getEntry(n);
    if (e == null) throw new IOException("falta " + n);
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setNamespaceAware(true); f.setExpandEntityReferences(false);
    javax.xml.parsers.DocumentBuilder b = f.newDocumentBuilder(); b.setEntityResolver((p, s) -> new org.xml.sax.InputSource(new java.io.StringReader("")));
    return b.parse(new ByteArrayInputStream(Acervo.le(z, e)));
  }
}
