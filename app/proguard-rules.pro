-optimizationpasses 5
-allowaccessmodification

# Mantiene las líneas de error en el Logcat por si la app crashea (recomendado)
-keepattributes SourceFile,LineNumberTable,Exceptions,Signature,*Annotation*

# 1. MODELOS DE DATOS (gson)
-keep class mx.com.bandline.apptaxihgo.model.** { *; }

# 2. INTERFAZ DE RETROFIT
-keep interface mx.com.bandline.apptaxihgo.interfaceapi.** { *; }

# 3. COMPONENTES DEL SISTEMA ANDROID
-keep public class * extends android.app.Activity
-keep public class * extends androidx.appcompat.app.AppCompatActivity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver

# 4. GSON Y RETROFIT
-dontwarn sun.misc.**
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclassmembers,allowobfuscation class * {
    @retrofit2.http.* <methods>;
}

# 5. MAPAS Y UBICACIÓN (MapLibre y Play Services)
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# 6. CORRUTINAS
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# 7. GSON CON TypeToken (GestionModel lee los errores por campo con un TypeToken)
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# 8. RETROFIT CON FUNCIONES suspend: R8 en modo completo necesita Response y Continuation con sus genéricos
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
