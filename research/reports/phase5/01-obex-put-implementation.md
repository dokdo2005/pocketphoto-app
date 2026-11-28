# OBEX PUT implementation

`ObexPutSession` negotiates CONNECT size, encodes NAME/TYPE/LENGTH/Connection ID headers, chunks streaming input into BODY/END_OF_BODY, requires CONTINUE for non-final packets, requires SUCCESS for the final packet, and sends DISCONNECT/close. Packet limits include headers. The sender does not retransmit automatically. A missing response after a PUT is reported as unknown outcome.

Virtual unit tests cover byte identity for single and multi-packet sends, negotiated packet bounds, exact-length mismatch, lost response/no retry, zero-length body and socket closure. No physical printer PUT was attempted. Compatibility with PD221 image PUT therefore remains unverified.
