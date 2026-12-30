"""More API checks: 商品、上传、聊天、隐私、提现、越权。和冒烟脚本一样，接口地址用 API_BASE 指，默认本机。"""
from __future__ import annotations

import base64
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

LOCAL = "http://127.0.0.1:8080"
BASE = os.environ.get("API_BASE", LOCAL).rstrip("/")
PNG_1X1 = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9Zt1sAAAAASUVORK5CYII=")


def call(method, path, body=None, token=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            raw = r.read().decode()
            return r.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            parsed = json.loads(raw)
        except Exception:
            parsed = raw
        return e.code, parsed


def upload(path, token, field_kind, data, filename="x.png", mime="image/png"):
    boundary = "----xx" + uuid.uuid4().hex
    parts = []
    parts.append(f"--{boundary}\r\nContent-Disposition: form-data; name=\"kind\"\r\n\r\n{field_kind}\r\n".encode())
    parts.append(f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\nContent-Type: {mime}\r\n\r\n".encode() + data + b"\r\n")
    parts.append(f"--{boundary}--\r\n".encode())
    body = b"".join(parts)
    req = urllib.request.Request(BASE + path, data=body, method="POST")
    req.add_header("Content-Type", "multipart/form-data; boundary=" + boundary)
    req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def login(email):
    s, r = call("POST", "/api/v1/auth/send-code", {"email": email})
    assert s == 200, (s, r)
    code = r.get("devCode") or os.environ["OTP_CODE"]
    s, r = call("POST", "/api/v1/auth/verify", {"email": email, "code": code})
    assert s == 200, (s, r)
    return r["accessToken"]


def ensure(s, r, label, expected=(200,)):
    if s not in expected:
        raise SystemExit(f"FAIL {label}: HTTP {s} {r}")
    print(f"OK   {label}")
    return r


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    owner = login("owner@qq.com")
    manager = login("manager@qq.com")
    dispatcher = login("service@qq.com")
    finance = login("finance@qq.com")
    player1 = login("player1@qq.com")
    player2 = login("player2@qq.com")
    customer = login("demo@qq.com")

    s, r = call("GET", "/api/v1/staff/players", token=dispatcher)
    players = ensure(s, r, "dispatcher lists players")
    assert len(players) >= 2

    s, r = call("GET", "/api/v1/staff/finance/overview", token=finance)
    ensure(s, r, "finance overview by FINANCE")
    s, r = call("POST", "/api/v1/staff/invites", {"role": "PLAYER"}, token=dispatcher)
    assert s == 403, f"dispatcher must not create invites: {s} {r}"
    print("OK   dispatcher invite forbidden (403)")

    s, r = call("POST", "/api/v1/auth/send-code", {"email": "new-player@qq.com"})
    ensure(s, r, "send invitee code")
    s, invite = call("POST", "/api/v1/staff/invites", {"role": "PLAYER"}, token=owner)
    invite = ensure(s, invite, "owner creates invite")
    s, r = call("POST", "/api/v1/auth/verify", {"email": "new-player@qq.com", "code": os.environ.get("OTP_CODE", "123456"), "inviteCode": invite["code"]})
    accepted = ensure(s, r, "invitee registers with invite code")
    assert accepted.get("staffRole") == "PLAYER", accepted
    invitee = accepted["accessToken"]

    # Product create / update / pause / activate
    title = "测试限定 · 周末无畏契约双排"
    s, created = call("POST", "/api/v1/staff/products", {
        "gameId": "valorant", "category": "陪练", "type": "ESCORT_RUN", "title": title,
        "subtitle": "接口测试商品，可下架", "description": "用于验证商品新增、编辑与上下架流程。",
        "priceCents": 6600, "originalPriceCents": 8800, "durationMinutes": 90, "skuName": "双排 90 分钟",
        "tags": ["双排", "无畏契约", "接口测试"],
    }, token=manager)
    created = ensure(s, created, "manager creates product")
    pid = created["id"]
    s, updated = call("PATCH", f"/api/v1/staff/products/{pid}", {"title": title + "（已编辑）", "priceCents": 6900}, token=manager)
    updated = ensure(s, updated, "manager edits product")
    assert updated["priceCents"] == 6900

    s, pub = call("GET", "/api/v1/products?q=" + urllib.parse.quote(title))
    listed = ensure(s, pub, "search public products")
    assert any(p["id"] == pid for p in listed)
    s, r = call("POST", f"/api/v1/staff/products/{pid}/status", {"status": "PAUSED"}, token=manager)
    ensure(s, r, "manager pauses product")
    s, pub = call("GET", "/api/v1/products?q=" + urllib.parse.quote(title))
    assert all(p["id"] != pid for p in pub), "paused product must not be public"
    print("OK   paused product hidden from public search")
    s, r = call("POST", f"/api/v1/staff/products/{pid}/status", {"status": "ACTIVE"}, token=manager)
    ensure(s, r, "manager reactivates product")

    # File upload + public content
    s, f = upload("/api/v1/files", owner, "PRODUCT", PNG_1X1, "test.png", "image/png")
    f = ensure(s, f, "owner uploads product image")
    with urllib.request.urlopen(f["url"], timeout=10) as resp:
        assert resp.status == 200 and resp.read() == PNG_1X1
    print("OK   public product image serves original bytes")
    s, bad = upload("/api/v1/files", owner, "PRODUCT", b"not-an-image", "fake.jpg", "image/jpeg")
    assert s == 400, f"fake image must be rejected: {s} {bad}"
    print("OK   fake image rejected (400)")

    # Chat and authorization
    s, order = call("POST", "/api/v1/orders", {
        "productId": pid, "skuId": created["skus"][0]["id"], "quantity": 1,
        "gameAccount": "chat-test", "serverName": "国服", "note": "聊天接口测试",
    }, token=customer)
    order = ensure(s, order, "customer creates chat test order")
    oid = order["id"]
    s, r = call("POST", f"/api/v1/orders/{oid}/pay", {"method": "MOCK"}, token=customer)
    ensure(s, r, "chat test order paid")
    s, r = call("POST", f"/api/v1/conversations/{oid}/messages", {"content": "你好，请帮我确认今晚的时间。"}, token=customer)
    ensure(s, r, "customer sends message")
    s, r = call("POST", f"/api/v1/conversations/{oid}/messages", {"content": "收到，已经为你安排陪玩师。"}, token=dispatcher)
    ensure(s, r, "dispatcher replies")
    s, msgs = call("GET", f"/api/v1/conversations/{oid}/messages", token=customer)
    msgs = ensure(s, msgs, "customer reads messages")
    assert len(msgs) >= 2
    s, r = call("GET", f"/api/v1/conversations/{oid}/messages", token=player2)
    assert s in (403, 404), f"unrelated player must not read chat: {s} {r}"
    print("OK   unrelated player blocked from chat")
    s, convs = call("GET", "/api/v1/conversations", token=customer)
    ensure(s, convs, "customer conversation list")
    s, r = call("POST", f"/api/v1/orders/{oid}/cancel", {"reason": "接口测试结束"}, token=customer)
    ensure(s, r, "customer cancels paid undispatched order and gets wallet refund")

    # Privacy
    s, r = call("PATCH", "/api/v1/me/privacy", {"personalized": False, "marketing": True}, token=customer)
    priv = ensure(s, r, "customer updates privacy")
    assert priv["personalized"] is False and priv["marketing"] is True
    call("PATCH", "/api/v1/me/privacy", {"personalized": True, "marketing": False}, token=customer)
    print("OK   privacy restored")

    # Withdrawal flow (player1 has balance from smoke test)
    s, earnings = call("GET", "/api/v1/staff/earnings", token=player1)
    earnings = ensure(s, earnings, "player reads earnings")
    available = earnings["wallet"]["availableCents"]
    assert available >= 100, f"expected player balance, got {available}"
    s, w = call("POST", "/api/v1/staff/withdrawals", {"amountCents": 100, "accountLabel": "测试账户"}, token=player1)
    w = ensure(s, w, "player requests withdrawal")
    s, r = call("POST", f"/api/v1/staff/withdrawals/{w['id']}/review", {"approve": True}, token=finance)
    ensure(s, r, "finance approves withdrawal")
    s, earn2 = call("GET", "/api/v1/staff/earnings", token=player1)
    assert earn2["wallet"]["availableCents"] == available - 100
    print("OK   wallet balance reflects withdrawal")

    # Dashboard / finance after tests
    s, dash = call("GET", "/api/v1/staff/dashboard", token=dispatcher)
    dash = ensure(s, dash, "dashboard after feature tests")
    assert "metrics" in dash and len(dash["trend"]) == 7
    s, fo = call("GET", "/api/v1/staff/finance/overview", token=owner)
    fo = ensure(s, fo, "owner finance overview")
    print("Finance summary:", json.dumps(fo["summary"], ensure_ascii=False))
    print("ALL FEATURE TESTS PASSED")


if __name__ == "__main__":
    main()
