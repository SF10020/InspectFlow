# ---- InspectFlow ----
# DTOs serializados con Gson (se accede a los campos por reflexión)
-keep class sv.edu.ues.inspectflow.data.remote.dto.** { *; }
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses

# Retrofit
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Gson
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Catálogo inicial leído con Gson (assets/catalogo_inicial.json)
-keep class sv.edu.ues.inspectflow.data.remote.dao.firestore.CatalogSeeder$Seed { *; }
