# PocketLab: interfaz guiada

Cambios sobre validation/alpha11: navegación compacta, contraste de barras del sistema, inicio con accesos descriptivos, ayuda desplegable de sensores, herramientas, adquisición, sesiones y redes. No se modifican motores ni permisos.

## Verificación pendiente en CI/dispositivo
- Compilar :app:assembleDebug, :app:lintDebug y :core:domain:test.
- Revisar navegación, Atrás, fuente al 100%, 150% y 200%, temas claro/oscuro, español e inglés.
- Abrir los 18 instrumentos, incluso los no disponibles; comprobar que Medir/Grabar solo se activan con hardware disponible.
- Abrir las 14 herramientas, verificar textos y controles reales.
- Comprobar Wi-Fi, BLE, simulación local, servicio autorizado, sesiones, exportación y calibración sin regresiones.
- Las nuevas cadenas están en español e inglés; los seis idiomas restantes tienen ayuda nueva en inglés como respaldo explícito hasta disponer de traducciones nativas. Las cadenas anteriores se mantienen.

## Segunda ampliación de UX
- Cambiar modo principiante/avanzado y reiniciar la app: la selección debe persistir; los detalles siguen accesibles.
- Buscar por términos con y sin acento, abrir instrumentos y herramientas desde el centro de ayuda, volver con Atrás.
- Verificar las 18 categorías de instrumentos y sus ejemplos, los 14 enlaces de herramientas y las definiciones offline.
- Verificar permisos Android sin solicitar permisos nuevos al abrir ayuda.
- Comprobar gráfica de señal y FFT, calidad baja y desconocida, y que las estadísticas permanezcan accesibles.

## Asistente y personalización
- Ejecutar LabAdvisorTest; comprobar avisos simultáneos, sin muestras, filtros de dificultad y cursor.
- Seleccionar hasta cuatro accesos, cerrar la app y comprobar persistencia.
- Probar recomendaciones completas y parciales; no iniciar automáticamente la adquisición.
- Diagnóstico de disponibilidad: probar permisos denegados y concedidos, GPS y BLE sin periférico; no confundir disponibilidad con sensor calibrado.
- Inspeccionar la gráfica con el cursor y verificar que no une valores no finitos; el cursor usa orden de muestra y no reconstruye tiempos.
- Asistente determinista local, sin modelo generativo ni diagnóstico metrológico.

## Guided autocalibration
- Unit tests: AutoCalibrationTest. Device tests: horizontal face-up accelerometer, stationary gyro and linear acceleration; reject movement, upside-down accelerometer, low quality, insufficient data and excessive offsets.
- Confirm offset preview replaces rather than adds to existing offsets; gravity remains in accelerometer readings; verify cancellation, screen change, background, stale settings, reset and persistence. No factory calibration or scale correction.
- Verify no session created, no calibration capture concurrent with acquisition, and no existing profiles altered without confirmation. Compare PDF descriptions, overlay toggles and local question library.
- Generative on-device model is not implemented; local questions are a searchable fixed knowledge base.

## Advanced calibration, on-device model and energy
- ExtendedCalibrationTest: six distinct poses; no scale correction is applied. Magnetometer min/max offset only; check full 3D coverage away from metal; no soft-iron correction. External scalar references: reject insufficient events, unstable and implausible values.
- Check 20-entry backup history, restore confirmation, per-sensor successful-check date and 30-day manual review notice. No hidden or background calibration. Test cancellation and thermal interruptions.
- Gemini Nano via Google ML Kit prompt beta4; default full build includes it, use -PpocketlabLocalAi=false for core-only build. Device compatibility is conditional; check status, explicit download, offline generation after assets, cancellation/background, no coordinate/audio/image identifiers in optional summary, and deterministic help fallback. Never label generated output as measured data. Official SDK: https://developers.google.com/ml-kit/genai/prompt/android/get-started
- Verify both build configurations, dependency resolution, merged manifest, physical AICore devices and unavailable devices; measure actual energy use on hardware before claiming savings.
- Energy mode reduces rendering/publishing frequency only; test recording counts against normal mode, thermal response and persisted preference. Validate science category search and radio section headers at large font sizes.

## Full-build compatibility fix
- At b343cd4, Core compiled, passed domain tests and lint, and APK signature verification passed. Full failed at Kotlin metadata (ML Kit beta4 uses Kotlin 2.3); upgrade to Kotlin 2.3.21, AGP 8.13.2, Gradle 8.13. Pin coroutines Android 1.11.0 for the documented ML Kit download/cancel issue. Validate both variants before publishing; do not skip Kotlin metadata checks.

## Room annotation processor compatibility
- Run 46315774253 attempt 1 failed in :app:kaptDebugKotlin before Full was reached: Room 2.6.1's metadata reader rejected Kotlin 2.3.0 metadata (maximum 2.0.0). Replace KAPT with KSP 2.3.9 and update Room runtime/compiler together to 2.8.5. No schema, database name, app identifier or minSdk changes; no destructive migration or metadata-check bypass. Validate existing DB opens and retains session/calibration rows on upgrade, both Core and Full builds, and emulator tests before release.

## Beta07
- HistoricalAnalysisTest: weighted block mean, bounds, no interpolation across gaps, invalid data and overflow rejection, relative change. UI: interval analysis uses only complete blocks and never claims reconstructed samples; check cursor gaps, filter/sort/history selection, global search and completion notices.
- Check version code 26 / beta07 and Core versus Full build metadata. Test upgrade from beta06 without clearing data (matching debug signing key required). AI question and optional-summary consent kept in transient Compose state, not rememberSaveable.

## Beta08 — scale correction and reusable protocols
- Optional per-axis accelerometer scale after six-face capture, (raw-offset)/scale; no cross-axis correction. Test legacy profiles (identity scale), finite bounds, retained gravity, quick/manual/reset clearing previous scale, profile backup/restore including scale and metadata export. Reserved calibration row key scale:ACCELEROMETER; no Room schema migration. Earlier versions ignore this row and may remove it on save, so downgrade is not recommended.
- Custom protocols: 30 local templates, save title, instruments, duration, description, tags; confirm load/delete, reject missing hardware, never start acquisition automatically. Verify reopening and data persistence; existing recorded sessions are untouched.

## Beta09 — advanced local mathematics
- AdvancedMathTest covers precedence, complex arithmetic, derivatives, integrals, bisection, invalid expressions, graph gaps, singular linear systems and Dijkstra. Inputs and computational bounds are explicit, no code evaluation. Test graph ranges and discontinuities; numerical methods are approximate and do not guarantee all singularities or convergence. Test UI cancellation and transient history. No network or AI dependency.

## Beta10 mathematics laboratory
- Exact rational polynomial differentiation/integration and Taylor about rational centers, not general CAS. RK4 scalar first-order ODE; normalized 3D wireframe; inverse up to 8x8; eigenpairs of symmetric 2x2 only. DFT unnormalized bins; finite-window Laplace; bounded two-variable linear program; truth mask, integer bases and seeded Monte Carlo. BFS/DFS, Prim/Kruskal forests and Floyd-Warshall. Historical regression on equally weighted block means, not raw samples. Test each example, invalid input, cancellation and graph visibility. Beta09 complex test failed on signed-zero branch; canonicalize zero argument for principal log.

- Symbolic elementary derivatives use product/quotient/chain and literal powers; elementary primitives are limited to supported sums, constants, powers of x and selected functions of x. Results valid only on real domains where expressions are defined; unsupported cases fail explicitly. Boolean expression tables support A-D, ! & ^ | and parentheses.

- Exact Taylor via truncated rational formal power series, degree 0–16. Supports rational arithmetic, integer powers, exp/sin/cos at zero, ln/sqrt at one, composition and rational centers satisfying these expansion conditions. No arbitrary transcendental constants or convergence guarantee. Test exp(x)*sin(x), ln(1-x), sqrt(1+x), inverse series and singular rejection.

## Beta11 precision mathematics
- Fix beta10 compile failure in BooleanLogic: convert filtered String to List before distinct/sorted. Add adaptive composite Simpson integration with explicit estimated error, convergence flag and evaluation limits; root scanning verifies residual and cannot guarantee all roots; Jacobi eigenpairs for symmetric real matrices up to 8x8, residual validation. Extended symbolic powers on positive real base and elementary primitives with structurally affine arguments. Tests in PrecisionMathTest. Validate both build variants and no silent claims of exact numerical results.

## Beta12 — computational kernels
- ExactArithmetic: checked 4096-bit integer budget, decimal MathContext 2–200 digits, combinatorics/modular power; rational cross-cancellation and polynomial expansion/division. FastSignalMath: flat DoubleArray radix-2 FFT/IFFT and zero-padded convolution, finite input/output bounds and checked sizing. DenseMath: partial-pivot LU, Householder QR, normalized polynomial regression; one-sided Jacobi SVD (thin, tall/square). CalculusKernels: finite limits, gradient, damped Newton and nonlinear systems, descent with residual/stationary indication. All long calculations run on Dispatchers.Default; input/output limits; no unbounded native memory. Tests in KernelMathTest and CalculusKernelsTest. Verify CI, benchmark actual phone and profile before claiming speedups. No native ABI introduced in this commit.

## Optional native FFT backend
- Build with -PpocketlabNativeMath=true (NDK 27.2.12479018, CMake 3.22.1). Default APK stays independent of NDK. JNI implements bounded FFT/IFFT for arm64-v8a, armeabi-v7a and x86_64. C++ std::vector, validated power-of-two sizes, checked finite values, exception handling, stack protection and no raw manual allocations. Kotlin performs a startup parity check and fallback; UI reports the actual backend. Native workflow runs host ASan/UBSan tests and packages optional Full Native APK. This does not accelerate every mathematical operation, nor demonstrate speedups before profiling.

## Beta13 optimization and graphics
- Fix beta12 LU formatting syntax. Add rational roots and exact rational-function cancellation (original excluded domain retained), primal simplex with feasible origin only, approximate normal/binomial/Poisson and bilateral Z/sign tests, parametric/polar curve sampling and 3D rotation. Tests in OptimizationStatisticsTest. Limits and convergence warnings documented in the UI.

## Beta13 native acceleration and benchmarking
- Optional Rust FFT staticlib, no dependencies; numerical implementation uses safe slices, FFI boundary checks alignment, length, overlap and checked arithmetic, with caller ownership contract. C++ ARM64 NEON FP64 butterfly pairs, scalar fallback elsewhere. Native and Kotlin cache one twiddle plan per thread; JNI reuses bounded buffers. Native build with -PpocketlabNativeMath=true -PpocketlabRustMath=true after scripts/build_rust_math.sh. Benchmark runs same FFT inputs, warmups, median timings including JNI overhead and relative-error parity; unavailable backend explicitly reported, no fake fallback timings. Parallel batch of eight independent Kotlin FFTs with 1–4 workers bounded by available processors. Does not claim parallel acceleration of one FFT or measured speedups before device runs. Validate native host tests, Rust tests, ABI builds and actual phone benchmarks. No native code is required by standard APK.

## Beta14 inference and two-phase optimization
- Separate two-phase simplex supports negative RHS with artificial variable, bounded pivots and normalized residual/objective checks. Distinguishes infeasible, unbounded, optimum and numerical/iteration failures. No claims of exact optimality; ill-conditioned problems may fail. Added Student t and chi-square tails (bounded incomplete beta/gamma), one-sample and Welch t tests and chi-square goodness-of-fit with explicit assumptions. Tests in AdvancedInferenceTest. Existing simplex and statistical operations retained.

## Beta14 stabilization gate
- Do not advance to new features until the same commit passes conventional Core/Full, native Full and Android API 29–36 matrix. Added Android NativeMathIntegrationTest: mandatory JNI execution when packaged, independent direct DFT reference for complex forward/inverse cases, maximum-length round trip, cache size/direction reuse, input immutability, rejection of invalid input and simultaneous worker isolation. Native workflow runs these on API35 x86_64 before publishing its APK. Host and emulator checks do not certify ARM64 NEON on physical hardware: a physical ARM64 run, sensor smoke tests and benchmark remain necessary for device-specific release confidence. No promise of zero defects.
