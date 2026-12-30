# Keep JavascriptInterface bridge methods when R8 is enabled
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
