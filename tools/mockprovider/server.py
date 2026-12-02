"""OpenAI 兼容模拟服务：仅用于 CVGAI M5/M6 自动化测试。

用法：
  E:\\py\\python.exe tools\\mockprovider\\server.py --port 18991
接口：
  GET  /v1/models
  POST /v1/chat/completions  （stream=true 时返回 SSE）
"""
import argparse
import json
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass

    def _json(self, payload, status=200):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path.startswith("/v1/models"):
            self._json({"data": [{"id": "mock-model", "object": "model"}]})
        else:
            self._json({"error": "not found"}, 404)

    def do_POST(self):
        if not self.path.startswith("/v1/chat/completions"):
            self._json({"error": "not found"}, 404)
            return
        auth = self.headers.get("Authorization", "")
        if not auth.startswith("Bearer "):
            self._json({"error": "missing key"}, 401)
            return
        length = int(self.headers.get("Content-Length", "0"))
        payload = json.loads(self.rfile.read(length).decode("utf-8"))
        messages = payload.get("messages", [])
        prompt = messages[-1].get("content", "") if messages else ""
        model = payload.get("model", "mock-model")
        # M6：按模型名区分回复，便于验证"两个不同模型各自出报告"。
        reply = "[%s] mock reply: %s" % (model, prompt)
        if payload.get("stream"):
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream; charset=utf-8")
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            for chunk in [reply[:8], reply[8:]]:
                data = json.dumps({
                    "choices": [{"delta": {"content": chunk}, "finish_reason": None}]
                }, ensure_ascii=False)
                self.wfile.write(("data: " + data + "\n\n").encode("utf-8"))
                self.wfile.flush()
                time.sleep(0.05)
            self.wfile.write(b"data: [DONE]\n\n")
            self.wfile.flush()
        else:
            self._json({
                "choices": [{"message": {"role": "assistant", "content": reply}, "finish_reason": "stop"}]
            })


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=18991)
    parser.add_argument("--host", default="0.0.0.0")
    args = parser.parse_args()
    server = ThreadingHTTPServer((args.host, args.port), Handler)
    print("mock provider listening on %s:%d" % (args.host, args.port), flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
