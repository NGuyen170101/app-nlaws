# NLaws Android App (`site.nnetwork.nlaws`) — v1.1.0

Ứng dụng Android Hybrid Native chính thức cho nền tảng **NLaws** (`https://nlaws.nnetwork.site`).

## Cấu trúc mã nguồn

```text
app/src/main/java/site/nnetwork/nlaws/
├── NLawsApplication.kt          # Khởi tạo sớm CookieManager & debug flag an toàn
├── MainActivity.kt              # Splash giữ đến first-paint, Insets, Back thông minh, vòng đời
├── security/
│   └── TrustedDomains.kt        # Whitelist HTTPS, chặn scheme nguy hiểm, xác thực nguồn Bridge
├── nativeui/
│   ├── NetworkMonitor.kt        # Giám sát mạng realtime (ConnectivityManager.NetworkCallback)
│   └── FileDownloadHelper.kt    # Tải HTTPS (DownloadManager) + Blob/Base64 DOCX/PDF + FileProvider
└── webview/
    ├── NLawsJsBridge.kt         # Cầu nối native: khóa PullToRefresh, Dark Mode, Share, Haptic, Blob
    ├── NLawsWebViewClient.kt    # Custom Tabs, RenderProcessGone recovery, auto-sync observer
    └── NLawsWebChromeClient.kt  # FileChooser (PDF/DOCX/ảnh), progress bar, fullscreen video
```

## Build tự động trên GitHub Actions

1. Tải tệp `nlaws-android-v1.1.0.zip` lên thư mục gốc repository `NGuyen170101/app-nlaws` và commit vào nhánh `main`.
2. Workflow **Auto Unzip & Build NLaws Android** tự giải nén, build **Signed Release APK (`NLaws.apk`)** + **Play Store `.aab`**, và tự cập nhật lên Release `latest`.
3. Nút **Android (.apk)** trên web `nlaws.nnetwork.site` tự động phục vụ bản mới nhất qua `/api/download-android`.

## Build cục bộ bằng Android Studio

- Mở thư mục dự án bằng Android Studio (JDK 17, Gradle 8.7, Android SDK 34).
- Chạy `./gradlew assembleDebug` để kiểm thử hoặc `./gradlew assembleRelease` (cần `keystore.properties`) để phát hành.
