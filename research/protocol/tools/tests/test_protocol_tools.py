import sys,unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from obex_parser import parse_packet,ParseError
from spp_parser import parse_frame
from jpeg_inspector import inspect,JPEGError
from validate_fixtures import validate

class ParserTests(unittest.TestCase):
 def test_obex_connect(self):
  self.assertEqual(parse_packet(bytes.fromhex('80 00 07 10 00 10 00'))['max_packet_size'],4096)
 def test_obex_name_type_length(self):
  packet=bytes.fromhex('82 00 1a 01 00 07 00 74 00 00 42 00 0b 69 6d 61 67 65 2f 2a 00 c3 00 00 00 03')
  self.assertEqual([h['name'] for h in parse_packet(packet)['headers']],['Name','Type','Length'])
 def test_obex_rejects_size_mismatch(self):
  with self.assertRaises(ParseError):parse_packet(bytes.fromhex('a0 00 04'))
 def test_spp_device_query(self):
  self.assertEqual(parse_frame(bytes.fromhex('55 55 00 00 01 00 55'))['command'],'get-device-info')
 def test_spp_rejects_bad_marker(self):
  with self.assertRaises(ParseError):parse_frame(bytes.fromhex('55 55 00 00 01 00 00'))
 def test_jpeg_baseline_and_gate(self):
  d=bytes.fromhex('ffd8 ffc0 000b 08 0020 0040 01 01 11 00 ffd9')
  r=inspect(d);self.assertEqual((r['width'],r['height']),(64,32));self.assertFalse(r['progressive']);self.assertTrue(r['apk_gate_accepts'])
 def test_jpeg_progressive(self):
  d=bytes.fromhex('ffd8 ffc2 000b 08 000a 0014 01 01 11 00 ffd9')
  self.assertTrue(inspect(d)['progressive'])
 def test_jpeg_rejects_non_jpeg(self):
  with self.assertRaises(JPEGError):inspect(b'not jpeg')
 def test_repository_fixtures_have_provenance(self):
  root=Path(__file__).resolve().parents[1]/'fixtures'
  for path in root.glob('**/*.json'): self.assertIn(validate(path)['evidence_level'],{'observed','inferred','synthetic'})
if __name__=='__main__':unittest.main()
