package com.lumenconnection.zum;

import android.app.AutomaticZenRule;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.Condition;
import android.service.notification.ZenPolicy;

/**
 * Avisos quietos durante a leitura. "Só o essencial" e "Silêncio total" são regras de Não perturbe só do Zum:
 * o Não perturbe da própria pessoa não é tocado, e desligar a regra devolve tudo.
 */
class Silencio {
  static final int NADA = 0, ESSENCIAL = 1, TOTAL = 3; // o 2 era "Eu escolho", que saiu na 0.1.2
  private static final Uri LENDO = Uri.parse("zum://lendo");
  private final Context c;
  private final NotificationManager nm;
  private final SharedPreferences p;

  Silencio(Context c) { this.c = c; nm = c.getSystemService(NotificationManager.class); p = c.getSharedPreferences("silencio", 0); }

  void guarda(int modo) { p.edit().putInt("modo", modo).remove("apps").remove("ligacoes").apply(); }

  boolean pode(int modo) { return modo == NADA || nm.isNotificationPolicyAccessGranted(); }
  Intent pedido() { return new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS); }

  void liga() {
    int modo = p.getInt("modo", ESSENCIAL);
    desliga();
    if (modo == NADA || !pode(modo)) return;
    try {
      if (Build.VERSION.SDK_INT >= 29) { String id = regra(modo); if (id != null) nm.setAutomaticZenRuleState(id, new Condition(LENDO, "Lendo", Condition.STATE_TRUE)); return; }
      int antes = nm.getCurrentInterruptionFilter(), novo = modo == TOTAL ? NotificationManager.INTERRUPTION_FILTER_NONE : NotificationManager.INTERRUPTION_FILTER_PRIORITY;
      if (antes != NotificationManager.INTERRUPTION_FILTER_ALL && modo == ESSENCIAL) return; // a pessoa já está em Não perturbe
      p.edit().putInt("antes", antes).putInt("posto", novo).commit(); nm.setInterruptionFilter(novo);
    } catch (RuntimeException e) { android.util.Log.w("Zum", "silencio", e); }
  }

  /** Também roda ao abrir o app: se ele caiu no meio da leitura, o celular não pode ficar mudo. */
  void desliga() {
    if (!nm.isNotificationPolicyAccessGranted()) return;
    try {
      if (Build.VERSION.SDK_INT >= 29) { for (int m : new int[]{ESSENCIAL, TOTAL}) { String id = p.getString("regra" + m, null); if (id != null && nm.getAutomaticZenRule(id) != null) nm.setAutomaticZenRuleState(id, new Condition(LENDO, "Parado", Condition.STATE_FALSE)); } return; }
      int posto = p.getInt("posto", 0);
      if (posto != 0 && nm.getCurrentInterruptionFilter() == posto) nm.setInterruptionFilter(p.getInt("antes", NotificationManager.INTERRUPTION_FILTER_ALL));
      p.edit().remove("posto").commit();
    } catch (RuntimeException e) { android.util.Log.w("Zum", "silencio", e); }
  }

  @android.annotation.TargetApi(29)
  private String regra(int modo) {
    String k = "regra" + modo, id = p.getString(k, null);
    if (id != null && nm.getAutomaticZenRule(id) != null) return id;
    ZenPolicy.Builder z = new ZenPolicy.Builder().disallowAllSounds().allowMedia(true).showPeeking(false).showFullScreenIntent(modo != TOTAL);
    if (modo == ESSENCIAL) {
      z.allowCalls(ZenPolicy.PEOPLE_TYPE_ANYONE).allowRepeatCallers(true).allowMessages(ZenPolicy.PEOPLE_TYPE_ANYONE).allowAlarms(true).allowReminders(true).allowEvents(true);
      if (Build.VERSION.SDK_INT >= 30) z.allowConversations(ZenPolicy.CONVERSATION_SENDERS_ANYONE);
    }
    AutomaticZenRule r = new AutomaticZenRule(modo == TOTAL ? "Zum: silêncio total" : "Zum: só o essencial", null, new ComponentName(c, Tela.class), LENDO, z.build(), NotificationManager.INTERRUPTION_FILTER_PRIORITY, true);
    id = nm.addAutomaticZenRule(r); p.edit().putString(k, id).commit(); return id;
  }
}
