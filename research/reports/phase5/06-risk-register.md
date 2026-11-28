# Phase 5 risk register

- **Physical output unknown:** no paper and no PUT were used; phase 2B-2 remains blocked.
- **OBEX printer behavior unknown:** protocol tests use a virtual transport; printer-specific MIME/name/chunk acceptance is unverified.
- **Image decoder limits:** the app bounds input size and dimensions, but format edge cases and device-specific decoder behavior require more fixtures.
- **Unknown transfer outcome:** a lost response may still mean the printer received data; automatic retransmission remains prohibited.
- **Signing continuity:** debug APK signing identity may differ between machines/runs. Do not assume the update can install over the prior release until certificate fingerprints are compared.
- **No hosted CI evidence:** hosted Actions was not triggered to conserve quota; local results are not an Actions Run URL.
