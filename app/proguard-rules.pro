# Aturan ProGuard/R8 untuk Scanner Dokumen.
# Native method tidak boleh di-obfuscate karena dipanggil dari libscanner.so.
-keepclasseswithmembernames class * {
    native <methods>;
}

-keep class com.rifki.scannerdokumen.NativeScanner { *; }
