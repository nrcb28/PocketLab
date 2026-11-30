//! Bounded FFT. Only the FFI boundary is unsafe; numerical code uses checked slices.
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
/// # Safety
/// Caller must supply initialized, writable, exclusive arrays of n f64 values.
/// The JNI C++ bridge owns separate std::vector buffers for the duration.
#[no_mangle]
pub unsafe extern "C" fn pocketlab_rust_fft(re:*mut f64,im:*mut f64,n:usize,inverse:bool)->i32{
    if !valid(n)||re.is_null()||im.is_null(){return 1}
    let bytes=match n.checked_mul(std::mem::size_of::<f64>()){Some(v)=>v,None=>return 1};
    let a=re as usize;let b=im as usize;
    if a%std::mem::align_of::<f64>()!=0||b%std::mem::align_of::<f64>()!=0{return 1}
    let end_a=match a.checked_add(bytes){Some(v)=>v,None=>return 1};
    let end_b=match b.checked_add(bytes){Some(v)=>v,None=>return 1};
    if a<end_b&&b<end_a{return 1}
    let r=unsafe{std::slice::from_raw_parts_mut(re,n)};
    let i=unsafe{std::slice::from_raw_parts_mut(im,n)};
    if fft(r,i,inverse){0}else{2}
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]fn roundtrip(){let mut re:Vec<f64>=(0..64).map(|i|(i as f64*0.2).sin()).collect();let orig=re.clone();let mut im=vec![0.0;64];assert!(fft(&mut re,&mut im,false));assert!(fft(&mut re,&mut im,true));for i in 0..64{assert!((re[i]-orig[i]).abs()<1e-10);assert!(im[i].abs()<1e-10)}}
    #[test]fn invalid(){assert!(!fft(&mut [1.0,2.0,3.0],&mut [0.0;3],false));assert!(!fft(&mut [f64::NAN,1.0],&mut [0.0;2],false))}
    #[test]fn alias(){let mut a=[1.0,2.0];assert_eq!(unsafe{pocketlab_rust_fft(a.as_mut_ptr(),a.as_mut_ptr(),2,false)},1)}
    #[test]fn max_size(){let mut a=vec![1.0;MAX];let mut b=vec![0.0;MAX];assert!(fft(&mut a,&mut b,false));assert_eq!(a[0],MAX as f64);assert!(fft(&mut a,&mut b,true));assert!((a[MAX-1]-1.0).abs()<1e-10)}
}
