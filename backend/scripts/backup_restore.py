#!/usr/bin/env python3
"""Offline backup and non-destructive restore for the local Docker PostgreSQL setup."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import sys
import tempfile
import zipfile

UUID = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
NAME = re.compile(r"[A-Za-z_][A-Za-z0-9_-]{0,62}")
MAX_ENTRY = 512 * 1024 * 1024

def run(args, data=None):
    result = subprocess.run(args, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode:
        raise RuntimeError(result.stderr.decode("utf-8", "replace").strip() or "command failed")
    return result.stdout

def db(container, user, database, sql):
    return run(["docker", "exec", "-i", container, "psql", "-X", "-v", "ON_ERROR_STOP=1",
                "-U", user, "-d", database, "-At", "-c", sql]).decode("utf-8").strip()

def check_offline(port):
    with socket.socket() as sock:
        sock.settimeout(1)
        if sock.connect_ex(("127.0.0.1", port)) == 0:
            raise ValueError("Backend port is listening. Stop the backend and all other writers first.")

def digest(data):
    return hashlib.sha256(data).hexdigest()

def verify(archive):
    with zipfile.ZipFile(archive) as z:
        names = z.namelist()
        if len(names) != len(set(names)) or "manifest.json" not in names or "database.dump" not in names:
            raise ValueError("Invalid archive entries")
        if any(info.file_size > MAX_ENTRY for info in z.infolist()):
            raise ValueError("Archive entry exceeds size limit")
        manifest = json.loads(z.read("manifest.json"))
        if manifest.get("format") != 1 or not isinstance(manifest.get("files"), dict):
            raise ValueError("Unsupported backup format")
        expected = manifest["files"]
        if set(names) != {"manifest.json", *expected} or "database.dump" not in expected:
            raise ValueError("Archive content does not match manifest")
        for name, checksum in expected.items():
            if name != "database.dump" and not (name.startswith("media/") and UUID.fullmatch(name[6:])):
                raise ValueError("Invalid archive path")
            if not isinstance(checksum, str) or digest(z.read(name)) != checksum:
                raise ValueError("Backup checksum mismatch: " + name)
        return manifest

def backup(args):
    check_offline(args.backend_port)
    if args.output.exists():
        raise ValueError("Backup destination already exists")
    rows = db(args.container,args.user,args.database,"SELECT id || ':' || size_bytes FROM media ORDER BY id").splitlines()
    files = {}
    for row in rows:
        media_id, separator, size = row.partition(":")
        if not UUID.fullmatch(media_id):
            raise ValueError("Invalid media ID in database")
        path = args.media / media_id
        if path.is_symlink() or not path.is_file():
            raise ValueError("Missing or unsafe media file: " + media_id)
        content = path.read_bytes()
        if not separator or not size.isdigit() or len(content) != int(size):
            raise ValueError("Media size does not match database: " + media_id)
        files["media/" + media_id] = content
    dump = run(["docker","exec",args.container,"pg_dump","-U",args.user,"-d",args.database,
                "--format=custom","--no-owner","--no-privileges"])
    files["database.dump"] = dump
    manifest = {"format": 1, "files": {name:digest(content) for name,content in files.items()}}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=args.output.parent, prefix=".blog-backup-", delete=False) as f:
        temp = Path(f.name)
    try:
        with zipfile.ZipFile(temp,"w",compression=zipfile.ZIP_DEFLATED) as z:
            z.writestr("manifest.json",json.dumps(manifest,sort_keys=True))
            for name,content in files.items(): z.writestr(name,content)
        verify(temp)
        os.link(temp,args.output)
    finally:
        temp.unlink(missing_ok=True)
    print("Backup created:", args.output)

def restore(args):
    check_offline(args.backend_port)
    manifest = verify(args.input)
    if args.media.exists():
        raise ValueError("Media destination already exists; choose a new path")
    existing = db(args.container,args.user,args.database,
                  "SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace "
                  "WHERE n.nspname NOT IN ('pg_catalog','information_schema') AND n.nspname NOT LIKE 'pg_toast%'")
    if existing != "0":
        raise ValueError("Target database is not empty")
    with zipfile.ZipFile(args.input) as z:
        dump=z.read("database.dump")
        run(["docker","exec","-i",args.container,"pg_restore","--list"],dump)
        # Stage files before restoring; a failed restore is never presented as successful.
        args.media.mkdir(parents=True,exist_ok=False)
        for name in manifest["files"]:
            if name.startswith("media/"):
                (args.media / name[6:]).write_bytes(z.read(name))
        run(["docker","exec","-i",args.container,"pg_restore","-U",args.user,"-d",args.database,
             "--exit-on-error","--single-transaction","--no-owner","--no-privileges"],dump)
    ids=set(db(args.container,args.user,args.database,"SELECT id FROM media ORDER BY id").splitlines())
    archived={name[6:] for name in manifest["files"] if name.startswith("media/")}
    if ids != archived:
        raise ValueError("Restored database media entries do not match backup; inspect target before use")
    print("Restore completed:", args.database, args.media)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    sub=parser.add_subparsers(dest="action",required=True)
    for name in ("backup","restore"):
        p=sub.add_parser(name)
        p.add_argument("--container",required=True)
        p.add_argument("--user",required=True)
        p.add_argument("--database",required=True)
        p.add_argument("--media",type=Path,required=True)
        p.add_argument("--backend-port",type=int,default=8080)
        p.add_argument("--confirm-stopped",action="store_true",required=True,
                       help="Confirm the backend and all other database/media writers are stopped")
        p.add_argument("--output" if name=="backup" else "--input",type=Path,required=True)
    a=parser.parse_args()
    try:
        if not NAME.fullmatch(a.user) or not NAME.fullmatch(a.database):
            raise ValueError("Invalid database or user name")
        (backup if a.action=="backup" else restore)(a)
    except (ValueError,RuntimeError,OSError,zipfile.BadZipFile,json.JSONDecodeError) as e:
        print("ERROR:",e,file=sys.stderr); return 1
    return 0

if __name__=="__main__":
    sys.exit(main())
