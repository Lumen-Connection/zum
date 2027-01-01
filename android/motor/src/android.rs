//! Ponte com o app: `Motor.java` chama as funções daqui.
use crate::{capitulo, texto, Caixa, Pagina};
use jni_sys::{jboolean, jbyteArray, jclass, jfloat, jfloatArray, jint, jobject, jstring, JNIEnv};
use std::ptr::null_mut;

#[repr(C)]
#[derive(Default)]
struct Info {
    w: u32,
    h: u32,
    passo: u32,
    formato: i32,
    marcas: u32,
}

#[link(name = "jnigraphics")]
extern "C" {
    fn AndroidBitmap_getInfo(env: *mut JNIEnv, b: jobject, i: *mut Info) -> i32;
    fn AndroidBitmap_lockPixels(env: *mut JNIEnv, b: jobject, p: *mut *mut u8) -> i32;
    fn AndroidBitmap_unlockPixels(env: *mut JNIEnv, b: jobject) -> i32;
}

/// Empresta os pixels do Bitmap enquanto `f` roda. Só aceita RGBA de 8 bits.
unsafe fn com_pixels<R>(env: *mut JNIEnv, b: jobject, f: impl FnOnce(Pagina) -> R) -> Option<R> {
    let (mut i, mut p) = (Info::default(), null_mut());
    if AndroidBitmap_getInfo(env, b, &mut i) != 0 || i.formato != 1 || i.w == 0 || i.h == 0 || AndroidBitmap_lockPixels(env, b, &mut p) != 0 {
        return None;
    }
    // SAFETY: o Android garante `passo * h` bytes válidos até unlockPixels.
    let px = std::slice::from_raw_parts(p, i.passo as usize * i.h as usize);
    let r = f(Pagina { px, w: i.w as usize, h: i.h as usize, passo: i.passo as usize });
    AndroidBitmap_unlockPixels(env, b);
    Some(r)
}

/// x, y, largura e altura de cada quadro, em sequência.
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_quadros(env: *mut JNIEnv, _: jclass, b: jobject) -> jfloatArray {
    let Some(qs) = com_pixels(env, b, crate::quadros) else { return null_mut() };
    devolve(env, &soltos(&qs))
}

/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_divide(env: *mut JNIEnv, _: jclass, b: jobject) -> jfloatArray {
    let Some(qs) = com_pixels(env, b, crate::divide) else { return null_mut() };
    devolve(env, &soltos(&qs))
}

fn soltos(qs: &[Caixa]) -> Vec<f32> {
    qs.iter().flat_map(|q| [q.x, q.y, q.w, q.h]).collect()
}
unsafe fn devolve(env: *mut JNIEnv, v: &[f32]) -> jfloatArray {
    let a = ((**env).NewFloatArray.unwrap())(env, v.len() as i32);
    if !a.is_null() {
        ((**env).SetFloatArrayRegion.unwrap())(env, a, 0, v.len() as i32, v.as_ptr());
    }
    a
}

/// Os mesmos quadros, na ordem de leitura.
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_ordem(env: *mut JNIEnv, _: jclass, q: jfloatArray, manga: jboolean, w: jfloat, h: jfloat) -> jfloatArray {
    let n = ((**env).GetArrayLength.unwrap())(env, q);
    let mut v = vec![0f32; n as usize];
    ((**env).GetFloatArrayRegion.unwrap())(env, q, 0, n, v.as_mut_ptr());
    let qs: Vec<_> = v.as_chunks::<4>().0.iter().map(|&[x, y, w, h]| Caixa { x, y, w, h }).collect();
    devolve(env, &soltos(&crate::ordena(&qs, manga != 0, w, h)))
}

/// Inclinação da página escaneada, em graus.
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_angulo(env: *mut JNIEnv, _: jclass, b: jobject) -> jfloat {
    com_pixels(env, b, texto::angulo).unwrap_or(0.)
}

/// Palavras e parágrafos da página (ver `texto::em_numeros`).
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_texto(env: *mut JNIEnv, _: jclass, b: jobject) -> jfloatArray {
    let Some(a) = com_pixels(env, b, texto::analisa) else { return null_mut() };
    devolve(env, &texto::em_numeros(&a))
}

/// Preenche `sai` (um byte por pixel, do mesmo tamanho) só com a tinta da página.
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_mascara(env: *mut JNIEnv, _: jclass, b: jobject, papel: jint, sai: jobject) -> jboolean {
    let (mut i, mut p) = (Info::default(), null_mut());
    if AndroidBitmap_getInfo(env, sai, &mut i) != 0 || i.formato != 8 || AndroidBitmap_lockPixels(env, sai, &mut p) != 0 {
        return 0;
    }
    // SAFETY: o Android garante `passo * h` bytes válidos até unlockPixels.
    let o = std::slice::from_raw_parts_mut(p, i.passo as usize * i.h as usize);
    let ok = com_pixels(env, b, |g| {
        let cabe = g.w == i.w as usize && g.h == i.h as usize;
        if cabe {
            texto::mascara(g, papel.clamp(0, 255) as u8, o, i.passo as usize);
        }
        cabe
    });
    AndroidBitmap_unlockPixels(env, sai);
    (ok == Some(true)) as jboolean
}

/// Capítulo de EPUB em texto com marcas (ver `capitulo::em_texto`).
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_capitulo(env: *mut JNIEnv, _: jclass, b: jbyteArray) -> jstring {
    let n = ((**env).GetArrayLength.unwrap())(env, b);
    let mut v = vec![0u8; n as usize];
    ((**env).GetByteArrayRegion.unwrap())(env, b, 0, n, v.as_mut_ptr().cast());
    let t = capitulo::em_texto(&capitulo::capitulo(&v));
    ((**env).NewString.unwrap())(env, t.as_ptr(), t.len() as i32)
}

/// Seis números de 32 bits (x, y, largura e altura na página; largura e altura do recorte) e os pixels RGBA.
///
/// # Safety
/// Chamada só pela JVM.
#[no_mangle]
pub unsafe extern "system" fn Java_com_lumenconnection_zum_Motor_balao(env: *mut JNIEnv, _: jclass, b: jobject, x: jfloat, y: jfloat) -> jbyteArray {
    let Some(Some(r)) = com_pixels(env, b, |p| crate::balao(p, x, y)) else { return null_mut() };
    let c = r.caixa;
    let mut v: Vec<u8> = [c.x, c.y, c.w, c.h, r.w as f32, r.h as f32].iter().flat_map(|f| f.to_le_bytes()).collect();
    v.extend_from_slice(&r.px);
    let a = ((**env).NewByteArray.unwrap())(env, v.len() as i32);
    if !a.is_null() {
        ((**env).SetByteArrayRegion.unwrap())(env, a, 0, v.len() as i32, v.as_ptr().cast());
    }
    a
}
