"""Write an empty vbmeta image with verity and verification turned off.

  python3 tools/vbmeta.py out/vbmeta-disabled.img

Same bytes as `avbtool make_vbmeta_image --flags 3 --padding_size 4096`:
a header with no descriptors, no key and algorithm NONE.
"""
import struct
import sys

FLAGS = 3  # HASHTREE_DISABLED | VERIFICATION_DISABLED

header = struct.pack(
    ">4sIIQQI11QII48s80s",
    b"AVB0", 1, 0,  # magic, libavb 1.0
    0, 0,           # authentication / auxiliary block sizes
    0,              # algorithm NONE
    *([0] * 11),    # hash, signature, key, key metadata, descriptor offsets/sizes, rollback index
    FLAGS, 0,       # flags, rollback index location
    b"ember vbmeta 1.0", b"",
)
assert len(header) == 256
with open(sys.argv[1], "wb") as f:
    f.write(header.ljust(4096, b"\0"))
print("wrote", sys.argv[1])
