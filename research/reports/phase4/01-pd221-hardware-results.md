# PD221 hardware results

See the source-hash-backed observation in `research/protocol/fixtures/observed/pd221-spp-device-info-20261128.json`. Observed: OPP and SPP UUIDs; all three connection order checks; OBEX 0xA0 CONNECT/DISCONNECT, remote max 65280 and negotiated 4096; 32-byte SPP response with parsed status 0, print count 3, mode 0, battery raw 89, firmware 1.3.2 and payload 0.

Not observed: HCI packets, print PUT, physical photo output, paper-ready state, battery units, firmware query separate from device info, or model identity inferred from service UUIDs. The user independently confirms the hardware is PD221.
