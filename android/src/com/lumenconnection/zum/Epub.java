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

/** Índice de um EPUB: capítulos na ordem de leitura e a imagem de capa. */
class Epub {
  final List<String> ordem = new ArrayList<>();
  String capa, lingua;

  static Epub abre(File f) throws Exception {
    try (ZipFile z = Acervo.abreZip(f)) {
      ZipEntry cifra = z.getEntry("META-INF/encryption.xml");
      // fontes embaralhadas são normais; capítulo cifrado é livro com proteção (DRM)
      if (cifra != null && new String(Acervo.le(z, cifra), StandardCharsets.UTF_8).matches("(?is).*URI=\"[^\"]+\\.x?html?\".*")) throw new IOException("protegido");
      String opf = ((Element) todos(xml(z, "META-INF/container.xml"), "rootfile").item(0)).getAttribute("full-path");
      Document d = xml(z, opf); URI base = new URI(null, null, "/" + opf, null);
      Map<String, String> por = new HashMap<>(); Epub e = new Epub(); String idCapa = null;
      NodeList ms = todos(d, "meta"); for (int i = 0; i < ms.getLength(); i++) if (((Element) ms.item(i)).getAttribute("name").equals("cover")) idCapa = ((Element) ms.item(i)).getAttribute("content");
      NodeList is = todos(d, "item");
      for (int i = 0; i < is.getLength(); i++) {
        Element x = (Element) is.item(i); String c;
        try { c = base.resolve(x.getAttribute("href").replace(" ", "%20")).getPath().substring(1); } catch (Exception ruim) { continue; }
        por.put(x.getAttribute("id"), c);
        if (x.getAttribute("media-type").startsWith("image/") && z.getEntry(c) != null && ((" " + x.getAttribute("properties") + " ").contains(" cover-image ") || (e.capa == null && x.getAttribute("id").equals(idCapa)))) e.capa = c;
      }
      NodeList ls = todos(d, "language"); if (ls.getLength() > 0) e.lingua = ls.item(0).getTextContent().trim();
      NodeList rs = todos(d, "itemref");
      for (int i = 0; i < rs.getLength(); i++) { String c = por.get(((Element) rs.item(i)).getAttribute("idref")); if (c != null && z.getEntry(c) != null) e.ordem.add(c); }
      if (e.ordem.isEmpty()) throw new IOException("sem capitulos");
      return e;
    }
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
