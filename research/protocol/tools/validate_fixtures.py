#!/usr/bin/env python3
"""Check protocol fixture JSON metadata and prevent false observed classifications."""
import argparse,json
from pathlib import Path
REQUIRED={'evidence_level','source','captured_at','device_model','firmware','transport','direction','sha256','privacy_reviewed','notes'}
LEVELS={'observed','inferred','synthetic'}
def validate_pd221_spp(obj):
 raw=bytes.fromhex(obj['response_hex_redacted'])
 if len(raw)!=32 or obj.get('response_length')!=32: raise ValueError('PD221 SPP response must be exactly 32 bytes')
 if bytes.fromhex(obj.get('request_hex',''))!=bytes.fromhex('55550000010055'): raise ValueError('unexpected PD221 device-info request')
 if raw[:3]!=bytes.fromhex('555501') or raw[4]!=3: raise ValueError('unrecognized SPP device-info frame prefix')
 if not obj.get('redacted_mac') or obj.get('redacted_offsets')!=[14,15,16,17,18,19] or any(raw[i] for i in range(14,20)): raise ValueError('SPP MAC bytes must remain redacted')
 parsed={'statusCode':raw[7], 'printCount':int.from_bytes(raw[8:10],'big'), 'printMode':raw[10], 'batteryRaw':raw[11], 'firmwareVersion':'.'.join(map(str,raw[20:23])), 'sppMaxPayload':int.from_bytes(raw[29:31],'big')}
 if parsed!=obj.get('expected'): raise ValueError(f'PD221 SPP parsed values differ from expected: {parsed}')
 if parsed['statusCode']==0 and ('no paper' not in obj['notes'].lower() or 'must not mean paper-present' not in obj['notes'].lower()): raise ValueError('status code zero must not be treated as paper-present')
 hashes=obj.get('source_files',{})
 if hashes:
  if obj.get('sha256') not in hashes.values(): raise ValueError('sha256 must match one of the documented source files')
 else:
  if obj.get('sha256') is not None: raise ValueError('do not claim source hash when original source files are absent')
def validate(path):
 obj=json.loads(Path(path).read_text(encoding='utf-8'))
 if not isinstance(obj,dict):raise ValueError('fixture root must be a JSON object')
 missing=REQUIRED-set(obj)
 if missing:raise ValueError('missing metadata: '+', '.join(sorted(missing)))
 if obj['evidence_level'] not in LEVELS:raise ValueError('invalid evidence_level')
 if obj['evidence_level']=='observed' and (not obj['captured_at'] or not obj['device_model']):raise ValueError('observed fixture needs capture time and device model')
 if obj['evidence_level']!='observed' and obj['captured_at'] is not None:raise ValueError('non-observed fixture must use captured_at=null')
 if obj['privacy_reviewed'] is not True:raise ValueError('privacy_reviewed must be true before adding fixture')
 if obj.get('protocol')=='SPP' or 'response_hex_redacted' in obj: validate_pd221_spp(obj)
 return obj
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('paths',nargs='*');a=p.parse_args()
 paths=a.paths or [str(x) for x in Path(__file__).resolve().parents[1].glob('fixtures/**/*.json')]
 try:
  for path in paths:validate(path);print(f'OK {path}')
 except (OSError,json.JSONDecodeError,ValueError) as e:p.error(str(e))
if __name__=='__main__':main()
