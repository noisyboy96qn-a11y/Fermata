# YT Car Personal — custom Fermata

Nhánh phát triển: `custom/youtube-car-personal`

Ứng dụng có ba tab cố định:
- **YouTube** — trang mở mặc định.
- **VTVgo**.
- **Google**.

Phạm vi lấy ý tưởng/chức năng từ YouTubeCar-v17-Personal: gesture mapping, player controls, MediaSession, foreground playback service, media-button mapping, bookmark và phục hồi vị trí. **Không tích hợp Waze hoặc thành phần bản đồ/Waze nào.**

## Các phần đã có mã nguồn

- WebView engine tách từ Fermata.
- Ba WebView có history riêng.
- Mini-player, seek, play/pause và HTML media observer.
- Gesture settings cho tap đơn/kép và swipe 1/2/3 ngón.
- Media button settings.
- PlaybackService, MediaSessionCompat, notification, audio focus.
- Playback speed, YouTube quality hook và snapshot/position restore.

## Giới hạn hiện tại

YouTube Web player DOM/hooks có thể thay đổi; cần kiểm thử runtime. Phát nền chưa phải một native streaming engine độc lập. Android Auto projection/media browsing service chuyên biệt và kiểm thử trên head unit/AAOS vẫn chưa hoàn thành. Build chỉ được xác nhận khi workflow CI kết thúc thành công.

Chi tiết phân tích APK và roadmap: [docs/youtube-car-personal-architecture.md](docs/youtube-car-personal-architecture.md).

## Build thử nghiệm

```bash
./gradlew :ytcar:assembleDebug
```

Đầu ra dự kiến: `ytcar/build/outputs/apk/debug/ytcar-debug.apk`.
