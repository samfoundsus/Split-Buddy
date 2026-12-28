# Split Buddy R8 / ProGuard keep rules

# Keep Room database implementations, entities, and migrations intact
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * extends androidx.room.migration.Migration { *; }
-dontwarn androidx.room.paging.**

# Keep ZXing QR generation classes
-keep class com.google.zxing.qrcode.QRCodeWriter { *; }
-keep class com.google.zxing.BarcodeFormat { *; }
-keep class com.google.zxing.EncodeHintType { *; }
-keep class com.google.zxing.common.BitMatrix { *; }

# Keep Coil runtime reflection intact (harmless if already covered by consumer rules)
-dontwarn coil.**
-dontwarn okio.**
-dontwarn okhttp3.**

# Keep AndroidX / Kotlin safe against benign optional warnings
-dontwarn java.lang.instrument.**
-dontwarn sun.misc.Unsafe
-dontwarn org.jetbrains.annotations.**
