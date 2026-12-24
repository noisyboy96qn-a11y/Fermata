# YouTube Car Personal — phạm vi custom và kiến trúc

## Mục tiêu đã chốt

Xây dựng ứng dụng Android mới dựa trên mã nguồn Fermata, giữ phần WebView engine cần thiết, tái tạo có chọn lọc cách YouTubeCar-v17-Personal xử lý gesture và media player.

Ứng dụng có ba tab trình duyệt độc lập:

1. **YouTube** — tab mặc định, mở ngay khi khởi động tại `https://m.youtube.com/`.
2. **VTVgo** — `https://vtvgo.vn/`.
3. **Google** — `https://www.google.com/`.

Waze không thuộc phạm vi. Không có Waze map, Waze bubble, Waze Mod, speed cluster hay giao diện chia đôi dành cho bản đồ.

## Những gì lấy từ Fermata

Giữ/tách phần WebView runtime, không giữ nguyên ứng dụng Fermata:

- Cấu hình WebView: JavaScript, DOM storage, cookie, media autoplay và viewport.
- Xử lý điều hướng HTTP/HTTPS.
- WebChromeClient cho HTML5 video fullscreen.
- Cookie flush và các tùy chọn UA/desktop site.
- Vòng đời WebView, khôi phục trạng thái và xử lý phím điều hướng cần thiết.

Không mang theo các lớp gắn chặt với UI Fermata như `WebBrowserAddon`, `MainActivityDelegate`, toolbar mediator, Fermata preferences, Fermata settings và các addon không sử dụng.

Module được tách: `:ytcar-webengine`. Hiện có lớp `me.aap.fermata.webengine.FermataWebView`, đã loại các dependency trực tiếp tới Fermata Activity/Add-on. Đây là lớp engine đã tách và cấu hình lại, không phải bản sao nguyên trạng các file Fermata.

## Những gì lấy từ YouTubeCar-v17-Personal

Phân tích APK đã xác nhận các class/resource dưới đây tồn tại trong DEX hoặc resource table. Đây là inventory tĩnh, không đồng nghĩa mọi hành vi đã được reverse-engineer đầy đủ.

### 1. Gesture system

Các loại gesture có trong APK:

- Tap một lần và tap hai lần.
- Vuốt 1 ngón: lên, xuống, trái, phải.
- Vuốt 2 ngón: lên, xuống, trái, phải.
- Vuốt 3 ngón: lên, xuống, trái, phải.

Các action ID tìm thấy:

- `none`
- `play_pause`
- `back`
- `reload`
- `scrub`
- `scroll_top`
- `full_view_enter`
- `full_view_exit`
- `full_view_toggle`
- `voice_search`
- `show_sites`
- `video_next`
- `video_previous`
- `bookmark_next`
- `bookmark_previous`
- `forward_or_next`

Các tên resource tương ứng gồm `gesture_tap_single`, `gesture_tap_double`, `gesture_swipe_1_*`, `gesture_swipe_2_*`, `gesture_swipe_3_*` và `gesture_action_*`.

**Cách custom:** xây dựng GestureController và màn hình cài đặt ánh xạ gesture → action. Không mặc định gán mọi action theo phỏng đoán; cần xác minh mapping mặc định và cách xử lý xung đột gesture từ APK trước khi mô phỏng chính xác.

### 2. Media player / playback

Các class được phát hiện:

- `ui.PlayerScreen`
- `ui.PlayerLayout` (có `ScrubListener`)
- `ui.PlaybackWebView`
- `media.PlaybackService`
- `media.PlayerSnapshot`
- `core.PositionRestore`
- `ui.ViewStateStore`
- `ui.PlaybackPreferences`
- `mod.MediaButtonHelper`

Các điểm giao tiếp JavaScript tìm thấy trong DEX:

- `window.YTCarPlayer.command(...)`
- `window.YTCarPlayer.setInput(...)`
- `window.YTCarPlayer.setQuality(...)`
- `window.YTCarPlayer.setFullView(...)`
- `window.YTCarPlayer.prepareShortcut(...)`
- `setBackground(...)` và `setHostVisible(...)`

Những phát hiện này cho thấy player có lớp giao tiếp Web ↔ Android, xử lý trạng thái player, seek/scrub, quality, fullscreen, media button và phục hồi vị trí. Chưa coi đây là đặc tả đầy đủ của từng phương thức; cần kiểm thử runtime để chốt tham số và hành vi.

**Cách custom:** thiết kế các lớp tương đương cho player bridge, playback controller, foreground playback service/MediaSession, snapshot/state store, position restore và media-button mapping. Ưu tiên API media HTML5/MediaSession công khai; chỉ dùng các hook cụ thể của trang YouTube khi đã kiểm thử và có fallback.

### 3. Chức năng bổ trợ

- Bookmark và quản lý site shortcuts.
- Lưu/khôi phục trạng thái từng tab.
- Điều khiển phát/dừng, tua và chuyển nội dung khi player hỗ trợ.
- Điều khiển qua media buttons/MediaSession.
- Cài đặt playback và gesture riêng.

## Những gì loại bỏ khỏi YouTubeCar

- Tất cả package/class trong nhánh `waze.*`.
- Waze preview, bubble, overlay, speed cluster, Waze Mod client/service.
- Bố cục web + bản đồ song song.
- Waze permissions, intents và integration hooks.
- Account/Activation flow của APK mẫu ở giai đoạn hiện tại; không phải phần cốt lõi của yêu cầu.

## Giao diện ứng dụng mới

Layout dùng chung cho điện thoại và màn hình rộng: thanh tiêu đề, ba tab ở trên, nội dung WebView ở giữa, các thao tác trình duyệt ở dưới. Không có panel bản đồ.

| Tab | URL ban đầu | Hành vi |
|---|---|---|
| YouTube | `https://m.youtube.com/` | Mở mặc định ngay khi khởi động |
| VTVgo | `https://vtvgo.vn/` | Chỉ tải khi người dùng mở tab lần đầu |
| Google | `https://www.google.com/` | Chỉ tải khi người dùng mở tab lần đầu |

Mỗi tab sử dụng WebView riêng để giữ history và page state. CookieManager dùng chung để chia sẻ phiên đăng nhập theo chính sách cookie của WebView.

## Cấu trúc module hiện tại

```text
Fermata/
├── fermata/                    # App Fermata gốc, giữ để tham chiếu
├── modules/web/                # Web addon gốc, giữ để tham chiếu
├── ytcar/                      # App YouTube Car Personal mới
│   └── MainActivity
└── ytcar-webengine/             # WebView engine đã tách
    └── FermataWebView
```

Application ID hiện tại là `com.ltdat.ytcar.custom` để có thể cài song song với APK tham chiếu.

## Trạng thái triển khai

### Đã có mã nguồn trong nhánh custom

- App Android độc lập `:ytcar` và thư viện WebView tách riêng `:ytcar-webengine`.
- WebView engine không import Fermata Activity/Add-on; chặn file access, mixed content và từ chối SSL lỗi.
- Ba tab độc lập YouTube / VTVgo / Google; YouTube mở mặc định; mỗi tab có history/state riêng.
- Thanh mini-player với nút play/pause và thanh tua.
- Theo dõi HTML video/audio, lấy title, currentTime, duration và trạng thái phát qua JavaScript bridge có allowlist host.
- Lệnh player: play, pause, toggle, seek, next, previous; hỗ trợ tốc độ và lựa chọn quality qua hook YouTube khi có.
- Lưu snapshot và khôi phục vị trí phát khi URL tương ứng tải lại.
- Foreground PlaybackService, MediaSessionCompat, notification controls và audio focus.
- Cấu hình gán gesture: tap đơn/kép và swipe 1/2/3 ngón theo bốn hướng.
- Cấu hình nút media vật lý: play, pause, toggle, next/previous, fast-forward/rewind.
- Gesture settings, media-button settings, bookmark và menu cài đặt.
- Layout điện thoại/màn hình rộng; không có Waze integration.

### Chưa thể coi là hoàn thành

- Chưa xác minh toàn bộ mapping gesture mặc định của APK gốc; mapping của app mới do người dùng tự cấu hình và mặc định không gán để tránh xung đột thao tác trang.
- Player bridge điều khiển thẻ HTML media và một số hook YouTube công khai/DOM. Đây không phải API ổn định được YouTube cam kết; cập nhật trang có thể làm thay đổi hành vi. Cần kiểm thử video ngắn, live, playlist, quảng cáo, fullscreen, pause/resume và quality.
- Phát nền dựa trên WebView tiếp tục chạy trong Activity khi task ở nền, cộng với MediaSession/foreground service/audio focus. Nếu Android hoặc WebView dừng renderer/process, service hiện chưa thể tự tái tạo phiên phát như một native streaming engine.
- Chưa tái tạo Android Auto projection service/UI chuyên biệt từ APK mẫu. MediaSession có thể được hệ thống xe nhận diện tùy head unit, nhưng điều đó không đồng nghĩa app đã có Android Auto media-browsing/projection hoàn chỉnh.
- Chưa kiểm thử trên điện thoại thật, head unit hoặc AAOS thật; chưa xác nhận build mới cho đến khi CI hoàn tất.

## Ghi chú nền tảng

Hỗ trợ điện thoại và thiết bị màn hình xe là mục tiêu giao diện. Android Auto projection và Android Automotive OS là hai target riêng, phải tích hợp và kiểm thử riêng nếu cần phân phối như ứng dụng car app. Không xem một layout landscape là đã hoàn thành Android Auto.

## Build thử nghiệm

```bash
./gradlew :ytcar:assembleDebug
```

APK dự kiến: `ytcar/build/outputs/apk/debug/ytcar-debug.apk`.

Chưa có xác nhận build thành công trong môi trường hiện tại; cần chạy lệnh trên máy có Android SDK tương thích với version catalog của repository.
