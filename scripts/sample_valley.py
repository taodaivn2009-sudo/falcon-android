"""Generate a synthetic nine-chunk fixture exclusively for Falcon inspection."""
import math
from pathlib import Path
from struct import pack, pack_into
import zlib


def label(value):
    return pack(">H", len(value)) + value.encode("ascii")


def tag(kind, key, value):
    return bytes([kind]) + label(key) + value


def words(values, bits):
    per = 64 // bits
    groups = [sum(v << (j * bits) for j, v in enumerate(values[i:i + per]))
              for i in range(0, len(values), per)]
    return pack(">I", len(groups)) + pack(">" + "Q" * len(groups), *groups)


def occupied(x, y, z):
    if z in (24, 25, 36, 37) and abs(x - 24) <= 5:
        if abs(x - 24) >= 4 or 10 <= y <= 11:
            return y <= 11
    if abs(x - 24) < 6:
        return y <= 3
    return y <= 4 + int(2 * math.sin(z / 3) + 2 * math.cos(x / 4))


def chunk(cx, cz):
    coords = [(cx * 16 + i % 16, cz * 16 + i // 16) for i in range(256)]
    cells = [int(occupied(x, y, z)) for y in range(16) for x, z in coords]
    heights = [1 + max(y for y in range(16) if cells[y * 256 + i]) for i in range(256)]
    palette = b"".join(tag(8, "Name", label(name)) + b"\0"
                       for name in ("minecraft:air", "demo:jade"))
    states = tag(9, "palette", pack(">BI", 10, 2) + palette)
    states += tag(12, "data", words(cells, 4))
    section = tag(1, "Y", b"\0") + tag(10, "block_states", states + b"\0") + b"\0"
    root = b"".join(tag(3, name, pack(">i", value)) for name, value in
                    (("xPos", 15 + cx), ("yPos", 0), ("zPos", 15 + cz)))
    root += tag(10, "Heightmaps", tag(12, "WORLD_SURFACE", words(heights, 9)) + b"\0")
    root += tag(9, "sections", pack(">BI", 10, 1) + section)
    return zlib.compress(tag(10, "", root + b"\0"))


if __name__ == "__main__":
    data = bytearray(4096 * 11)
    for i in range(9):
        cx, cz = i % 3, i // 3
        payload = chunk(cx, cz)
        assert len(payload) < 4092
        pack_into(">I", data, 4 * (15 + cx + (15 + cz) * 32), (i+2)*256+1)
        pack_into(">IB", data, 4096 * (i+2), len(payload)+1, 2)
        start = 4096 * (i+2) + 5
        data[start:start + len(payload)] = payload
    Path("build/Falcon-Jade.mca").write_bytes(data)
