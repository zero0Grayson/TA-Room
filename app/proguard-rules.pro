# ProGuard / R8 optimization rules for OC小游戏合集

# Keep line numbers cleanly stripped in release while preserving stack readability if needed
-keepattributes Signature,InnerClasses,EnclosingMethod

# DataStore & Coroutines
-keepclassmembers class * extends androidx.datastore.preferences.core.Preferences { *; }
-keepnames class kotlinx.coroutines.** { *; }

# Keep NightPatrol & OCCollection model/enum classes used by Navigation / JSON / Compose
-keepclassmembers class com.aistudio.nightpatrol.model.** { *; }
-keepclassmembers class com.aistudio.occollection.core.model.** { *; }
-keepclassmembers class com.aistudio.occollection.shimeji.** { *; }
