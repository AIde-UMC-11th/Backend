"""소셜 로그인 확인용 임시 front.

실행: python3 temp-front/server.py  ->  http://localhost:3000
"""

import json
import re
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlencode, urlsplit

ROOT: Path = Path(__file__).resolve().parent
PORT: int = 3000
APPLE_CALLBACK: str = "/oauth/apple/callback"
MAX_FORM_BYTES: int = 16_384
HANGUL: re.Pattern[str] = re.compile("[가-힣]+")


def apple_profile(user_json: str) -> dict[str, str]:
    """Apple의 user JSON에서 name, email을 꺼낸다. 없는 값은 넣지 않는다."""
    try:
        user: object = json.loads(user_json)
    except json.JSONDecodeError:
        return {}
    if not isinstance(user, dict):
        return {}
    name: object = user.get("name")
    parts: dict[str, object] = name if isinstance(name, dict) else {}
    first: str = str(parts.get("firstName") or "")
    last: str = str(parts.get("lastName") or "")
    # 한글 이름은 성+이름으로 붙이고, 그 밖에는 "first last".
    full: str = last + first if HANGUL.fullmatch(last + first) else f"{first} {last}".strip()
    email: object = user.get("email")
    profile: dict[str, str] = {}
    if full:
        profile["name"] = full
    if isinstance(email, str) and email:
        profile["email"] = email
    return profile


class FrontHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        path: str = urlsplit(self.path).path
        if path == "/app.js":
            self._send_file("app.js", "text/javascript; charset=utf-8")
        elif path == "/" or path.startswith("/oauth/"):
            self._send_file("index.html", "text/html; charset=utf-8")
        else:
            self.send_error(HTTPStatus.NOT_FOUND)

    def do_POST(self) -> None:
        """Apple은 결과를 form POST로 보낸다. 다른 소셜과 같게 GET 콜백으로 바꾼다."""
        if urlsplit(self.path).path != APPLE_CALLBACK:
            self.send_error(HTTPStatus.NOT_FOUND)
            return
        length: int = min(int(self.headers.get("Content-Length", "0")), MAX_FORM_BYTES)
        form: dict[str, list[str]] = parse_qs(self.rfile.read(length).decode("utf-8"))
        query: dict[str, str] = {key: form[key][0] for key in ("code", "state", "error") if key in form}
        if "user" in form:
            query.update(apple_profile(form["user"][0]))
        self.send_response(HTTPStatus.SEE_OTHER)
        self.send_header("Location", f"{APPLE_CALLBACK}?{urlencode(query)}")
        self.end_headers()

    def log_request(self, code: int | str = "-", size: int | str = "-") -> None:
        # code와 이름이 들어 있는 query는 log에 남기지 않는다.
        self.log_message("%s %s %s", self.command, urlsplit(self.path).path, code)

    def _send_file(self, name: str, content_type: str) -> None:
        body: bytes = (ROOT / name).read_bytes()
        self.send_response(HTTPStatus.OK)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    print(f"임시 front: http://localhost:{PORT}")
    ThreadingHTTPServer(("127.0.0.1", PORT), FrontHandler).serve_forever()
