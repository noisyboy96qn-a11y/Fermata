# YT Car Personal — custom Fermata

Nhánh phát triển: `custom/youtube-car-personal`

Ứng dụng mới dùng WebView engine đã tách từ Fermata và có ba tab cố định:
- YouTube — trang mở mặc định.
- VTVgo.
- Google.

Phạm vi lấy từ YouTubeCar-v17-Personal: gesture mapping, cách tổ chức player/media controls, playback service/MediaSession, bookmark và phục hồi trạng thái. **Không tích hợp Waze hoặc bất kỳ thành phần bản đồ/Waze nào.**

Chi tiết phân tích APK, các action gesture đã tìm thấy, lớp player/media và roadmap nằm trong [docs/youtube-car-personal-architecture.md](docs/youtube-car-personal-architecture.md).

## Build thử nghiệm

```bash
./gradlew :ytcar:assembleDebug
```

Đầu ra dự kiến: `ytcar/build/outputs/apk/debug/ytcar-debug.apk`.

Lưu ý: giao diện ba tab và WebView engine đã có scaffold; gesture engine, player bridge, MediaSession/background playback và tích hợp Android Auto vẫn đang trong roadmap, chưa được tuyên bố hoàn thiện.
