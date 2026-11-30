# Keep Gson reflection models used for shike-timetable JSON backup serialization/deserialization
-keepattributes Signature,InnerClasses,EnclosingMethod
-keep class cn.aust.mytimetable.data.TimetableBackup { *; }
-keep class cn.aust.mytimetable.data.SnapshotRow { *; }
-keep class cn.aust.mytimetable.data.CourseRow { *; }
-keep class cn.aust.mytimetable.data.LocalChangeRow { *; }

# Keep WebView @JavascriptInterface bridge for Second Class QR scanning
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class cn.aust.mytimetable.AndroidScanBridge { *; }

# Keep no-arg constructors of ML Kit / Firebase ComponentRegistrar implementations
# (firebase-components 16.1.0 omits `<init>();`, causing R8 full mode to strip BarcodeRegistrar.<init>())
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}

# Keep ViewModel and WorkManager workers instantiated via reflection
-keep class cn.aust.mytimetable.school.SchoolViewModel { *; }
-keep class cn.aust.mytimetable.school.WeeklySyncWorker { *; }
