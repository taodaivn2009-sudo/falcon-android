"""Build a private offline import from an existing local installation."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile


def prepare(root, output):
    root = root.resolve(strict=True)

    def local(name):
        path = (root / name).resolve(strict=True)
        path.relative_to(root)
        if not path.is_file():
            raise ValueError(name)
        return path

    base = "versions/26.4/26.4"
    descriptor = local(base + ".json")
    info = json.loads(descriptor.read_text(encoding="utf-8"))
    if info["id"] != "26.4":
        raise ValueError("Expected version 26.4")
    index = info["assetIndex"]
    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,64}", index["id"]):
        raise ValueError("Invalid asset index")
    index_name = "assets/indexes/" + index["id"] + ".json"
    objects = json.loads(local(index_name).read_text(encoding="utf-8"))["objects"]
    items = {base + ".jar": info["downloads"]["client"], index_name: index}
    for item in objects.values():
        digest = item["hash"]
        if not re.fullmatch("[a-f0-9]{40}", digest):
            raise ValueError("Invalid object hash")
        items["assets/objects/" + digest[:2] + "/" + digest] = item
    with output.open("xb") as dest:
        try:
            with zipfile.ZipFile(dest, "w", compression=zipfile.ZIP_STORED) as archive:
                archive.write(descriptor, base + ".json")
                for name, spec in items.items():
                    checksum = hashlib.sha1()
                    size = 0
                    with local(name).open("rb") as src, archive.open(name, "w") as dst:
                        for block in iter(lambda: src.read(65536), b""):
                            size += len(block)
                            checksum.update(block)
                            dst.write(block)
                    if size != spec["size"] or checksum.hexdigest() != spec.get("hash", spec.get("sha1")):
                        raise ValueError("Mismatched local file: " + name)
            if dest.tell() > (1536 << 20):
                raise ValueError("Archive exceeds 1.5 GiB")
        except BaseException:
            dest.close()
            output.unlink()
            raise
    print("Private import created:", output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path, help="Local .minecraft directory")
    parser.add_argument("output", type=Path, help="New private ZIP file")
    args = parser.parse_args()
    prepare(args.root, args.output)
