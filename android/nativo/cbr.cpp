// Ponte entre o app e o UnRAR (android/unrar, licença em android/unrar/license.txt).
// Só lê o CBR; as imagens saem com número no lugar do nome, para um nome malicioso não escolher onde gravar.
#include <jni.h>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>
#ifndef _UNIX
#define _UNIX
#endif
#include "dll.hpp"

struct Saida { FILE *f = nullptr; long long n = 0; bool disco = false; };
static const long long MAX_IMG = 80000000LL;

static int CALLBACK volta(UINT msg, LPARAM dado, LPARAM p1, LPARAM p2) {
  Saida *s = (Saida *)dado;
  if (msg == UCM_PROCESSDATA) {
    if (!s->f) return 1; // arquivo pulado dentro de um CBR sólido
    s->n += p2;
    if (s->n > MAX_IMG) return -1;
    if (fwrite((void *)p1, 1, p2, s->f) != (size_t)p2) { s->disco = true; return -1; }
    return 1;
  }
  if (msg == UCM_LARGEDICT) return 0;
  return -1; // senha ou outro volume: não dá
}
static std::string texto(JNIEnv *e, jbyteArray a) { std::string s(e->GetArrayLength(a), 0); e->GetByteArrayRegion(a, 0, s.size(), (jbyte *)&s[0]); return s; }
static HANDLE abre(std::string &c, int modo, Saida *s, unsigned *flags) {
  RAROpenArchiveDataEx d; memset(&d, 0, sizeof d);
  d.ArcName = &c[0]; d.OpenMode = modo; d.Callback = volta; d.UserData = (LPARAM)s;
  HANDLE h = RAROpenArchiveEx(&d);
  if (h && d.OpenResult) { RARCloseArchive(h); h = nullptr; }
  *flags = d.Flags; return h;
}

// Nomes na ordem do arquivo; pastas viram texto vazio. null: estragado, com senha ou dividido em volumes.
extern "C" JNIEXPORT jobjectArray JNICALL Java_com_lumenconnection_zum_Cbr_nomes(JNIEnv *e, jclass, jbyteArray caminho) {
  std::string c = texto(e, caminho); Saida s; unsigned fl;
  HANDLE h = abre(c, RAR_OM_LIST, &s, &fl);
  if (!h) return nullptr;
  std::vector<std::u16string> v; bool ok = !(fl & (ROADF_VOLUME | ROADF_ENCHEADERS));
  std::vector<RARHeaderDataEx> cab(1); // grande demais para a pilha
  while (ok) {
    memset(&cab[0], 0, sizeof cab[0]);
    int r = RARReadHeaderEx(h, &cab[0]);
    if (r) { ok = r == ERAR_END_ARCHIVE || !v.empty(); break; }
    if (cab[0].Flags & RHDF_ENCRYPTED || v.size() > 20000) { ok = false; break; }
    std::u16string n;
    if (!(cab[0].Flags & RHDF_DIRECTORY)) for (wchar_t *w = cab[0].FileNameW; *w; w++) { unsigned x = *w; if (x < 0x10000) n += (char16_t)x; else { x -= 0x10000; n += (char16_t)(0xD800 + (x >> 10)); n += (char16_t)(0xDC00 + (x & 1023)); } }
    v.push_back(n);
    if (RARProcessFileW(h, RAR_SKIP, nullptr, nullptr)) break; // cortado no meio: vale o que veio antes
  }
  RARCloseArchive(h);
  if (!ok) return nullptr;
  jobjectArray o = e->NewObjectArray(v.size(), e->FindClass("java/lang/String"), nullptr);
  for (size_t i = 0; o && i < v.size(); i++) { jstring t = e->NewString((const jchar *)v[i].data(), v[i].size()); e->SetObjectArrayElement(o, i, t); e->DeleteLocalRef(t); }
  return o;
}

// Grava pasta/<i> para cada quais[i]. Devolve quantas saíram inteiras, ou -1 se faltou espaço.
extern "C" JNIEXPORT jint JNICALL Java_com_lumenconnection_zum_Cbr_tira(JNIEnv *e, jclass, jbyteArray caminho, jbyteArray pasta, jbooleanArray quais) {
  std::string c = texto(e, caminho), p = texto(e, pasta); Saida s; unsigned fl;
  std::vector<jboolean> q(e->GetArrayLength(quais)); e->GetBooleanArrayRegion(quais, 0, q.size(), q.data());
  size_t ultimo = 0; for (size_t i = 0; i < q.size(); i++) if (q[i]) ultimo = i;
  HANDLE h = abre(c, RAR_OM_EXTRACT, &s, &fl);
  if (!h) return 0;
  std::vector<RARHeaderDataEx> cab(1); int feitas = 0;
  for (size_t i = 0; i < q.size() && i <= ultimo && !s.disco; i++) {
    memset(&cab[0], 0, sizeof cab[0]);
    if (RARReadHeaderEx(h, &cab[0])) break;
    std::string alvo = p + "/" + std::to_string(i); s.n = 0;
    if (q[i] && !(s.f = fopen(alvo.c_str(), "wb"))) { s.disco = true; break; }
    int r = RARProcessFileW(h, q[i] ? RAR_TEST : RAR_SKIP, nullptr, nullptr);
    if (s.f) { if (fclose(s.f)) s.disco = true; s.f = nullptr; if (r == 0) feitas++; else if (r != ERAR_BAD_DATA) remove(alvo.c_str()); }
    if (r && r != ERAR_BAD_DATA) break;
  }
  RARCloseArchive(h);
  return s.disco ? -1 : feitas;
}
