# OmniSuite Pro v2.2.0

Ứng dụng Android tổng hợp **Bộ Office Pro • PDF Studio • Quét Tài Liệu Camera • Ảnh • Video PiP • Nhạc Karaoke & EQ • AI & TTS • Truyền Tệp Wi-Fi LAN • Tự Động Cập Nhật GitHub • ZIP • Kho Bảo Mật AES-256** với giao diện **Kính Lỏng (Liquid Glass / Glassmorphism)** hỗ trợ **AMOLED Tối / Kính Sáng / 120Hz**.

![Giao diện Trang chủ, Office & Kho Bảo Mật](mockups/omnisuite_home_office_ui.jpg)
![Giao diện PDF Studio, Video Pro & Music Studio](mockups/omnisuite_pdf_media_ui.jpg)

## Tính năng nổi bật (v2.2.0)

### 0. Tự Động Cập Nhật (GitHub Releases)
- Tự động kiểm tra bản phát hành mới nhất từ GitHub Releases khi mở ứng dụng (có nút kiểm tra thủ công & công tắc bật/tắt ở tab Công cụ).
- Tải trực tiếp file APK ngay trong ứng dụng với thanh tiến trình `%` và mở trình cài đặt nhanh qua `FileProvider`.

### 1. Bộ Office Pro (Đọc • Chỉnh sửa • Tạo mới • Xuất PDF)
- **Word Studio Pro (`.docx`, `.doc`, `.rtf`)**:
  - Undo / Redo 30 bước, in đậm, in nghiêng, gạch chân, gạch ngang chữ, cỡ chữ (`10–32sp`), màu chữ, tô nền Highlight, căn lề, gạch đầu dòng, danh sách đánh số tự động `1. 2. 3.`, khối Trích dẫn (Quote), Đường kẻ phân cách (Divider).
  - Chèn hình ảnh trực tiếp vào tài liệu & PDF xuất ra, chỉnh sửa Bảng biểu động (`+Hàng`, `-Hàng`, `+Cột`, `-Cột`).
  - Di chuyển khối lên/xuống, nhân bản khối, **Mục lục tự động (Outline)**, **Tìm & Thay thế**, **Kho 4 mẫu dựng sẵn** (*CV Xin Việc, Hợp Đồng Dịch Vụ, Biên Bản Cuộc Họp, Đơn Xin Nghỉ Phép*), **Lưu tên mới (Save As)** và xuất PDF khổ A4.
- **Excel Studio Pro (`.xlsx`, `.csv`)**:
  - Undo / Redo 30 bước, lưới bảng tính 2D mượt, **Ghim cố định hàng tiêu đề 1 (Freeze Header Row)**, tùy chỉnh độ rộng cột, chèn/xóa Hàng & Cột.
  - **18 Hàm Công Thức + Kho chọn hàm `fx`**: `SUM`, `AVERAGE`, `MIN`, `MAX`, `COUNT`, `COUNTA`, `MEDIAN`, `PRODUCT`, `IF`, `ROUND`, `ABS`, `SQRT`, `POWER`, `CONCAT`, `UPPER`, `LOWER`, `LEN`, `TODAY`.
  - Định dạng từng ô (In đậm, In nghiêng, Căn lề, 6 màu nền, 5 định dạng số `Auto / ₫ VNĐ / $ USD / % / #,##0.00`), Sao chép/Dán ô, **Điền nhanh xuống 5 hàng tự động dịch công thức**, Sắp xếp cột, Tìm kiếm ô, Thanh thống kê cột, **Biểu đồ Cột & Tròn**, quản lý đa Sheet (Đổi tên / Nhân bản / Xóa) và lưu `.XLSX` / `.CSV` / xuất PDF.
- **PowerPoint Studio (`.pptx`)**: Soạn slide, ghi chú diễn giả, 4 chủ đề giao diện, **Trình chiếu toàn màn hình** và xuất PDF 16:9.
- **Văn bản / Markdown / Code (`.txt`, `.md`, `.json`, `.xml`, `.html`...)**: Xem trước Markdown, font Code, Tìm & Thay thế, TTS, AI và xuất PDF.

### 2. Trợ Lý AI & Đọc To Tài Liệu (TTS)
- **Đọc to TTS tiếng Việt/Anh** chạy nền tùy chỉnh tốc độ `0.6x–2.0x`.
- **Trợ lý AI đa nhà cung cấp** (Google Gemini, OpenAI-Compatible, Local Ollama): Tóm tắt 1 chạm, Dịch Anh ↔ Việt, Sửa chính tả, Viết tiếp nội dung & Hỏi tự do theo tài liệu.

### 3. Quét Tài Liệu Camera & PDF Studio Toàn Năng
- **Document Scanner**: Chụp nhiều trang giấy tờ/hóa đơn, áp 4 bộ lọc (*Ảnh gốc, Tăng nét Magic, Trắng đen Scan, Xám tài liệu*), xoay trang và ghép thành PDF A4.
- **PDF Studio**: Thu phóng đa điểm, chế độ đọc đêm, Bút vẽ, Highlight, Ghi chú chữ, **Ký tên tay** rồi lưu gộp PDF mới, Đánh dấu trang (Bookmark), **Quản lý trang** (Xoay / Đổi thứ tự / Xóa trang), **Chèn Watermark**, **Nén PDF 3 mức**, **Ghép PDF**, **Tách trang PDF**, **Ảnh → PDF**, **Xuất trang PNG**.

### 4. Trung Tâm Media (Ảnh • Video Pro • Music Studio)
- **Ảnh**: Thu phóng/chạm đúp, xoay 90°, lật ngang, 5 bộ lọc màu, chuyển đổi & nén ảnh (`JPG / PNG / WEBP`).
- **Video Pro (Media3 ExoPlayer)**: Cử chỉ vuốt chỉnh sáng/âm lượng/tua mượt, chạm đúp ±10s, tốc độ `0.5x–2.0x`, khóa cảm ứng, nạp phụ đề ngoài (`.srt`/`.vtt`), **Picture-in-Picture (PiP)**, **Chụp khung hình PNG**, **Tách âm thanh MP4 → M4A**.
- **Music Studio (MediaSessionService)**: Phát nhạc nền, Mini-Player nổi toàn app, sóng Visualizer, **Lời bài hát Karaoke `.lrc` đồng bộ**, **5-Band EQ kèm 5 Preset & Bass Boost**, hẹn giờ ngủ và quản lý Playlist.

### 5. Quản Lý Tệp Thông Minh • Wi-Fi LAN • ZIP • Kho Bảo Mật AES-256
- **Truyền Tệp Wi-Fi LAN (PC ↔ Điện thoại)**: Web Server nội bộ 1 chạm (`http://<ip>:8088`) tải xuống/gửi tệp qua trình duyệt không cần dây cáp.
- **Nén & Giải nén ZIP**, **Quét tệp trùng lặp (SHA-256)** & tệp lớn, **Thùng rác khôi phục 30 ngày**, đăng ký **Open With** toàn hệ thống.
- **Kho Bảo Mật AES-256-GCM**: Khóa **Vân tay / Khuôn mặt (`BiometricPrompt`)** kết hợp PIN SHA-256 và `AndroidKeyStore`, tự động khóa khi thoát app.

## Công nghệ
- Kotlin 2.2.10 • Jetpack Compose BOM 2026.06.01 • Material 3
- AndroidX Media3 ExoPlayer & MediaSessionService 1.6.1
- Compile SDK 36 • Min SDK 26 • Pure Kotlin OOXML / PDF / AES-256-GCM / HTTP Server
