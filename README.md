# Falcon Android

Bản chuyển thử nghiệm phần đồ họa Vulkan của [Falcon](https://github.com/itarqos5/Falcon) sang Android ARM64. Mã nguồn mở miễn phí theo Apache 2.0. Dự án độc lập do cộng đồng phát triển.

**0.1.0 · Graphics preview** renders an original mountain landscape. Swipe to pan, switch between daylight and night, pause the animation or select a 30/60 FPS cap. The counter measures the preview render loop. No accounts, network permissions or game assets. There is no playable world, game launcher or multiplayer in this build.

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
- The standalone Android executable `build/smoke` needs libfalcon.so from the APK on its library path. Run it in a writable directory. It presents 48 frames to two AImageReader surfaces, checks day/night RGB sums and saves two PPM files. It does not exercise the Activity.
- For device QA, check first launch, swipe, toggles, the back button, rotation, background and resume. Report your device, Android version, GPU, Vulkan version and the steps to reproduce.

Contributions welcome through issues and pull requests. Please use original assets and omit private credentials. See [NOTICE](NOTICE) and [LICENSE](LICENSE).
