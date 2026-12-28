# Falcon Android

Bản chuyển thử nghiệm phần đồ họa Vulkan của [Falcon](https://github.com/itarqos5/Falcon) sang Android ARM64. Mã nguồn mở miễn phí theo Apache 2.0. Dự án độc lập do cộng đồng phát triển.

## 0.9.0-alpha.3 · Đi bộ góc nhìn thứ nhất

Chọn **Địa hình 3D → Đi bộ · Thung lũng đèn** để mở cảnh voxel tự tạo, chạy độc lập bằng C++20 và Vulkan. Vuốt để nhìn, di chuyển bằng cần ảo hoặc W/A/S/D. Nhảy bằng Space hoặc nút Nhảy. Shift trái hoặc Đèn bật và tắt ánh sáng xung quanh. Ctrl trái hoặc Nhanh tăng tốc. Đặt lại đưa nhân vật về điểm xuất phát. Khi rơi khỏi vùng, nhân vật tự trở về.

**Địa hình 3D → Đi bộ · Chọn .mca** đọc tối đa 3 × 3 chunk quanh điểm có dữ liệu gần tâm tệp. Vùng quan sát tối đa 48 × 48 × 48 ô. Cần cả WORLD_SURFACE và sections với block_states theo định dạng hỗ trợ. Ba loại không khí được coi là trống. Các loại khác, kể cả nước và cây, được coi là khối đặc. Màu do Falcon tự tạo. Không ghi thay đổi vào tệp nguồn. Thử nghiệm này chưa hỗ trợ sinh tồn, vật phẩm, máy chủ hoặc một phiên chơi Java 26.4.

Tạo tệp thử chín chunk có hai vòm bằng `python3 scripts/sample_valley.py` sau khi tạo thư mục build. Mở `build/Falcon-Jade.mca` trực tiếp qua trình chọn tệp. Đây là mẫu cho trình đọc, không đưa vào thư mục bản lưu. Tệp mẫu cũ Falcon-Demo.mca chỉ có độ cao, dùng cho chế độ bay và bản đồ.

[Build ARM64](https://github.com/taodaivn2009-sudo/falcon-android/actions/runs/52272219173) · [Kiểm thử](docs/arm64-0.9.0-alpha.3.txt) · [Định dạng chunk](https://minecraft.wiki/w/Chunk_format)

## 0.9.0-alpha.2 · Xem địa hình 3D độc lập

- Chọn **Địa hình 3D → Bay thử**. Vùng mẫu tự tạo đi kèm APK. Không cần launcher, JAR, tài khoản hoặc mạng.
- Chọn **Địa hình 3D → Chọn .mca** để mở một tệp vùng cục bộ. Phạm vi định dạng giống trình xem 2D bên dưới. Tệp được mở để đọc. Phần chưa có mẫu độ cao được để trống.
- Dùng cần ảo và vuốt để điều hướng. **Lên**, **Xuống**, **Nhanh**, phím vật lý, chuyển sáng tối, tạm dừng và **Đặt lại** đều dùng được trong chế độ địa hình. **Đặt lại** đặt camera về góc nhìn ban đầu.
- Java quản lý giao diện Android, cảm ứng và việc chọn tệp. C++20 đọc NBT của chunk, dựng lưới, tính chuyển động camera và gửi lệnh Vulkan. Các shader GLSL chiếu phối cảnh và tô màu theo độ cao, độ dốc và khoảng cách. Lưới đầy đủ có 262.144 đỉnh và 522.242 tam giác. Chỉ tải lại khi đổi vùng hoặc khởi tạo lại bề mặt.
- Độ cao được chuẩn hóa trong khoảng 0–80 để quan sát địa hình. Trình xem không tái tạo vật liệu, sinh vật, hang động hay phiên chơi Java Edition. Chế độ bản đồ 2D hiển thị độ cao gốc.

Ứng dụng không tìm hoặc mở Zalith. Chức năng nhập bố cục vẫn hoạt động. Tùy chọn **Dữ liệu → Kiểm tra… → Xuất hồ sơ .mrpack** lưu cấu hình rời nếu cần.

[Kiểm thử thiết bị](docs/arm64-0.9.0-alpha.2.txt) · [Build APK](https://github.com/taodaivn2009-sudo/falcon-android/actions/runs/52270760292)

**Dữ liệu → Kiểm tra… → Xem phiên bản JAR** đối chiếu kích thước và SHA-1 với [mô tả bản phát hành của Mojang](https://piston-meta.mojang.com/v1/packages/939140a66838424aa7b3e2e2457bdfba2577f29c/26.4.json). Đây là đối chiếu tệp với bản cụ thể, không kiểm tra quyền sở hữu hoặc khả năng chạy. Chức năng nhập ZIP của Falcon hiển thị thêm kết quả đối chiếu danh mục. Kết quả không khớp không ngăn nhập dữ liệu tùy chỉnh.

**Offline terrain viewer** renders an original mountain landscape. Use the virtual stick to fly over the islands and swipe to look around, switch between daylight and night, pause the animation or select a 30/60 FPS cap. The counter measures the preview render loop. No accounts, network permissions or game assets. There is no survival gameplay, game launcher or multiplayer in this build.

## Cài đặt và mở bản đồ mẫu 0.8.7.1

Mở tệp .apk đã ký bằng trình quản lý tệp Android. Sau khi cài, chọn **Dữ liệu → Kiểm tra… → Mở bản đồ mẫu**. APK đã chứa vùng mẫu tự tạo. Tệp .mca là dữ liệu để mở bên trong Falcon. Tệp ZIP mã nguồn dành cho người muốn tự biên dịch.

## Bản đồ độ cao 0.8.7

Chọn **Dữ liệu → Kiểm tra… → Bản đồ độ cao · .mca** và mở một tệp `r.x.z.mca` trong thư mục `region` của bản lưu Java. Không chọn tệp cùng tên trong `entities` hay `poi`. Tệp nguồn chỉ được mở để đọc. Ứng dụng dùng bản sao trong bộ nhớ đệm và xóa sau khi đọc xong. Chức năng này độc lập với bộ nhập JAR.

Kéo để di chuyển, dùng hai ngón để phóng to và chạm để xem X, Z, Y. Nút **Toàn vùng** đưa bản đồ về tỉ lệ ban đầu. Màu chuyển từ xanh đậm ở vùng thấp sang kem ở vùng cao theo phạm vi từng tệp. Màu không xác định loại khối. Vùng thiếu dữ liệu có màu nền phẳng. Y là độ cao bề mặt đã lưu, có thể bao gồm tán cây hoặc công trình.

Bộ đọc hỗ trợ tệp tối đa 64 MiB, chunk nội tuyến dạng thô, zlib hoặc GZIP tối đa 4 MiB sau giải nén. Cần các trường xPos, yPos, zPos và Heightmaps.WORLD_SURFACE gồm 37 số 64 bit, mỗi số chứa tối đa 7 giá trị 9 bit. Các mục LZ4, tệp ngoài .mcc và cấu trúc khác bị bỏ qua. Bộ đếm bỏ qua chỉ tính mục có thông tin vị trí. Không dựng lại thế giới từ seed.

[Kiểm thử 0.8.7](docs/arm64-0.8.7.txt) · [Bản dựng Android](https://github.com/taodaivn2009-sudo/falcon-android/actions/runs/52261809861) · [Tài liệu định dạng vùng](https://minecraft.wiki/w/Region_file_format)

Để tạo vùng mẫu tổng hợp, chạy từ thư mục dự án trên Linux sau khi cài các phụ thuộc của bộ thử JNI.

```sh
bash tests/import.sh
java -ea -cp build/install85:build/import-json.jar org.community.falcon.RegionTest generate
```

Kết quả nằm tại `build/Falcon-Demo.mca` và `build/map.argb` (512 × 512). Dùng tệp mẫu trực tiếp trong trình xem. Không đưa tệp mẫu vào bản lưu.

## Kiểm tra dữ liệu 0.8.6

Chọn **Dữ liệu → Kiểm tra…**.

- **Quét bộ đang cài** dùng Falcon ResourceSource để mở tệp ngôn ngữ Anh, Việt và danh mục âm thanh. Nếu đã nhập ZIP có asset-index.json, ứng dụng đọc lại kích thước và SHA-1 của từng mục trong danh mục đã lưu. Khi có lỗi, báo cáo ghi đường dẫn đầu tiên. Quét không thay đổi bộ đang cài.
- **Đọc thế giới · level.dat** cho phép chọn tệp Java NBT thô hoặc GZIP tối đa 8 MiB. Ứng dụng đọc tên, phiên bản, DataVersion, chế độ và seed nếu có. Dấu gạch ngang biểu thị trường bị thiếu hoặc không đọc được.
- [Tệp thử tự tạo](examples/inspection/Falcon-Demo-level.dat) chỉ chứa thông tin minh họa. Chọn trực tiếp qua trình chọn tệp. Không chép đè level.dat trong bản lưu.
- [Kết quả kiểm thử 0.8.6](docs/arm64-0.8.6.txt). Kiểm tra tệp chưa xác nhận được khả năng chơi.

## Chuẩn bị dữ liệu 26.4

Ứng dụng dùng tệp của người chơi, không yêu cầu quyền mạng. Chọn **Dữ liệu → Nhập…**. Có hai cách nhập độc lập. Lần nhập thành công tiếp theo thay toàn bộ bộ dữ liệu trước.

1. **JAR** nhận client 26.4 giao thức 777, tối đa 128 MiB. Java và Falcon C++ cùng đọc version.json. Ứng dụng lưu assets, data và version.json. Kho tài nguyên bên ngoài vẫn thiếu.
2. **ZIP** nhận cả JAR và tài nguyên ngoài. Nếu có sẵn thư mục cài trên máy tính, có thể chạy lệnh bên dưới bằng Python 3. Dùng đường dẫn tới thư mục chứa cả versions và assets. Giữ ZIP trên thiết bị cá nhân.

```sh
python3 scripts/prepare_26_4.py "/path/to/.minecraft" "private-26.4.zip"
```

ZIP chứa versions/26.4/26.4.jar, versions/26.4/26.4.json, assets/indexes/&lt;id&gt;.json và các tệp assets/objects cần thiết. Công cụ không gom thư mục tài khoản, bản đồ hay mod. Giới hạn ZIP 1,5 GiB. Khi nhập cần thêm dung lượng cho dữ liệu giải nén và bộ cũ. Ứng dụng so sánh kích thước và SHA-1 theo danh mục trong gói. Việc đối chiếu này không xác minh nguồn gốc gói. Chỉ dùng nguồn bạn tin cậy.

**Chưa thể mở thế giới 26.4.** Còn thiếu bảng dữ liệu đúng phiên bản, tích hợp phiên chơi, kết xuất thế giới và kiểm tra đầu vào trên thiết bị. Không dùng bảng 26.3 thay cho 26.4. [Phạm vi kiểm tra 0.8.5](docs/arm64-0.8.5.md).

## Bay và điều khiển

- **Đua 8 vòng** mở đường bay tính giờ trên quần đảo. Bay thẳng để qua vòng đầu, sau đó dùng chỉ dẫn trái, phải và độ cao. Có thể bay ngược qua vòng đã lỡ. Tạm dừng để ngừng đồng hồ. Kỷ lục lưu trên thiết bị.
- **Bay tự do** cho phép lưu và khôi phục vị trí. Trong cuộc đua, ứng dụng ẩn mục này để tránh dịch chuyển tức thời.
- Dùng cần ảo hoặc bàn phím vật lý W/A/S/D, Space, Shift trái và Ctrl trái. Vuốt để nhìn quanh. Có thể nhập một phần bố cục Zalith Launcher 2 như hướng dẫn bên dưới.
- **Dữ liệu → Kiểm tra… → Xem phiên bản JAR** đọc thông tin phiên bản, giao thức và dữ liệu thế giới từ version.json trong tệp do bạn chọn. Ứng dụng tạo bản sao tạm trong thư mục riêng rồi xóa sau khi đọc. Giới hạn tệp 128 MiB và metadata 64 KiB. Dữ liệu do tệp tự khai báo. Ứng dụng không thực thi mã JAR.

## Lộ trình cộng đồng

Mục tiêu 0.9 là kiểm chứng khả năng chơi Java 26.4. Cần có bằng chứng chạy phiên chơi trên thiết bị, điều khiển, hiển thị và thoát an toàn trước khi xác nhận hỗ trợ. 0.9.0-alpha.3 chưa tích hợp phiên chơi đó. 1.0 là mốc dự kiến phát hành chính thức sau khi kiểm tra độ ổn định.

## Requirements

Android 9 or later on ARM64 with a Vulkan 1.3 driver, dynamic rendering, synchronization2 and the texture formats required by Falcon. Some devices on older Android versions lack the required driver.

## Build on Linux x86-64

Install JDK 17, Android command-line tools, glslang-tools and zip. Set ANDROID_HOME to the SDK root. Use a private signing key of your own for installation and updates.

```sh
sdkmanager "platforms;android-35" "build-tools;35.0.0" "ndk;27.2.12479018"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
./build.sh
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks "$HOME/falcon.jks" --out build/falcon.apk build/falcon-unsigned.apk
```

CI only produces unsigned APKs. Keep your signing keys outside the repository.

## Implementation and tests

- [Upstream revision](https://github.com/itarqos5/Falcon/tree/7df41e7cf7db014c9df53ad88a99277b74470c1e/src/vulkan) provides the device selection, Vulkan resources, synchronization and swapchain in `native/falcon`. The Android adapter replaces GLFW with libvulkan and ANativeWindow.
- The Java Activity owns the SurfaceView. A worker thread calls the C++ renderer via JNI. The shader sources live in `shaders/`.
- The standalone Android executable `build/smoke` needs libfalcon.so from the APK on its library path. Run it in a writable directory. It presents 48 frames to two AImageReader surfaces, checks day/night RGB sums, compares frames with and without the first ring and saves seven PPM files. It does not exercise the Activity.
- For device QA, check first launch, swipe, toggles, the back button, rotation, background and resume. Report your device, Android version, GPU, Vulkan version and the steps to reproduce.

Contributions welcome through issues and pull requests. Please use original assets and omit private credentials. See [NOTICE](NOTICE) and [LICENSE](LICENSE).

## Điều khiển (0.4)

- Chọn **Điều khiển → Chỉnh sửa**. Kéo để di chuyển, chạm để chọn rồi bấm **−** hoặc **+**. **Phím** cho phép bật và ẩn từng nút. **Đặt lại** khôi phục bố cục mặc định trong bản nháp. **Lưu** ghi thay đổi trên máy, **Hủy** quay lại bố cục đã lưu.
- Cần ảo hoặc W/A/S/D điều khiển hướng bay. Giữ **Lên** (Space) hoặc **Xuống** (Shift trái) để đổi độ cao từ 6,5 đến 16. **Nhanh** (Ctrl trái) tăng gấp đôi tốc độ ngang. Vuốt ngoài nút để xoay camera.
- **Điều khiển → Nhập JSON** đọc [bố cục Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2/blob/main/ZalithLauncher/src/main/assets/default_layout.json) tối đa 1 MiB. Thao tác nhập lưu ngay các mục hỗ trợ. Các vị trí khác giữ nguyên. Ứng dụng đọc cần ảo và nút đơn đầu tiên của mỗi phím trên các lớp không ẩn. Kích thước nút tròn dựa trên chiều cao phần trăm nếu tham chiếu chiều cao màn hình. Vùng trên dành cho thanh công cụ.
- Chưa hỗ trợ macro, chế độ bật/tắt, kiểu nút gốc hay chuyển lớp. Bộ đọc JSON độc lập, không đóng gói mã hoặc tài nguyên của Zalith.

The original island shader traces a height field from a free camera. Rendering is capped at 1280×720 to bound memory use. Flight uses its own scenery. Imported client data stays separate.

## Performance and camera (0.3)

Chọn **Cài đặt** để đổi độ phân giải tối đa, độ nhạy từ 50% đến 200% và bật hoặc tắt làm mượt camera. Ứng dụng giữ tỷ lệ màn hình, lưu lựa chọn trên máy và giữ vị trí khi tạm chuyển ứng dụng. Tạm dừng sẽ ngừng gửi khung hình mới cho Vulkan sau khung cuối. Menu giới hạn ở 30 FPS.

The fullscreen shader skips empty space above the highest terrace. Its pass needs only a color buffer. The standalone `build/bench` uses the same library path as `build/smoke`. It traces a fixed flight at 1280×720 with 20 warm-up frames and 100 measured frames. Report median and p95 wall time through CPU image acquisition. This includes synchronization and polling overhead and excludes the Java UI and display compositor.

## Tài nguyên (0.5)

Vào **Tài nguyên** và chọn bảng màu để bay thử. **Áp dụng** lưu lựa chọn trên máy. **Hủy** quay lại thư viện với gói cũ. **Gỡ** xóa bản nhập trong ứng dụng và giữ nguyên tệp nguồn. Gỡ gói đang dùng sẽ đưa cảnh về mặc định.

Bản thử này dùng định dạng Falcon riêng cho màu môi trường và họa tiết địa hình. Chưa hỗ trợ resource pack của Minecraft. Có sẵn hai gói trong [packs](packs). Để tự tạo gói, sửa [ví dụ Đảo tuyết](examples/falcon.json) và chọn **Nhập JSON / ZIP**.

- JSON UTF-8 tối đa 16 KiB, hoặc ZIP tối đa 64 KiB chỉ chứa một tệp `falcon.json` ở thư mục gốc.
- Dùng `format` bằng 1 và `name` dài 1–40 ký tự. Tám màu dạng `#RRGGBB` gồm `sky`, `horizon`, `water`, `shore`, `low`, `high`, `stone`, `cliff`.
- `tile` là tám chuỗi, mỗi chuỗi gồm tám chữ số thập lục phân từ 0 đến F. Giá trị 8 giữ nguyên màu, số nhỏ hơn làm tối và số lớn hơn làm sáng. Họa tiết lặp trên đất và vách đá.
- Lưu tối đa 16 gói nhập. Nếu màu và họa tiết trùng một gói đã có, ứng dụng sẽ mở gói đó.

For the desktop parser test, set JSON_JAR to the local path of org.json:json:20240303, then run the commands below. The APK uses Android's built-in org.json. The test writes two 64-byte material files for the optional argument of the ARM64 smoke test, e.g. `./smoke aurora.bin`.

```sh
mkdir -p build/packtests
javac -encoding UTF-8 -cp "$JSON_JAR" -d build/packtests src/org/community/falcon/ScenePack.java tests/PackTest.java
java -cp "build/packtests:$JSON_JAR" org.community.falcon.PackTest
```

## ARM64 (0.6)

Mở **Giới thiệu → Kiểm tra ARM64**. Ứng dụng kiểm tra phép biến đổi và góc quay, UTF-8, cấu hình trong bộ nhớ, mã tài nguyên và khả năng đọc SPIR-V. Nút **Sao chép** đưa kết quả cùng tên máy và thông tin GPU hiện có vào bộ nhớ tạm. Các bài thử sử dụng năm mô-đun C++ nguyên bản trong `native/upstream` và hai shader của bản thử. Các mô-đun này được tích hợp để chẩn đoán. Kết quả 5/5 chưa xác nhận khả năng mở thế giới hay kết nối máy chủ.

### Reproducing the wider build check

On Linux x86-64 with Android NDK 27.2.12479018, set ANDROID_NDK_HOME and run `tools/arm64-check.sh`, or start the **Falcon upstream ARM64 checks** workflow. The script fetches the pinned source and verifies hashes. It compiles selected translation units independently for API 28. See `build/arm64-check/out/units.txt` for each result, even on a green CI run. This inventory includes the base, Vulkan, UI, audio, render, packs and top-level client sources. It excludes the full gameplay tree, launcher, generated icon, wasm3 runtime dependency and final desktop linking. GLFW headers alone do not supply a working Android window backend.

The `shaders` and `log-test` executables are separate upstream tests. Both target API 28. The patched log test omits native backtrace capture below API 33. Run each in a private writable Android directory with TMPDIR set to a fresh subdirectory. The shader test reads SPIR-V metadata without rendering. The Android APK and its own smoke tests build separately with `build.sh`.

[Xem kết quả kiểm tra ARM64 bản 0.6.0](docs/arm64-0.6.0.md)

## Landscape presentation (0.6.1)

The menu and flight scene produce upright Android window coordinates. Their swapchain uses the SurfaceView buffer size and identity pre-transform so Android handles screen rotation. Rebuild on resize or an out-of-date swapchain. A persistent suboptimal status alone does not trigger recreation.

Run `build/orientation` alongside the ARM64 smoke test. It injects four simulated transform hints, checks the actual swapchain parameters and compares GPU readbacks of both scenes at 1280×590. It also checks that a suboptimal presentation does not cause repeated recreation. For display QA, launch in both landscape orientations, rotate while flying and verify the horizon, sun and terrain orientation against the Android controls.

## Vị trí bay (0.7.0)

Chọn **Bay tự do → Vị trí**. Ứng dụng lưu một điểm gồm tọa độ, độ cao và hướng nhìn vào thư mục riêng bằng OptionsFile của Falcon. Lưu lần nữa sẽ ghi đè điểm cũ. Về điểm xuất phát vẫn giữ điểm đã lưu. Xóa dữ liệu ứng dụng sẽ xóa điểm này.

**Giới thiệu → Kiểm tra ARM64** hiển thị thêm RAM thường trú (RSS) của tiến trình khi đọc được.

[Xem phạm vi kiểm thử và kết quả bản 0.7.0](docs/arm64-0.7.0.md)

[Kiểm thử ARM64 và mô phỏng đường đua 0.8](docs/arm64-0.8.0.md)
