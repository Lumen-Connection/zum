package com.lumenconnection.zum;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/**
 * O ícone do app na tela inicial. Cada um é um "apelido" da mesma tela no manifesto, e só um fica ligado.
 * O de fábrica se chama Principal porque era o nome da tela até a 0.8: assim o atalho de quem já usa não some ao atualizar.
 */
class Icones {
  static final String[][] LISTA = {{"contafios", "Conta-fios", "Principal"}, {"papel", "Papel", "IconePapel"}, {"ciano", "Ciano", "IconeCiano"}, {"magenta", "Magenta", "IconeMagenta"}, {"amarelo", "Amarelo", "IconeAmarelo"}, {"banca", "Banca", "IconeBanca"}, {"manga", "Mangá", "IconeManga"}, {"noite", "Noite", "IconeNoite"}};
  static final int[] DESENHO = {R.mipmap.ic_contafios, R.mipmap.ic_papel, R.mipmap.ic_ciano, R.mipmap.ic_magenta, R.mipmap.ic_amarelo, R.mipmap.ic_banca, R.mipmap.ic_manga, R.mipmap.ic_noite};
  private static ComponentName nome(Context c, int i) { return new ComponentName(c, "com.lumenconnection.zum." + LISTA[i][2]); }

  /** O escolhido, mesmo que ainda não esteja aplicado. */
  static int atual(Context c) { String id = c.getSharedPreferences("icone", 0).getString("id", LISTA[0][0]); for (int i = 0; i < LISTA.length; i++) if (LISTA[i][0].equals(id)) return i; return 0; }
  static void escolhe(Context c, int i) { c.getSharedPreferences("icone", 0).edit().putString("id", LISTA[i][0]).apply(); }
  /**
   * Chame quando a pessoa sai do app: desligar o ícone por onde o app foi aberto faz o Android fechar a tela dele.
   * Liga o novo antes de desligar o antigo, para o app nunca ficar sem ícone.
   */
  static void aplica(Context c) {
    PackageManager p = c.getPackageManager(); int novo = atual(c); poe(c, p, novo, true); for (int i = 0; i < LISTA.length; i++) if (i != novo) poe(c, p, i, false);
  }
  private static void poe(Context c, PackageManager p, int i, boolean on) {
    int e = p.getComponentEnabledSetting(nome(c, i)); boolean ja = e == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ? i == 0 : e == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    if (ja != on) p.setComponentEnabledSetting(nome(c, i), on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
  }
}
