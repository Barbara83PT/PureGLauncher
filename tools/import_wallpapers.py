#!/usr/bin/env python3
"""Converte imagens de wallpapers_temp/ para WebP 1920x1080 (qualidade 85) em assets do launcher.

Suporta Pillow quando disponível e recorre automaticamente a Java ImageIO + libwebp.so.7
caso o ambiente não tenha Pillow nem cwebp/ffmpeg instalados.
"""

from __future__ import annotations

import argparse
import ctypes
import os
import struct
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Optional, Tuple

SUPPORTED_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}

JAVA_RESIZER_SOURCE = r"""
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

public class CoverResizer {
    public static void main(String[] args) throws Exception {
        String mode = args[0];
        Path inputPath = Path.of(args[1]);
        Path outputPath = Path.of(args[2]);
        int targetW = Integer.parseInt(args[3]);
        int targetH = Integer.parseInt(args[4]);

        BufferedImage src;
        if ("--raw-rgba".equals(mode)) {
            int inW = Integer.parseInt(args[5]);
            int inH = Integer.parseInt(args[6]);
            byte[] raw = Files.readAllBytes(inputPath);
            src = new BufferedImage(inW, inH, BufferedImage.TYPE_INT_ARGB);
            int[] px = new int[inW * inH];
            for (int i = 0; i < px.length; i++) {
                int base = i * 4;
                int r = raw[base] & 0xFF;
                int g = raw[base + 1] & 0xFF;
                int b = raw[base + 2] & 0xFF;
                int a = raw[base + 3] & 0xFF;
                px[i] = (a << 24) | (r << 16) | (g << 8) | b;
            }
            src.setRGB(0, 0, inW, inH, px, 0, inW);
        } else {
            src = ImageIO.read(inputPath.toFile());
            if (src == null) {
                throw new IllegalArgumentException("Imagem não suportada por ImageIO: " + inputPath);
            }
        }

        double srcW = src.getWidth();
        double srcH = src.getHeight();
        double targetAspect = targetW / (double) targetH;
        double srcAspect = srcW / srcH;

        int cropX = 0;
        int cropY = 0;
        int cropW = src.getWidth();
        int cropH = src.getHeight();

        if (srcAspect > targetAspect) {
            cropW = Math.max(1, (int) Math.round(srcH * targetAspect));
            cropX = Math.max(0, (src.getWidth() - cropW) / 2);
        } else if (srcAspect < targetAspect) {
            cropH = Math.max(1, (int) Math.round(srcW / targetAspect));
            cropY = Math.max(0, (src.getHeight() - cropH) / 2);
        }

        // Se o corte for exatamente igual ao alvo, não reescalar desnecessariamente
        BufferedImage working = src;
        int curX = cropX;
        int curY = cropY;
        int curW = cropW;
        int curH = cropH;

        // Recortar primeiro para a proporção 16:9 e fazer redução em 2 passos se a redução for > ~1.35x,
        // preservando micro-textura nas folhas, rochas e areia sem efeito suavizado
        if (curW > targetW * 1.35 || curH > targetH * 1.35) {
            int midW = Math.max(targetW + 1, (int) Math.round((curW + targetW) * 0.55));
            int midH = Math.max(targetH + 1, (int) Math.round((curH + targetH) * 0.55));
            BufferedImage mid = new BufferedImage(midW, midH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gm = mid.createGraphics();
            gm.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            gm.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            gm.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            gm.drawImage(working, 0, 0, midW, midH, curX, curY, curX + curW, curY + curH, null);
            gm.dispose();
            working = mid;
            curX = 0;
            curY = 0;
            curW = midW;
            curH = midH;
        }

        BufferedImage dst = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dst.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.drawImage(working, 0, 0, targetW, targetH, curX, curY, curX + curW, curY + curH, null);
        g2.dispose();

        int[] outPx = dst.getRGB(0, 0, targetW, targetH, null, 0, targetW);
        byte[] rgba = new byte[outPx.length * 4];
        for (int i = 0; i < outPx.length; i++) {
            int argb = outPx[i];
            int base = i * 4;
            rgba[base] = (byte) ((argb >> 16) & 0xFF);
            rgba[base + 1] = (byte) ((argb >> 8) & 0xFF);
            rgba[base + 2] = (byte) (argb & 0xFF);
            rgba[base + 3] = (byte) ((argb >> 24) & 0xFF);
        }
        Files.write(outputPath, rgba);
    }
}
"""


def load_libwebp() -> ctypes.CDLL:
    for candidate in (
        "libwebp.so.7",
        "/usr/lib/x86_64-linux-gnu/libwebp.so.7",
        "/usr/lib/aarch64-linux-gnu/libwebp.so.7",
        "libwebp.so",
    ):
        try:
            lib = ctypes.CDLL(candidate)
            lib.WebPEncodeRGBA.argtypes = [
                ctypes.c_void_p,
                ctypes.c_int,
                ctypes.c_int,
                ctypes.c_int,
                ctypes.c_float,
                ctypes.POINTER(ctypes.c_void_p),
            ]
            lib.WebPEncodeRGBA.restype = ctypes.c_size_t
            lib.WebPDecodeRGBA.argtypes = [
                ctypes.c_void_p,
                ctypes.c_size_t,
                ctypes.POINTER(ctypes.c_int),
                ctypes.POINTER(ctypes.c_int),
            ]
            lib.WebPDecodeRGBA.restype = ctypes.c_void_p
            lib.WebPFree.argtypes = [ctypes.c_void_p]
            lib.WebPFree.restype = None
            return lib
        except OSError:
            continue
    raise RuntimeError("Não foi possível carregar libwebp para codificação WebP.")


def decode_webp_rgba(libwebp: ctypes.CDLL, webp_path: Path) -> Tuple[bytes, int, int]:
    raw = webp_path.read_bytes()
    buf = (ctypes.c_ubyte * len(raw)).from_buffer_copy(raw)
    w = ctypes.c_int()
    h = ctypes.c_int()
    ptr = libwebp.WebPDecodeRGBA(ctypes.cast(buf, ctypes.c_void_p), len(raw), ctypes.byref(w), ctypes.byref(h))
    if not ptr:
        raise RuntimeError(f"Falha ao descodificar WebP: {webp_path}")
    try:
        rgba = ctypes.string_at(ptr, w.value * h.value * 4)
        return rgba, w.value, h.value
    finally:
        libwebp.WebPFree(ptr)


def encode_rgba_webp(libwebp: ctypes.CDLL, rgba: bytes, width: int, height: int, quality: float) -> bytes:
    stride = width * 4
    buf = (ctypes.c_ubyte * len(rgba)).from_buffer_copy(rgba)
    out_ptr = ctypes.c_void_p()
    try:
        size = libwebp.WebPEncodeRGBA(
            ctypes.cast(buf, ctypes.c_void_p),
            width,
            height,
            stride,
            ctypes.c_float(quality),
            ctypes.byref(out_ptr),
        )
        if size == 0 or not out_ptr.value:
            raise RuntimeError(f"WebPEncodeRGBA devolveu 0 bytes (q={quality})")
        return ctypes.string_at(out_ptr.value, size)
    finally:
        if out_ptr.value:
            libwebp.WebPFree(out_ptr)


def convert_with_pillow(src: Path, dst: Path, width: int, height: int, quality: int) -> bool:
    try:
        from PIL import Image, ImageOps
    except ImportError:
        return False

    with Image.open(src) as img:
        has_alpha = img.mode in ("RGBA", "LA") or "transparency" in img.info
        converted = img.convert("RGBA" if has_alpha else "RGB")
        fitted = ImageOps.fit(converted, (width, height), method=Image.Resampling.LANCZOS, centering=(0.5, 0.5))
        fitted.save(dst, format="WEBP", quality=quality, method=6)
    return True


def convert_with_java_and_libwebp(
    java_file: Path,
    libwebp: ctypes.CDLL,
    tmp_dir: Path,
    src: Path,
    dst: Path,
    width: int,
    height: int,
    quality: float,
) -> None:
    raw_out = tmp_dir / f"{src.stem}_out.rgba"
    if src.suffix.lower() == ".webp":
        decoded_rgba, in_w, in_h = decode_webp_rgba(libwebp, src)
        raw_in = tmp_dir / f"{src.stem}_in.rgba"
        raw_in.write_bytes(decoded_rgba)
        cmd = ["java", str(java_file), "--raw-rgba", str(raw_in), str(raw_out), str(width), str(height), str(in_w), str(in_h)]
    else:
        cmd = ["java", str(java_file), "--image", str(src), str(raw_out), str(width), str(height)]

    subprocess.run(cmd, check=True)
    resized_rgba = raw_out.read_bytes()
    webp_bytes = encode_rgba_webp(libwebp, resized_rgba, width, height, quality)
    dst.write_bytes(webp_bytes)


def convert_directory(
    source: Path,
    dest: Path,
    width: int,
    height: int,
    quality: int,
    single_file: Optional[Path] = None,
    output_name: Optional[str] = None,
) -> int:
    dest.mkdir(parents=True, exist_ok=True)
    if single_file is not None:
        inputs = [single_file]
    else:
        if not source.exists():
            print(f"Pasta de origem não existe: {source}")
            return 0
        inputs = sorted(
            p for p in source.iterdir()
            if p.is_file() and p.suffix.lower() in SUPPORTED_EXTENSIONS
        )

    if not inputs:
        print(f"Aviso: nenhuma imagem encontrada em {source}. Nada a converter.")
        return 0

    with tempfile.TemporaryDirectory(prefix="pureg_import_wp_") as td:
        tmp_dir = Path(td)
        java_file = tmp_dir / "CoverResizer.java"
        java_file.write_text(JAVA_RESIZER_SOURCE, encoding="utf-8")
        libwebp: Optional[ctypes.CDLL] = None

        converted = 0
        for src in inputs:
            target_stem = output_name if (single_file is not None and output_name) else src.stem
            dst = dest / f"{target_stem}.webp"
            if not convert_with_pillow(src, dst, width, height, quality):
                if libwebp is None:
                    libwebp = load_libwebp()
                convert_with_java_and_libwebp(
                    java_file=java_file,
                    libwebp=libwebp,
                    tmp_dir=tmp_dir,
                    src=src,
                    dst=dst,
                    width=width,
                    height=height,
                    quality=float(quality),
                )
            kb = dst.stat().st_size / 1024.0
            print(f"[OK] {src.name} -> {dst} ({width}x{height}, q={quality}, {kb:.1f} KB)")
            converted += 1

    print(f"Concluído: {converted} imagem(ns) convertida(s) em {dest}.")
    return 0


def parse_resolution(raw: str) -> Tuple[int, int]:
    cleaned = raw.strip().lower().replace("×", "x")
    parts = cleaned.split("x")
    if len(parts) != 2:
        raise argparse.ArgumentTypeError(
            f"Resolução inválida '{raw}'. Utiliza o formato LARGURAxALTURA (ex.: 1280x720 ou 1920x1080)."
        )
    try:
        width = int(parts[0])
        height = int(parts[1])
    except ValueError as exc:
        raise argparse.ArgumentTypeError(
            f"Dimensões inválidas em '{raw}'. Utiliza inteiros positivos (ex.: 1280x720)."
        ) from exc
    if width <= 0 or height <= 0:
        raise argparse.ArgumentTypeError("Largura e altura têm de ser superiores a zero.")
    return width, height


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(
        description="Converte imagens de wallpapers_temp/ para WebP (padrão 1920x1080 ou --resolution 1280x720, qualidade 85)."
    )
    parser.add_argument("--source", type=Path, default=root / "wallpapers_temp")
    parser.add_argument("--dest", type=Path, default=root / "app" / "src" / "main" / "assets" / "wallpapers" / "packs" / "default")
    parser.add_argument("--resolution", type=parse_resolution, default=None, help="Resolução alvo no formato LxA (ex.: 1280x720 ou 1920x1080)")
    parser.add_argument("--width", type=int, default=1920)
    parser.add_argument("--height", type=int, default=1080)
    parser.add_argument("--quality", type=int, default=85)
    parser.add_argument("--file", type=Path, default=None, help="Converter apenas um ficheiro específico")
    parser.add_argument("--output-name", type=str, default=None, help="Nome base de saída para --file")
    args = parser.parse_args()

    target_width, target_height = args.resolution if args.resolution is not None else (args.width, args.height)

    return convert_directory(
        source=args.source,
        dest=args.dest,
        width=target_width,
        height=target_height,
        quality=args.quality,
        single_file=args.file,
        output_name=args.output_name,
    )


if __name__ == "__main__":
    raise SystemExit(main())
