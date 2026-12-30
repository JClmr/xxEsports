"""Upload a local file to the configured SSH host via SFTP.

Environment: SSH_HOST, SSH_USER, SSH_PASSWORD, LOCAL_PATH, REMOTE_PATH.
"""
from __future__ import annotations

import os
import posixpath
import sys

import paramiko


def main() -> int:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    host = os.environ.get("SSH_HOST", "")
    user = os.environ.get("SSH_USER", "")
    password = os.environ.get("SSH_PASSWORD")
    local_path = os.environ.get("LOCAL_PATH")
    remote_path = os.environ.get("REMOTE_PATH")
    if not host or not user or not password or not local_path or not remote_path:
        print("SSH_HOST / SSH_USER / SSH_PASSWORD / LOCAL_PATH / REMOTE_PATH 都填上再来", file=sys.stderr)
        return 2
    client = paramiko.SSHClient()
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    client.connect(host, username=user, password=password, timeout=15, look_for_keys=False, allow_agent=False)
    try:
        sftp = client.open_sftp()
        parent = posixpath.dirname(remote_path)
        if parent:
            parts = parent.strip("/").split("/")
            cur = "/"
            for part in parts:
                cur = posixpath.join(cur, part)
                try:
                    sftp.stat(cur)
                except FileNotFoundError:
                    sftp.mkdir(cur)
        sftp.put(local_path, remote_path, confirm=True)
        sftp.close()
        print(f"uploaded {local_path} -> {host}:{remote_path}")
    finally:
        client.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
