# NLaws Android App (`site.nnetwork.nlaws`)

Ứng dụng Android chính thức cho nền tảng **NLaws** (`https://nlaws.nnetwork.site`).

## Tính năng tích hợp sẵn
- Mở toàn màn hình không thanh địa chỉ trình duyệt, hỗ trợ **Splash Screen** Android 12+.
- **Kéo xuống để làm mới** (`SwipeRefreshLayout`) chỉ kích hoạt khi cuộn lên đầu trang.
- **Tải tệp lên** (`.docx`, `.pdf`, `.txt`) từ bộ nhớ điện thoại vào Rà soát hợp đồng / So sánh phiên bản.
- **Tải tệp xuống** (`.docx`, `.pdf`) trực tiếp vào thư mục `Downloads` của Android.
- **Nút Back vật lý** điều hướng mượt trong lịch sử trang, bấm 2 lần ở trang gốc để thoát.
- **Màn hình ngoại tuyến** thân thiện khi mất Wi-Fi/4G kèm nút thử kết nối lại.
- Mở liên kết ngoài (`zalo.me`, `chinhphu.vn`, `mailto:`) bằng ứng dụng hệ thống tương ứng.

## Cách lấy file `.apk` tự động bằng GitHub Actions (Miễn phí, không cần cài Android Studio)
1. Tạo 1 repository mới trên GitHub (ví dụ: `nlaws-android`).
2. Giải nén toàn bộ thư mục này và đẩy mã nguồn lên nhánh `main` (đảm bảo có tệp `.github/workflows/build-android-apk.yml`).
3. Vào tab **Actions** trên GitHub → chọn workflow **Build NLaws Android APK** (nếu chưa tự chạy thì bấm **Run workflow**).
4. Chờ khoảng 1–2 phút cho biểu tượng chuyển xanh → kéo xuống mục **Artifacts** → tải **NLaws-Android-APK** về, giải nén lấy file `app-debug.apk` và cài trực tiếp lên điện thoại Android!
