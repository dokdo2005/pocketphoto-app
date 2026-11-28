# Phase 2 protocol analysis workspace

This workspace records APK-derived protocol facts separately from physical observations. See [spec](spec/), [fixture policy](fixtures/README.md), [capture guide](captures/README.md), and [Phase 2 report](../../reports/phase2/00-summary.md).

Evidence labels: **APK confirmed** = directly present in decompiled source/Smali; **inferred** = interpretation of that implementation; **observed** = captured from a physical printer; **unknown** = requires hardware validation. No `observed` fixture is present yet.

Run parser unit tests with `python3 -m unittest discover -s research/protocol/tools/tests -v`.
