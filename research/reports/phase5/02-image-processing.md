# Image processing

The Photo Picker is used without broad storage permission. The preparation path supports common image MIME types, rejects unknown types and any input at or above 10 MiB, passes a baseline JPEG through unchanged, and converts other decodable images to baseline JPEG at quality 100. Converted decoding is sampled and limited to reduce memory risk; EXIF orientation is applied. The final JPEG is also required to be below 10 MiB. There is no claimed PD221-specific dimension limit.

Automated Android image fixture coverage for every MIME/size/EXIF boundary is not yet complete. The current implementation was compiled and linted locally; implementation completion is not equivalent to image compatibility on the printer.
