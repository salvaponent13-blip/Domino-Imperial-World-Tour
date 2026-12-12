# Reglas de ProGuard/R8 para Domino Imperial: World Tour.
#
# OJO: el build de release tiene `isMinifyEnabled = false` (ver app/build.gradle.kts).
# Se probo a activar R8 y el arranque fallaba: R8 eliminaba androidx.room.Room y WorkManager
# (que entra con el SDK de AdMob) no podia crear su WorkDatabase, tumbando la app antes de
# pintar nada. Si se retoma, ademas de las reglas de abajo hacen falta keeps para:
#   androidx.room.**, androidx.work.**, androidx.sqlite.** y androidx.startup.**
# y verificar el APK ofuscado en un dispositivo real antes de publicar.

# ---------------------------------------------------------------------------
# Kotlinx Serialization
# ---------------------------------------------------------------------------
# La app persiste la carrera World Tour como JSON con kotlinx.serialization, que
# genera serializadores por reflexión sobre los @Serializable. Sin estas reglas, R8
# elimina los miembros generados y la carga del progreso falla en release.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.example.dominograndprix.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.dominograndprix.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.dominograndprix.**$$serializer { *; }

# Reglas oficiales de kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---------------------------------------------------------------------------
# Jetpack Compose
# ---------------------------------------------------------------------------
# Compose se apoya en metadatos de Kotlin y en la firma de los composables.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# ---------------------------------------------------------------------------
# Android / Kotlin por defecto
# ---------------------------------------------------------------------------
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn org.jetbrains.annotations.**

# ---------------------------------------------------------------------------
# Google Mobile Ads / AdMob
# ---------------------------------------------------------------------------
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.ads.**

# ---------------------------------------------------------------------------
# Google Play Billing (IAP remove_ads)
# ---------------------------------------------------------------------------
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**
