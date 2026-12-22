# Keep WebView JavaScript Bridge interfaces & methods intact under R8 minification
-keepattributes *Annotation*
-keep class site.nnetwork.nlaws.webview.NLawsJsBridge { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
