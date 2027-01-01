package com.lumenconnection.zum;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Modo "Eu escolho": durante a leitura, adia os avisos dos apps marcados. Só olha de qual app o aviso veio;
 * título e texto nunca são lidos nem guardados. O Android devolve cada aviso sozinho quando o prazo acaba.
 */
public class Avisos extends NotificationListenerService {
  private static final long PRAZO = 5 * 60 * 1000;
  private static volatile Set<String> quais = Collections.emptySet();
  private static volatile boolean ligacoes;
  private static volatile Avisos eu;

  static void cala(Set<String> apps, boolean lig) { quais = new HashSet<>(apps); ligacoes = lig; Avisos a = eu; if (a != null) a.toque(); }
  private void toque() { try { requestListenerHints(ligacoes ? HINT_HOST_DISABLE_CALL_EFFECTS : 0); } catch (RuntimeException e) { android.util.Log.w("Zum", "toque", e); } }

  @Override public void onListenerConnected() { eu = this; toque(); }
  @Override public void onListenerDisconnected() { eu = null; }
  @Override public void onNotificationPosted(StatusBarNotification s) {
    if (quais.contains(s.getPackageName()) && s.isClearable()) snoozeNotification(s.getKey(), PRAZO);
  }
}
