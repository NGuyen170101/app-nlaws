# NLaws Android App (`site.nnetwork.nlaws`)

Ứng dụng Android chính thức cho nền tảng tra cứu & nghiên cứu pháp luật **NLaws** (`https://nlaws.nnetwork.site`) thuộc hệ sinh thái **NNetwork**.

## Tự động đóng gói APK & AAB có chữ ký số trên GitHub Actions
1. Tạo repository mới trên GitHub (ví dụ `nlaws-android`) và đẩy mã nguồn lên nhánh `main`.
2. Vào **Settings → Secrets and variables → Actions → New repository secret** và thêm 4 biến từ gói `nlaws-signing-kit.zip` (không đưa file `.jks` lên Git):
   - `ANDROID_KEYSTORE_BASE64`: nội dung file `keystore-base64.txt`
   - `ANDROID_KEYSTORE_PASSWORD`: mật khẩu keystore trong `KEYSTORE_CREDENTIALS.txt`
   - `ANDROID_KEY_ALIAS`: `nlaws-release`
   - `ANDROID_KEY_PASSWORD`: mật khẩu key trong `KEYSTORE_CREDENTIALS.txt`
3. Mở tab **Actions**, bấm vào lượt chạy xanh mới nhất (**Build NLaws Android APK & AAB**), kéo xuống cuối trang sẽ thấy mục **Artifacts** chứa `NLaws-Android-Release-APK` và `NLaws-Android-PlayStore-AAB`.
