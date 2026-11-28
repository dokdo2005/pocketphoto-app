#!/usr/bin/env python3
"""Small, dependency-free decoder for complete OBEX packets (not an OBEX stack)."""
from __future__ import annotations
import argparse, json, struct

class ParseError(ValueError): pass

HEADER_NAMES = {0x01:"Name",0x42:"Type",0xC3:"Length",0x48:"Target",0x4C:"Count",0x4D:"Description",0x49:"Who",0xCB:"Time4",0xC0:"Time",0x80:"Body",0x81:"End-of-Body",0x97:"Connection-ID"}

def parse_headers(data: bytes):
    out=[]; i=0
    while i < len(data):
        ident=data[i]; kind=ident >> 6
        if kind in (0,1):
            if i+3>len(data): raise ParseError("truncated variable-length header")
            n=int.from_bytes(data[i+1:i+3],"big")
            if n<3 or i+n>len(data): raise ParseError("invalid variable-length header size")
            value=data[i+3:i+n]
            if ident==0x01:
                if len(value)%2: raise ParseError("OBEX Name is not UTF-16BE aligned")
                value=value[:-2] if value.endswith(b'\0\0') else value
                rendered=value.decode('utf-16-be',errors='replace')
            elif ident==0x42: rendered=value.rstrip(b'\0').decode('ascii',errors='replace')
            else: rendered=value.hex()
            out.append({"id":f"0x{ident:02x}","name":HEADER_NAMES.get(ident,"Unknown"),"length":n,"value":rendered})
            i+=n
        elif kind==2:
            if i+2>len(data): raise ParseError("truncated one-byte header")
            out.append({"id":f"0x{ident:02x}","name":HEADER_NAMES.get(ident,"Unknown"),"value":data[i+1]}); i+=2
        else:
            if i+5>len(data): raise ParseError("truncated four-byte header")
            out.append({"id":f"0x{ident:02x}","name":HEADER_NAMES.get(ident,"Unknown"),"value":int.from_bytes(data[i+1:i+5],"big")}); i+=5
    return out

def parse_packet(data: bytes):
    if len(data)<3: raise ParseError("packet shorter than OBEX minimum")
    size=int.from_bytes(data[1:3],"big")
    if size != len(data): raise ParseError(f"declared packet length {size} != supplied {len(data)}")
    op=data[0]; label={0x80:"CONNECT",0x81:"DISCONNECT",0x02:"PUT",0x82:"PUT_FINAL",0x90:"CONTINUE",0xA0:"SUCCESS"}.get(op,f"0x{op:02x}")
    result={"opcode_or_response":label,"code":f"0x{op:02x}","packet_length":size}
    if op==0x80:
        if size<7: raise ParseError("CONNECT packet missing fixed fields")
        result["version"]=f"0x{data[3]:02x}"; result["flags"]=data[4]; result["max_packet_size"]=int.from_bytes(data[5:7],"big"); result["headers"]=parse_headers(data[7:])
    else: result["headers"]=parse_headers(data[3:])
    return result

def main():
    p=argparse.ArgumentParser(description=__doc__); p.add_argument("hex",help="hex bytes of one complete OBEX packet"); a=p.parse_args()
    try: print(json.dumps(parse_packet(bytes.fromhex(a.hex)),indent=2,ensure_ascii=False))
    except (ValueError,ParseError) as e: p.error(str(e))
if __name__=="__main__": main()
