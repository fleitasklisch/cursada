# Reglas de R8 para el build de release.

# Glance crea los ActionCallback por reflexión a partir del nombre de la clase.
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }

# kotlinx.serialization: plan de estudios y backups.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
