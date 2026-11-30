# Native pool, dispatch and experimental compute

Large matrix JNI operations use exclusive 64-byte-aligned blocks (3 x 16384 doubles); admission reserves the entire 384 KiB block. At most one idle block is retained outside the 2 MiB active scratch budget; normal total scratch payload can reach 2 MiB + 384 KiB. Memory pressure releases idle storage and disables retention; already running operations complete. Small matrices keep exact-size per-call vectors. Output never aliases pooled storage. Pool counters are visible in DEVICE. Allocations can still fail, and the budget excludes JVM and allocator overhead.

Rust selects AVX2, SSE2, NEON or scalar once per multiply, with scalar tails. Tile shapes depend on matrix dimensions; no calibrated cache or speed claim. Integer-domain dot products are an independent exact reference. ThreadSanitizer runs host C++ pool/budget tests separately from ASan. Miri and fuzzing remain enabled.

SVE is an isolated cross-compiled Android C++ prototype, with runtime HWCAP check in the baseline harness, not a production Rust backend. To run on a compatible ARM64 device: build with `bash scripts/build_sve_prototype.sh`, push `build/sve-prototype/sve-test` to /data/local/tmp, then execute via adb. Exit 77 means unsupported. No SVE physical run claimed.

Perfetto: `bash scripts/profile_perfetto_native.sh SERIAL 45` while exercising PocketLab in the foreground on a debuggable device. Verify actual heapprofd events and process identity; sample traces are not leak proofs.

Vulkan prototype: compile `vulkan_vector.comp` to SPIR-V and run `vulkan_test.cpp` linked to libvulkan. Queries compute queues and shaderFloat64; uses coherent bounded storage, host/compute synchronization and a CPU reference plus untouched guard. CI forces Mesa lavapipe software Vulkan, not actual GPU hardware. This prototype is not part of the Android APK and is not eligible for automatic dispatch. Physical Android Vulkan driver, precision, performance, energy and failure-path validation remain prerequisites.
