# R8 pravila za TV Finder (AD-13). Compose, tv-material, OkHttp, Coil i kotlinx.serialization nose svoja
# pravila (consumer rules) u svojim AAR/JAR paketima; ovde su samo pravila same aplikacije.

# M5 (pregled 5.1, Murat 5.7, Boby #250): dijagnostički Log.v/d/i ne idu u release; ostaju samo Log.w i Log.e.
# R8 uklanja pozive (i u bibliotekama); Gradle zadatak checkReleaseDexLogging posle pakovanja proverava da
# nijedan classes*.dex u release APK-u više ne poziva Log.v, Log.d ni Log.i.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
