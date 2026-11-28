#!/usr/bin/env python3
"""Decode command frames built by the APK DataParseHelper; unknown replies stay opaque."""
import argparse,json
from obex_parser import ParseError
COMMANDS={0:"print-ready",1:"get-device-info",2:"get-image-info",3:"set-device-info",4:"cancel",5:"upgrade-ready",6:"bulk-transfer",7:"camera-shutter"}

def parse_frame(raw: bytes):
    if len(raw)<7 or raw[:4]!=b'\x55\x55\x00\x00': raise ParseError("missing known 55 55 00 00 command prefix")
    cmd,sub,marker=raw[4],raw[5],raw[6]
    if marker!=0x55: raise ParseError("command marker at offset 6 is not 0x55")
    if cmd not in COMMANDS: raise ParseError(f"unknown command id {cmd}")
    # Decompiled APK builders emit compact 7-byte queries/cancel/shutter, or longer payload forms.
    return {"classification":"APK-command-template; response semantics unverified","command_id":cmd,"command":COMMANDS[cmd],"subcommand":sub,"length":len(raw),"payload_after_marker":raw[7:].hex(),"padding_or_payload_32byte":len(raw)==32}

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('hex');a=p.parse_args()
    try: print(json.dumps(parse_frame(bytes.fromhex(a.hex)),indent=2))
    except ValueError as e:p.error(str(e))
if __name__=='__main__':main()
