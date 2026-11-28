# Phase 4 — PD221 hardware evidence

Status: application-level communication results observed from the user-provided diagnostic files. Actual printing is not verified. The complete evidence and limitations are recorded in `research/reports/phase2/13-pd221-measurement-update.md` and `research/protocol/spec/models/pd221.md`.

The device name was unknown, while SDP OPP/SPP UUIDs, OPP, SPP, OPP-held-while-opening-SPP, OBEX CONNECT/DISCONNECT, and one consented SPP device-info exchange succeeded. Status 0 was received with no paper; it must not mean paper-present or ready. JSON/TXT diagnostic IDs differ and SDP/OBEX `rxHex` values were hex-encoded summary text rather than captured packets. No HCI capture exists.

Phase 2B-1 communication checks are recorded as successful for these specific events. Phase 2B-2 remains BLOCKED pending paper and explicit print-test approval.
