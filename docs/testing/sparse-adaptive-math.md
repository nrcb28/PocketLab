# Sparse and adaptive math
Canonical CSR matrix: up to 4096 rows and columns, 65536 supplied entries, sorted indices, duplicate summation and zero removal, transpose and compensated matrix-vector products. API transpose not exposed as a separate UI mode. No dense expansion or sparse factorization. Managed Kotlin implementation; native acceleration and CSC storage remain pending.
Adaptive coupled RK4 step doubling: up to 8 states in API, 2 autonomous variables in UI, local absolute/relative tolerances, bounded attempts, explicit stop status and cooperative cancellation. Not a stiff solver and not a certified global error bound.
Symbolic repeated integration by parts for x^n times exp/sin/cos of affine argument, 1 <= n <= 12, bounded output. No general integrator or partial fractions claim. Tests compare against derivative and analytic solutions.
New labels Spanish/English; English fallback elsewhere. Device validation and benchmarks pending.
