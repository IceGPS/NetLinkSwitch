# R8 full mode keeps manifest components by their constructors (see the generated
# aapt rules). These rules also keep the methods SystemUI, the activity manager,
# and the notification shade call on those instances.

-keep class com.icegps.netlinkswitch.NetLinkApp { *; }
-keep class com.icegps.netlinkswitch.ui.MainActivity { *; }
-keep class com.icegps.netlinkswitch.ui.LaunchActivity { *; }
-keep class com.icegps.netlinkswitch.overlay.OverlayService { *; }
-keep class com.icegps.netlinkswitch.overlay.OverlayButtonView { *; }
-keep class com.icegps.netlinkswitch.overlay.OverlayWindow { *; }
-keep class com.icegps.netlinkswitch.tile.NetLinkTileService { *; }
-keep class com.icegps.netlinkswitch.boot.BootReceiver { *; }

-keep class * extends android.service.quicksettings.TileService { *; }

# Compose, lifecycle, and WindowManager ship their own consumer rules.
# Do not add a blanket keep for androidx.compose.** — that cancels the shrink.

-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Hidden API, read only to label MIUI / HyperOS in the guide. Absent on AOSP.
-dontwarn android.os.SystemProperties
