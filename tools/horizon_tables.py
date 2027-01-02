"""Rebuild or verify Cubiq's computed tables against horizon-prepare pack-facts output.

Usage: python tools/horizon_tables.py path/to/horizon-facts-26.4.1.zip [--write]
Generate the input with Horizon revision 03eb48c5ff19390eebe025892885fa6f82c3fedb.
Only computed tables and the manifest belong in the APK.
"""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
from zipfile import ZipFile, ZIP_DEFLATED

CLIENT = "32a48281531d930e37901a7dda4bfa945f4ad92cbd3bd00308bfcc63a52809a1"
BUNDLE = Path(__file__).resolve().parents[1] / "CubiqLauncher/src/main/assets/engine-data-26.4.1.zip"


def run():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("facts", type=Path)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    with ZipFile(args.facts) as source:
        index = json.loads(source.read("horizon-facts.json"))
        manifest = index["manifest"]
        if (index["output_version"] != 6 or manifest["schema"] != 7 or
                manifest["minecraft"] != "26.4.1" or manifest["client_sha256"] != CLIENT):
            raise ValueError("Expected Horizon 26.4.1 facts, output 6, schema 7")
        tables = index["files"]
        if len(tables) != 33 or not {"registries.json", "facts.json", "worldgen/block_flags.json"} <= tables.keys():
            raise ValueError("Incomplete facts archive")
        for name, digest in tables.items():
            path = PurePosixPath(name)
            if (path.is_absolute() or ".." in path.parts or chr(92) in name or ":" in name or
                    path.parts[0] in {"assets", "data"} or path.suffix not in {".json", ".nbt"} or
                    hashlib.sha256(source.read(name)).hexdigest() != digest):
                raise ValueError(f"Invalid table {name}")
        if args.write:
            temporary = BUNDLE.with_suffix(".tmp")
            with ZipFile(temporary, "w", ZIP_DEFLATED, compresslevel=7) as output:
                for name in sorted(tables):
                    output.writestr(name, source.read(name))
                output.writestr("horizon-resources.json", json.dumps(manifest))
            temporary.replace(BUNDLE)
    with ZipFile(BUNDLE) as result:
        if sorted(result.namelist()) != sorted([*tables, "horizon-resources.json"]):
            raise ValueError("Unexpected table list")
        if json.loads(result.read("horizon-resources.json")) != manifest:
            raise ValueError("Manifest mismatch")
        for name, digest in tables.items():
            if hashlib.sha256(result.read(name)).hexdigest() != digest:
                raise ValueError(f"Checksum mismatch for {name}")
    print("Verified 26.4.1 manifest and all 33 tables")


if __name__ == "__main__":
    run()
