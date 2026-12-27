#!/usr/bin/env python3
"""Servidor HTTP local leve para a pré-visualização web do motor MinimalSky (sem CORS)."""

from __future__ import annotations

import argparse
import functools
import http.server
import pathlib
import socketserver
import sys


class QuietHandler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {
        **http.server.SimpleHTTPRequestHandler.extensions_map,
        ".webp": "image/webp",
        ".html": "text/html; charset=utf-8",
        ".js": "application/javascript; charset=utf-8",
        ".css": "text/css; charset=utf-8",
    }

    def end_headers(self) -> None:
        self.send_header("Cache-Control", "no-store")
        super().end_headers()


class ReusableTCPServer(socketserver.TCPServer):
    allow_reuse_address = True


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Serve a raiz do PureGLauncher localmente para testar tools/sky_preview/.",
    )
    parser.add_argument("--host", default="127.0.0.1", help="Endereço de escuta (por defeito 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8765, help="Porta HTTP (por defeito 8765)")
    args = parser.parse_args()

    repo_root = pathlib.Path(__file__).resolve().parent.parent.parent
    handler = functools.partial(QuietHandler, directory=str(repo_root))

    with ReusableTCPServer((args.host, args.port), handler) as httpd:
        url = f"http://{args.host}:{args.port}/tools/sky_preview/"
        print(f"PureG Sky Preview a correr em: {url}", flush=True)
        print(f"Raiz servida: {repo_root}", flush=True)
        print("Prima Ctrl+C para terminar.", flush=True)
        try:
            httpd.serve_forever()
        except KeyboardInterrupt:
            print("\nServidor encerrado.", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
