
# ==========================================
# NOX SOUND - R8 CONFIGURATION
# ==========================================

# Preserve runtime metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ==========================================
# JNI / NATIVE METHODS
# ==========================================

-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# ==========================================
# GLIDE
# ==========================================

# Preserve custom Glide modules if present
-keep public class * extends com.bumptech.glide.module.AppGlideModule
-keep public class * implements com.bumptech.glide.module.GlideModule
