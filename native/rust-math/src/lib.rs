//! Bounded FFT and linear algebra. Unsafe code is limited to checked FFI and SIMD boundaries.
#![deny(unsafe_op_in_unsafe_fn)]
use std::f64::consts::PI;
const MAX:usize=16384;
fn valid(n:usize)->bool { (2..=MAX).contains(&n)&&n.is_power_of_two() }
pub fn fft(re:&mut [f64],im:&mut [f64],inverse:bool)->bool {
    let n=re.len();
    if !valid(n)||im.len()!=n||re.iter().chain(im.iter()).any(|x|!x.is_finite()||x.abs()>1e100){return false}
    let bits=n.trailing_zeros();
    for i in 0..n {let j=i.reverse_bits()>>(usize::BITS-bits);if i<j{re.swap(i,j);im.swap(i,j)}}
    let sign=if inverse{1.0}else{-1.0};
    let mut len=2;
    loop{
        let half=len/2;
        for j in 0..half{
            let theta=sign*2.0*PI*(j as f64)/(len as f64);
            let (s,c)=theta.sin_cos();
            for base in (0..n).step_by(len){
                let u=base+j;let v=u+half;
                let r=c*re[v]-s*im[v];let q=c*im[v]+s*re[v];
                re[v]=re[u]-r;im[v]=im[u]-q;re[u]+=r;im[u]+=q;
            }
        }
        if len==n{break}
        len*=2;
    }
    if inverse{for x in re.iter_mut().chain(im.iter_mut()){*x/=n as f64}}
    re.iter().chain(im.iter()).all(|x|x.is_finite())
}
// Checked metadata cannot establish pointer provenance or actual allocation size.
// The FFI caller remains responsible for allocation validity and exclusive writable access.
fn checked_range<T>(p:*const T,n:usize)->Option<(usize,usize)> {
    if p.is_null() || n==0 || !p.is_aligned() { return None; }
    let bytes=n.checked_mul(std::mem::size_of::<T>())?;
    if bytes>isize::MAX as usize { return None; }
    let start=p.addr();
    Some((start,start.checked_add(bytes)?))
}
fn overlaps(a:(usize,usize),b:(usize,usize))->bool { a.0<b.1 && b.0<a.1 }
/// # Safety
/// Caller supplies live, initialized, writable arrays of the declared lengths.
/// Arrays must not be accessed concurrently. Length checks do not prove allocation validity.
#[no_mangle]
pub unsafe extern "C" fn pocketlab_rust_fft(re:*mut f64,re_len:usize,im:*mut f64,im_len:usize,inverse:bool)->i32{
    if !valid(re_len)||im_len!=re_len {return 1}
    let (Some(a),Some(b))=(checked_range(re,re_len),checked_range(im,im_len)) else {return 1;};
    if overlaps(a,b){return 1}
    let r=unsafe{std::slice::from_raw_parts_mut(re,re_len)};
    let i=unsafe{std::slice::from_raw_parts_mut(im,im_len)};
    if fft(r,i,inverse){0}else{2}
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]fn roundtrip(){let mut re:Vec<f64>=(0..64).map(|i|(i as f64*0.2).sin()).collect();let orig=re.clone();let mut im=vec![0.0;64];assert!(fft(&mut re,&mut im,false));assert!(fft(&mut re,&mut im,true));for i in 0..64{assert!((re[i]-orig[i]).abs()<1e-10);assert!(im[i].abs()<1e-10)}}
    #[test]fn invalid(){assert!(!fft(&mut [1.0,2.0,3.0],&mut [0.0;3],false));assert!(!fft(&mut [f64::NAN,1.0],&mut [0.0;2],false))}
    #[test]fn alias(){let mut a=[1.0,2.0];assert_eq!(unsafe{pocketlab_rust_fft(a.as_mut_ptr(),2,a.as_mut_ptr(),2,false)},1)}
    #[test]fn ffi_fft_metadata(){
        let mut a=[1.,2.,3.,4.,5.,6.,7.,8.];
        let p=a.as_mut_ptr();
        assert_eq!(unsafe{pocketlab_rust_fft(p,4,p.add(2),4,false)},1);
        assert_eq!(unsafe{pocketlab_rust_fft(p,4,p.add(4),2,false)},1);
        assert_eq!(unsafe{pocketlab_rust_fft(p,usize::MAX,p.add(4),4,false)},1);
        let misaligned=p.cast::<u8>().wrapping_add(1).cast::<f64>();
        assert_eq!(unsafe{pocketlab_rust_fft(misaligned,4,p.add(4),4,false)},1);
        assert_eq!(a,[1.,2.,3.,4.,5.,6.,7.,8.]);
        let p=a.as_mut_ptr();
        assert_eq!(unsafe{pocketlab_rust_fft(p,4,p.add(4),4,false)},0);
        assert_eq!(a[0],10.);
        assert_eq!(a[4],26.);
    }
    #[test]fn max_size(){let mut a=vec![1.0;MAX];let mut b=vec![0.0;MAX];assert!(fft(&mut a,&mut b,false));assert_eq!(a[0],MAX as f64);assert!(fft(&mut a,&mut b,true));assert!((a[MAX-1]-1.0).abs()<1e-10)}
}


pub mod linalg {
    pub const MAX_DIM: usize = 128;
    const MAX_VALUE: f64 = 1e100;
    const PIVOT_TOL: f64 = 1e-12;
    #[derive(Debug, Clone, Copy, PartialEq, Eq)]
    #[repr(i32)]
    pub enum Error { Invalid = 1, Singular = 2, NonFinite = 3 }
    fn dim(n: usize) -> bool { (1..=MAX_DIM).contains(&n) }
    fn bounded(x: &[f64]) -> bool { x.iter().all(|v| v.is_finite() && v.abs() <= MAX_VALUE) }
    pub fn multiply(a: &[f64], b: &[f64], out: &mut [f64], m: usize, k: usize, n: usize) -> Result<(), Error> {
        if !dim(m) || !dim(k) || !dim(n) || a.len()!=m*k || b.len()!=k*n || out.len()!=m*n || !bounded(a) || !bounded(b) {
            return Err(Error::Invalid);
        }
        out.fill(0.0);
        // Shape-dependent bounded tiles; no timing or cache-size claim.
        // The inner index remains monotonic for each result.
        let (row,inner,col)=tile_shape(m,k,n);
        let kernel=select_kernel();
        for ib in (0..m).step_by(row) {
            for pb in (0..k).step_by(inner) {
                for jb in (0..n).step_by(col) {
                    let end=(jb+col).min(n);
                    for i in ib..(ib+row).min(m) {
                        let dst=&mut out[i*n+jb..i*n+end];
                        for p in pb..(pb+inner).min(k) {
                            axpy_with(kernel,dst,&b[p*n+jb..p*n+end],a[i*k+p]);
                        }
                    }
                }
            }
        }
        if out.iter().all(|x|x.is_finite()) { Ok(()) } else { Err(Error::NonFinite) }
    }
    fn scalar_axpy(dst:&mut [f64], src:&[f64], v:f64) {
        for (d,s) in dst.iter_mut().zip(src) { *d += v * *s; }
    }
    fn tile_shape(m:usize,k:usize,n:usize)->(usize,usize,usize){
        if m<=8&&k<=32&&n<=32 {(m,k,n)}
        else if n<=8 {(32,k.min(64),n)}
        else if m<=4 {(m,k.min(32),n.min(64))}
        else {(16,32,32)}
    }
    #[derive(Clone,Copy,Debug,PartialEq,Eq)]
    enum Kernel {
        Scalar,
        #[cfg(all(target_arch="aarch64",not(miri)))] Neon,
        #[cfg(all(target_arch="x86_64",not(miri)))] Sse2,
        #[cfg(all(target_arch="x86_64",not(miri)))] Avx2,
    }
    fn select_kernel()->Kernel{
        #[cfg(all(target_arch="aarch64",not(miri)))]
        if std::arch::is_aarch64_feature_detected!("neon"){return Kernel::Neon}
        #[cfg(all(target_arch="x86_64",not(miri)))]
        {
            if std::arch::is_x86_feature_detected!("avx2"){return Kernel::Avx2}
            if std::arch::is_x86_feature_detected!("sse2"){return Kernel::Sse2}
        }
        Kernel::Scalar
    }
    fn axpy_with(kernel:Kernel,dst:&mut [f64],src:&[f64],v:f64){
        assert_eq!(dst.len(),src.len());
        match kernel{
            Kernel::Scalar=>scalar_axpy(dst,src,v),
            #[cfg(all(target_arch="aarch64",not(miri)))]
            Kernel::Neon=>unsafe{neon_axpy(dst,src,v)},
            #[cfg(all(target_arch="x86_64",not(miri)))]
            Kernel::Sse2=>unsafe{sse2_axpy(dst,src,v)},
            #[cfg(all(target_arch="x86_64",not(miri)))]
            Kernel::Avx2=>unsafe{avx2_axpy(dst,src,v)},
        }
    }
    #[cfg(test)]
    fn axpy(dst:&mut [f64],src:&[f64],v:f64){axpy_with(select_kernel(),dst,src,v)}
    #[cfg(all(target_arch="x86_64",not(miri)))]
    #[target_feature(enable="avx2")]
    unsafe fn avx2_axpy(dst:&mut [f64],src:&[f64],v:f64){
        use std::arch::x86_64::*;
        let lanes=dst.len()/4*4;
        let vv=_mm256_set1_pd(v);
        for j in (0..lanes).step_by(4){
            // Runtime AVX2 check, unaligned loads, full four-lane chunks only.
            unsafe{
                let x=_mm256_loadu_pd(src.as_ptr().add(j));
                let y=_mm256_loadu_pd(dst.as_ptr().add(j));
                _mm256_storeu_pd(dst.as_mut_ptr().add(j),_mm256_add_pd(y,_mm256_mul_pd(vv,x)));
            }
        }
        scalar_axpy(&mut dst[lanes..],&src[lanes..],v);
    }
    #[cfg(all(target_arch="aarch64",not(miri)))]
    #[target_feature(enable="neon")]
    unsafe fn neon_axpy(dst:&mut [f64],src:&[f64],v:f64) {
        use std::arch::aarch64::*;
        let pairs=dst.len()/2*2;
        let vv=vdupq_n_f64(v);
        for j in (0..pairs).step_by(2) {
            // Multiplication and addition kept separate for scalar-order parity.
            unsafe {
                let x=vld1q_f64(src.as_ptr().add(j));
                let y=vld1q_f64(dst.as_ptr().add(j));
                vst1q_f64(dst.as_mut_ptr().add(j),vaddq_f64(y,vmulq_f64(vv,x)));
            }
        }
        scalar_axpy(&mut dst[pairs..],&src[pairs..],v);
    }
    #[cfg(all(target_arch="x86_64",not(miri)))]
    #[target_feature(enable="sse2")]
    unsafe fn sse2_axpy(dst:&mut [f64],src:&[f64],v:f64) {
        use std::arch::x86_64::*;
        let pairs=dst.len()/2*2;
        let vv=_mm_set1_pd(v);
        for j in (0..pairs).step_by(2) {
            unsafe {
                let x=_mm_loadu_pd(src.as_ptr().add(j));
                let y=_mm_loadu_pd(dst.as_ptr().add(j));
                _mm_storeu_pd(dst.as_mut_ptr().add(j),_mm_add_pd(y,_mm_mul_pd(vv,x)));
            }
        }
        scalar_axpy(&mut dst[pairs..],&src[pairs..],v);
    }
    /// Solves A*x=b in place using scaled partial pivoting.
    /// On failure the scratch buffers may have changed; the caller must discard them.
    pub fn solve(a: &mut [f64], b: &mut [f64], n: usize) -> Result<(), Error> {
        if !dim(n) || a.len()!=n*n || b.len()!=n || !bounded(a) || !bounded(b) {
            return Err(Error::Invalid);
        }
        let mut scales=[0.0_f64; MAX_DIM];
        for i in 0..n {
            scales[i]=a[i*n..(i+1)*n].iter().fold(0.0_f64, |s,v|s.max(v.abs()));
            if scales[i]==0.0 { return Err(Error::Singular); }
        }
        for k in 0..n {
            let mut pivot=k;
            let mut best=0.0_f64;
            for i in k..n {
                let ratio=a[i*n+k].abs()/scales[i];
                if ratio>best { best=ratio; pivot=i; }
            }
            if !best.is_finite() { return Err(Error::NonFinite); }
            if best<=PIVOT_TOL { return Err(Error::Singular); }
            if pivot!=k {
                for j in 0..n { a.swap(k*n+j,pivot*n+j); }
                b.swap(k,pivot); scales.swap(k,pivot);
            }
            let diagonal=a[k*n+k];
            for i in k+1..n {
                let factor=a[i*n+k]/diagonal;
                a[i*n+k]=0.0;
                for j in k+1..n { a[i*n+j]-=factor*a[k*n+j]; }
                b[i]-=factor*b[k];
                if !b[i].is_finite() || a[i*n+k+1..(i+1)*n].iter().any(|v|!v.is_finite()) { return Err(Error::NonFinite); }
            }
        }
        for i in (0..n).rev() {
            let mut v=b[i];
            for j in i+1..n { v-=a[i*n+j]*b[j]; }
            b[i]=v/a[i*n+i];
            if !b[i].is_finite() { return Err(Error::NonFinite); }
        }
        Ok(())
    }
    fn code(r:Result<(),Error>)->i32 { match r { Ok(())=>0, Err(e)=>e as i32 } }
    /// # Safety
    /// Caller supplies initialized arrays of the implied lengths; output is exclusive.
    #[no_mangle]
    pub unsafe extern "C" fn pocketlab_rust_matmul(a:*const f64,al:usize,b:*const f64,bl:usize,out:*mut f64,ol:usize,m:usize,k:usize,n:usize)->i32 {
        if !dim(m)||!dim(k)||!dim(n)||al!=m*k||bl!=k*n||ol!=m*n { return 1; }
        let (Some(ar),Some(br),Some(or))=(super::checked_range(a,al),super::checked_range(b,bl),super::checked_range(out,ol)) else { return 1; };
        if super::overlaps(ar,or)||super::overlaps(br,or) { return 1; }
        code(multiply(unsafe{std::slice::from_raw_parts(a,m*k)},unsafe{std::slice::from_raw_parts(b,k*n)},unsafe{std::slice::from_raw_parts_mut(out,m*n)},m,k,n))
    }
    /// # Safety
    /// Caller supplies initialized, writable, exclusive arrays of n*n and n values.
    #[no_mangle]
    pub unsafe extern "C" fn pocketlab_rust_solve(a:*mut f64,al:usize,b:*mut f64,bl:usize,n:usize)->i32 {
        if !dim(n)||al!=n*n||bl!=n { return 1; }
        let (Some(ar),Some(br))=(super::checked_range(a,al),super::checked_range(b,bl)) else { return 1; };
        if super::overlaps(ar,br) { return 1; }
        code(solve(unsafe{std::slice::from_raw_parts_mut(a,n*n)},unsafe{std::slice::from_raw_parts_mut(b,n)},n))
    }
    #[cfg(test)]
    mod tests {
        use super::*;
        #[test] fn simd_scalar_parity_and_tail() {
            for n in 0..=MAX_DIM {
                for scale in [1e-100,1.,1e100] {
                    let src:Vec<f64>=(0..n+2).map(|i|((i%13) as f64-6.)*scale).collect();
                    let mut actual=vec![0.125*scale;n+2];
                    let mut expected=actual.clone();
                    scalar_axpy(&mut expected[1..n+1],&src[1..n+1],-0.375);
                    axpy(&mut actual[1..n+1],&src[1..n+1],-0.375);
                    assert_eq!(actual,expected,"length {n}, scale {scale}");
                }
            }
        }
        #[test] fn each_available_simd_matches_independent_scalar(){
            let mut kernels=vec![Kernel::Scalar];
            #[cfg(all(target_arch="x86_64",not(miri)))]
            {
                if std::arch::is_x86_feature_detected!("sse2"){kernels.push(Kernel::Sse2);}
                if std::arch::is_x86_feature_detected!("avx2"){kernels.push(Kernel::Avx2);}
            }
            #[cfg(all(target_arch="aarch64",not(miri)))]
            if std::arch::is_aarch64_feature_detected!("neon"){kernels.push(Kernel::Neon);}
            for kernel in kernels{
                for n in 0..=128{
                    let src:Vec<f64>=(0..n+2).map(|i|(i as f64-13.)*0.125).collect();
                    let mut actual=vec![42.;n+2];let mut expected=actual.clone();
                    for i in 1..n+1{expected[i]+=src[i]*(-0.75);}
                    axpy_with(kernel,&mut actual[1..n+1],&src[1..n+1],-0.75);
                    assert_eq!(actual,expected,"kernel {kernel:?}, n {n}");
                }
            }
        }
        #[test] fn adaptive_tiles_against_independent_dot_products(){
            for(m,k,n)in [(3,21,5),(128,128,3),(3,127,128),(65,33,65),(128,128,128)]{
                let a:Vec<f64>=(0..m*k).map(|i|((i%17) as f64-8.)/16.).collect();
                let b:Vec<f64>=(0..k*n).map(|i|((i%13) as f64-6.)/8.).collect();
                let mut out=vec![0.;m*n];multiply(&a,&b,&mut out,m,k,n).unwrap();
                for i in 0..m{for j in 0..n{
                    let exact:i64=(0..k).map(|p|(((i*k+p)%17) as i64-8)*(((p*n+j)%13) as i64-6)).sum();
                    assert_eq!(out[i*n+j],exact as f64/128.);
                }}
            }
        }
        #[test] fn rectangular_odd_columns_reference() {
            for (m,k,n) in [(1,1,1),(3,7,5),(11,3,127),(128,128,127)] {
                let a:Vec<f64>=(0..m*k).map(|i|((i%19) as f64-9.)*0.125).collect();
                let b:Vec<f64>=(0..k*n).map(|i|((i%23) as f64-11.)*0.25).collect();
                let mut out=vec![0.;m*n];
                multiply(&a,&b,&mut out,m,k,n).unwrap();
                for i in 0..m { for j in 0..n {
                    let expected=(0..k).fold(0.,|s,p|s+a[i*k+p]*b[p*n+j]);
                    assert_eq!(out[i*n+j],expected);
                }}
            }
        }
        #[test] fn rectangular() { let mut out=[0.0;4]; multiply(&[1.,2.,3.,4.,5.,6.],&[7.,8.,9.,10.,11.,12.],&mut out,2,3,2).unwrap(); assert_eq!(out,[58.,64.,139.,154.]); }
        #[test] fn pivot_and_scale() { for scale in [1e-100,1.,1e100] { let mut a=[0.,scale,scale,scale]; let mut b=[scale,scale]; solve(&mut a,&mut b,2).unwrap(); assert!(b[0].abs()<1e-12); assert!((b[1]-1.).abs()<1e-12); } }
        #[test] fn singular_and_invalid() { assert_eq!(solve(&mut [1.,2.,2.,4.],&mut [1.,2.],2),Err(Error::Singular)); assert_eq!(solve(&mut [1.,1.,1.,1.+1e-14],&mut [1.,2.],2),Err(Error::Singular)); assert_eq!(multiply(&[f64::NAN],&[1.],&mut [0.],1,1,1),Err(Error::Invalid)); assert_eq!(multiply(&[],&[],&mut [],129,1,1),Err(Error::Invalid)); }
        #[test] fn max_dimension_identity() { let n=MAX_DIM; let mut a=vec![0.;n*n]; for i in 0..n {a[i*n+i]=1.;} let b:Vec<f64>=(0..n*n).map(|i|(i%17) as f64).collect(); let mut out=vec![0.;n*n]; multiply(&a,&b,&mut out,n,n,n).unwrap(); assert_eq!(out,b); let mut rhs:Vec<f64>=(0..n).map(|i|i as f64).collect(); let expected=rhs.clone(); solve(&mut a,&mut rhs,n).unwrap(); assert_eq!(rhs,expected); }
        #[test] fn randomized_tile_and_fft_properties(){
            let mut state=0x5eed_u64;
            let mut next=||{state=state.wrapping_mul(6364136223846793005).wrapping_add(1);(state>>32) as u32};
            for _ in 0..256 {
                let m=1+(next() as usize%19);let k=1+(next() as usize%65);let n=1+(next() as usize%67);
                let a:Vec<f64>=(0..m*k).map(|_|(next()%101) as f64/8.-6.).collect();
                let b:Vec<f64>=(0..k*n).map(|_|(next()%101) as f64/8.-6.).collect();
                let mut out=vec![0.;m*n];multiply(&a,&b,&mut out,m,k,n).unwrap();
                for i in 0..m{for j in 0..n{assert_eq!(out[i*n+j],(0..k).fold(0.,|s,p|s+a[i*k+p]*b[p*n+j]));}}
                let len=1usize<<(1+next()%10);
                let mut re:Vec<f64>=(0..len).map(|_|(next()%101) as f64/8.-6.).collect();
                let orig=re.clone();let mut im=vec![0.;len];
                assert!(super::super::fft(&mut re,&mut im,false));
                assert!(super::super::fft(&mut re,&mut im,true));
                for i in 0..len{assert!((re[i]-orig[i]).abs()<1e-9&&im[i].abs()<1e-9);}
            }
        }
        #[test] fn ffi_lengths_and_partial_overlap(){
            let mut a=[1.,2.,3.,4.,5.,6.,7.,8.];
            let mut out=[91.;4];
            let p=a.as_mut_ptr();
            assert_eq!(unsafe{pocketlab_rust_matmul(p,3,p,4,out.as_mut_ptr(),4,2,2,2)},1);
            assert_eq!(out,[91.;4]);
            assert_eq!(unsafe{pocketlab_rust_matmul(p,4,p,4,p.add(1),4,2,2,2)},1);
            assert_eq!(unsafe{pocketlab_rust_solve(p,4,p.add(3),2,2)},1);
            assert_eq!(unsafe{pocketlab_rust_solve(p,usize::MAX,p.add(4),2,2)},1);
            assert_eq!(unsafe{pocketlab_rust_matmul(p,4,p,4,out.as_mut_ptr(),4,usize::MAX,2,2)},1);
            assert_eq!(a,[1.,2.,3.,4.,5.,6.,7.,8.]);
            let p=a.as_mut_ptr();
            assert_eq!(unsafe{pocketlab_rust_matmul(p,4,p,4,out.as_mut_ptr(),4,2,2,2)},0);
            assert_eq!(out,[7.,10.,15.,22.]);
        }
        #[test] fn ffi_guards() { let mut a=[1.,2.,3.,4.]; let p=a.as_mut_ptr(); assert_eq!(unsafe{pocketlab_rust_solve(p,4,p,2,2)},1); assert_eq!(unsafe{pocketlab_rust_matmul(p,4,p,4,p,4,2,2,2)},1); assert_eq!(unsafe{pocketlab_rust_solve(std::ptr::null_mut(),4,p,2,2)},1); }
    }
}

pub mod sparse {
    /// Canonical CSR SpMV. No heap allocation, no unchecked indexing.
    pub fn multiply(offsets:&[i32],indices:&[i32],values:&[f64],x:&[f64],out:&mut [f64])->bool{
        let rows=out.len();let cols=x.len();let nnz=values.len();
        if !(1..=1_000_000).contains(&rows)||!(1..=1_000_000).contains(&cols)||nnz>1_000_000||
            offsets.len()!=rows+1||indices.len()!=nnz||offsets[0]!=0||offsets[rows]!=nnz as i32||
            values.iter().chain(x).any(|v|!v.is_finite()||v.abs()>1e100){return false}
        // Validate all structure before any writes.
        for r in 0..rows{
            let lo=offsets[r];let hi=offsets[r+1];
            if lo<0||hi<lo||hi as usize>nnz{return false}
            let row=&indices[lo as usize..hi as usize];
            if row.iter().any(|&j|j<0||j as usize>=cols)||row.windows(2).any(|w|w[0]>=w[1]){return false}
        }
        for r in 0..rows{
            let mut sum=0.;let mut c=0.;
            for i in offsets[r] as usize..offsets[r+1] as usize{
                let v=values[i]*x[indices[i] as usize]-c;let t=sum+v;c=(t-sum)-v;sum=t;
            }
            if !sum.is_finite(){return false}
            out[r]=sum;
        }
        true
    }
}
/// # Safety
/// Caller owns valid initialized buffers for all counts and exclusive output.
#[no_mangle]
pub unsafe extern "C" fn pocketlab_rust_csr(offsets:*const i32,ol:usize,indices:*const i32,il:usize,values:*const f64,vl:usize,x:*const f64,xl:usize,out:*mut f64,yl:usize)->i32{
    if !(1..=1_000_000).contains(&yl)||!(1..=1_000_000).contains(&xl)||ol!=yl+1||il!=vl||vl>1_000_000{return 1}
    let (Some(a),Some(b),Some(c))=(checked_range(offsets,ol),checked_range(x,xl),checked_range(out,yl))else{return 1};
    if overlaps(a,c)||overlaps(b,c){return 1}
    let (idx,val)=if vl==0{(&[][..],&[][..])}else{
        let (Some(d),Some(e))=(checked_range(indices,il),checked_range(values,vl))else{return 1};
        if overlaps(d,c)||overlaps(e,c){return 1}
        (unsafe{std::slice::from_raw_parts(indices,il)},unsafe{std::slice::from_raw_parts(values,vl)})
    };
    let offsets=unsafe{std::slice::from_raw_parts(offsets,ol)};
    let x=unsafe{std::slice::from_raw_parts(x,xl)};
    let out=unsafe{std::slice::from_raw_parts_mut(out,yl)};
    if sparse::multiply(offsets,idx,val,x,out){0}else{2}
}
#[cfg(test)]
mod sparse_tests{
    use super::*;
    #[test]fn ffi_csr_valid_and_malformed(){
        let o=[0,1,3];let i=[0,0,1];let a=[2.,3.,4.];let x=[5.,6.];let mut y=[0.;2];
        assert_eq!(unsafe{pocketlab_rust_csr(o.as_ptr(),3,i.as_ptr(),3,a.as_ptr(),3,x.as_ptr(),2,y.as_mut_ptr(),2)},0);
        assert_eq!(y,[10.,39.]);
        let bad=[0,4,3];
        assert_eq!(unsafe{pocketlab_rust_csr(bad.as_ptr(),3,i.as_ptr(),3,a.as_ptr(),3,x.as_ptr(),2,y.as_mut_ptr(),2)},2);
        assert_eq!(y,[10.,39.]);
        assert_eq!(unsafe{pocketlab_rust_csr(o.as_ptr(),2,i.as_ptr(),3,a.as_ptr(),3,x.as_ptr(),2,y.as_mut_ptr(),2)},1);
    }
    #[test]fn large_csr(){
        let n=100_000;let offsets:Vec<i32>=(0..=n).map(|i|i as i32).collect();
        let indices:Vec<i32>=(0..n).map(|i|i as i32).collect();
        let a=vec![2.;n];let x=vec![3.;n];let mut y=vec![0.;n];
        assert!(sparse::multiply(&offsets,&indices,&a,&x,&mut y));assert!(y.iter().all(|v|*v==6.));
    }
}

pub fn photo_contrast(pixels:&mut [u32])->bool{
    if pixels.is_empty()||pixels.len()>262_144{return false}
    fn gray(p:u32)->usize { ((77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8) as usize }
    let mut hist=[0usize;256];
    for &p in pixels.iter(){hist[gray(p)]+=1;}
    let tail=pixels.len()/100;let mut lo=0;let mut hi=255;let mut sum=0;
    while lo<255&&sum+hist[lo]<=tail{sum+=hist[lo];lo+=1}
    sum=0;while hi>0&&sum+hist[hi]<=tail{sum+=hist[hi];hi-=1}
    if hi.saturating_sub(lo)<24{return true}
    for p in pixels{
        let g=(((gray(*p) as i32-lo as i32)*255/(hi-lo) as i32).clamp(0,255)) as u32;
        *p=(*p&0xff000000)|(g<<16)|(g<<8)|g;
    }
    true
}
/// # Safety
/// Caller provides an initialized, exclusively writable allocation of len pixels.
#[no_mangle]
pub unsafe extern "C" fn pocketlab_rust_photo_contrast(pixels:*mut u32,len:usize)->i32{
    if !(1..=262_144).contains(&len)||checked_range(pixels,len).is_none(){return 1}
    if photo_contrast(unsafe{std::slice::from_raw_parts_mut(pixels,len)}){0}else{2}
}
#[cfg(test)]
mod photo_tests{
    use super::*;
    #[test]fn ffi_photo_contrast(){
        let mut pixels=[0xff404040,0xff808080,0xffc0c0c0];
        assert_eq!(unsafe{pocketlab_rust_photo_contrast(pixels.as_mut_ptr(),3)},0);
        assert_eq!(pixels,[0xff000000,0xff7f7f7f,0xffffffff]);
        assert_eq!(unsafe{pocketlab_rust_photo_contrast(pixels.as_mut_ptr(),0)},1);
    }
}
