# PD221 image transfer MVP guide

## Current pre-release boundary

The app can select an image through Android Photo Picker and prepare a local JPEG preview. It does not connect an image transfer operation to the printer UI. `ObexPutSession` is a transport implementation tested with virtual byte streams only. No image PUT was sent to the physical PD221. Do not interpret a successful OBEX CONNECT as a print.

The transfer control remains unavailable until a separate explicit approval to enable real hardware printing. A future approval should be requested only after paper is available and a reviewed APK/build is ready.

## Image preparation

Supported picker MIME types are JPEG, PNG, WebP, GIF, and BMP. Inputs must be smaller than 10 MiB; an input of exactly 10 MiB is rejected. A recognized baseline JPEG is copied byte for byte into a private cache file. Other decodable formats, including progressive JPEG, are decoded with a bounded sample size and converted to baseline JPEG at quality 100. EXIF orientation is applied for converted images. The final JPEG must also remain under 10 MiB. Temporary source and prepared files are deleted when replaced, removed, or the ViewModel is cleared.

The direct path preserves JPEG bytes and dimensions; no model-specific resolution cap is claimed. The conversion path limits decoding to avoid excessive allocations, and can reduce large images through sampling. Some very large images will be refused. The Photo Picker URI itself is not placed in diagnostic exports.

## Interpreting results

An accepted OBEX PUT (when the app eventually enables it) means the peer accepted the transfer protocol request. It does not verify paper presence, mechanical printing, image quality, or completion. An uncertain response must not be retried automatically because the image may already have reached the printer.
