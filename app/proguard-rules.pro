# Split Buddy R8 / ProGuard rules (applied to release builds only)

# Optimize bytecode structure and shrink class names
-repackageclasses ''
-allowaccessmodification

# Strip verbose, debug, and info logging from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Room 2.7 ships consumer rules for RoomDatabase; keep only the generated database constructor
# so reflective instantiation via Room.databaseBuilder() stays safe under R8 full mode.
-keep class com.samfoundsus.splitbuddy.data.SplitBuddyDatabase_Impl {
    <init>();
}
-dontwarn androidx.room.paging.**

# Coil ships its own consumer ProGuard rules; suppress benign optional warnings
-dontwarn coil.**
-dontwarn okio.**
-dontwarn okhttp3.**

# ZXing QRCodeWriter, BarcodeFormat, EncodeHintType, and BitMatrix are called directly
# without reflection, so no keep rules are needed.

# Suppress benign optional AndroidX / JDK / JetBrains annotation warnings
-dontwarn java.lang.instrument.**
-dontwarn sun.misc.Unsafe
-dontwarn org.jetbrains.annotations.**
