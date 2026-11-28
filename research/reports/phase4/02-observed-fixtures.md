# Observed fixtures

`research/protocol/fixtures/observed/pd221-spp-device-info-20261128.json` preserves the MAC-redacted response and both source file hashes. `research/protocol/tools/validate_fixtures.py` checks its frame structure, exact expected values, redaction offsets and source provenance. SDP and OBEX response summary fields are intentionally not represented as raw packet fixtures.
