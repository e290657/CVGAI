"""OpenAI 兼容模拟服务：仅用于 CVGAI M5/M6 自动化测试。

用法：
  E:\\py\\python.exe tools\\mockprovider\\server.py --port 18991
接口：
  GET  /v1/models
  POST /v1/chat/completions  （stream=true 时返回 SSE；stream=false 返回 JSON）
  GET  /health

模拟器内访问：http://10.0.2.2:18991/v1
"""
import argparse
import json
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit

DEFAULT_MODELS = [
    "mock-model",
    "mock-model-a",
    "mock-model-b",
    "mock-fast",
    "mock-deep",
]

STREAM_DELAY_SECONDS = 0.08
MAX_BODY_BYTES = 8 * 1024 * 1024


def _content_text(content):
    """把 OpenAI messages[].content 归一成纯文本，兼容字符串/分段数组/空值。"""
    if content is None:
        return ""
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        parts = []
        for item in content:
            if isinstance(item, dict):
                text = item.get("text")
                if text is None and isinstance(item.get("content"), str):
                    text = item["content"]
                parts.append("" if text is None else str(text))
            elif item is not None:
                parts.append(str(item))
        return "".join(parts)
    return str(content)


def _short(text, limit=40):
    text = " ".join(text.split())
    if len(text) <= limit:
        return text
    return text[:limit] + "..."


def _build_reply(model, messages):
    """构造回显：模型名 + 收到消息数 + 上下文轨迹，用于验证多轮上下文传递。"""
    if not isinstance(messages, list):
        messages = []
    count = len(messages)
    trace = []
    last_user = ""
    for index, message in enumerate(messages, 1):
        if not isinstance(message, dict):
            role, text = "unknown", _content_text(message)
        else:
            role = str(message.get("role") or "user")
            text = _content_text(message.get("content"))
        trace.append("%d.%s(%d字)" % (index, role, len(text)))
        if role == "user":
            last_user = text
    context = " | ".join(trace) if trace else "无"
    return (
        "[%s] 收到 %d 条消息。上下文=%s。最后用户输入=%s。"
        "这是用于验证流式上屏与多轮上下文的 mock 回复。"
        % (model, count, context, _short(last_user) or "无")
    )


def _split_chunks(text, size=6):
    """按固定字符数切块，至少两块，便于观察流式逐块上屏。"""
    chunks = [text[i:i + size] for i in range(0, len(text), size)]
    if len(chunks) <= 1:
        mid = max(1, len(text) // 2)
        chunks = [text[:mid], text[mid:]]
    return chunks


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    server_version = "CVGAIMockProvider/2.0"

    def log_message(self, fmt, *args):
        pass

    def _json(self, payload, status=200):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _error(self, message, status=400, code="invalid_request_error"):
        # 出错时关闭连接：未读取的请求体不会污染同一 keep-alive 连接上的后续请求。
        self.close_connection = True
        body = json.dumps(
            {"error": {"message": message, "type": code}}, ensure_ascii=False
        ).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(body)

    def _sse_start(self):
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream; charset=utf-8")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Connection", "close")
        self.send_header("X-Accel-Buffering", "no")
        self.end_headers()

    def _sse_write(self, payload):
        if isinstance(payload, str):
            data = payload
        else:
            data = json.dumps(payload, ensure_ascii=False)
        self.wfile.write(("data: " + data + "\n\n").encode("utf-8"))
        self.wfile.flush()

    def _read_payload(self):
        raw_length = self.headers.get("Content-Length", "0") or "0"
        try:
            length = int(raw_length)
        except ValueError:
            self._error("invalid Content-Length")
            return None
        if length < 0 or length > MAX_BODY_BYTES:
            self._error("request body too large", 413)
            return None
        if length == 0:
            return {}
        raw = self.rfile.read(length)
        try:
            payload = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            self._error("invalid JSON body")
            return None
        if not isinstance(payload, dict):
            self._error("JSON body must be an object")
            return None
        return payload

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_GET(self):
        path = urlsplit(self.path).path.rstrip("/") or "/"
        if path in ("/v1/models", "/models"):
            self._json({
                "object": "list",
                "data": [
                    {"id": model, "object": "model", "owned_by": "cvgai-mock"}
                    for model in DEFAULT_MODELS
                ],
            })
        elif path in ("/health", "/v1/health"):
            self._json({"status": "ok", "service": "cvgai-mock-provider"})
        else:
            self._error("not found", 404, "not_found_error")

    def do_POST(self):
        path = urlsplit(self.path).path.rstrip("/") or "/"
        if path not in ("/v1/chat/completions", "/chat/completions"):
            self._error("not found", 404, "not_found_error")
            return
        auth = self.headers.get("Authorization", "")
        if not auth.startswith("Bearer "):
            self._error("missing key", 401, "authentication_error")
            return
        payload = self._read_payload()
        if payload is None:
            return

        messages = payload.get("messages")
        if not isinstance(messages, list):
            messages = []
        model = payload.get("model") or "mock-model"
        if not isinstance(model, str):
            model = "mock-model"
        stream = payload.get("stream", False)
        if isinstance(stream, str):
            stream = stream.strip().lower() in ("1", "true", "yes", "on")

        reply = _build_reply(model, messages)
        completion_id = "chatcmpl-mock-%s" % uuid.uuid4().hex[:12]
        created = int(time.time())

        if not stream:
            self._json({
                "id": completion_id,
                "object": "chat.completion",
                "created": created,
                "model": model,
                "choices": [{
                    "index": 0,
                    "message": {"role": "assistant", "content": reply},
                    "finish_reason": "stop",
                }],
                "usage": {
                    "prompt_tokens": sum(len(_content_text(
                        m.get("content") if isinstance(m, dict) else m)) for m in messages),
                    "completion_tokens": len(reply),
                    "total_tokens": len(reply),
                },
            })
            return

        self._sse_start()
        try:
            self._sse_write({
                "id": completion_id,
                "object": "chat.completion.chunk",
                "created": created,
                "model": model,
                "choices": [{"index": 0, "delta": {"role": "assistant"}, "finish_reason": None}],
            })
            for chunk in _split_chunks(reply):
                if not chunk:
                    continue
                self._sse_write({
                    "id": completion_id,
                    "object": "chat.completion.chunk",
                    "created": created,
                    "model": model,
                    "choices": [{"index": 0, "delta": {"content": chunk}, "finish_reason": None}],
                })
                time.sleep(STREAM_DELAY_SECONDS)
            self._sse_write({
                "id": completion_id,
                "object": "chat.completion.chunk",
                "created": created,
                "model": model,
                "choices": [{"index": 0, "delta": {}, "finish_reason": "stop"}],
            })
            self._sse_write("[DONE]")
        except (BrokenPipeError, ConnectionResetError):
            return
        finally:
            self.close_connection = True


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=18991)
    parser.add_argument("--host", "--bind", dest="host", default="0.0.0.0")
    args = parser.parse_args()
    server = ThreadingHTTPServer((args.host, args.port), Handler)
    print("mock provider listening on %s:%d" % (args.host, args.port), flush=True)
    print("emulator base url: http://10.0.2.2:%d/v1" % args.port, flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
