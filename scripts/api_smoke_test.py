"""End-to-end API smoke test. 默认打本机；服务器在别的机器上就传 API_BASE，例如 API_BASE=http://10.0.0.5:8080"""
from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request

LOCAL = "http://127.0.0.1:8080"
BASE = os.environ.get("API_BASE", LOCAL).rstrip("/")


def call(method: str, path: str, body=None, token: str | None = None):
    data = None if body is None else json.dumps(body).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            parsed = json.loads(raw)
        except Exception:
            parsed = raw
        return e.code, parsed


def expect(status_code: int, result, label: str, allowed=(200,)):
    if status_code not in allowed:
        raise SystemExit(f"[FAIL] {label}: HTTP {status_code} {result}")
    print(f"[ OK ] {label}")
    return result


def login(email: str) -> tuple[str, dict]:
    s, r = call("POST", "/api/v1/auth/send-code", {"email": email})
    expect(s, r, f"send-code {email}")
    code = r.get("devCode") or os.environ.get("OTP_CODE")
    if not code:
        raise SystemExit("No devCode returned; set OTP_CODE to a real QQ mailbox code")
    s, r = call("POST", "/api/v1/auth/verify", {"email": email, "code": code})
    expect(s, r, f"verify {email}")
    return r["accessToken"], r


def main() -> int:
    s, r = call("GET", "/actuator/health")
    expect(s, r, "health")
    s, r = call("GET", "/api/v1/home")
    home = expect(s, r, "home")
    product = next((p for p in home["featured"] if p["title"] == "99元保1800万哈弗币"), None)
    if not product:
        raise SystemExit("Seed product 99元保1800万哈弗币 not found")
    print("       product:", product["title"], product["id"], "skus:", len(product["skus"]))

    customer_token, customer = login("demo@qq.com")
    print("       customer role:", customer.get("staffRole"), "ageConfirmed:", customer["user"].get("ageConfirmed"))
    s, r = call("POST", "/api/v1/orders", {
        "productId": product["id"], "skuId": product["skus"][0]["id"], "quantity": 1,
        "gameAccount": "smoke-test-operator", "serverName": "国服", "note": "API 冒烟测试，可取消",
    }, customer_token)
    order = expect(s, r, "create order")
    order_id = order["id"]
    print("       order:", order["orderNo"], order["status"], "payable:", order["payableCents"])
    s, r = call("POST", f"/api/v1/orders/{order_id}/pay", {"method": "MOCK"}, customer_token)
    order = expect(s, r, "pay order (mock)")
    print("       paid status:", order["status"])

    dispatcher_token, _ = login("service@qq.com")
    s, r = call("GET", f"/api/v1/staff/orders/{order_id}", token=dispatcher_token)
    expect(s, r, "staff view order")
    s, r = call("POST", f"/api/v1/staff/orders/{order_id}/broadcast", token=dispatcher_token)
    expect(s, r, "broadcast order")

    player_token, player = login("player1@qq.com")
    s, offers = call("GET", "/api/v1/player/offers", token=player_token)
    offers = expect(s, offers, "player offers")
    if not any(o["id"] == order_id for o in offers):
        raise SystemExit("[FAIL] broadcast offer not visible to player1")
    s, r = call("POST", f"/api/v1/player/offers/{order_id}/accept", token=player_token)
    expect(s, r, "player accept offer")
    s, r = call("POST", f"/api/v1/player/orders/{order_id}/start", token=player_token)
    expect(s, r, "player start service")
    s, r = call("POST", f"/api/v1/player/orders/{order_id}/complete", {"note": "已按约定完成保底，截图由客服补录", "fileIds": []}, player_token)
    expect(s, r, "player submit completion")
    s, r = call("POST", f"/api/v1/orders/{order_id}/accept", token=customer_token)
    order = expect(s, r, "customer accept completion")
    print("       final order:", order["status"], "playerShareCents:", order["playerShareCents"])
    s, r = call("GET", "/api/v1/orders", token=customer_token)
    orders = expect(s, r, "customer order list")
    print("       customer orders:", len(orders))
    s, r = call("POST", f"/api/v1/orders/{order_id}/reviews", {"rating": 5, "content": "响应很快，过程清楚。", "anonymous": False}, customer_token)
    expect(s, r, "customer review")
    s, r = call("GET", "/api/v1/staff/earnings", token=player_token)
    earnings = expect(s, r, "player earnings")
    print("       player wallet:", earnings["wallet"], "ledger entries:", len(earnings["ledger"]))
    s, r = call("GET", "/api/v1/staff/dashboard", token=dispatcher_token)
    dash = expect(s, r, "staff dashboard")
    print("       dashboard metrics:", dash["metrics"])
    s, r = call("GET", "/api/v1/staff/finance/overview", token=dispatcher_token)
    print("       dispatcher finance access status (expected 403):", s)
    owner_token, _ = login("owner@qq.com")
    s, r = call("GET", "/api/v1/staff/finance/overview", token=owner_token)
    finance = expect(s, r, "owner finance overview")
    print("       finance summary:", finance["summary"])
    print("ALL SMOKE TESTS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
