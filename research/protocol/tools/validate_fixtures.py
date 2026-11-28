#!/usr/bin/env python3
"""Check protocol fixture JSON metadata and prevent false observed classifications."""
import argparse,json
from pathlib import Path
REQUIRED={'evidence_level','source','captured_at','device_model','firmware','transport','direction','sha256','privacy_reviewed','notes'}
LEVELS={'observed','inferred','synthetic'}
def validate(path):
 obj=json.loads(Path(path).read_text(encoding='utf-8'))
 if not isinstance(obj,dict):raise ValueError('fixture root must be a JSON object')
 missing=REQUIRED-set(obj)
 if missing:raise ValueError('missing metadata: '+', '.join(sorted(missing)))
 if obj['evidence_level'] not in LEVELS:raise ValueError('invalid evidence_level')
 if obj['evidence_level']=='observed' and (not obj['captured_at'] or not obj['device_model']):raise ValueError('observed fixture needs capture time and device model')
 if obj['evidence_level']!='observed' and obj['captured_at'] is not None:raise ValueError('non-observed fixture must use captured_at=null')
 if obj['privacy_reviewed'] is not True:raise ValueError('privacy_reviewed must be true before adding fixture')
 return obj
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('paths',nargs='*');a=p.parse_args()
 paths=a.paths or [str(x) for x in Path(__file__).resolve().parents[1].glob('fixtures/**/*.json')]
 try:
  for path in paths:validate(path);print(f'OK {path}')
 except (OSError,json.JSONDecodeError,ValueError) as e:p.error(str(e))
if __name__=='__main__':main()
