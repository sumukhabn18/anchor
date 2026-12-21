"""Exercise the deployed Firebase -> Cloud Run -> provider path using a disposable anonymous user."""
import argparse
import json
from pathlib import Path
import re
import sys
import uuid
import time
from urllib.error import HTTPError
from urllib.parse import urlencode, urlparse
from urllib.request import Request, urlopen


def post(url, data, content_type="application/json", token=None):
    body = json.dumps(data).encode() if content_type == "application/json" else urlencode(data).encode()
    headers = {"Content-Type": content_type}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = Request(url, data=body, headers=headers)
    try:
        with urlopen(request, timeout=30) as response:
            return response.status, json.load(response)
    except HTTPError as error:
        try:
            parsed = json.load(error)
        except (ValueError, UnicodeError):
            parsed = {}
        return error.code, parsed


CASES = [
    ("Serendipity", r"chance|unexpected|accident|fortunate", 200),
    ("Misogyny", r"women|woman|female", 200),
    ("Piece of cake", r"easy|simple|little effort", 200),
    ("Stop the cap", r"lying|lie|dishonest|exaggerat|truth", 200),
    ("Rizz", r"charm|charisma|flirt|attract", 200),
    ("Aura farming", r"cool|charism|impress|image|reputation|attention|perception", 200),
    ("Spit bowling", "", 422),
    ("Aquistic", "", 422),
    ("Not my circus, not my monkeys", r"responsib|problem|concern|involv|business", 200),
    ("In the nick of time", r"just|last|before|barely", 200),
    ("Carry coals to Newcastle", r"unnecessary|abundan|plent|already|pointless|redundant", 200),
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", help="Verified HTTPS URL of an Anchor Cloud Run revision")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--term", default="In the nick of time")
    mode.add_argument("--suite", action="store_true", help="Run the acceptance terms against the provider")
    args = parser.parse_args()
    path = Path(__file__).resolve().parents[1] / "app" / "vocabulary-public.properties"
    config = dict(line.split("=", 1) for line in path.read_text().splitlines() if line and not line.startswith("#"))
    url = (args.url or config["ANCHOR_API_URL"]).rstrip("/")
    parsed = urlparse(url)
    if parsed.scheme != "https" or not (parsed.hostname or "").endswith(".run.app"):
        raise ValueError("Use the HTTPS Cloud Run URL from the project console")
    cases = CASES if args.suite else [next((c for c in CASES if c[0].casefold() == args.term.casefold()), (args.term, "", 200))]
    key = config["ANCHOR_FIREBASE_API_KEY"]
    auth_api = "https://identitytoolkit.googleapis.com/v1/accounts:"
    status, _ = post(url + "/v1/define", {"term": cases[0][0]})
    if status != 401:
        raise RuntimeError(f"Unauthenticated lookup returned HTTP {status}, expected 401")
    status, account = post(auth_api + "signUp?key=" + key, {"returnSecureToken": True})
    if status != 200:
        raise RuntimeError(f"Firebase anonymous sign-in returned HTTP {status}")
    token = account["idToken"]
    try:
        status, session = post("https://securetoken.googleapis.com/v1/token?key=" + key,
                               {"grant_type": "refresh_token", "refresh_token": account["refreshToken"]},
                               "application/x-www-form-urlencoded")
        if status != 200:
            raise RuntimeError(f"Firebase refresh returned HTTP {status}")
        token = session["id_token"]
        print("PASS Anonymous sign-in, token refresh, and rejection of unauthenticated lookup", flush=True)
        failures = 0
        for term, expected, expected_status in cases:
            start = time.monotonic()
            status, answer = post(url + "/v1/define", {"term": term, "requestId": str(uuid.uuid4())}, token=token)
            elapsed = time.monotonic() - start
            meaning = answer.get("meaning", "")
            code = answer.get("code", "")
            if expected_status == 422:
                passed = status == 422 and code == "needs_context" and not meaning
            else:
                passed = status == 200 and bool(meaning.strip()) and re.search(expected, meaning, re.IGNORECASE)
            print(f"{'PASS' if passed else 'FAIL'} {term} | HTTP {status} | {elapsed:.2f}s | "
                  f"{meaning or code or answer.get('error', 'no answer')}", flush=True)
            if status == 200:
                for field in ("context", "tone", "example"):
                    if answer.get(field):
                        print(f"  {field}: {answer[field]}", flush=True)
            if not passed:
                failures += 1
        if failures:
            raise SystemExit(1)
    finally:
        status, _ = post(auth_api + "delete?key=" + key, {"idToken": token})
        if status != 200:
            print(f"Temporary test identity cleanup returned HTTP {status}", file=sys.stderr)


if __name__ == "__main__":
    main()
