# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /opt/android-sdk-linux/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}
-dontobfuscate

# Keep Java serialization hooks for Serializable classes.  Download missions
# are handed to DownloadService through an Intent as Serializable extras; R8
# otherwise removes DownloadMission.readObject() because it is only invoked
# reflectively by ObjectInputStream.  Without that hook the transient runtime
# state (most importantly `threads`) stays null after deserialization and the
# mission crashes with a NullPointerException when started.
-keepclassmembers class * implements java.io.Serializable {
    private static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Preserve the fields that take part in Java serialization of missions and
# downloaders passed through Intent extras.
-keepclassmembers class free.rm.skytube.businessobjects.download.Mission,
                          free.rm.skytube.businessobjects.download.DownloadMission,
                          free.rm.skytube.businessobjects.download.FinishedMission,
                          free.rm.skytube.businessobjects.FileDownloader,
                          free.rm.skytube.businessobjects.YouTube.POJOs.YouTubeVideo$VideoDownloader,
                          free.rm.skytube.businessobjects.YouTube.POJOs.YouTubeVideo$AudioDownloader {
    !static !transient <fields>;
}

-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.ocpsoft.prettytime.i18n.** { *; }

-keep class * extends androidx.preference.PreferenceFragmentCompat

-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn org.slf4j.impl.StaticLoggerBinder

# New Rhino warnings
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor

# jsoup re2j warnings
-dontwarn com.google.re2j.Matcher
-dontwarn com.google.re2j.Pattern
