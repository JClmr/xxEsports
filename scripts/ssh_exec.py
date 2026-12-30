"""Small local helper: run a command on the configured SSH host.

Credentials come from SSH_HOST / SSH_USER / SSH_PASSWORD env vars.
Optional stdin can be supplied through SSH_STDIN (used for sudo -S).
"""
from __future__ import annotations

import os
import sys

import paramiko


def main() -> int:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    host = os.environ.get("SSH_HOST", "")
    user = os.environ.get("SSH_USER", "")
    password = os.environ.get("SSH_PASSWORD")
    if not host or not user or not password:
        print("先把 SSH_HOST / SSH_USER / SSH_PASSWORD 三个环境变量填上（别写进仓库）", file=sys.stderr)
        return 2

    command = os.environ.get("SSH_COMMAND") or (sys.argv[-1] if len(sys.argv) > 1 else sys.stdin.read())
    client = paramiko.SSHClient()
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    try:
        client.connect(
            host,
            username=user,
            password=password,
            timeout=15,
            banner_timeout=15,
            auth_timeout=15,
            look_for_keys=False,
            allow_agent=False,
        )
        stdin, stdout, stderr = client.exec_command(command, timeout=120, get_pty=False)
        stdin_data = os.environ.get("SSH_STDIN")
        if stdin_data:
            stdin.write(stdin_data)
            stdin.flush()
        stdin.channel.shutdown_write()
        out = stdout.read().decode("utf-8", "replace")
        err = stderr.read().decode("utf-8", "replace")
        status = stdout.channel.recv_exit_status()
        if out:
            print(out, end="")
        if err:
            print(err, end="", file=sys.stderr)
        return status
    finally:
        client.close()


if __name__ == "__main__":
    raise SystemExit(main())
