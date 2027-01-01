package com.lumenconnection.zum;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Deixa o instalador do Android ler a versão nova baixada, e nenhum outro arquivo. Só entra quem recebeu o endereço do Zum. */
public class Entrega extends ContentProvider {
  static final Uri APK = Uri.parse("content://com.lumenconnection.zum.entrega/Zum.apk");
  static File arquivo(android.content.Context c) { return new File(new File(c.getFilesDir(), "versao"), "Zum.apk"); }
  @Override public boolean onCreate() { return true; }
  @Override public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException { if (!APK.equals(u) || !"r".equals(modo)) throw new FileNotFoundException(); return ParcelFileDescriptor.open(arquivo(getContext()), ParcelFileDescriptor.MODE_READ_ONLY); }
  @Override public String getType(Uri u) { return "application/vnd.android.package-archive"; }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}); if (APK.equals(u)) c.addRow(new Object[]{"Zum.apk", arquivo(getContext()).length()}); return c; }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
