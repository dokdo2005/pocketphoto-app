# Diagnostic improvements

The exporter now uses one stable diagnostic ID from the active view state for JSON and text exports. SDP UUIDs and OBEX response summaries are no longer written as fake `rxHex` packets. The app version is 0.2.0-alpha.1 (2). Printer evidence state is distinct from exact model identity and print validation. A user can explicitly confirm the selected device as PD221; service UUIDs alone do not do that. Diagnostic device-info remains behind a confirmation dialog and is sent once.

No HCI capture has been generated. The source files have different historical IDs, which is a defect in the previous APK and cannot be repaired in those originals.
