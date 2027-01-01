package com.lumenconnection.zum;

import android.app.AutomaticZenRule;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.Condition;
import android.service.notification.ZenPolicy;
import java.util.*;

/**
 * Avisos quietos durante a leitura. "Só o essencial" e "Silêncio total" são regras de Não perturbe só do Zum:
 * o Não perturbe da própria pessoa não é tocado, e desligar a regra devolve tudo. "Eu escolho" usa a classe Avisos.
 */
class Silencio {
  static final int NADA = 0, ESSENCIAL = 1, ESCOLHA = 2, TOTAL = 3;
  private static final Uri LENDO = Uri.parse("zum://lendo");
  // Conversa com pessoas nunca entra na sugestão de apps para calar.
  private static final Set<String> CONVERSA = new HashSet<>(Arrays.asList("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms", "com.facebook.orca", "com.google.android.apps.messaging", "com.google.android.gm", "com.discord"));
  private static final String[] DISTRAI = {"instagram", "facebook.katana", "twitter", "tiktok", "musically", "pinterest", "snapchat", "reddit", "linkedin", "youtube", "netflix", "twitch", "shopee", "mercadolibre", "alibaba", "amazon.mShop", "com.shein", "temu", "magazineluiza", "ifood", "rappi", "kwai"};
  private final Context c;
  private final NotificationManager nm;
  private final SharedPreferences p;

  Silencio(Context c) { this.c = c; nm = c.getSystemService(NotificationManager.class); p = c.getSharedPreferences("silencio", 0); }

  void guarda(int modo, Set<String> apps, boolean ligacoes) { p.edit().putInt("modo", modo).putStringSet("apps", apps).putBoolean("ligacoes", ligacoes).apply(); }

  boolean pode(int modo) {
    if (modo == NADA) return true;
    if (modo != ESCOLHA) return nm.isNotificationPolicyAccessGranted();
    String l = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
    return l != null && l.contains(new ComponentName(c, Avisos.class).flattenToString());
  }
  Intent pedido(int modo) { return new Intent(modo == ESCOLHA ? Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS : Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS); }

  void liga() {
    int modo = p.getInt("modo", ESSENCIAL);
    desliga();
    if (modo == NADA || !pode(modo)) return;
    if (modo == ESCOLHA) { Avisos.cala(p.getStringSet("apps", Collections.emptySet()), p.getBoolean("ligacoes", false)); return; }
    try {
      if (Build.VERSION.SDK_INT >= 29) { String id = regra(modo); if (id != null) nm.setAutomaticZenRuleState(id, new Condition(LENDO, "Lendo", Condition.STATE_TRUE)); return; }
      int antes = nm.getCurrentInterruptionFilter(), novo = modo == TOTAL ? NotificationManager.INTERRUPTION_FILTER_NONE : NotificationManager.INTERRUPTION_FILTER_PRIORITY;
      if (antes != NotificationManager.INTERRUPTION_FILTER_ALL && modo == ESSENCIAL) return; // a pessoa já está em Não perturbe
      p.edit().putInt("antes", antes).putInt("posto", novo).commit(); nm.setInterruptionFilter(novo);
    } catch (RuntimeException e) { android.util.Log.w("Zum", "silencio", e); }
  }

  /** Também roda ao abrir o app: se ele caiu no meio da leitura, o celular não pode ficar mudo. */
  void desliga() {
    Avisos.cala(Collections.emptySet(), false);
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

  static class App { String pacote, nome; boolean distrai; ApplicationInfo info; }
  /** Apps que a pessoa abre, para a lista. Demora: rode fora da tela. */
  List<App> apps() {
    List<App> o = new ArrayList<>(); PackageManager pm = c.getPackageManager(); Set<String> ja = new HashSet<>(); ja.add(c.getPackageName());
    for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
      ApplicationInfo a = r.activityInfo.applicationInfo; if (!ja.add(a.packageName)) continue;
      App x = new App(); x.pacote = a.packageName; x.nome = String.valueOf(a.loadLabel(pm)); x.distrai = distrai(a); x.info = a; o.add(x);
    }
    java.text.Collator ordem = java.text.Collator.getInstance(new Locale("pt", "BR")); o.sort((a, b) -> ordem.compare(a.nome, b.nome)); return o;
  }
  private static boolean distrai(ApplicationInfo a) {
    if (CONVERSA.contains(a.packageName)) return false;
    if (a.category == ApplicationInfo.CATEGORY_GAME || a.category == ApplicationInfo.CATEGORY_SOCIAL || a.category == ApplicationInfo.CATEGORY_NEWS || a.category == ApplicationInfo.CATEGORY_VIDEO) return true;
    for (String d : DISTRAI) if (a.packageName.contains(d)) return true;
    return false;
  }
}
