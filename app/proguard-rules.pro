-dontobfuscate
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

# Dipakai lewat refleksi/JNI
-keep class io.github.muntashirakon.** { *; }
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
