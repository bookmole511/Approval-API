#!/usr/bin/env python3
"""Verify the local approval API against docs/api-test-scenarios.md."""

from __future__ import annotations

import json
import sys
import urllib.error
import urllib.request

BASE_URL = "http://localhost:8080"


class CheckFailed(Exception):
    pass


def request(method: str, path: str, token: str | None = None, body: dict | None = None):
    data = None if body is None else json.dumps(body).encode()
    headers = {"Accept": "application/json"}
    if body is not None:
        headers["Content-Type"] = "application/json"
    if token is not None:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(BASE_URL + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req) as response:
            raw = response.read().decode()
            return response.status, json.loads(raw) if raw else {}
    except urllib.error.HTTPError as error:
        raw = error.read().decode()
        try:
            payload = json.loads(raw) if raw else {}
        except json.JSONDecodeError:
            payload = {"raw": raw}
        return error.code, payload


def expect(condition: bool, message: str) -> None:
    if not condition:
        raise CheckFailed(message)


def token(user_id: str) -> str:
    status, payload = request(
        "POST",
        "/api/v1/auth/login",
        body={"loginId": user_id, "password": "password"},
    )
    expect(status == 200, f"login status {status}: {payload}")
    value = payload.get("data", {}).get("accessToken")
    expect(bool(value), "access token missing")
    return value


def create(requester: str, approvers: list[str], title: str = "출장비") -> dict:
    status, payload = request(
        "POST",
        "/api/v1/approvals",
        requester,
        {"title": title, "type": "expense", "amount": 120000, "approvers": approvers},
    )
    expect(status == 201, f"create status {status}: {payload}")
    return payload["data"]


def field_names(payload: dict) -> set[str]:
    details = payload.get("error", {}).get("details") or []
    return {item.get("field") for item in details}


def run() -> None:
    results: list[tuple[str, str]] = []

    def scenario(scenario_id: str, title: str, fn) -> None:
        try:
            fn()
        except CheckFailed as error:
            results.append((scenario_id, f"FAIL {title}: {error}"))
            print(f"FAIL {scenario_id} {title}: {error}")
        except Exception as error:  # noqa: BLE001 - script should report and continue
            results.append((scenario_id, f"FAIL {title}: {error}"))
            print(f"FAIL {scenario_id} {title}: {error}")
        else:
            results.append((scenario_id, "PASS"))
            print(f"PASS {scenario_id} {title}")

    requester = token("requester-001")
    kim = token("kim")
    lee = token("lee")
    outsider = token("outsider")

    def s01():
        status, payload = request(
            "POST",
            "/api/v1/auth/login",
            body={"loginId": "requester-001", "password": "wrong-password"},
        )
        expect(status == 401, f"wrong password status {status}")
        expect(payload.get("error", {}).get("code") == "UNAUTHORIZED", str(payload))
        expect(bool(requester), "empty token")

    scenario("S01", "로그인", s01)

    def s02():
        status, payload = request("GET", "/api/v1/approvals")
        expect(status == 401, f"status {status}")
        expect(payload.get("error", {}).get("code") == "UNAUTHORIZED", str(payload))

    scenario("S02", "인증 없이 목록 조회", s02)

    created = {}

    def s03():
        created.update(create(requester, ["kim", "lee"]))
        expect(created.get("status") == "pending", str(created))
        expect(created.get("currentApprover") == "kim", str(created))
        expect(created.get("approvers") == ["kim", "lee"], str(created))

    scenario("S03", "승인 요청 생성", s03)
    approval_id = created.get("id", "")

    def s04():
        status, payload = request("GET", "/api/v1/approvals?status=", requester)
        expect(status == 200, f"status {status}")
        ids = [row.get("id") for row in payload.get("data") or []]
        expect(approval_id in ids, f"created id missing: {payload}")

    scenario("S04", "빈 상태 필터", s04)

    def s05():
        status, payload = request("GET", f"/api/v1/approvals/{approval_id}", requester)
        expect(status == 200, f"status {status}")
        expect(payload.get("data", {}).get("id") == approval_id, str(payload))

    scenario("S05", "요청자 상세 조회", s05)

    def s06():
        status, payload = request("GET", f"/api/v1/approvals/{approval_id}", kim)
        expect(status == 200, f"status {status}: {payload}")

    scenario("S06", "결재선 사용자 상세 조회", s06)

    def s07():
        status, payload = request("GET", f"/api/v1/approvals/{approval_id}", outsider)
        expect(status == 403, f"status {status}")
        expect(payload.get("error", {}).get("code") == "FORBIDDEN", str(payload))

    scenario("S07", "외부 사용자 상세 조회", s07)

    def s08():
        status, payload = request(
            "PATCH",
            f"/api/v1/approvals/{approval_id}/status",
            requester,
            {"status": "approved"},
        )
        expect(status == 403, f"status {status}")
        expect(payload.get("error", {}).get("code") == "FORBIDDEN", str(payload))

    scenario("S08", "요청자 본인 승인", s08)

    def s09():
        status, payload = request(
            "PATCH",
            f"/api/v1/approvals/{approval_id}/status",
            kim,
            {"status": "approved", "comment": "1차 확인"},
        )
        data = payload.get("data") or {}
        expect(status == 200, f"status {status}: {payload}")
        expect(data.get("status") == "pending", str(data))
        expect(data.get("currentApprover") == "lee", str(data))

    scenario("S09", "1차 승인", s09)

    def s10():
        status, payload = request(
            "PATCH",
            f"/api/v1/approvals/{approval_id}/status",
            lee,
            {"status": "approved", "comment": "2차 확인"},
        )
        data = payload.get("data") or {}
        expect(status == 200, f"status {status}: {payload}")
        expect(data.get("status") == "approved", str(data))

    scenario("S10", "2차 승인", s10)

    def s11():
        status, payload = request("GET", f"/api/v1/approvals/{approval_id}/history", requester)
        rows = payload.get("data") or []
        comments = [row.get("comment") for row in rows]
        expect(status == 200, f"status {status}")
        expect(len(rows) == 3, str(rows))
        expect("1차 확인" in comments and "2차 확인" in comments, str(comments))

    scenario("S11", "결재 이력", s11)

    def s12():
        doc = create(requester, ["kim"], title="반려 대상")
        status, payload = request(
            "PATCH",
            f"/api/v1/approvals/{doc['id']}/status",
            kim,
            {"status": "rejected", "comment": "반려"},
        )
        expect(status == 200, f"status {status}: {payload}")
        expect(payload.get("data", {}).get("status") == "rejected", str(payload))

    scenario("S12", "반려", s12)

    def s13():
        doc = create(requester, ["kim"], title="취소 대상")
        status, payload = request("DELETE", f"/api/v1/approvals/{doc['id']}", requester)
        expect(status == 200, f"status {status}: {payload}")

    scenario("S13", "요청자 취소", s13)

    def s14():
        doc = create(requester, ["kim"], title="취소 권한")
        status, payload = request("DELETE", f"/api/v1/approvals/{doc['id']}", kim)
        expect(status == 403, f"status {status}")
        expect(payload.get("error", {}).get("code") == "FORBIDDEN", str(payload))

    scenario("S14", "다른 사용자 취소", s14)

    def s15():
        status, payload = request(
            "POST",
            "/api/v1/approvals",
            requester,
            {"title": "", "type": "expense", "amount": -1, "approvers": ["kim"]},
        )
        expect(status == 400, f"status {status}")
        expect(payload.get("error", {}).get("code") == "VALIDATION_ERROR", str(payload))
        names = field_names(payload)
        expect("title" in names and "amount" in names, str(payload))

    scenario("S15", "입력 검증", s15)

    def s16():
        status, payload = request("GET", "/api/v1/approvals?page=0", requester)
        expect(status == 400, f"status {status}")
        expect(payload.get("error", {}).get("code") == "VALIDATION_ERROR", str(payload))

    scenario("S16", "페이지 경계", s16)

    def s17():
        status, payload = request(
            "POST",
            "/api/v1/approvals",
            requester,
            {"title": "출장비", "type": "expense", "amount": 1, "approvers": ["requester-001"]},
        )
        expect(status == 400, f"status {status}")
        expect(payload.get("error", {}).get("code") == "VALIDATION_ERROR", str(payload))

    scenario("S17", "자기 자신을 결재선에 포함", s17)

    def s18():
        status, payload = request(
            "POST",
            "/api/v1/approvals",
            requester,
            {"title": "출장비", "type": "expense", "amount": 1, "approvers": ["kim", "kim"]},
        )
        expect(status == 400, f"status {status}")
        expect(payload.get("error", {}).get("code") == "VALIDATION_ERROR", str(payload))

    scenario("S18", "중복 승인자", s18)

    failed = [item for item in results if item[1] != "PASS"]
    print(f"\n{len(results) - len(failed)}/{len(results)} passed")
    if failed:
        sys.exit(1)


if __name__ == "__main__":
    run()
