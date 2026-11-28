#!/usr/bin/env python3
"""Inspect JPEG marker structure and APK's 10 MiB integer-division gate."""
import argparse,json,os
class JPEGError(ValueError):pass

def inspect(data:bytes):
    if len(data)<4 or data[:2]!=b'\xff\xd8': raise JPEGError('missing JPEG SOI')
    i=2; width=height=None; sof=None; progressive=False; exif=False; icc=False
    standalone={0x01,*range(0xD0,0xD8),0xD8,0xD9}
    while i<len(data):
        while i<len(data) and data[i]!=0xff:i+=1
        while i<len(data) and data[i]==0xff:i+=1
        if i>=len(data):break
        m=data[i];i+=1
        if m==0x00:continue
        if m in standalone:
            if m==0xD9:break
            continue
        if i+2>len(data):raise JPEGError('truncated marker length')
        n=int.from_bytes(data[i:i+2],'big')
        if n<2 or i+n>len(data):raise JPEGError('invalid/truncated segment')
        payload=data[i+2:i+n]
        if m==0xE1 and payload.startswith(b'Exif\0\0'):exif=True
        if m==0xE2 and payload.startswith(b'ICC_PROFILE\0'):icc=True
        if m in (0xC0,0xC1,0xC2,0xC3,0xC5,0xC6,0xC7,0xC9,0xCA,0xCB,0xCD,0xCE,0xCF) and len(payload)>=6:
            sof=m; height=int.from_bytes(payload[1:3],'big');width=int.from_bytes(payload[3:5],'big');progressive=m in (0xC2,0xC6,0xCA,0xCE)
        i+=n
        if m==0xDA:break
    if width is None:raise JPEGError('no supported SOF marker found')
    size=len(data); mib=1024*1024
    return {"bytes":size,"width":width,"height":height,"sof_marker":f"0x{sof:02x}","progressive":progressive,"exif_present":exif,"icc_profile_present":icc,"apk_gate_integer_mib":size//mib,"apk_gate_accepts":size//mib<10,"boundary_note":"APK checks floor(size / 1 MiB) < 10; 9 MiB accepted, exactly 10 MiB rejected."}

def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('file');a=p.parse_args()
 try:
  with open(a.file,'rb') as f:r=inspect(f.read())
 except (OSError,JPEGError) as e:p.error(str(e))
 print(json.dumps(r,indent=2))
if __name__=='__main__':main()
