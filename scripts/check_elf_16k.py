#!/usr/bin/env python3
"""Check all shipped 64-bit ELF PT_LOAD alignments without extracting archive paths."""
import argparse
import struct
import zipfile

def check(data):
    if data[:6] != b"\x7fELF\x02\x01" or len(data)<64:
        raise ValueError("not a supported little-endian ELF64")
    offset=struct.unpack_from("<Q",data,32)[0]
    size,count=struct.unpack_from("<HH",data,54)
    if size<56 or count==0 or offset+size*count>len(data):
        raise ValueError("invalid program headers")
    loads=0
    for i in range(count):
        kind,flags,off,va,pa,fs,ms,align=struct.unpack_from("<IIQQQQQQ",data,offset+i*size)
        if kind==1:
            loads+=1
            if align<16384 or align&(align-1) or off%16384!=va%16384:
                raise ValueError(f"PT_LOAD alignment={align}, offset={off}, virtual={va}")
    if not loads:
        raise ValueError("no PT_LOAD segments")

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("apk")
    args=parser.parse_args()
    failures=[]
    with zipfile.ZipFile(args.apk) as apk:
        names=[n for n in apk.namelist() if n.startswith(("lib/arm64-v8a/","lib/x86_64/")) and n.endswith(".so")]
        if not names:
            raise SystemExit("no 64-bit shared libraries found")
        for name in names:
            try:
                check(apk.read(name))
                print("OK",name)
            except ValueError as e:
                failures.append(name)
                print("FAIL",name,e)
    if failures:
        raise SystemExit(f"{len(failures)} incompatible shared libraries")

if __name__=="__main__":
    main()
