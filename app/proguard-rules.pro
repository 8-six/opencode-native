# Keep kotlinx.serialization metadata for @Serializable models.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** { *** Companion; }
-keep,includedescriptorclasses class dev.eightsix.opencode.**$$serializer { *; }
-keepclassmembers class dev.eightsix.opencode.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
