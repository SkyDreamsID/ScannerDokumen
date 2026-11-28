package com.rifki.scannerdokumen;

/**
 * JNI bridge ke library Rust (`libscanner.so`).
 * Ditulis dalam Java supaya nama method JNI (Java_com_rifki_scannerdokumen_NativeScanner_*)
 * benar-benar deterministik.
 */
public final class NativeScanner {
    static {
        System.loadLibrary("scanner");
    }

    private NativeScanner() {
    }

    /** Deteksi 4 sudut dokumen. Hasil: 8 float normal (x0,y0, x1,y1, x2,y2, x3,y3). */
    public static native float[] detectDocument(byte[] jpeg);

    /** Warp + enhancement. mode: 0 warna, 1 abu, 2 kontras, 3 biner, 4 tajam. */
    public static native byte[] enhanceDocument(byte[] jpeg, float[] corners, int mode, int quality);

    /** Susun PDF dari beberapa halaman beserta layer teks OCR-nya. */
    public static native byte[] buildPdf(byte[][] pages, String[][] textLayers);
}
