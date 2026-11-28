#!/usr/bin/env python3
"""Summarize btsnoop record metadata; does not reconstruct RFCOMM or payload semantics."""
import argparse,json,struct
MAGIC=b'btsnoop\0'
def analyze(data):
 if len(data)<16 or data[:8]!=MAGIC:raise ValueError('invalid btsnoop magic/header')
 version,linktype=struct.unpack('>II',data[8:16]);i=16;records=[]
 while i<len(data):
  if i+24>len(data):raise ValueError('truncated record header')
  orig,inc,flags,drops,ts=struct.unpack('>IIIIQ',data[i:i+24]);i+=24
  if inc>orig or inc>len(data)-i:raise ValueError('invalid/truncated record payload')
  packet=data[i:i+inc];i+=inc
  records.append({'original_length':orig,'included_length':inc,'flags':flags,'drops':drops,'timestamp_us_since_2000':ts,'packet_type':packet[0] if packet else None})
 return {'format':'btsnoop','version':version,'linktype':linktype,'record_count':len(records),'records':records,'scope':'record metadata only; no RFCOMM/OBEX reconstruction'}
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('file');a=p.parse_args()
 try:
  with open(a.file,'rb') as f:r=analyze(f.read())
 except (OSError,ValueError) as e:p.error(str(e))
 print(json.dumps(r,indent=2))
if __name__=='__main__':main()
