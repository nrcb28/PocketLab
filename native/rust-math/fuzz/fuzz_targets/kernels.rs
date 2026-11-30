#![no_main]
use libfuzzer_sys::fuzz_target;
use pocketlab_rust::{fft,linalg};
fuzz_target!(|data:&[u8]|{
    if data.len()<5{return}
    let sample=|i:usize| (data[i%data.len()] as f64-128.)/16.;
    if data[0]%2==0{
        let n=1usize<<(1+data[1]%10);
        let mut re:Vec<_>=(0..n).map(|i|sample(i+3)).collect();
        let mut im:Vec<_>=(0..n).map(|i|sample(i+4)).collect();
        if data[2]%7==0 {im.pop();assert!(!fft(&mut re,&mut im,false));return}
        if data[2]%7==1 {re[0]=f64::NAN;assert!(!fft(&mut re,&mut im,false));return}
        let a=re.clone();let b=im.clone();
        assert!(fft(&mut re,&mut im,false));assert!(fft(&mut re,&mut im,true));
        for i in 0..n {assert!((re[i]-a[i]).abs()<1e-8&&(im[i]-b[i]).abs()<1e-8)}
    }else{
        let m=1+data[1] as usize%17;
        let k=1+data[2] as usize%65;
        let n=1+data[3] as usize%67;
        let mut a:Vec<_>=(0..m*k).map(|i|sample(i+5)).collect();
        let b:Vec<_>=(0..k*n).map(|i|sample(i+7)).collect();
        let mut out=vec![0.;m*n];
        if data[4]%7==0 {a.pop();assert!(linalg::multiply(&a,&b,&mut out,m,k,n).is_err());return}
        linalg::multiply(&a,&b,&mut out,m,k,n).unwrap();
        for i in 0..m{for j in 0..n{
            let expected=(0..k).fold(0.,|s,p|s+a[i*k+p]*b[p*n+j]);
            assert_eq!(out[i*n+j],expected);
        }}
    }
});
