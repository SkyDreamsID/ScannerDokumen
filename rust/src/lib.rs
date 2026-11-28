//! JNI bridge untuk aplikasi Scanner Dokumen.
//! Fungsi di sini dipanggil dari `NativeScanner` (Java) yang dipakai Kotlin.

mod geometry;
mod imageproc;
mod pdf;

use jni::objects::{JByteArray, JClass, JFloatArray, JObjectArray, JString};
use jni::sys::{jint, jsize};
use jni::JNIEnv;

fn throw(env: &mut JNIEnv, message: &str) {
    // Kalau JNI sudah melemparkan exception (misal AIOOBE), jangan timpa dengan ThrowNew.
    if env.exception_check().unwrap_or(false) {
        return;
    }
    let _ = env.throw_new("java/lang/RuntimeException", message);
}

macro_rules! jni_try {
    ($env:expr, $expr:expr) => {
        match $expr {
            Ok(value) => value,
            Err(err) => {
                throw(&mut $env, &format!("{:?}", err));
                return std::ptr::null_mut();
            }
        }
    };
}

fn write_bytes<'local>(
    env: &mut JNIEnv<'local>,
    data: &[u8],
) -> Result<jni::sys::jbyteArray, jni::errors::Error> {
    let array = env.new_byte_array(data.len() as jsize)?;
    let signed: Vec<i8> = data.iter().map(|&b| b as i8).collect();
    env.set_byte_array_region(&array, 0, &signed)?;
    Ok(array.into_raw())
}

/// Deteksi 4 sudut dokumen dari JPEG. Hasil: 8 float (x0,y0,x1,y1,x2,y2,x3,y3) normal 0..1.
#[no_mangle]
pub extern "C" fn Java_com_rifki_scannerdokumen_NativeScanner_detectDocument<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    data: JByteArray<'local>,
) -> jni::sys::jfloatArray {
    let bytes = jni_try!(env, env.convert_byte_array(&data));
    let quad = jni_try!(env, imageproc::detect_quad(&bytes));
    let values = quad.to_normalized();

    let array = jni_try!(env, env.new_float_array(8));
    jni_try!(env, env.set_float_array_region(&array, 0, &values));
    array.into_raw()
}

/// Warp perspektif + enhancement. mode: 0 warna, 1 gray, 2 contrast, 3 binarized, 4 warna tajam.
#[no_mangle]
pub extern "C" fn Java_com_rifki_scannerdokumen_NativeScanner_enhanceDocument<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    data: JByteArray<'local>,
    corners: JFloatArray<'local>,
    mode: jint,
    quality: jint,
) -> jni::sys::jbyteArray {
    let bytes = jni_try!(env, env.convert_byte_array(&data));
    let mut raw = [0f32; 8];
    jni_try!(env, env.get_float_array_region(&corners, 0, &mut raw));
    let quad = geometry::Quad::from_normalized(&raw);
    let quality = quality.clamp(40, 98) as u8;

    let result = jni_try!(env, imageproc::enhance(&bytes, &quad, mode as i32, quality));
    jni_try!(env, write_bytes(&mut env, &result))
}

/// Susun PDF dari beberapa JPEG. `text_layers` berisi baris OCR per halaman.
#[no_mangle]
pub extern "C" fn Java_com_rifki_scannerdokumen_NativeScanner_buildPdf<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    pages: JObjectArray<'local>,
    text_layers: JObjectArray<'local>,
) -> jni::sys::jbyteArray {
    let page_count = jni_try!(env, env.get_array_length(&pages));
    let layer_count = jni_try!(env, env.get_array_length(&text_layers));
    let mut images: Vec<Vec<u8>> = Vec::with_capacity(page_count as usize);
    let mut layers: Vec<Vec<String>> = Vec::with_capacity(page_count as usize);

    for i in 0..page_count {
        let page_obj = jni_try!(env, env.get_object_array_element(&pages, i));
        let page_bytes: JByteArray = page_obj.into();
        images.push(jni_try!(env, env.convert_byte_array(&page_bytes)));
        // Hapus referensi lokal supaya tidak menumpuk saat banyak halaman.
        let _ = env.delete_local_ref(page_bytes);

        if i >= layer_count {
            layers.push(Vec::new());
            continue;
        }

        let layer_obj = jni_try!(env, env.get_object_array_element(&text_layers, i));
        let layer_array: JObjectArray = layer_obj.into();
        let line_count = jni_try!(env, env.get_array_length(&layer_array));
        let mut lines = Vec::with_capacity(line_count as usize);
        for j in 0..line_count {
            let line_obj = jni_try!(env, env.get_object_array_element(&layer_array, j));
            let line_str: JString = line_obj.into();
            let java_str = jni_try!(env, env.get_string(&line_str));
            lines.push(String::from(java_str));
            let _ = env.delete_local_ref(line_str);
        }
        layers.push(lines);
        let _ = env.delete_local_ref(layer_array);
    }

    let result = jni_try!(env, pdf::build_pdf(&images, &layers));
    jni_try!(env, write_bytes(&mut env, &result))
}
